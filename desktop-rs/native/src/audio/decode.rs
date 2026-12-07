// one long-lived thread that turns the current song into samples at the speaker's rate, fades into the next one, and keeps the ring topped up

use super::mix::Mixer;
use super::speed::Stretch;
use sonara_core::automix::planner::TransitionPlan;
use super::stream::{Reader, StreamBuffer};
use super::Shared;
use rtrb::Producer;
use rubato::audioadapter_buffers::direct::InterleavedSlice;
use rubato::{Fft, FixedSync, Resampler};
use std::sync::atomic::Ordering;
use std::sync::mpsc::{Receiver, RecvTimeoutError};
use std::sync::{Arc, OnceLock};
use std::time::Duration;
use symphonia::core::codecs::audio::{AudioDecoder, AudioDecoderOptions};
use symphonia::core::codecs::registry::CodecRegistry;
use symphonia::core::common::Tier;
use symphonia::core::formats::probe::Hint;
use symphonia::core::formats::{FormatOptions, FormatReader, SeekMode, SeekTo, TrackType};
use symphonia::core::io::{MediaSourceStream, MediaSourceStreamOptions};
use symphonia::core::meta::MetadataOptions;
use symphonia::core::units::Time;

// the resampler takes the song this many frames at a time
const CHUNK: usize = 1024;

// the next song only opens once this much of it has arrived, so opening it never stalls the one still playing
pub(crate) const NEXT_READY_BYTES: usize = 192 * 1024;

pub(crate) enum Command {
    Load { buffer: Arc<StreamBuffer>, gain: f32, duration: f64 },
    // the song to fade into (or follow with no gap) once this one nears its end
    Queue { buffer: Arc<StreamBuffer>, gain: f32, duration: f64 },
    Unqueue,
    // how to mix into the queued song, from automix; none goes back to the plain crossfade
    Plan(Option<Box<TransitionPlan>>),
    // a skip that mixes: blend into the queued song over this many seconds starting now, instead of cutting
    MixNow(f64),
    Seek(f64),
    Stop,
}

// the song being decoded, its demuxer, its decoder and the resampler between its rate and the speaker's
struct Session {
    format: Box<dyn FormatReader>,
    decoder: Box<dyn AudioDecoder>,
    track: u32,
    meta: super::DecodedMeta,
    resampler: Option<Fft<f32>>,
    // decoded stereo waiting to fill a resampler chunk
    pending: Vec<f32>,
    // frames to throw away after a seek, which lands a little before where it was asked to
    skip: u64,
    scratch: Vec<f32>,
}

// a song with what it needs around its session, its bytes, its loudness evening, its length and how far it has been decoded
struct Track {
    session: Session,
    buffer: Arc<StreamBuffer>,
    gain: f32,
    duration: f64,
    // output frames made from it so far, which says where in the song the decoder is
    frames: u64,
    // played faster to beatmatch the song before it, and eased back to its own tempo once the mix is over
    tempo: Option<Tempo>,
}

// the most a song is sped up to meet the one before it, as on the kotlin desktop
const MAX_TEMPO: f64 = 1.1;
// how much of the speed-up comes off on each beat once a mix is over
const TEMPO_STEP_PER_BEAT: f64 = 0.0075;
const EASE_FALLBACK_SECONDS: f64 = 0.5;

struct Tempo {
    stretch: Stretch,
    rate: f64,
    // the step taken off every `every` output frames, from `next` on; no step while the mix is still running
    step: f64,
    every: u64,
    next: u64,
    out: u64,
}

impl Tempo {
    fn pass(&mut self, stereo: Vec<f32>) -> Vec<f32> {
        let out = self.stretch.process(stereo, self.rate as f32);
        self.out += (out.len() / 2) as u64;
        out
    }

    // a step off the speed-up for each beat gone by, true when it took one
    fn ease(&mut self) -> bool {
        let mut eased = false;
        while self.step > 0.0 && self.out >= self.next && self.rate > 1.0 {
            self.rate = (self.rate - self.step).max(1.0);
            self.next += self.every;
            eased = true;
        }
        if self.rate <= 1.0001 {
            self.rate = 1.0;
        }
        eased
    }
}

// a song waiting its turn, not opened yet
struct Queued {
    buffer: Arc<StreamBuffer>,
    gain: f32,
    duration: f64,
}

// two songs overlapping, the outgoing one fading down while the next one comes up
struct Fade {
    next: Track,
    mixer: Mixer,
    out: Vec<f32>,
    inc: Vec<f32>,
    out_ended: bool,
    // the speaker has been told to show the next song from the handoff on
    switched: bool,
}

struct Decoder {
    shared: Arc<Shared>,
    rate: u32,
    channels: usize,
    current: Option<Track>,
    queued: Option<Queued>,
    fade: Option<Fade>,
    plan: Option<TransitionPlan>,
    // samples ready for the ring, and the frames written into it so far
    ready: Vec<f32>,
    written: u64,
    // the playback speed stage, on the finished stereo before it's spread over the speaker's channels
    stretch: Stretch,
}

