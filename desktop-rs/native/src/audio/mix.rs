// how an automix plan sounds: the filter each side rides, the fader shapes, and the beat roll, reverb and texture sends
// on the outgoing deck. a port of sonara's kotlin DesktopTransitionRide, TransitionFilter and DesktopTransition* effects,
// with the same numbers, so both desktops mix the same way

use sonara_core::automix::planner::{FilterTransitionVariant, TransitionPlan, TransitionStyle};
use std::f64::consts::PI;

// ---- the filter -------------------------------------------------------------------------------------------------

/// a low-pass at or above this does nothing audible
pub(crate) const OPEN_HZ: f32 = 20_000.0;
/// a high-pass at or below this does nothing audible
pub(crate) const OFF_HZ: f32 = 20.0;
const MAX_HIGH_PASS_HZ: f32 = 2_000.0;
/// frames between coefficient updates
pub(crate) const GLIDE_FRAMES: usize = 64;
const MIN_HZ: f32 = 10.0;
// two cascaded second-order sections, 24 db an octave, with butterworth qs
const STAGES: usize = 2;
const BUTTERWORTH_Q: [f32; STAGES] = [0.54120, 1.30656];
const GLIDE_RATE: f32 = 0.05;
const SETTLED_HZ: f32 = 1.0;
const MAX_CUTOFF_FRACTION: f32 = 0.45;

#[derive(Clone, Copy, Default)]
struct Coefficients {
    a1: [f32; STAGES],
    a2: [f32; STAGES],
    a3: [f32; STAGES],
    k: [f32; STAGES],
}

/// a state-variable low-pass and high-pass pair whose cutoffs glide to where they're aimed
pub(crate) struct TransitionFilter {
    rate: f32,
    target_low: f32,
    target_high: f32,
    low_hz: f32,
    high_hz: f32,
    low_state: Vec<f32>,
    high_state: Vec<f32>,
    low: Coefficients,
    high: Coefficients,
    low_on: bool,
    high_on: bool,
}

impl TransitionFilter {
    pub fn new(channels: usize, rate: u32) -> Self {
        Self {
            rate: rate as f32,
            target_low: OPEN_HZ,
            target_high: OFF_HZ,
            low_hz: OPEN_HZ,
            high_hz: OFF_HZ,
            low_state: vec![0.0; channels * STAGES * 2],
            high_state: vec![0.0; channels * STAGES * 2],
            low: Coefficients::default(),
            high: Coefficients::default(),
            low_on: false,
            high_on: false,
        }
    }

    pub fn set_cutoffs(&mut self, low_pass: f32, high_pass: f32) {
        self.target_low = low_pass.clamp(MIN_HZ, OPEN_HZ);
        self.target_high = high_pass.clamp(OFF_HZ, MAX_HIGH_PASS_HZ);
    }

    pub fn open(&mut self) {
        self.set_cutoffs(OPEN_HZ, OFF_HZ);
    }

    /// one sub-block closer to the targets
    pub fn advance(&mut self) {
        self.low_hz = glide_hz(self.low_hz, self.target_low);
        self.high_hz = glide_hz(self.high_hz, self.target_high);
        self.low_on = self.low_hz < OPEN_HZ - SETTLED_HZ;
        self.high_on = self.high_hz > OFF_HZ + SETTLED_HZ;
        if self.low_on {
            self.low = self.coefficients(self.low_hz);
        }
        if self.high_on {
            self.high = self.coefficients(self.high_hz);
        }
    }


    fn coefficients(&self, hz: f32) -> Coefficients {
        let usable = hz.clamp(MIN_HZ, self.rate * MAX_CUTOFF_FRACTION);
        let g = (PI * usable as f64 / self.rate as f64).tan() as f32;
        let mut c = Coefficients::default();
        for stage in 0..STAGES {
            let k = 1.0 / BUTTERWORTH_Q[stage];
            let a1 = 1.0 / (1.0 + g * (g + k));
            c.a1[stage] = a1;
            c.a2[stage] = g * a1;
            c.a3[stage] = g * (g * a1);
            c.k[stage] = k;
        }
        c
    }

