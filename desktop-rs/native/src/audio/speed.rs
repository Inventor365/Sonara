// playback speed without a change of pitch: windowed overlap-add that slides each window to where it best continues
// the last one (wsola). a port of sonara's kotlin DesktopAudioSpeed, so both desktops sound the same at 1.25x

/// how much better than the running continuation another join has to score to win
const JOIN_MARGIN: f32 = 0.001;

pub(crate) const MIN_SPEED: f32 = 0.25;
pub(crate) const MAX_SPEED: f32 = 3.0;

pub(crate) struct Stretch {
    channels: usize,
    /// half a window, in frames
    hop: usize,
    /// how far either side a window may slide to find a better join
    search: usize,
    pending: Vec<f32>,
    tail: Vec<f32>,
    has_tail: bool,
    /// where in `pending` the next window's nominal read sits, in frames
    read_from: usize,
    /// where the last window joined, and how far that was from its nominal read
    last_join: usize,
    last_offset: isize,
    /// once a song has been stretched it stays in the windowed path, even back at 1x, until it's reset
    engaged: bool,
}

impl Stretch {
    pub fn new(channels: usize, rate: u32) -> Self {
        let hop = ((rate as f32 * 0.028).round() as usize).max(64);
        let search = ((rate as f32 * 0.007).round() as usize).max(16);
        Self {
            channels: channels.max(1),
            hop,
            search,
            pending: Vec::new(),
            tail: vec![0.0; hop * channels.max(1)],
            has_tail: false,
            read_from: 0,
            last_join: 0,
            last_offset: 0,
            engaged: false,
        }
    }

    fn frames(&self) -> usize {
        self.pending.len() / self.channels
    }

    /// stretches interleaved samples by `speed`; at 1x, untouched and handed straight back
    pub fn process(&mut self, input: Vec<f32>, speed: f32) -> Vec<f32> {
        let speed = speed.clamp(MIN_SPEED, MAX_SPEED);
        if (speed - 1.0).abs() < 0.001 && !self.engaged {
            // a window pass at 1x would still smear transients a little, so it isn't made at all
            self.reset();
            return input;
        }
        self.engaged = true;
        self.pending.extend_from_slice(&input[..input.len() / self.channels * self.channels]);

        let advance = ((self.hop as f32 * speed).round() as usize).max(1);
        // every window needs its own length, the next hop, and room to slide
        let needed = 2 * self.hop + self.search;
        let mut out = Vec::with_capacity(input.len() * 2);
        let mut read = self.read_from;
        while self.frames().saturating_sub(read) >= needed + self.search {
            self.window(read, &mut out);
            read += advance;
        }

        // keep the `search` frames before the next read, so the next join can still slide back onto the true
        // continuation, and nothing past where the source carries on from the last window, which drain copies from
        let carry_on = if self.has_tail { self.last_join + self.hop } else { read };
        let drop = read.saturating_sub(self.search).min(carry_on);
        if drop > 0 {
            self.pending.drain(..drop * self.channels);
        }
        self.read_from = read - drop;
        self.last_join = self.last_join.saturating_sub(drop);
        out
    }

    /// everything still held, as a straight copy of what follows the last window, then reset
    pub fn drain(&mut self) -> Vec<f32> {
        let from = if self.has_tail { self.last_join + self.hop } else { self.read_from };
        let start = (from * self.channels).min(self.pending.len());
        let rest = self.pending[start..].to_vec();
        self.reset();
        rest
    }

    /// forgets the window in flight, for a seek or a new song
    pub fn reset(&mut self) {
        self.pending.clear();
        self.has_tail = false;
        self.engaged = false;
        self.read_from = 0;
        self.last_join = 0;
        self.last_offset = 0;
    }