pub(crate) fn run(commands: Receiver<Command>, mut ring: Producer<f32>, shared: Arc<Shared>, out_rate: u32, out_channels: usize) {
    let stretch = Stretch::new(2, out_rate);
    let mut d = Decoder { shared, rate: out_rate, channels: out_channels, current: None, queued: None, fade: None, plan: None, ready: Vec::new(), written: 0, stretch };
    loop {
        // when idle it sleeps until told to do something, and when busy it only glances at the mailbox between chunks
        let command = if d.current.is_none() && d.ready.is_empty() {
            match commands.recv() {
                Ok(c) => Some(c),
                Err(_) => return,
            }
        } else {
            match commands.recv_timeout(Duration::ZERO) {
                Ok(c) => Some(c),
                Err(RecvTimeoutError::Timeout) => None,
                Err(RecvTimeoutError::Disconnected) => return,
            }
        };
        if let Some(command) = command {
            d.obey(command);
            d.shared.mixing.store(d.fade.is_some(), Ordering::Release);
            continue;
        }
        d.shared.mixing.store(d.fade.is_some(), Ordering::Release);

        // samples go into the ring in whole frames, as many as fit, and the rest waits for the speaker to make room
        if !d.ready.is_empty() {
            let fits = (ring.slots() / d.channels) * d.channels;
            let n = fits.min(d.ready.len());
            if n == 0 {
                std::thread::sleep(Duration::from_millis(5));
                continue;
            }
            if let Ok(chunk) = ring.write_chunk_uninit(n) {
                chunk.fill_from_iter(d.ready.drain(..n));
                d.written += (n / d.channels) as u64;
            }
            continue;
        }
        d.produce();
    }
}

impl Decoder {
    fn obey(&mut self, command: Command) {
        match command {
            Command::Load { buffer, gain, duration } => {
                self.ready.clear();
                self.stretch.reset();
                self.fade = None;
                self.queued = None;
                self.plan = None;
                self.flush(0.0);
                self.shared.decoded_all.store(false, Ordering::Release);
                self.shared.ended.store(false, Ordering::Release);
                self.current = match open(buffer.clone(), self.rate) {
                    Ok(session) => {
                        if let Ok(mut slot) = self.shared.decoded.lock() {
                            *slot = session.meta.clone();
                        }
                        Some(Track { session, buffer, gain, duration, frames: 0, tempo: None })
                    }
                    // a song skipped while it was still opening goes quietly, or its error would land on the next one
                    Err(e) => {
                        if !buffer.dropped() {
                            self.shared.fail(e);
                        }
                        None
                    }
                };
            }
            Command::Queue { buffer, gain, duration } => {
                if self.fade.is_none() {
                    self.queued = Some(Queued { buffer, gain, duration });
                    self.plan = None;
                }
            }
            Command::Unqueue => {
                if self.fade.is_none() {
                    self.queued = None;
                    self.plan = None;
                }
            }
            Command::Plan(plan) => {
                if self.fade.is_none() {
                    self.plan = plan.map(|p| *p);
                }
            }
            Command::MixNow(seconds) => self.mix_now(seconds),
            Command::Seek(seconds) => {
                // a switch the speaker hasn't reached yet happens now, so the ui and the sound agree on which song this seek is in
                if self.shared.switch_at.swap(u64::MAX, Ordering::AcqRel) != u64::MAX {
                    self.shared.switched.store(true, Ordering::Release);
                }
                // a mix in progress is called off: past its handoff the next song is the one on screen, so it carries on
                // alone and the seek is in it, and before that the next song goes back to waiting
                if let Some(fade) = self.fade.take() {
                    if fade.switched {
                        self.current = Some(Track { tempo: None, ..fade.next });
                    } else {
                        self.queued = Some(Queued { buffer: fade.next.buffer, gain: fade.next.gain, duration: fade.next.duration });
                    }
                }
                if let Some(track) = &mut self.current {
                    track.tempo = None;
                }
                if let Some(track) = &mut self.current {
                    self.ready.clear();
                    self.stretch.reset();
                    track.session.seek(seconds);
                    track.frames = (seconds * self.rate as f64) as u64;
                    self.flush(seconds);
                    self.shared.decoded_all.store(false, Ordering::Release);
                    self.shared.ended.store(false, Ordering::Release);
                }
            }
            Command::Stop => {
                self.current = None;
                self.queued = None;
                self.fade = None;
                self.plan = None;
                self.ready.clear();
                self.stretch.reset();
                self.flush(0.0);
            }
        }
    }

    // empties what's queued for the speaker and starts counting the position again from seconds
    fn flush(&self, seconds: f64) {
        self.shared.switch_at.store(u64::MAX, Ordering::Release);
        self.shared.rebase_at.store(u64::MAX, Ordering::Release);
        self.shared.base_ms.store((seconds * 1000.0) as u64, Ordering::Release);
        self.shared.flush.store(true, Ordering::Release);
        // the speaker drops what's queued on its next pass, which is a few milliseconds away
        for _ in 0..100 {
            if !self.shared.flush.load(Ordering::Acquire) {
                break;
            }
            std::thread::sleep(Duration::from_millis(2));
        }
    }