    pub fn filter(&mut self, channel: usize, input: f32) -> f32 {
        let mut value = input;
        if self.low_on {
            for stage in 0..STAGES {
                let i = (channel * STAGES + stage) * 2;
                let (ic1, ic2) = (self.low_state[i], self.low_state[i + 1]);
                let v3 = value - ic2;
                let v1 = self.low.a1[stage] * ic1 + self.low.a2[stage] * v3;
                let v2 = ic2 + self.low.a2[stage] * ic1 + self.low.a3[stage] * v3;
                self.low_state[i] = 2.0 * v1 - ic1;
                self.low_state[i + 1] = 2.0 * v2 - ic2;
                value = v2;
            }
        }
        if self.high_on {
            for stage in 0..STAGES {
                let i = (channel * STAGES + stage) * 2;
                let (ic1, ic2) = (self.high_state[i], self.high_state[i + 1]);
                let v3 = value - ic2;
                let v1 = self.high.a1[stage] * ic1 + self.high.a2[stage] * v3;
                let v2 = ic2 + self.high.a2[stage] * ic1 + self.high.a3[stage] * v3;
                self.high_state[i] = 2.0 * v1 - ic1;
                self.high_state[i + 1] = 2.0 * v2 - ic2;
                value -= self.high.k[stage] * v1 + v2;
            }
        }
        value
    }
}

fn glide_hz(current: f32, target: f32) -> f32 {
    let from = current.max(MIN_HZ).ln();
    let to = target.max(MIN_HZ).ln();
    (from + (to - from) * GLIDE_RATE).exp()
}

// ---- the ride: where each filter sits and how loud each deck is, at a point in the transition --------------------

const FILTER_ENTRY_HZ: f64 = 7_000.0;
const FILTER_FLOOR_HZ: f64 = 300.0;
const FILTER_SWEEP_SHAPE: f64 = 0.75;
const ENTRY_HIGH_PASS_HZ: f64 = 1_200.0;
const ENTRY_OPEN_BY: f64 = 0.6;
const ENTRY_SHAPE: f64 = 0.35;
const VOCAL_SEPARATION_FLOOR_HZ: f64 = 1_600.0;
const VOCAL_SEPARATION_HIGH_PASS_HZ: f64 = 700.0;
const BASS_SWAP_HZ: f64 = 200.0;
const BASS_SWAP_WIDTH: f64 = 0.10;
const BLEND_ENTRY_HIGH_PASS_HZ: f64 = 520.0;
const BLEND_ENTRY_OPEN_BY: f64 = 0.45;
const BLEND_ENTRY_CLASH_HIGH_PASS_HZ: f64 = 950.0;
const BLEND_ENTRY_CLASH_OPEN_BY: f64 = 0.7;
const BLEND_EXIT_FROM: f64 = 0.3;
const BLEND_EXIT_CLASH_FROM: f64 = 0.12;
const BLEND_EXIT_LOW_PASS_HZ: f64 = 2_200.0;
const BLEND_EXIT_CLASH_LOW_PASS_HZ: f64 = 1_100.0;
const FILTER_BASS_SWAP_AT: f64 = 0.5;
const FILTER_RISE_SHAPE: f32 = 0.8;
const FILTER_FALL_SHAPE: f32 = 1.6;
const FALLBACK_HANDOFF_ENTRY_HZ: f64 = 900.0;
const FALLBACK_HANDOFF_FLOOR_HZ: f64 = 1_600.0;
const FALLBACK_HANDOFF_SHAPE: f64 = 0.8;
const VOCAL_SAFE_ENTRY_HIGH_PASS_HZ: f64 = 2_400.0;
const VOCAL_SAFE_ENTRY_OPEN_BY: f64 = 0.78;
const VOCAL_SAFE_EXIT_SHAPE: f64 = 0.55;
const SWAP_BEATS: f64 = 0.5;
const ECHO_RIDE_RISE_SHAPE: f32 = 0.7;
const ECHO_RIDE_FALL_SHAPE: f32 = 1.35;
const VOCAL_SAFE_RISE_SHAPE: f32 = 1.65;
const VOCAL_SAFE_FALL_SHAPE: f32 = 0.65;

/// points both filters where the plan wants them at this progress (0..1). the planner never asks for an echo any more,
/// so the echo ride's own filter move isn't here
pub(crate) fn aim(plan: &TransitionPlan, progress: f32, outgoing: &mut TransitionFilter, incoming: &mut TransitionFilter) {
    match plan.transition_style {
        TransitionStyle::DjFilter => match plan.filter_variant {
            FilterTransitionVariant::BassHandoff => fallback_bass_handoff(plan, progress, outgoing, incoming),
            _ => filter_sweep(plan, progress, outgoing, incoming),
        },
        TransitionStyle::DjBlend if plan.bass_swap => bass_swap(plan, progress, outgoing, incoming),
        // an album played straight through, where any filtering would be an edit the record didn't ask for
        TransitionStyle::Gapless => {
            outgoing.open();
            incoming.open();
        }
        _ => vocal_separation(plan, progress, outgoing, incoming),
    }
}

