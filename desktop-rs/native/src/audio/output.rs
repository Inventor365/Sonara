// the speaker, the system calls this for every few milliseconds of sound and it hands over whatever's queued in the ring

use super::Shared;
use cpal::traits::{DeviceTrait, HostTrait, StreamTrait};
use rtrb::Consumer;
use std::sync::atomic::Ordering;
use std::sync::Arc;

// how many samples a pause or resume fades over, so the sound never stops or starts with a click
const FADE_FRAMES: f32 = 480.0;

pub(crate) struct Output {
    // never read, only held, since the sound stops the moment the stream is dropped
    pub _stream: Held,
    pub rate: u32,
    pub channels: usize,
    // which device this plays on, so a change of default output can be followed
    pub device: Option<cpal::DeviceId>,
    pub device_name: Option<String>,
}

pub(crate) enum Held {
    Stream(#[allow(dead_code)] cpal::Stream),
    Silent(#[allow(dead_code)] Silent),
}

// SONARA_SILENT_OUTPUT=1 plays into nothing at a real speaker's pace, for checking playback timing (listen together's
// sync) on a computer with no sound card; a null device would take a whole song in a moment
pub(crate) struct Silent(Arc<std::sync::atomic::AtomicBool>);

impl Drop for Silent {
    fn drop(&mut self) {
        self.0.store(true, Ordering::Release);
    }
}

pub(crate) fn silent_wanted() -> bool {
    std::env::var("SONARA_SILENT_OUTPUT").is_ok_and(|v| v == "1")
}

// a speaker someone can pick, its id as text so it keeps in the settings, and its name
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct OutputChoice {
    pub id: String,
    pub name: String,
}

// the system's current default output, to compare against the one in use
pub(crate) fn default_device() -> Option<cpal::DeviceId> {
    cpal::default_host().default_output_device().and_then(|d| d.id().ok())
}

// every speaker the system has right now, slow on some linux setups so it's never asked from a frame
pub fn devices() -> Vec<OutputChoice> {
    let Ok(found) = cpal::default_host().output_devices() else { return Vec::new() };
    found
        .filter_map(|d| {
            let id = d.id().ok()?.to_string();
            let name = d.description().ok().map(|n| n.name().to_string()).unwrap_or_else(|| id.clone());
            Some(OutputChoice { id, name })
        })
        .collect()
}

// the picked speaker when it's plugged in, otherwise the system's default one
fn pick(host: &cpal::Host, preferred: Option<&str>) -> Option<cpal::Device> {
    let chosen = preferred.and_then(|p| p.parse::<cpal::DeviceId>().ok()).and_then(|id| host.device_by_id(&id));
    chosen.or_else(|| host.default_output_device())
}

// true when the picked speaker is plugged in, so a player on the default one can move back to it
pub(crate) fn has_device(id: &str) -> bool {
    id.parse::<cpal::DeviceId>().ok().is_some_and(|id| cpal::default_host().device_by_id(&id).is_some())
}

// the picked or default output device at its own rate, so the system never switches the hardware's rate under other apps
pub(crate) fn open(shared: Arc<Shared>, preferred: Option<&str>, make_ring: impl FnOnce(u32, usize) -> Consumer<f32>) -> Result<Output, String> {
    let host = cpal::default_host();
    let silent = silent_wanted();
    let device = if silent { None } else { Some(pick(&host, preferred).ok_or("There's no sound output on this computer.")?) };
    let supported = match &device {
        Some(d) => Some(d.default_output_config().map_err(|_| "Couldn't use the sound output. Check your speakers or headphones.".to_string())?),
        None => None,
    };
    let rate = supported.as_ref().map_or(48_000, |s| s.sample_rate());
    let channels = supported.as_ref().map_or(2, |s| s.channels() as usize);
    let mut ring = make_ring(rate, channels);
    let mut level = 0.0f32;
    let mut gain = 1.0f32;
    let mut equalizer = super::eq::Equalizer::new(rate, channels);
    // frames taken out of the ring since it was made, played or dropped, matching the decoder's count of frames put in
    let mut consumed: u64 = 0;

    let callback_shared = shared.clone();
    let mut fill = move |out: &mut [f32]| {
        let shared = &callback_shared;
        shared.beats.fetch_add(1, Ordering::Relaxed);
        let ch = channels.max(1);
        if shared.flush.load(Ordering::Acquire) {
            let queued = ring.slots();
            if let Ok(chunk) = ring.read_chunk(queued) {
                chunk.commit_all();
            }
            consumed += (queued / ch) as u64;
            shared.played.store(0, Ordering::Release);
            shared.flush.store(false, Ordering::Release);
        }
        let frames = out.len() / ch;
        let paused = shared.paused.load(Ordering::Acquire);
        // a paused speaker that has already faded out takes nothing from the ring, so the song waits where it was
        if paused && level <= 0.0 {
            out.fill(0.0);
            return;
        }
        let target_gain = f32::from_bits(shared.gain.load(Ordering::Acquire));
        let available = (ring.slots() / ch) * ch;
        let n = available.min(out.len());
        let step_level = if paused { -1.0 / FADE_FRAMES } else { 1.0 / FADE_FRAMES };
        let step_gain = (target_gain - gain) / frames.max(1) as f32;
        if let Ok(chunk) = ring.read_chunk(n) {
            let (a, b) = chunk.as_slices();
            for (i, sample) in a.iter().chain(b.iter()).enumerate() {
                if i % ch == 0 {
                    level = (level + step_level).clamp(0.0, 1.0);
                    gain += step_gain;
                }
                out[i] = sample * level * gain;
            }
            chunk.commit_all();
        }
        equalizer.process(&shared.eq, &mut out[..n]);
        out[n..].fill(0.0);
        gain = target_gain;
        let taken = (n / ch) as u64;
        // the next song starts somewhere in these frames, and from there on the position counts it
        let switch_at = shared.switch_at.load(Ordering::Acquire);
        if switch_at != u64::MAX && consumed + taken >= switch_at {
            shared.switch_at.store(u64::MAX, Ordering::Release);
            shared.base_ms.store(shared.switch_ms.load(Ordering::Acquire), Ordering::Release);
            shared.played.store(consumed + taken - switch_at, Ordering::Release);
            shared.switched.store(true, Ordering::Release);
        } else {
            shared.played.fetch_add(taken, Ordering::AcqRel);
        }
        // the decoder's word on where the song really is at a frame, for a deck it's playing faster than the position counts
        let rebase_at = shared.rebase_at.load(Ordering::Acquire);
        if rebase_at != u64::MAX && shared.switch_at.load(Ordering::Acquire) == u64::MAX && consumed + taken >= rebase_at {
            shared.rebase_at.store(u64::MAX, Ordering::Release);
            shared.base_ms.store(shared.rebase_ms.load(Ordering::Acquire), Ordering::Release);
            shared.played.store(consumed + taken - rebase_at, Ordering::Release);
        }
        consumed += taken;
        if n < out.len() && shared.decoded_all.load(Ordering::Acquire) && ring.is_empty() {
            shared.ended.store(true, Ordering::Release);
        }
    };
    let (Some(device), Some(supported)) = (device, supported) else {
        let stop = Arc::new(std::sync::atomic::AtomicBool::new(false));
        let stopped = stop.clone();
        std::thread::Builder::new()
            .name("sonara-silent-output".into())
            .spawn(move || {
                // 10 ms at a time against a fixed timeline, so sleeping late never adds up to drift
                let block = (rate / 100) as usize * channels;
                let mut out = vec![0.0f32; block];
                let start = std::time::Instant::now();
                let mut blocks: u32 = 0;
                while !stopped.load(Ordering::Acquire) {
                    fill(&mut out);
                    blocks += 1;
                    let due = start + std::time::Duration::from_millis(10) * blocks;
                    if let Some(wait) = due.checked_duration_since(std::time::Instant::now()) {
                        std::thread::sleep(wait);
                    }
                }
            })
            .map_err(|_| "Couldn't start the sound output.".to_string())?;
        return Ok(Output { _stream: Held::Silent(Silent(stop)), rate, channels, device: None, device_name: Some("Silent output".into()) });
    };
    let callback = move |out: &mut [f32], _: &cpal::OutputCallbackInfo| fill(out);
    // a device unplugged or switched off ends the stream, and the player rebuilds it on the next frame
    let lost = shared.clone();
    let errors = move |_: cpal::Error| lost.lost.store(true, Ordering::Release);
    let stream = device
        .build_output_stream::<f32, _, _>(supported.config(), callback, errors, None)
        .map_err(|_| "Couldn't open the sound output. Check your speakers or headphones.".to_string())?;
    stream.play().map_err(|_| "Couldn't start the sound output. Check your speakers or headphones.".to_string())?;
    let device_name = device.description().ok().map(|d| d.name().to_string());
    Ok(Output { _stream: Held::Stream(stream), rate, channels, device: device.id().ok(), device_name })
}