    // where in the output the next sample to be made will land
    fn produced(&self) -> u64 {
        self.written + (self.ready.len() / self.channels) as u64
    }

    fn fade_secs(&self) -> f64 {
        self.shared.crossfade_ms.load(Ordering::Acquire) as f64 / 1000.0
    }

    fn produce(&mut self) {
        if self.fade.is_some() {
            self.produce_fade();
            return;
        }
        let Some(track) = &self.current else { return };
        // automix's planned moment, or close enough to the end for the crossfade, with the next song in hand
        let at = track.frames as f64 / self.rate as f64;
        let (due, fade, cue) = match &self.plan {
            Some(p) => (!p.blocked && p.fade_seconds > 0.05 && at >= p.transition_start && at < p.transition_end.max(p.transition_start + 0.5), p.fade_seconds, p.incoming_cue_time.max(0.0)),
            None => {
                let fade = self.fade_secs();
                (fade > 0.05 && track.duration > fade * 2.0 && at >= track.duration - fade, fade, 0.0)
            }
        };
        // a song entered partway in needs its bytes that far along, or opening it would stall the one still playing
        let ready = self.queued.as_ref().is_some_and(|q| q.buffer.has_enough(NEXT_READY_BYTES) && (cue <= 0.0 || q.buffer.has_through(cue / q.duration.max(1.0), NEXT_READY_BYTES)));
        if due && ready {
            if let Some(mut next) = self.open_queued() {
                let plan = self.plan.take();
                if cue > 0.0 {
                    next.session.seek(cue);
                    next.frames = (cue * self.rate as f64) as u64;
                }
                let rate = plan.as_ref().map_or(1.0, |p| p.incoming_playback_rate);
                if rate > 1.0001 {
                    next.tempo = Some(Tempo { stretch: Stretch::new(2, self.rate), rate: rate.min(MAX_TEMPO), step: 0.0, every: 0, next: 0, out: 0 });
                }
                let mixer = Mixer::new(plan, fade, self.rate, 2);
                self.fade = Some(Fade { next, mixer, out: Vec::new(), inc: Vec::new(), out_ended: false, switched: false });
                return;
            }
        }
        let speed = self.shared.speed();
        let rate = self.rate as f64;
        let Some(track) = &mut self.current else { return };
        match track.session.next_stereo() {
            Some(mut stereo) => {
                scale(&mut stereo, track.gain);
                let from = track.frames;
                track.frames += (stereo.len() / 2) as u64;
                let mut rebase = false;
                if let Some(t) = &mut track.tempo {
                    stereo = t.pass(stereo);
                    rebase = t.ease();
                    if t.rate <= 1.0 {
                        // back at its own tempo: what the stretch still holds goes out as it is and the song plays straight
                        stereo.extend(t.stretch.drain());
                        track.tempo = None;
                        rebase = true;
                    }
                }
                if rebase {
                    let ms = (from as f64 / rate * 1000.0) as u64;
                    rebase_at(&self.shared, self.written + (self.ready.len() / self.channels) as u64, ms);
                }
                emit(&mut self.stretch, speed, stereo, self.channels, &mut self.ready);
            }
            None => self.finish_current(),
        }
    }

    // the queued song blends in from here over the asked length, kept inside what's left of either song, as an equal-power
    // fade like the kotlin desktop's skip-mix
    fn mix_now(&mut self, seconds: f64) {
        let Some(track) = &self.current else { return };
        if self.fade.is_some() || !self.queued.as_ref().is_some_and(|q| q.buffer.has_enough(NEXT_READY_BYTES)) {
            return;
        }
        let at = track.frames as f64 / self.rate as f64;
        let left = if track.duration > 0.0 { track.duration - at } else { f64::INFINITY };
        let next_length = self.queued.as_ref().map_or(f64::INFINITY, |q| if q.duration > 0.0 { q.duration } else { f64::INFINITY });
        let fade = seconds.min(left).min(next_length).max(2.0);
        let Some(next) = self.open_queued() else { return };
        self.plan = None;
        let plan = TransitionPlan { should_start: true, transition_start: at, transition_end: at + fade, fade_seconds: fade, ..Default::default() };
        let mixer = Mixer::new(Some(plan), fade, self.rate, 2);
        self.fade = Some(Fade { next, mixer, out: Vec::new(), inc: Vec::new(), out_ended: false, switched: false });
    }