/// where in the transition the player shows the incoming song: on the bass swap of a beatmatched blend, else halfway
pub(crate) fn handoff_at(plan: &TransitionPlan) -> f32 {
    if plan.transition_style == TransitionStyle::DjBlend && plan.bass_swap {
        on_beat(plan, plan.bass_swap_fraction) as f32
    } else {
        0.5
    }
}

/// the two fader levels, outgoing then incoming, at this progress
pub(crate) fn gains(plan: &TransitionPlan, progress: f32) -> (f32, f32) {
    let p = progress.clamp(0.0, 1.0);
    let (plain_in, plain_out) = (rise(p), fall(p));
    let (mut out, mut into) = (plain_out, plain_in);
    match plan.transition_style {
        TransitionStyle::DjBlend if plan.bass_swap => {
            let swap = on_beat(plan, plan.bass_swap_fraction) as f32;
            into = plain_in.max(rise(p / swap));
            out = if p <= swap { 1.0 } else { fall((p - swap) / (1.0 - swap)) };
        }
        TransitionStyle::DjFilter => match plan.filter_variant {
            FilterTransitionVariant::BassHandoff => {
                let swap = filter_swap_at(plan) as f32;
                out = if p <= swap { 1.0 } else { fall((p - swap) / (1.0 - swap)) };
                into = rise(p / swap);
            }
            FilterTransitionVariant::EchoRide => {
                out = if plan.echo_seconds > 0.0 { 1.0 } else { fall(p.powf(ECHO_RIDE_FALL_SHAPE)) };
                into = rise(p.powf(ECHO_RIDE_RISE_SHAPE));
            }
            FilterTransitionVariant::Sweep => {
                out = fall(p.powf(FILTER_FALL_SHAPE));
                into = rise(p.powf(FILTER_RISE_SHAPE));
            }
        },
        _ => {}
    }
    // two singers at once pull both faders toward the vocal-safe shapes
    let clash = (plan.vocal_overlap as f32).clamp(0.0, 1.0);
    let (safe_out, safe_in) = (fall(p.powf(VOCAL_SAFE_FALL_SHAPE)), rise(p.powf(VOCAL_SAFE_RISE_SHAPE)));
    (out + (safe_out - out) * clash, into + (safe_in - into) * clash)
}

fn rise(p: f32) -> f32 {
    (p.clamp(0.0, 1.0) * std::f32::consts::FRAC_PI_2).sin()
}

fn fall(p: f32) -> f32 {
    (p.clamp(0.0, 1.0) * std::f32::consts::FRAC_PI_2).cos()
}

fn fallback_bass_handoff(plan: &TransitionPlan, progress: f32, outgoing: &mut TransitionFilter, incoming: &mut TransitionFilter) {
    let p = progress as f64;
    let clash = plan.vocal_overlap.clamp(0.0, 1.0);
    let swap = filter_swap_at(plan);
    let width = swap_width(plan);
    let handover = ((p - (swap - width)) / width).clamp(0.0, 1.0);
    let exit = ((p - swap) / (1.0 - swap)).clamp(0.0, 1.0);
    let handoff_tone = glide(OPEN_HZ as f64, FALLBACK_HANDOFF_FLOOR_HZ, exit.powf(FALLBACK_HANDOFF_SHAPE));
    let vocal_tone = glide(OPEN_HZ as f64, VOCAL_SEPARATION_FLOOR_HZ, clash * p.powf(VOCAL_SAFE_EXIT_SHAPE));
    outgoing.set_cutoffs(handoff_tone.min(vocal_tone) as f32, bass_cutoff(handover));
    let entry = entry_high_pass(progress, 1.0, glide(FALLBACK_HANDOFF_ENTRY_HZ, VOCAL_SAFE_ENTRY_HIGH_PASS_HZ, clash), vocal_entry_open_by(plan, ENTRY_OPEN_BY, clash));
    incoming.set_cutoffs(OPEN_HZ, bass_cutoff(1.0 - handover).max(entry));
}

// the least it can do: pull two colliding vocals apart and otherwise leave the sound alone
fn vocal_separation(plan: &TransitionPlan, progress: f32, outgoing: &mut TransitionFilter, incoming: &mut TransitionFilter) {
    let amount = plan.vocal_overlap.clamp(0.0, 1.0);
    if amount <= 0.0 {
        outgoing.open();
        incoming.open();
        return;
    }
    let floor = glide(OPEN_HZ as f64, VOCAL_SEPARATION_FLOOR_HZ, amount);
    outgoing.set_cutoffs(glide(OPEN_HZ as f64, floor, (progress as f64).powf(FILTER_SWEEP_SHAPE)) as f32, OFF_HZ);
    incoming.set_cutoffs(OPEN_HZ, entry_high_pass(progress, amount, VOCAL_SEPARATION_HIGH_PASS_HZ, ENTRY_OPEN_BY));
}

