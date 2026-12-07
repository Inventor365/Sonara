/*
 * Ported from Orchard (https://github.com/SFG5453/Orchard) by way of Sonara's TrackAnalysis.kt and TrackFeatures.kt.
 *
 * Copyright (C) 2026 SFG545 (original Orchard implementation)
 * Copyright (C) 2026 Kushagra Singh (BitChord adaptation)
 *
 * Orchard's original source is licensed under the GNU Affero General Public License, version 3 or later. Per AGPLv3
 * section 13, this file is combined here into Sonara -- a work licensed under the GNU General Public License,
 * version 3 or later -- and remains itself governed by the AGPLv3 as part of that combination.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public License for more
 * details. You should have received a copy of the GNU Affero General Public License along with this program. If not,
 * see <https://www.gnu.org/licenses/>.
 */

// what the analyzer found in one track, in its own seconds: the contract between the analyzer and the transition
// policy. nothing here is audio, and every field may be missing; the policy degrades on missing evidence rather than
// requiring it, so an all-defaults analysis is a legitimate input that lands on the plainest transition

use serde::{Deserialize, Serialize};
use serde_json::Value;

pub const STATUS_READY: &str = "ready";
/// the rate the analyzer's window and hop constants assume
pub const ANALYSIS_RATE: f64 = 11_025.0;
/// frames per second of [`TrackAnalysis::level_windows`]
pub const LEVEL_FRAME_RATE: f64 = 10.0;

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct TrackAnalysis {
    /// blank means nothing reported, which counts as ready; anything else must be ready to be trusted
    pub status: String,
    pub track_id: String,
    pub duration: f64,
    pub bpm: f64,
    /// seconds per beat, measured directly, so preferred over the bpm
    pub beat_interval: f64,
    /// how far the beat grid can be trusted, 0..1
    pub beat_confidence: f64,
    pub downbeats: Vec<f64>,
    pub phrase_boundaries: Vec<f64>,
    pub first_beat: f64,
    pub key: String,
    pub key_confidence: f64,
    pub audible_start_time: Option<f64>,
    pub pickup_time: Option<f64>,
    pub intro_end_time: f64,
    /// where the music ends, before any trailing silence
    pub content_end_time: f64,
    pub outro_start_time: f64,
    pub mix_in_time: f64,
    pub mix_out_time: f64,
    pub mix_in_candidates: Vec<MixCandidate>,
    pub mix_out_candidates: Vec<MixCandidate>,
    pub energy_curve: Vec<EnergySample>,
    /// low-band energy, which drives the bass swap
    pub low_energy_curve: Vec<EnergySample>,
    /// per energy-curve sample; any other length means no evidence, which never blocks a transition
    pub vocal_activity_mask: Vec<f64>,
    pub vocal_probability: f64,
    /// the beat model's grids over the opening and the last minute, kept apart; the desktop has no beat model, so
    /// these stay empty and the policy uses the analyzer's own grid
    pub head_beats: Option<BeatSide>,
    pub tail_beats: Option<BeatSide>,
    pub vocal_windows: Vec<CurveWindow>,
    pub level_windows: Vec<CurveWindow>,
}