    // the song ran out, a failed download says so unless the song was skipped, a queued song follows with no gap, otherwise the speaker plays out what's left
    fn finish_current(&mut self) {
        if let Some(track) = self.current.as_ref().filter(|t| t.buffer.failed()) {
            let skipped = track.buffer.dropped();
            self.current = None;
            if !skipped {
                self.shared.fail("The connection dropped partway through this song.".into());
            }
            return;
        }
        if self.queued.is_some() {
            if let Some(next) = self.open_queued() {
                if let Ok(mut slot) = self.shared.decoded.lock() {
                    *slot = next.session.meta.clone();
                }
                self.mark_switch();
                self.current = Some(next);
                return;
            }
        }
        // the last of the song still held by the speed stage, so a faster song doesn't lose its ending
        let rest = self.stretch.drain();
        spread(&rest, self.channels, &mut self.ready);
        self.current = None;
        self.shared.decoded_all.store(true, Ordering::Release);
    }

    fn open_queued(&mut self) -> Option<Track> {
        let q = self.queued.take()?;
        match open(q.buffer.clone(), self.rate) {
            Ok(session) => Some(Track { session, buffer: q.buffer, gain: q.gain, duration: q.duration, frames: 0, tempo: None }),
            Err(_) => None,
        }
    }

    // the speaker counts the next song from here on, starting at ms into it
    fn mark_switch(&self) {
        self.switch_from(0);
    }

    fn switch_from(&self, ms: u64) {
        self.shared.switch_ms.store(ms, Ordering::Release);
        self.shared.switch_at.store(self.produced(), Ordering::Release);
    }

    // both songs through the mixer, one chunk at a time, and past the faders the sends ringing out over the next song
    fn produce_fade(&mut self) {
        let Some(fade) = &mut self.fade else { return };
        let Some(cur) = &mut self.current else {
            // nothing to fade from any more, the next song simply carries on
            if let Some(f) = self.fade.take() {
                self.current = Some(f.next);
            }
            return;
        };
        let want = CHUNK * 2;
        while fade.out.len() < want && !fade.out_ended {
            match cur.session.next_stereo() {
                Some(mut s) => {
                    scale(&mut s, cur.gain);
                    fade.out.extend_from_slice(&s);
                }
                None => fade.out_ended = true,
            }
        }
        let mut next_ended = false;
        while fade.inc.len() < want {
            match fade.next.session.next_stereo() {
                Some(mut s) => {
                    scale(&mut s, fade.next.gain);
                    fade.next.frames += (s.len() / 2) as u64;
                    let s = match &mut fade.next.tempo {
                        Some(t) => t.pass(s),
                        None => s,
                    };
                    fade.inc.extend_from_slice(&s);
                }
                None => {
                    next_ended = true;
                    break;
                }
            }
        }
        // an outgoing song that ran out is silence for the rest of the mix
        let frames = if fade.out_ended { fade.inc.len() / 2 } else { (fade.out.len() / 2).min(fade.inc.len() / 2) };
        let mut mixed = Vec::with_capacity(frames * 2);
        fade.mixer.mix(&fade.out, &fade.inc, frames, &mut mixed);
        fade.out.drain(..(frames * 2).min(fade.out.len()));
        fade.inc.drain(..frames * 2);
        cur.frames += frames as u64;
        let speed = self.shared.speed();
        emit(&mut self.stretch, speed, mixed, self.channels, &mut self.ready);
        // the player shows the next song once it's the louder one, counting from where it really is
        let rate = self.rate as f64;
        let Some(fade) = &mut self.fade else { return };
        if !fade.switched && fade.mixer.progress() >= fade.mixer.handoff() {
            fade.switched = true;
            let tempo = fade.next.tempo.as_ref().map_or(1.0, |t| t.rate);
            let buffered = (fade.inc.len() / 2) as f64 * tempo;
            let ms = ((fade.next.frames as f64 - buffered).max(0.0) / rate * 1000.0) as u64;
            let meta = fade.next.session.meta.clone();
            self.switch_from(ms);
            if let Ok(mut slot) = self.shared.decoded.lock() {
                *slot = meta;
            }
        }
        let Some(fade) = &mut self.fade else { return };
        let over = fade.mixer.over() || (fade.out_ended && fade.out.is_empty() && fade.mixer.progress() >= 1.0) || next_ended;
        if over {
            if let Some(f) = self.fade.take() {
                let mut next = f.next;
                let beat = f.mixer.plan().map_or(0.0, |p| p.beat_seconds);
                if !f.inc.is_empty() {
                    emit(&mut self.stretch, speed, f.inc, self.channels, &mut self.ready);
                }
                // the speed-up comes off a little on every beat from here, so the tempo drifts home unheard
                if let Some(t) = &mut next.tempo {
                    let steps = ((t.rate - 1.0) / TEMPO_STEP_PER_BEAT).ceil().max(1.0);
                    t.step = (t.rate - 1.0) / steps;
                    t.every = ((if beat > 0.0 { beat } else { EASE_FALLBACK_SECONDS }) * rate).max(1.0) as u64;
                    t.next = t.out + t.every;
                }
                if !f.switched {
                    let ms = (next.frames as f64 / rate * 1000.0) as u64;
                    self.switch_from(ms);
                    if let Ok(mut slot) = self.shared.decoded.lock() {
                        *slot = next.session.meta.clone();
                    }
                }
                self.current = Some(next);
            }
        }
    }
}