// the outgoing song behind a closing low-pass while the incoming one arrives with its body lifted out
fn filter_sweep(plan: &TransitionPlan, progress: f32, outgoing: &mut TransitionFilter, incoming: &mut TransitionFilter) {
    let sweep = plan.filter_sweep.clamp(0.0, 1.0);
    if sweep <= 0.0 {
        outgoing.open();
        incoming.open();
        return;
    }
    let p = progress as f64;
    let entry = glide(OPEN_HZ as f64, FILTER_ENTRY_HZ, sweep);
    let floor = glide(OPEN_HZ as f64, FILTER_FLOOR_HZ, sweep);
    let cutoff = glide(entry, floor, p.powf(FILTER_SWEEP_SHAPE));
    let clash = plan.vocal_overlap.clamp(0.0, 1.0);
    let swap = filter_swap_at(plan);
    let width = swap_width(plan);
    let handover = ((p - (swap - width)) / width).clamp(0.0, 1.0);
    outgoing.set_cutoffs(cutoff as f32, bass_cutoff(handover));
    let entry_hp = entry_high_pass(progress, sweep, glide(ENTRY_HIGH_PASS_HZ, VOCAL_SAFE_ENTRY_HIGH_PASS_HZ, clash), vocal_entry_open_by(plan, ENTRY_OPEN_BY, clash));
    incoming.set_cutoffs(OPEN_HZ, bass_cutoff(1.0 - handover).max(entry_hp));
}

// the low end changes hands once, where the planner chose
fn bass_swap(plan: &TransitionPlan, progress: f32, outgoing: &mut TransitionFilter, incoming: &mut TransitionFilter) {
    let p = progress as f64;
    let swap_at = on_beat(plan, plan.bass_swap_fraction);
    let width = swap_width(plan);
    let handover = ((p - (swap_at - width)) / width).clamp(0.0, 1.0);
    let clash = plan.vocal_overlap.clamp(0.0, 1.0);
    let entry = bass_cutoff(1.0 - handover).max(entry_high_pass(
        progress,
        1.0,
        glide(BLEND_ENTRY_HIGH_PASS_HZ, BLEND_ENTRY_CLASH_HIGH_PASS_HZ, clash),
        on_bar(plan, BLEND_ENTRY_OPEN_BY + (BLEND_ENTRY_CLASH_OPEN_BY - BLEND_ENTRY_OPEN_BY) * clash),
    ));
    incoming.set_cutoffs(OPEN_HZ, entry);
    let from = on_bar(plan, BLEND_EXIT_FROM + (BLEND_EXIT_CLASH_FROM - BLEND_EXIT_FROM) * clash);
    let amount = ((p - from) / (1.0 - from)).clamp(0.0, 1.0);
    let floor = glide(BLEND_EXIT_LOW_PASS_HZ, BLEND_EXIT_CLASH_LOW_PASS_HZ, clash);
    outgoing.set_cutoffs(glide(OPEN_HZ as f64, floor, amount) as f32, bass_cutoff(handover));
}

fn bass_cutoff(amount: f64) -> f32 {
    glide(OFF_HZ as f64, BASS_SWAP_HZ, amount) as f32
}

fn entry_high_pass(progress: f32, amount: f64, top_hz: f64, open_by: f64) -> f32 {
    let remaining = (1.0 - progress as f64 / open_by).clamp(0.0, 1.0);
    glide(OFF_HZ as f64, top_hz, amount * remaining.powf(ENTRY_SHAPE)) as f32
}

// geometric, so a cutoff moves evenly by ear
fn glide(from: f64, to: f64, amount: f64) -> f64 {
    from * (to / from).powf(amount.clamp(0.0, 1.0))
}

fn filter_swap_at(plan: &TransitionPlan) -> f64 {
    on_bar(
        plan,
        match plan.filter_variant {
            FilterTransitionVariant::Sweep => FILTER_BASS_SWAP_AT,
            FilterTransitionVariant::BassHandoff => 0.43,
            FilterTransitionVariant::EchoRide => 0.58,
        },
    )
}

fn swap_width(plan: &TransitionPlan) -> f64 {
    if plan.transition_beats >= 2 {
        SWAP_BEATS / plan.transition_beats as f64
    } else {
        2.0 * BASS_SWAP_WIDTH
    }
}

fn vocal_entry_open_by(plan: &TransitionPlan, base: f64, clash: f64) -> f64 {
    on_bar(plan, base + (VOCAL_SAFE_ENTRY_OPEN_BY - base) * clash)
}