    // one hop of output, faded from the tail into the best join near `read`
    fn window(&mut self, read: usize, out: &mut Vec<f32>) {
        let at = if self.has_tail { (read as isize + self.best_offset(read)).max(0) as usize } else { read };
        let (hop, ch) = (self.hop, self.channels);
        self.last_join = at;
        for frame in 0..hop {
            let weight = frame as f32 / hop as f32;
            for c in 0..ch {
                let incoming = self.pending[(at + frame) * ch + c];
                let outgoing = if self.has_tail { self.tail[frame * ch + c] } else { incoming };
                out.push(outgoing * (1.0 - weight) + incoming * weight);
            }
        }
        self.tail.copy_from_slice(&self.pending[(at + hop) * ch..(at + 2 * hop) * ch]);
        self.has_tail = true;
        self.last_offset = at as isize - read as isize;
    }

    // the offset in the search window whose shape best matches the tail, by normalised correlation; the running
    // continuation is scored first and only a clearly better match displaces it, so steady tones don't hop
    fn best_offset(&self, from: usize) -> isize {
        let search = self.search as isize;
        let mut best_offset = self.last_offset.clamp(-search, search);
        let mut best = self.score(from as isize + best_offset);
        for offset in -search..=search {
            if offset == best_offset {
                continue;
            }
            let candidate = self.score(from as isize + offset);
            if candidate > best + JOIN_MARGIN * best.abs() {
                best = candidate;
                best_offset = offset;
            }
        }
        best_offset
    }

    fn score(&self, start: isize) -> f32 {
        if start < 0 || start as usize + 2 * self.hop > self.frames() {
            return f32::NEG_INFINITY;
        }
        let (start, ch) = (start as usize, self.channels);
        let (mut dot, mut energy) = (0.0f32, 0.0f32);
        // every fourth frame: the correlation surface is smooth at audio rates
        for frame in (0..self.hop).step_by(4) {
            let (mut t, mut p) = (0.0, 0.0);
            for c in 0..ch {
                t += self.tail[frame * ch + c];
                p += self.pending[(start + frame) * ch + c];
            }
            dot += t * p;
            energy += p * p;
        }
        dot / (energy + 1e-9).sqrt()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const RATE: u32 = 48_000;

    fn sine(freq: f32, secs: f32) -> Vec<f32> {
        let n = (RATE as f32 * secs) as usize;
        (0..n).flat_map(|i| {
            let v = (i as f32 / RATE as f32 * freq * std::f32::consts::TAU).sin() * 0.5;
            [v, v]
        })
        .collect()
    }

    fn run(input: &[f32], speed: f32) -> Vec<f32> {
        let mut s = Stretch::new(2, RATE);
        let mut out = Vec::new();
        for chunk in input.chunks(2048) {
            out.extend(s.process(chunk.to_vec(), speed));
        }
        out.extend(s.drain());
        out
    }

    // rising zero crossings per second on the left channel
    fn pitch(samples: &[f32]) -> f32 {
        let left: Vec<f32> = samples.iter().step_by(2).copied().collect();
        let ups = left.windows(2).filter(|w| w[0] <= 0.0 && w[1] > 0.0).count();
        ups as f32 / (left.len() as f32 / RATE as f32)
    }

    #[test]
    fn one_x_is_left_alone() {
        let input = sine(440.0, 0.5);
        assert_eq!(run(&input, 1.0), input);
    }

    #[test]
    fn faster_and_slower_change_the_length() {
        let input = sine(440.0, 3.0);
        for speed in [0.5f32, 0.75, 1.25, 1.5, 2.0] {
            let out = run(&input, speed);
            let ratio = input.len() as f32 / out.len() as f32;
            assert!((ratio - speed).abs() / speed < 0.04, "speed {speed}: got {ratio}");
        }
    }

    #[test]
    fn the_pitch_stays_put() {
        let input = sine(440.0, 3.0);
        for speed in [0.75f32, 1.5, 2.0] {
            let out = run(&input, speed);
            let p = pitch(&out[RATE as usize..out.len() - RATE as usize / 2]);
            assert!((p - 440.0).abs() < 8.0, "speed {speed}: heard {p} Hz");
        }
    }

    #[test]
    fn a_reset_drops_what_was_held() {
        let mut s = Stretch::new(2, RATE);
        let _ = s.process(sine(440.0, 0.2), 1.5);
        s.reset();
        assert!(s.drain().is_empty());
    }
}