// the speaker sets the position to ms when it reaches frame, unless an earlier word is still waiting
fn rebase_at(shared: &Shared, frame: u64, ms: u64) {
    if shared.rebase_at.load(Ordering::Acquire) == u64::MAX {
        shared.rebase_ms.store(ms, Ordering::Release);
        shared.rebase_at.store(frame, Ordering::Release);
    }
}

// stereo through the speed stage, then out over the speaker's channels
fn emit(stretch: &mut Stretch, speed: f32, stereo: Vec<f32>, channels: usize, ready: &mut Vec<f32>) {
    let out = stretch.process(stereo, speed);
    spread(&out, channels, ready);
}

fn scale(stereo: &mut [f32], gain: f32) {
    if (gain - 1.0).abs() > 1e-4 {
        stereo.iter_mut().for_each(|s| *s *= gain);
    }
}

// symphonia's own decoders plus opus, built once, so a phone's opus files and webm downloads play like any other song
fn codecs() -> &'static CodecRegistry {
    static CODECS: OnceLock<CodecRegistry> = OnceLock::new();
    CODECS.get_or_init(|| {
        let mut registry = CodecRegistry::new();
        symphonia::default::register_enabled_codecs(&mut registry);
        registry.register_audio_decoder_at_tier::<symphonia_opus::OpusDecoder>(Tier::Fallback);
        registry
    })
}

// a whole song as mono at its own rate, for automix's analysis; none when it can't be read
pub(crate) fn decode_mono(source: Box<dyn symphonia::core::io::MediaSource>, max_seconds: f64) -> Option<(Vec<f32>, f64)> {
    let stream = MediaSourceStream::new(source, MediaSourceStreamOptions::default());
    let mut hint = Hint::new();
    hint.with_extension("m4a");
    let mut format = symphonia::default::get_probe().probe(&hint, stream, FormatOptions::default(), MetadataOptions::default()).ok()?;
    let track = format.default_track(TrackType::Audio)?;
    let track_id = track.id;
    let params = track.codec_params.as_ref().and_then(|p| p.audio())?.clone();
    let mut decoder = codecs().make_audio_decoder(&params, &AudioDecoderOptions::default()).ok()?;
    let rate = params.sample_rate? as f64;
    let mut mono = Vec::new();
    let mut scratch = Vec::new();
    while let Ok(Some(packet)) = format.next_packet() {
        if packet.track_id != track_id {
            continue;
        }
        let Ok(decoded) = decoder.decode(&packet) else { continue };
        let channels = decoded.spec().channels().count().max(1);
        scratch.clear();
        decoded.copy_to_vec_interleaved::<f32>(&mut scratch);
        mono.extend(scratch.chunks(channels).map(|f| f.iter().sum::<f32>() / channels as f32));
        if mono.len() as f64 >= max_seconds * rate {
            break;
        }
    }
    (!mono.is_empty()).then_some((mono, rate))
}

fn open(buffer: Arc<StreamBuffer>, out_rate: u32) -> Result<Session, String> {
    let failed = buffer.clone();
    let source = MediaSourceStream::new(Box::new(Reader::new(buffer)), MediaSourceStreamOptions::default());
    let mut hint = Hint::new();
    hint.with_extension("m4a");
    let format = symphonia::default::get_probe().probe(&hint, source, FormatOptions::default(), MetadataOptions::default()).map_err(|_| {
        if failed.failed() {
            "Couldn't download this song. Check your connection and try again.".to_string()
        } else {
            "This song's file looks damaged, so it can't play.".to_string()
        }
    })?;
    let track = format.default_track(TrackType::Audio).ok_or("This song has no sound in it.")?;
    let track_id = track.id;
    let params = track.codec_params.as_ref().and_then(|p| p.audio()).ok_or("This song has no sound in it.")?.clone();
    let decoder = codecs()
        .make_audio_decoder(&params, &AudioDecoderOptions::default())
        .map_err(|_| "This song comes in a format the app can't play yet.".to_string())?;
    let in_rate = params.sample_rate.unwrap_or(44_100);
    let channels = params.channels.as_ref().map(|c| c.count()).filter(|&n| n > 0);
    let meta = super::DecodedMeta {
        codec: Some(decoder.codec_info().short_name.to_uppercase()),
        sample_rate: params.sample_rate,
        channels,
        bit_depth: params.bits_per_sample,
        resampled_from: (in_rate != out_rate).then_some(in_rate),
        resampled_to: (in_rate != out_rate).then_some(out_rate),
    };
    let resampler = if in_rate == out_rate {
        None
    } else {
        Some(Fft::<f32>::new(in_rate as usize, out_rate as usize, CHUNK, 2, FixedSync::Input).map_err(|_| "Couldn't match the speaker's sample rate.".to_string())?)
    };
    Ok(Session { format, decoder, track: track_id, meta, resampler, pending: Vec::new(), skip: 0, scratch: Vec::new() })
}