fn on_beat(plan: &TransitionPlan, fraction: f64) -> f64 {
    let beats = plan.transition_beats as f64;
    if beats < 2.0 {
        return fraction.clamp(0.05, 0.95);
    }
    ((fraction * beats).round_ties_even() / beats).clamp(1.0 / beats, 1.0 - 1.0 / beats)
}

fn on_bar(plan: &TransitionPlan, fraction: f64) -> f64 {
    let beats = plan.transition_beats as f64;
    if beats >= 8.0 {
        ((fraction * beats / 4.0).round_ties_even() * 4.0 / beats).clamp(4.0 / beats, 1.0 - 4.0 / beats)
    } else {
        on_beat(plan, fraction)
    }
}

// ---- sends on the outgoing deck ---------------------------------------------------------------------------------

/// a slice of the outgoing song frozen and looped as it leaves, each loop quieter
pub(crate) struct BeatRepeat {
    ring: Vec<f32>,
    write: usize,
    read: usize,
    latched: bool,
    since_latch: usize,
}

impl BeatRepeat {
    pub fn new(rate: u32, channels: usize, slice_seconds: f64) -> Self {
        let wanted = (slice_seconds * rate as f64 * channels as f64) as usize;
        let largest = rate as usize * channels;
        Self { ring: vec![0.0; wanted.clamp(channels, largest)], write: 0, read: 0, latched: false, since_latch: 0 }
    }

    pub fn latch(&mut self) {
        if !self.latched {
            self.latched = true;
            self.read = self.write;
            self.since_latch = 0;
        }
    }

    pub fn latched(&self) -> bool {
        self.latched
    }

    /// fed every sample, so the ring holds the last slice of live sound until it's latched
    pub fn process(&mut self, sample: f32) -> f32 {
        let n = self.ring.len();
        if !self.latched {
            self.ring[self.write] = sample;
            self.write = (self.write + 1) % n;
            return 0.0;
        }
        let out = self.ring[self.read];
        self.read = (self.read + 1) % n;
        self.since_latch += 1;
        let loops = self.since_latch / n;
        out * 0.55f32.powi(loops as i32)
    }
}

const COMB_TUNINGS: [usize; 4] = [1_557, 1_617, 1_491, 1_422];
const ALLPASS_TUNINGS: [usize; 2] = [556, 441];

/// a small freeverb-style tail
pub(crate) struct Reverb {
    combs: Vec<Vec<Vec<f32>>>,
    comb_pos: Vec<Vec<usize>>,
    comb_store: Vec<Vec<f32>>,
    allpasses: Vec<Vec<Vec<f32>>>,
    allpass_pos: Vec<Vec<usize>>,
}

impl Reverb {
    pub fn new(rate: u32, channels: usize) -> Self {
        let scale = rate as f64 / 44_100.0;
        let len = |base: usize| ((base as f64 * scale) as usize).max(1);
        let channels = channels.max(1);
        Self {
            combs: (0..channels).map(|_| COMB_TUNINGS.iter().map(|t| vec![0.0; len(*t)]).collect()).collect(),
            comb_pos: vec![vec![0; COMB_TUNINGS.len()]; channels],
            comb_store: vec![vec![0.0; COMB_TUNINGS.len()]; channels],
            allpasses: (0..channels).map(|_| ALLPASS_TUNINGS.iter().map(|t| vec![0.0; len(*t)]).collect()).collect(),
            allpass_pos: vec![vec![0; ALLPASS_TUNINGS.len()]; channels],
        }
    }