impl TrackAnalysis {
    /// whether this describes a track, rather than standing in for one not analysed or whose decode failed
    pub fn is_usable(&self) -> bool {
        self.status == STATUS_READY && self.bpm > 0.0
    }
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct EnergySample {
    pub time: f64,
    pub energy: f64,
}

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct MixCandidate {
    pub time: f64,
    pub score: f64,
    pub kind: String,
}

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct BeatSide {
    pub beats: Vec<f64>,
    pub downbeats: Vec<f64>,
    pub bpm: f64,
    pub confidence: f64,
}

/// one curve over one analysed window: values at frame_rate per second from start_time
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct CurveWindow {
    pub start_time: f64,
    pub frame_rate: f64,
    pub values: Vec<f32>,
}

impl CurveWindow {
    pub fn end_time(&self) -> f64 {
        self.start_time + self.values.len() as f64 / self.frame_rate
    }
}

/// an rms as a level window value: -60..0 dBFS onto 0..1
pub fn level_from_rms(rms: f64) -> f64 {
    if rms <= 1e-3 {
        0.0
    } else {
        ((20.0 * rms.log10() + 60.0) / 60.0).clamp(0.0, 1.0)
    }
}

pub fn rms_from_level(level: f64) -> f64 {
    if level <= 0.0 {
        0.0
    } else {
        10f64.powf((level * 60.0 - 60.0) / 20.0)
    }
}

// ---- the analyzer --------------------------------------------------------------------------------

extern "C" {
    fn sonara_analyze(samples: *const f32, count: usize, sample_rate: f64, duration: f64) -> *mut std::os::raw::c_char;
    fn sonara_analysis_free(json: *mut std::os::raw::c_char);
    fn sonara_resample(samples: *const f32, count: usize, input_rate: f64, output_rate: f64, out: *mut *mut f32) -> usize;
    fn sonara_samples_free(samples: *mut f32);
}

/// mono pcm from one rate to another through the analyzer's anti-aliasing filter
pub fn resample(samples: &[f32], input_rate: f64, output_rate: f64) -> Option<Vec<f32>> {
    if samples.is_empty() || !(input_rate > 0.0) || !(output_rate > 0.0) {
        return None;
    }
    if (input_rate - output_rate).abs() < 1e-9 {
        return Some(samples.to_vec());
    }
    let mut out: *mut f32 = std::ptr::null_mut();
    // safety: the c side reads count floats from samples and hands back a malloc'd buffer of the returned length
    let n = unsafe { sonara_resample(samples.as_ptr(), samples.len(), input_rate, output_rate, &mut out) };
    if n == 0 || out.is_null() {
        return None;
    }
    let result = unsafe { std::slice::from_raw_parts(out, n) }.to_vec();
    unsafe { sonara_samples_free(out) };
    Some(result)
}

/// analyses a whole track from mono pcm at any rate; none when the analyzer declined it
pub fn analyze(track_id: &str, mono: &[f32], sample_rate: f64, duration: f64) -> Option<TrackAnalysis> {
    let at_rate = resample(mono, sample_rate, ANALYSIS_RATE)?;
    // safety: the c side reads count floats and returns a malloc'd, nul-terminated string or null
    let raw = unsafe { sonara_analyze(at_rate.as_ptr(), at_rate.len(), ANALYSIS_RATE, duration) };
    if raw.is_null() {
        return None;
    }
    let json = unsafe { std::ffi::CStr::from_ptr(raw) }.to_string_lossy().into_owned();
    unsafe { sonara_analysis_free(raw) };
    let mut analysis = parse_features(&serde_json::from_str(&json).ok()?)?;
    analysis.track_id = track_id.to_string();
    analysis.status = STATUS_READY.to_string();
    Some(analysis)
}

// the analyzer's json, as TrackFeatures.parse reads it
pub fn parse_features(root: &Value) -> Option<TrackAnalysis> {
    let num = |k: &str| root.get(k).and_then(Value::as_f64).filter(|v| v.is_finite()).unwrap_or(0.0);
    let doubles = |k: &str| root.get(k).and_then(Value::as_array).map(|a| a.iter().filter_map(Value::as_f64).filter(|v| v.is_finite()).collect()).unwrap_or_default();
    let curve = |k: &str| -> Vec<EnergySample> {
        root.get(k)
            .and_then(Value::as_array)
            .map(|a| a.iter().filter_map(|p| Some(EnergySample { time: p.get("t")?.as_f64()?, energy: p.get("e")?.as_f64()? })).filter(|p| p.time.is_finite() && p.energy.is_finite()).collect())
            .unwrap_or_default()
    };
    let cues = |k: &str| -> Vec<MixCandidate> {
        root.get(k)
            .and_then(Value::as_array)
            .map(|a| {
                a.iter()
                    .filter_map(|p| {
                        let time = p.get("t")?.as_f64().filter(|t| t.is_finite())?;
                        Some(MixCandidate { time, score: p.get("s").and_then(Value::as_f64).unwrap_or(0.0), kind: p.get("y").and_then(Value::as_str).unwrap_or("").to_string() })
                    })
                    .collect()
            })
            .unwrap_or_default()
    };
    root.as_object()?;
    Some(TrackAnalysis {
        duration: num("duration"),
        bpm: num("bpm"),
        beat_interval: num("beatInterval"),
        first_beat: num("firstBeat"),
        beat_confidence: num("beatConfidence"),
        key: root.get("key").and_then(Value::as_str).unwrap_or("").to_string(),
        key_confidence: num("keyConfidence"),
        audible_start_time: Some(num("audibleStartTime")),
        pickup_time: Some(num("pickupTime")),
        intro_end_time: num("introEndTime"),
        outro_start_time: num("outroStartTime"),
        content_end_time: num("contentEndTime"),
        mix_in_time: num("mixInTime"),
        mix_out_time: num("mixOutTime"),
        vocal_probability: num("vocalProbability"),
        downbeats: doubles("downbeats"),
        phrase_boundaries: doubles("phraseBoundaries"),
        vocal_activity_mask: doubles("vocalActivityMask"),
        energy_curve: curve("energyCurve"),
        low_energy_curve: curve("lowEnergyCurve"),
        mix_in_candidates: cues("mixInCandidates"),
        mix_out_candidates: cues("mixOutCandidates"),
        ..TrackAnalysis::default()
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    // a click track at 120 bpm with a steady tone under it: the analyzer should find the tempo
    #[test]
    fn the_analyzer_hears_a_click_track() {
        let rate = 44_100.0;
        let seconds = 60.0;
        let n = (rate * seconds) as usize;
        let mut pcm = vec![0f32; n];
        let beat = (rate * 0.5) as usize;
        for (i, s) in pcm.iter_mut().enumerate() {
            let t = i as f64 / rate;
            *s = 0.05 * (2.0 * std::f64::consts::PI * 220.0 * t).sin() as f32;
            let into_beat = i % beat;
            if into_beat < 2_000 {
                let decay = (-(into_beat as f64) / 300.0).exp();
                *s += (0.8 * decay * (2.0 * std::f64::consts::PI * 1_000.0 * t).sin()) as f32;
            }
        }
        let a = analyze("click", &pcm, rate, seconds).expect("analysis");
        assert!(a.is_usable(), "{a:?}");
        assert!((a.bpm - 120.0).abs() < 2.0 || (a.bpm - 60.0).abs() < 1.0 || (a.bpm - 240.0).abs() < 4.0, "bpm {}", a.bpm);
        assert!((a.duration - seconds).abs() < 1.0);
        assert!(!a.energy_curve.is_empty());
    }

    #[test]
    fn resampling_keeps_the_length_in_proportion() {
        let pcm = vec![0.25f32; 44_100];
        let out = resample(&pcm, 44_100.0, ANALYSIS_RATE).unwrap();
        assert!((out.len() as f64 - ANALYSIS_RATE).abs() < 64.0, "{}", out.len());
    }
}