impl Session {
    fn seek(&mut self, seconds: f64) {
        let Some(time) = Time::try_from_secs_f64(seconds.max(0.0)) else { return };
        if let Ok(seeked) = self.format.seek(SeekMode::Accurate, SeekTo::Time { time, track_id: Some(self.track) }) {
            self.skip = seeked.required_ts.get().saturating_sub(seeked.actual_ts.get()) as u64;
        }
        self.decoder.reset();
        self.pending.clear();
        if let Some(r) = &mut self.resampler {
            r.reset();
        }
    }

    // the next stretch of the song as interleaved stereo at the speaker's rate, or none at the end
    fn next_stereo(&mut self) -> Option<Vec<f32>> {
        loop {
            let packet = match self.format.next_packet() {
                Ok(Some(p)) => p,
                Ok(None) | Err(_) => return self.drain(),
            };
            if packet.track_id != self.track {
                continue;
            }
            // a damaged packet is skipped rather than ending the song
            let Ok(decoded) = self.decoder.decode(&packet) else { continue };
            let channels = decoded.spec().channels().count().max(1);
            self.scratch.clear();
            decoded.copy_to_vec_interleaved::<f32>(&mut self.scratch);
            let mut stereo = to_stereo(&self.scratch, channels);
            if self.skip > 0 {
                let drop = (self.skip as usize).min(stereo.len() / 2);
                stereo.drain(..drop * 2);
                self.skip -= drop as u64;
            }
            let out = self.resample(stereo, false);
            if !out.is_empty() {
                return Some(out);
            }
        }
    }

    // whatever the resampler is still holding once the song has run out
    fn drain(&mut self) -> Option<Vec<f32>> {
        if self.resampler.is_none() || self.pending.is_empty() {
            return None;
        }
        let out = self.resample(Vec::new(), true);
        (!out.is_empty()).then_some(out)
    }

    fn resample(&mut self, stereo: Vec<f32>, last: bool) -> Vec<f32> {
        let Some(resampler) = &mut self.resampler else { return stereo };
        self.pending.extend_from_slice(&stereo);
        let mut out = Vec::new();
        let mut chunk_out = vec![0.0f32; resampler.output_frames_max() * 2];
        while self.pending.len() >= CHUNK * 2 || (last && !self.pending.is_empty()) {
            let frames = (self.pending.len() / 2).min(CHUNK);
            let mut input = self.pending[..frames * 2].to_vec();
            // the final short chunk is padded with silence because the resampler only takes whole chunks
            input.resize(CHUNK * 2, 0.0);
            let Ok(input_adapter) = InterleavedSlice::new(&input, 2, CHUNK) else { break };
            let out_frames = resampler.output_frames_max();
            let Ok(mut output_adapter) = InterleavedSlice::new_mut(&mut chunk_out, 2, out_frames) else { break };
            let Ok((_, produced)) = resampler.process_into_buffer(&input_adapter, &mut output_adapter, None) else { break };
            out.extend_from_slice(&chunk_out[..produced * 2]);
            self.pending.drain(..frames * 2);
        }
        out
    }
}

fn to_stereo(samples: &[f32], channels: usize) -> Vec<f32> {
    match channels {
        2 => samples.to_vec(),
        1 => samples.iter().flat_map(|s| [*s, *s]).collect(),
        n => samples.chunks(n).flat_map(|f| [f[0], f[1]]).collect(),
    }
}