    pub fn process(&mut self, channel: usize, input: f32) -> f32 {
        let ch = channel.min(self.combs.len() - 1);
        let mut out = 0.0;
        for c in 0..COMB_TUNINGS.len() {
            let pos = self.comb_pos[ch][c];
            let buffered = self.combs[ch][c][pos];
            let filtered = buffered * (1.0 - 0.35) + self.comb_store[ch][c] * 0.35;
            self.comb_store[ch][c] = filtered;
            self.combs[ch][c][pos] = input + filtered * 0.80;
            out += buffered;
            self.comb_pos[ch][c] = (pos + 1) % self.combs[ch][c].len();
        }
        out *= 0.18;
        for a in 0..ALLPASS_TUNINGS.len() {
            let pos = self.allpass_pos[ch][a];
            let buffered = self.allpasses[ch][a][pos];
            self.allpasses[ch][a][pos] = out + buffered * 0.5;
            out = buffered - out;
            self.allpass_pos[ch][a] = (pos + 1) % self.allpasses[ch][a].len();
        }
        out * 0.32
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub(crate) enum TextureKind {
    Flanger,
    Crush,
    Phaser,
    Vibrato,
    Stereo,
}

/// one texture per transition, from what the planner knows about the pair: two singers get the stereo spread, fast
/// sparse songs the crush, a tempo gap the phaser, slow songs the vibrato, and anything else the flanger
pub(crate) fn choose_texture(plan: &TransitionPlan) -> TextureKind {
    let bpm = plan.outgoing_bpm;
    if bpm <= 0.0 {
        return TextureKind::Flanger;
    }
    let gap = (plan.incoming_bpm - plan.outgoing_bpm).abs();
    if plan.vocal_overlap >= 0.5 {
        TextureKind::Stereo
    } else if bpm >= 128.0 && plan.vocal_overlap <= 0.15 {
        TextureKind::Crush
    } else if gap > 4.0 {
        TextureKind::Phaser
    } else if bpm < 95.0 {
        TextureKind::Vibrato
    } else {
        TextureKind::Flanger
    }
}

/// the texture send, with the kotlin effects' quirks kept: the lfos step once per sample of every channel
pub(crate) struct Texture {
    kind: TextureKind,
    rate: f64,
    channels: usize,
    ring: Vec<f32>,
    cursor: usize,
    phase: f64,
    held: Vec<f32>,
    held_for: usize,
    x: Vec<f32>,
    y: Vec<f32>,
}

impl Texture {
    pub fn new(kind: TextureKind, rate: u32, channels: usize) -> Self {
        let (r, ch) = (rate as f64, channels.max(1));
        let ring = match kind {
            TextureKind::Flanger => ((0.005 * r) as usize + 1) * ch,
            TextureKind::Vibrato => ((0.003 + 0.0015) * r) as usize * ch + ch,
            TextureKind::Stereo => (0.012 * r) as usize * ch + ch,
            _ => 0,
        };
        Self { kind, rate: r, channels: ch, ring: vec![0.0; ring], cursor: 0, phase: 0.0, held: vec![0.0; ch], held_for: 0, x: vec![0.0; ch], y: vec![0.0; ch] }
    }

    fn step_phase(&mut self, hz: f64) {
        self.phase += 2.0 * PI * hz / self.rate;
        if self.phase > 2.0 * PI {
            self.phase -= 2.0 * PI;
        }
    }

    fn delayed(&self, seconds: f64) -> f32 {
        let ch = self.channels;
        let delay = ((seconds * self.rate * ch as f64) as usize).clamp(ch, self.ring.len() - ch);
        self.ring[(self.cursor + self.ring.len() - delay) % self.ring.len()]
    }

    pub fn process(&mut self, channel: usize, sample: f32) -> f32 {
        let ch = channel % self.channels;
        match self.kind {
            TextureKind::Flanger => {
                let lane = self.cursor % self.channels;
                let sweep = 0.5 * (1.0 + (self.phase + lane as f64 * PI / 2.0).sin());
                let d = self.delayed(0.0005 + sweep * (0.005 - 0.0005));
                self.ring[self.cursor] = sample + d * 0.6;
                self.cursor = (self.cursor + 1) % self.ring.len();
                self.step_phase(0.4);
                d * 0.7
            }
            TextureKind::Crush => {
                if self.held_for >= 6 {
                    self.held[ch] = sample;
                    self.held_for = 0;
                } else {
                    self.held_for += 1;
                }
                // java's Math.round rounds half up
                let stepped = ((self.held[ch] * 4.0 + 0.5).floor() / 4.0).clamp(-1.0, 1.0);
                stepped * 0.7
            }
            TextureKind::Phaser => {
                let a = (0.5 + 0.5 * (self.phase + ch as f64 * (PI / self.channels as f64)).sin()).clamp(0.02, 0.98);
                let y = -a * sample as f64 + self.x[ch] as f64 + a * self.y[ch] as f64;
                self.x[ch] = sample;
                self.y[ch] = y as f32;
                self.step_phase(0.6);
                ((sample as f64 - y) * 0.5 * 0.8) as f32
            }
            TextureKind::Vibrato => {
                self.ring[self.cursor] = sample;
                let wobble = (self.phase + ch as f64 * (PI / 2.0)).sin();
                let d = self.delayed(0.003 + wobble * 0.0015);
                self.cursor = (self.cursor + 1) % self.ring.len();
                self.step_phase(5.5);
                d * 0.7
            }
            TextureKind::Stereo => {
                self.ring[self.cursor] = sample;
                let haas = self.delayed(0.012);
                self.cursor = (self.cursor + 1) % self.ring.len();
                let swing = self.phase.sin();
                self.step_phase(0.35);
                let offset = if ch % 2 == 0 { -swing } else { swing };
                (sample * 0.35 + haas * 0.35) * (1.0 + 0.5 * offset.abs() as f32) * 0.6
            }
        }
    }
}

// ---- one transition, start to finish ----------------------------------------------------------------------------

const ROLL_START: f32 = 0.55;
const ROLL_SEND: f32 = 0.5;
const ROLL_TAIL_SECONDS: f64 = 0.9;
const REVERB_START: f32 = 0.5;
const REVERB_SEND: f32 = 0.55;
const REVERB_TAIL_SECONDS: f64 = 1.4;
const TEXTURE_START: f32 = 0.4;
const TEXTURE_SEND: f32 = 0.4;
const TEXTURE_TAIL_SECONDS: f64 = 0.6;
// a beat shorter than this rolls on the eighth note
const EIGHTH_NOTE_MAX_BEAT_SECONDS: f64 = 0.4;

/// the mixing of two decks over one planned transition: the faders, both filters and the sends, and the effects' tail
/// after the faders finish
pub(crate) struct Mixer {
    plan: Option<TransitionPlan>,
    channels: usize,
    /// frames of fading, and frames of fading plus the sends ringing out
    fade: u64,
    total: u64,
    done: u64,
    outgoing: TransitionFilter,
    incoming: TransitionFilter,
    roll: Option<BeatRepeat>,
    reverb: Option<Reverb>,
    texture: Option<Texture>,
}

impl Mixer {
    /// a mix over `fade_seconds`; with no plan it's the plain equal-power crossfade
    pub fn new(plan: Option<TransitionPlan>, fade_seconds: f64, rate: u32, channels: usize) -> Self {
        let fade = ((fade_seconds * rate as f64) as u64).max(1);
        let dj = plan.as_ref().is_some_and(|p| matches!(p.transition_style, TransitionStyle::DjBlend | TransitionStyle::DjFilter) && p.echo_seconds <= 0.0);
        let roll = plan.as_ref().filter(|p| dj && p.beat_seconds > 0.0 && p.transition_beats >= 4).map(|p| {
            let division = if p.beat_seconds < EIGHTH_NOTE_MAX_BEAT_SECONDS { 2.0 } else { 1.0 };
            BeatRepeat::new(rate, channels, p.beat_seconds / division)
        });
        let reverb = dj.then(|| Reverb::new(rate, channels));
        let texture = plan.as_ref().filter(|_| dj).map(|p| Texture::new(choose_texture(p), rate, channels));
        let tail = if roll.is_some() { ROLL_TAIL_SECONDS } else { 0.0 } + if reverb.is_some() { REVERB_TAIL_SECONDS } else { 0.0 } + if texture.is_some() { TEXTURE_TAIL_SECONDS } else { 0.0 };
        Self {
            plan,
            channels,
            fade,
            total: fade + (tail * rate as f64) as u64,
            done: 0,
            outgoing: TransitionFilter::new(channels, rate),
            incoming: TransitionFilter::new(channels, rate),
            roll,
            reverb,
            texture,
        }
    }

    pub fn progress(&self) -> f32 {
        self.done as f32 / self.fade as f32
    }

    pub fn over(&self) -> bool {
        self.done >= self.total
    }

    pub fn plan(&self) -> Option<&TransitionPlan> {
        self.plan.as_ref()
    }

    /// where the display should move to the incoming song
    pub fn handoff(&self) -> f32 {
        self.plan.as_ref().map_or(0.5, handoff_at)
    }

    /// mixes interleaved frames of both decks into `out`; a missing sample on either side is silence
    pub fn mix(&mut self, leaving: &[f32], arriving: &[f32], frames: usize, out: &mut Vec<f32>) {
        let ch = self.channels;
        let mut frame = 0;
        while frame < frames {
            let progress = self.progress();
            let p = progress.clamp(0.0, 1.0);
            if let Some(plan) = &self.plan {
                aim(plan, p, &mut self.outgoing, &mut self.incoming);
            }
            self.outgoing.advance();
            self.incoming.advance();
            let (gain_out, gain_in) = match &self.plan {
                Some(plan) => gains(plan, p),
                None => ((1.0 - p).sqrt(), p.sqrt()),
            };
            // equal-power gains sum past 1 at the middle, so a smooth trim keeps two loud songs from clipping
            let trim = 1.0 / (gain_out + gain_in).max(1.0).sqrt();
            let latch = self.roll.as_ref().is_some_and(|r| !r.latched()) && progress >= ROLL_START;
            if latch {
                if let Some(r) = &mut self.roll {
                    r.latch();
                }
            }
            let roll_ramp = ((progress - ROLL_START) / (1.0 - ROLL_START)).clamp(0.0, 1.0) * ROLL_SEND;
            let reverb_ramp = ((progress - REVERB_START) / (1.0 - REVERB_START)).clamp(0.0, 1.0) * REVERB_SEND;
            let texture_ramp = ((progress - TEXTURE_START) / (1.0 - TEXTURE_START)).clamp(0.0, 1.0) * TEXTURE_SEND;
            let stop = frames.min(frame + GLIDE_FRAMES);
            for f in frame..stop {
                for c in 0..ch {
                    let i = f * ch + c;
                    let dry_out = leaving.get(i).copied().unwrap_or(0.0);
                    let dry_in = arriving.get(i).copied().unwrap_or(0.0);
                    let l = self.outgoing.filter(c, dry_out);
                    let a = self.incoming.filter(c, dry_in);
                    // post-fader sends, so they ring on after the outgoing song has faded to nothing
                    let mut send = 0.0;
                    if let Some(r) = &mut self.roll {
                        send += r.process(l) * roll_ramp;
                    }
                    if reverb_ramp > 0.0 {
                        if let Some(r) = &mut self.reverb {
                            send += r.process(c, l) * reverb_ramp;
                        }
                    }
                    if texture_ramp > 0.0 {
                        if let Some(t) = &mut self.texture {
                            send += t.process(c, l) * texture_ramp;
                        }
                    }
                    out.push(soft_clip((l * gain_out + a * gain_in + send) * trim));
                }
            }
            self.done += (stop - frame) as u64;
            frame = stop;
        }
    }
}

// the sends ring on over a full-level incoming song, and two loud masters can still meet above full scale; the kotlin
// desktop lets the sink clip those hard, here they bend into a knee above 0.9 and nothing below it changes
fn soft_clip(x: f32) -> f32 {
    let m = x.abs();
    if m <= 0.9 {
        x
    } else {
        x.signum() * (0.9 + 0.1 * ((m - 0.9) / 0.1).tanh())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn blend(beats: i32) -> TransitionPlan {
        TransitionPlan { transition_style: TransitionStyle::DjBlend, bass_swap: true, bass_swap_fraction: 0.7, transition_beats: beats, beat_seconds: 0.5, outgoing_bpm: 120.0, incoming_bpm: 120.0, ..Default::default() }
    }

    #[test]
    fn a_plain_crossfade_starts_on_the_outgoing_song_and_ends_on_the_incoming_one() {
        let mut m = Mixer::new(None, 1.0, 1000, 2);
        let ones = vec![0.5; 2000];
        let mut out = Vec::new();
        m.mix(&ones, &vec![0.0; 2000], 1000, &mut out);
        // the faders move once per 64-frame sub-block, as on the kotlin desktop
        assert!((out[0] - 0.5).abs() < 0.01);
        // halfway, equal power less the headroom trim of 1/sqrt(out + in)
        let (o, i) = ((1.0f32 - 0.448).sqrt(), 0.448f32.sqrt());
        assert!((out[1000] - 0.5 * o / (o + i).sqrt()).abs() < 0.01, "{}", out[1000]);
        assert!(out[1998].abs() < 0.13, "{}", out[1998]);
        assert!(m.over());
    }

    #[test]
    fn a_bass_swap_holds_the_outgoing_fader_until_the_swap() {
        let plan = blend(16);
        let (out_before, _) = gains(&plan, 0.5);
        let (out_after, in_after) = gains(&plan, 0.95);
        assert_eq!(out_before, 1.0);
        assert!(out_after < 0.3 && in_after > 0.99);
        assert_eq!(handoff_at(&plan), 0.6875);
    }

    #[test]
    fn a_closed_low_pass_takes_the_highs_out() {
        let mut f = TransitionFilter::new(1, 48_000);
        f.set_cutoffs(300.0, OFF_HZ);
        for _ in 0..400 {
            f.advance();
        }
        // a 10 khz tone through a 300 hz low-pass comes out far quieter
        let peak = (0..4800).map(|i| f.filter(0, (i as f32 * 2.0 * std::f32::consts::PI * 10_000.0 / 48_000.0).sin())).skip(480).fold(0.0f32, |m, v| m.max(v.abs()));
        assert!(peak < 0.01, "{peak}");
    }

    #[test]
    fn the_knee_leaves_ordinary_levels_alone_and_never_passes_full_scale() {
        assert_eq!(soft_clip(0.5), 0.5);
        assert_eq!(soft_clip(-0.9), -0.9);
        assert!(soft_clip(1.2) < 1.0 && soft_clip(1.2) > 0.99);
        assert!(soft_clip(-3.0) >= -1.0);
    }

    #[test]
    fn a_dj_transition_rings_on_past_its_fade() {
        let m = Mixer::new(Some(blend(16)), 8.0, 1000, 2);
        assert_eq!(m.fade, 8000);
        assert_eq!(m.total, 8000 + 900 + 1400 + 600);
    }
}