// stereo laid out for however many channels the speaker has, left and right first and any others silent
fn spread(stereo: &[f32], channels: usize, out: &mut Vec<f32>) {
    if channels == 2 {
        out.extend_from_slice(stereo);
        return;
    }
    for frame in stereo.chunks(2) {
        match channels {
            1 => out.push((frame[0] + frame[1]) * 0.5),
            _ => {
                out.push(frame[0]);
                out.push(frame[1]);
                out.extend(std::iter::repeat_n(0.0, channels - 2));
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::super::stream::StreamBuffer;
    use super::super::Shared;
    use super::Command;
    use sonara_core::automix::planner::{plan_transition, CrossfadeMode, PlanRequest, TransitionTrackInfo};
    use std::sync::atomic::Ordering;
    use std::sync::Arc;

    fn measure(path: &str) -> (sonara_core::automix::analysis::TrackAnalysis, f64) {
        let (mono, rate) = super::decode_mono(Box::new(std::fs::File::open(path).unwrap()), 1200.0).expect("decode");
        let duration = mono.len() as f64 / rate;
        (sonara_core::automix::analysis::analyze(path, &mono, rate, duration).expect("analysis"), duration)
    }

    // a planned automix between two real files through the decoder thread, by hand:
    // AUTOMIX_A=a.m4a AUTOMIX_B=b.m4a AUTOMIX_OUT=mix.wav cargo test mix_two_real_tracks -- --ignored --nocapture
    #[test]
    #[ignore]
    fn mix_two_real_tracks() {
        let (Ok(a), Ok(b)) = (std::env::var("AUTOMIX_A"), std::env::var("AUTOMIX_B")) else { return };
        let ((first, first_len), (second, second_len)) = (measure(&a), measure(&b));
        println!("A {:.1} bpm conf {:.2} key {} | B {:.1} bpm conf {:.2} key {}", first.bpm, first.beat_confidence, first.key, second.bpm, second.beat_confidence, second.key);
        let info = |id: &str, len: f64| TransitionTrackInfo { id: id.into(), duration_ms: (len * 1000.0) as i64, ..Default::default() };
        let (ia, ib) = (info(&a, first_len), info(&b, second_len));
        let request = |at: f64| PlanRequest { current_track: Some(&ia), next_track: Some(&ib), current_time: at, duration: first_len, mode: CrossfadeMode::Smart, advanced: true, mix_window: true, ..PlanRequest::new(&first, &second) };
        let plan = plan_transition(&request(10.0));
        println!(
            "plan: {:?} {:?} start {:.2} end {:.2} fade {:.2}s beats {} cue {:.2} rate {:.4} swap {:.3} vocal {:.2} reasons {:?} ({})",
            plan.transition_style, plan.filter_variant, plan.transition_start, plan.transition_end, plan.fade_seconds, plan.transition_beats, plan.incoming_cue_time, plan.incoming_playback_rate, plan.bass_swap_fraction, plan.vocal_overlap, plan.policy_reasons, plan.reason
        );
        assert!(!plan.blocked);

        // the decoder thread, with this test standing in for the speaker
        let (rate, channels) = (48_000u32, 2usize);
        let shared = Arc::new(Shared::default());
        let (tx, rx) = std::sync::mpsc::channel();
        let (producer, mut consumer) = rtrb::RingBuffer::new(rate as usize * channels / 2);
        let decoder_shared = shared.clone();
        std::thread::spawn(move || super::run(rx, producer, decoder_shared, rate, channels));
        let lead = 6.0;
        let from = (plan.transition_start - lead).max(0.0);
        tx.send(Command::Load { buffer: StreamBuffer::from_file(a.clone().into()).unwrap(), gain: 1.0, duration: first_len }).unwrap();
        tx.send(Command::Queue { buffer: StreamBuffer::from_file(b.clone().into()).unwrap(), gain: 1.0, duration: second_len }).unwrap();
        tx.send(Command::Plan(Some(Box::new(plan.clone())))).unwrap();
        tx.send(Command::Seek(from)).unwrap();
        let want = ((lead + plan.fade_seconds + 12.0) * rate as f64) as usize * channels;
        let mut out: Vec<f32> = Vec::with_capacity(want);
        let (mut consumed, mut switch) = (0u64, None);
        let mut rebases = Vec::new();
        let started = std::time::Instant::now();
        while out.len() < want && started.elapsed().as_secs() < 60 {
            if shared.flush.swap(false, Ordering::AcqRel) {
                while consumer.pop().is_ok() {}
                out.clear();
                consumed = 0;
                continue;
            }
            let n = (consumer.slots() / channels) * channels;
            if n == 0 {
                std::thread::sleep(std::time::Duration::from_millis(1));
                continue;
            }
            let chunk = consumer.read_chunk(n).unwrap();
            out.extend(chunk.into_iter());
            let frames = (n / channels) as u64;
            let at = shared.switch_at.load(Ordering::Acquire);
            if at != u64::MAX && consumed + frames >= at {
                shared.switch_at.store(u64::MAX, Ordering::Release);
                switch = Some((at, shared.switch_ms.load(Ordering::Acquire)));
            }
            let at = shared.rebase_at.load(Ordering::Acquire);
            if at != u64::MAX && shared.switch_at.load(Ordering::Acquire) == u64::MAX && consumed + frames >= at {
                shared.rebase_at.store(u64::MAX, Ordering::Release);
                rebases.push((at, shared.rebase_ms.load(Ordering::Acquire)));
            }
            consumed += frames;
        }
        tx.send(Command::Stop).unwrap();

        // the levels in 100 ms windows, from the seek on
        let window = rate as usize / 10 * channels;
        let rms: Vec<f32> = out.chunks(window).map(|w| (w.iter().map(|s| s * s).sum::<f32>() / w.len() as f32).sqrt()).collect();
        // the mix and its sends' tail; a song's own peaks before and after it are the song's
        let mixed = ((lead * rate as f64) as usize * channels).min(out.len())..(((lead + plan.fade_seconds + 2.9) * rate as f64) as usize * channels).min(out.len());
        let peak = out[mixed].iter().fold(0.0f32, |m, s| m.max(s.abs()));
        let mix_from = (lead * 10.0) as usize;
        let mix_to = ((lead + plan.fade_seconds) * 10.0) as usize;
        let quietest = rms[mix_from.min(rms.len() - 1)..mix_to.min(rms.len())].iter().fold(f32::MAX, |m, v| m.min(*v));
        let median = {
            let mut sorted = rms.clone();
            sorted.sort_by(|a, b| a.total_cmp(b));
            sorted[sorted.len() / 2]
        };
        println!("peak {peak:.3}, median 100ms rms {median:.3}, quietest in the mix {quietest:.3}");
        let line: String = rms.iter().step_by(5).map(|v| format!("{:.2} ", v)).collect();
        println!("rms every 0.5s from {from:.1}s: {line}");
        if let Ok(path) = std::env::var("AUTOMIX_OUT") {
            let mut wav = Vec::new();
            let bytes = (out.len() * 2) as u32;
            wav.extend_from_slice(b"RIFF");
            wav.extend_from_slice(&(36 + bytes).to_le_bytes());
            wav.extend_from_slice(b"WAVEfmt ");
            wav.extend_from_slice(&16u32.to_le_bytes());
            wav.extend_from_slice(&1u16.to_le_bytes());
            wav.extend_from_slice(&(channels as u16).to_le_bytes());
            wav.extend_from_slice(&rate.to_le_bytes());
            wav.extend_from_slice(&(rate * channels as u32 * 2).to_le_bytes());
            wav.extend_from_slice(&(channels as u16 * 2).to_le_bytes());
            wav.extend_from_slice(&16u16.to_le_bytes());
            wav.extend_from_slice(b"data");
            wav.extend_from_slice(&bytes.to_le_bytes());
            for s in &out {
                wav.extend_from_slice(&((s.clamp(-1.0, 1.0) * 32767.0) as i16).to_le_bytes());
            }
            std::fs::write(path, wav).unwrap();
        }
        let (switch_frame, switch_ms) = switch.expect("the speaker was told to switch songs");
        let switch_secs = switch_frame as f64 / rate as f64;
        println!("switched {switch_secs:.2}s after the seek, into B at {:.2}s; rebased {} times: {:?}", switch_ms as f64 / 1000.0, rebases.len(), rebases.iter().map(|(f, ms)| (*f as f64 / rate as f64, *ms as f64 / 1000.0)).collect::<Vec<_>>());
        let handoff = super::super::mix::handoff_at(&plan) as f64;
        let expect_switch = (plan.transition_start - from) + handoff * plan.fade_seconds;
        assert!((switch_secs - expect_switch).abs() < 0.3, "switch at {switch_secs:.2}s, expected {expect_switch:.2}s");
        let expect_b = plan.incoming_cue_time + handoff * plan.fade_seconds * plan.incoming_playback_rate.clamp(1.0, 1.1);
        assert!((switch_ms as f64 / 1000.0 - expect_b).abs() < 0.3, "B at {:.2}s, expected {expect_b:.2}s", switch_ms as f64 / 1000.0);
        assert!(peak <= 1.0, "clipped at {peak}");
        assert!(quietest > median * 0.05, "a dropout in the mix");
    }

    // the automix analyzer over a real file, by hand: AUTOMIX_FILE=song.m4a cargo test analyse_a_real_track -- --ignored --nocapture
    #[test]
    #[ignore]
    fn analyse_a_real_track() {
        let Ok(path) = std::env::var("AUTOMIX_FILE") else { return };
        let started = std::time::Instant::now();
        let (mono, rate) = super::decode_mono(Box::new(std::fs::File::open(&path).unwrap()), 1200.0).expect("decode");
        let duration = mono.len() as f64 / rate;
        let decoded_in = started.elapsed();
        let started = std::time::Instant::now();
        let a = sonara_core::automix::analysis::analyze("file", &mono, rate, duration).expect("analysis");
        println!("decoded {duration:.1}s in {decoded_in:?}, analysed in {:?}", started.elapsed());
        println!("bpm {:.2} (beat {:.4}s, confidence {:.2}), first beat {:.2}s, key {} ({:.2})", a.bpm, a.beat_interval, a.beat_confidence, a.first_beat, a.key, a.key_confidence);
        println!("audible from {:?}, intro ends {:.1}, outro from {:.1}, content ends {:.1} of {:.1}", a.audible_start_time, a.intro_end_time, a.outro_start_time, a.content_end_time, a.duration);
        println!("mix in {:.1}, mix out {:.1}; vocals {:.2}; {} downbeats, {} phrases, {} energy points", a.mix_in_time, a.mix_out_time, a.vocal_probability, a.downbeats.len(), a.phrase_boundaries.len(), a.energy_curve.len());
        println!("mix-in candidates {:?}", a.mix_in_candidates.iter().take(4).map(|c| (c.time.round(), c.kind.as_str())).collect::<Vec<_>>());
        println!("mix-out candidates {:?}", a.mix_out_candidates.iter().take(4).map(|c| (c.time.round(), c.kind.as_str())).collect::<Vec<_>>());
    }
}
