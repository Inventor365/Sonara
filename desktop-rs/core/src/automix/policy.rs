/*
 * Ported from Orchard (https://github.com/SFG5453/Orchard) by way of Sonara's TransitionPolicy.kt.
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

// the confidence-aware transition policy: how ambitious a transition the stored analysis supports, judged from its
// fields and confidences alone. ambition falls in explicit tiers as certainty does, rather than one engine quietly
// doing beat maths on junk

use super::analysis::{MixCandidate, TrackAnalysis};

/// below this a beat grid is a guess, and nothing may stretch or phase-align against it
pub const MIN_BEATMATCH_CONFIDENCE: f64 = 0.55;
/// below this on both tracks even the dj-assisted crossfade is off, and the mix is a plain fade
pub const MIN_DJ_CONFIDENCE: f64 = 0.2;
pub const MIN_BPM: f64 = 40.0;
pub const MAX_BPM: f64 = 220.0;
/// the blend's stretch window: slowed by at most 10%, sped up by at most 25%
pub const MIN_INCOMING_RATE: f64 = 0.9;
pub const MAX_INCOMING_RATE: f64 = 1.25;
/// a vocal mask value at or above this counts as singing
pub const VOCAL_ACTIVE_THRESHOLD: f64 = 0.25;
const HEURISTIC_VOCAL_THRESHOLD: f64 = 0.6;
/// how much of the outgoing track's remaining music a transition may skip
pub const MAX_DISCARDED_MUSIC_SECONDS: f64 = 12.0;
const AUDIBLE_ENERGY_FRACTION: f64 = 0.1;
/// how much simultaneous vocal an overlap may carry before it's a clash
pub const VOCAL_CLASH_TOLERANCE: f64 = 0.05;

fn mix_in_type_weight(kind: &str) -> f64 {
    match kind {
        "main_drop" => 0.5,
        "intro_drop" => 0.4,
        "pickup" => 0.15,
        "phrase" => 0.1,
        _ => 0.0,
    }
}

fn mix_out_type_score(kind: &str) -> f64 {
    match kind {
        "energy_cliff" | "interior_mix_out" => 0.95,
        "outro_start" => 0.9,
        "content_end" => 0.75,
        _ => 0.0,
    }
}

#[derive(Clone, Debug, PartialEq)]
pub struct RankedMixCandidate {
    pub time: f64,
    pub score: f64,
    pub kind: String,
    pub rank_score: f64,
    /// seconds of audible music skipped by ending here (mix-out only)
    pub discarded_music_seconds: f64,
    /// false when there was no energy curve and the discard is the raw gap
    pub measured: bool,
}

#[derive(Clone, Debug, PartialEq)]
pub struct MixOutAnchor {
    pub time: f64,
    pub kind: String,
    pub discarded_music_seconds: f64,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum TransitionTier {
    /// both grids trusted and the tempi inside the stretch window
    Beatmatched,
    /// beat-quantized anchors and eq handoffs, no time-stretching
    DjAssisted,
    /// nothing beyond an equal-power fade at the analysed anchor
    PlainCrossfade,
}

#[derive(Clone, Debug, PartialEq)]
pub struct TransitionPolicyVerdict {
    pub tier: TransitionTier,
    /// most disqualifying first
    pub reasons: Vec<&'static str>,
    pub beat_confidence: f64,
}

pub fn or_zero(v: f64) -> f64 {
    if v.is_finite() {
        v
    } else {
        0.0
    }
}

pub fn clamp(value: f64, min: f64, max: f64) -> f64 {
    if value.is_finite() {
        value.min(max).max(min)
    } else {
        min
    }
}

/// halves or doubles the incoming tempo until it's as close as it gets to the outgoing one
pub fn align_tempo_octave(outgoing_bpm: f64, incoming_bpm: f64) -> f64 {
    if outgoing_bpm <= 0.0 || incoming_bpm <= 0.0 {
        return incoming_bpm;
    }
    let mut aligned = incoming_bpm;
    while aligned / outgoing_bpm > 1.5 {
        aligned /= 2.0;
    }
    while aligned / outgoing_bpm < 0.67 {
        aligned *= 2.0;
    }
    aligned
}

/// the rate the incoming song plays at to meet the outgoing tempo
pub fn incoming_rate_between(outgoing_bpm: f64, incoming_bpm: f64) -> f64 {
    if outgoing_bpm <= 0.0 || incoming_bpm <= 0.0 {
        return f64::NAN;
    }
    outgoing_bpm / align_tempo_octave(outgoing_bpm, incoming_bpm)
}

pub fn stretch_reachable(outgoing_bpm: f64, incoming_bpm: f64) -> bool {
    let rate = incoming_rate_between(outgoing_bpm, incoming_bpm);
    rate.is_finite() && rate >= MIN_INCOMING_RATE - 1e-9 && rate <= MAX_INCOMING_RATE + 1e-9
}

/// the dsp heuristic's vocal value moved onto the model's scale, its 0.6 boundary landing on the threshold
pub fn heuristic_vocal_on_model_scale(value: f64) -> f64 {
    if !value.is_finite() {
        return value;
    }
    let v = value.clamp(0.0, 1.0);
    if v < HEURISTIC_VOCAL_THRESHOLD {
        v / HEURISTIC_VOCAL_THRESHOLD * VOCAL_ACTIVE_THRESHOLD
    } else {
        VOCAL_ACTIVE_THRESHOLD + (v - HEURISTIC_VOCAL_THRESHOLD) / (1.0 - HEURISTIC_VOCAL_THRESHOLD) * (1.0 - VOCAL_ACTIVE_THRESHOLD)
    }
}

/// mean vocal activity over start..end, or none without a usable mask there
pub fn vocal_activity_between(analysis: &TrackAnalysis, start: f64, end: f64) -> Option<f64> {
    let (mask, curve) = (&analysis.vocal_activity_mask, &analysis.energy_curve);
    if mask.is_empty() || mask.len() != curve.len() || end <= start {
        return None;
    }
    let (mut sum, mut count) = (0.0, 0);
    for (i, value) in mask.iter().enumerate() {
        let time = curve[i].time;
        if !time.is_finite() || time < start || time > end || !value.is_finite() {
            continue;
        }
        sum += value;
        count += 1;
    }
    (count > 0).then(|| sum / count as f64)
}

pub fn is_vocal_clash(outgoing: Option<f64>, incoming: Option<f64>) -> bool {
    matches!((outgoing, incoming), (Some(o), Some(i)) if o >= VOCAL_ACTIVE_THRESHOLD && i >= VOCAL_ACTIVE_THRESHOLD)
}

/// how strongly two windows sing over each other, 0..1, governed by the quieter of the two
pub fn vocal_overlap_amount(outgoing: Option<f64>, incoming: Option<f64>) -> f64 {
    let (Some(o), Some(i)) = (outgoing, incoming) else { return 0.0 };
    let both = o.min(i);
    if both <= VOCAL_ACTIVE_THRESHOLD {
        return 0.0;
    }
    ((both - VOCAL_ACTIVE_THRESHOLD) / (1.0 - VOCAL_ACTIVE_THRESHOLD)).clamp(0.0, 1.0)
}

/// the fraction of an overlap where both tracks sing at the same instant, the incoming side mapped through its rate
pub fn simultaneous_vocal_fraction(outgoing: &TrackAnalysis, incoming: &TrackAnalysis, out_start: f64, out_end: f64, in_start: f64, rate: f64) -> Option<f64> {
    let (out_mask, out_curve) = (&outgoing.vocal_activity_mask, &outgoing.energy_curve);
    let (in_mask, in_curve) = (&incoming.vocal_activity_mask, &incoming.energy_curve);
    if out_mask.is_empty() || out_mask.len() != out_curve.len() || in_mask.is_empty() || in_mask.len() != in_curve.len() || out_end <= out_start {
        return None;
    }
    let step = if rate.is_finite() && rate > 0.0 { rate } else { 1.0 };
    let (mut in_index, mut both, mut total) = (0usize, 0usize, 0usize);
    for (i, value) in out_mask.iter().enumerate() {
        let time = out_curve[i].time;
        if !time.is_finite() || time < out_start {
            continue;
        }
        if time > out_end {
            break;
        }
        total += 1;
        if *value < VOCAL_ACTIVE_THRESHOLD {
            continue;
        }
        let target = in_start + (time - out_start) * step;
        while in_index + 1 < in_curve.len() && in_curve[in_index + 1].time <= target {
            in_index += 1;
        }
        if in_mask[in_index] >= VOCAL_ACTIVE_THRESHOLD {
            both += 1;
        }
    }
    (total > 0).then(|| both as f64 / total as f64)
}

/// seconds of audible music in start..end, against the track's own loud-end reference
pub fn audible_seconds_between(analysis: &TrackAnalysis, start: f64, end: f64) -> Option<f64> {
    let curve = &analysis.energy_curve;
    if curve.len() < 2 || end <= start {
        return None;
    }
    let mut energies: Vec<f64> = curve.iter().map(|p| p.energy).filter(|e| e.is_finite() && *e >= 0.0).collect();
    if energies.is_empty() {
        return None;
    }
    energies.sort_by(|a, b| a.total_cmp(b));
    let reference = or_zero(energies[((energies.len() - 1) as f64 * 0.85).floor() as usize]);
    if reference <= 0.0 {
        return Some(0.0);
    }
    let threshold = reference * AUDIBLE_ENERGY_FRACTION;
    let (first, last) = (curve[0].time, curve[curve.len() - 1].time);
    if !first.is_finite() || !last.is_finite() || last <= first {
        return None;
    }
    let sample_seconds = (last - first) / (curve.len() - 1) as f64;
    Some(curve.iter().filter(|p| p.time.is_finite() && p.time >= start && p.time <= end && p.energy >= threshold).count() as f64 * sample_seconds)
}

/// the earliest point the analysis says the track makes sound; a zero first beat means unmeasured, not the start
pub fn audible_start_of(analysis: &TrackAnalysis) -> f64 {
    let first_beat = Some(analysis.first_beat).filter(|b| b.is_finite() && *b > 0.0);
    [analysis.audible_start_time, analysis.pickup_time, first_beat].into_iter().flatten().filter(|t| t.is_finite() && *t >= 0.0).fold(None, |m: Option<f64>, t| Some(m.map_or(t, |m| m.min(t)))).unwrap_or(0.0)
}

pub fn nearest_value(values: &[f64], target: f64, tolerance: f64) -> Option<f64> {
    values.iter().copied().filter(|v| v.is_finite() && (v - target).abs() <= tolerance).min_by(|a, b| (a - target).abs().total_cmp(&(b - target).abs()))
}

fn beat_seconds_of(analysis: &TrackAnalysis) -> f64 {
    let interval = or_zero(analysis.beat_interval);
    if interval > 0.0 {
        interval
    } else if or_zero(analysis.bpm) > 0.0 {
        60.0 / analysis.bpm
    } else {
        0.5
    }
}

/// a track's mix-in candidates as entry points, best first
pub fn rank_mix_in_candidates(analysis: &TrackAnalysis) -> Vec<RankedMixCandidate> {
    let beat = beat_seconds_of(analysis);
    let audible_start = audible_start_of(analysis);
    let mut ranked: Vec<RankedMixCandidate> = analysis
        .mix_in_candidates
        .iter()
        .filter(|c| c.time.is_finite() && c.time >= 0.0)
        .map(|c| {
            let mut rank = or_zero(c.score) + mix_in_type_weight(&c.kind);
            if nearest_value(&analysis.downbeats, c.time, beat / 2.0).is_some() {
                rank += 0.1;
            }
            // a cold open: nothing before the point to bed under the outgoing track
            if c.time - audible_start < beat * 4.0 {
                rank -= 0.2;
            }
            // an instrumental run-up is preferred over one that already sings
            if let Some(vocal) = vocal_activity_between(analysis, audible_start.max(c.time - beat * 16.0), c.time) {
                rank += (0.5 - vocal) * 0.4;
            }
            RankedMixCandidate { time: c.time, score: or_zero(c.score), kind: c.kind.clone(), rank_score: rank, discarded_music_seconds: 0.0, measured: true }
        })
        .collect();
    // a stable sort, like kotlin's sortedByDescending
    ranked.sort_by(|a, b| b.rank_score.total_cmp(&a.rank_score));
    ranked
}

fn mix_out_candidates_of(analysis: &TrackAnalysis, content_end: f64) -> Vec<MixCandidate> {
    let supplied: Vec<&MixCandidate> = analysis.mix_out_candidates.iter().filter(|c| c.time.is_finite() && c.time > 0.0).collect();
    let mut candidates: Vec<MixCandidate> = supplied.iter().map(|c| MixCandidate { time: c.time, score: or_zero(c.score), kind: c.kind.clone() }).collect();
    if supplied.is_empty() {
        let mix_out = or_zero(analysis.mix_out_time);
        let outro = or_zero(analysis.outro_start_time);
        if mix_out > 0.0 && mix_out < content_end - 1.0 {
            candidates.push(MixCandidate { time: mix_out, score: 0.95, kind: "energy_cliff".into() });
        }
        if outro > 0.0 && outro < content_end - 1.0 {
            candidates.push(MixCandidate { time: outro, score: 0.9, kind: "outro_start".into() });
        }
    }
    // the transition always has somewhere to end: where the content does
    if !candidates.iter().any(|c| (c.time - content_end).abs() < 0.05) {
        candidates.push(MixCandidate { time: content_end, score: 0.75, kind: "content_end".into() });
    }
    candidates
}

fn resolve_content_end(analysis: &TrackAnalysis, content_end: f64, duration: f64) -> f64 {
    [content_end, analysis.content_end_time, duration].into_iter().map(or_zero).find(|v| *v != 0.0).unwrap_or_else(|| or_zero(analysis.duration))
}

/// a track's mix-out candidates as places to end, best first, none that would skip too much music
pub fn rank_mix_out_candidates(analysis: &TrackAnalysis, content_end: f64, duration: f64) -> Vec<RankedMixCandidate> {
    let end = resolve_content_end(analysis, content_end, duration);
    if end <= 0.0 {
        return Vec::new();
    }
    let mut ranked: Vec<RankedMixCandidate> = mix_out_candidates_of(analysis, end)
        .into_iter()
        .map(|c| {
            let measured = audible_seconds_between(analysis, c.time, end);
            RankedMixCandidate {
                time: c.time,
                score: c.score,
                rank_score: c.score + mix_out_type_score(&c.kind),
                kind: c.kind,
                discarded_music_seconds: measured.unwrap_or((end - c.time).max(0.0)),
                measured: measured.is_some(),
            }
        })
        .filter(|c| c.discarded_music_seconds <= MAX_DISCARDED_MUSIC_SECONDS)
        .collect();
    ranked.sort_by(|a, b| b.rank_score.total_cmp(&a.rank_score).then(b.time.total_cmp(&a.time)));
    ranked
}

/// where the outgoing track's transition ends: the best candidate inside the budget, or the end of content
pub fn resolve_mix_out_anchor(analysis: &TrackAnalysis, content_end: f64, duration: f64) -> MixOutAnchor {
    let end = resolve_content_end(analysis, content_end, duration);
    match rank_mix_out_candidates(analysis, end, duration).into_iter().next() {
        Some(best) => MixOutAnchor { time: best.time, kind: best.kind, discarded_music_seconds: best.discarded_music_seconds },
        None => MixOutAnchor { time: end, kind: "content_end".into(), discarded_music_seconds: 0.0 },
    }
}

/// how ambitious a transition the analysis of both tracks supports
pub fn assess_transition_tier(analysis: &TrackAnalysis, next: &TrackAnalysis) -> TransitionPolicyVerdict {
    let (out_bpm, in_bpm) = (or_zero(analysis.bpm), or_zero(next.bpm));
    let (out_conf, in_conf) = (or_zero(analysis.beat_confidence), or_zero(next.beat_confidence));
    let floor = out_conf.min(in_conf);
    let mut reasons = Vec::new();
    if !(MIN_BPM..=MAX_BPM).contains(&out_bpm) {
        reasons.push("outgoing-tempo");
    }
    if !(MIN_BPM..=MAX_BPM).contains(&in_bpm) {
        reasons.push("incoming-tempo");
    }
    if !reasons.is_empty() {
        return TransitionPolicyVerdict { tier: TransitionTier::PlainCrossfade, reasons, beat_confidence: floor };
    }
    if out_conf < MIN_DJ_CONFIDENCE && in_conf < MIN_DJ_CONFIDENCE {
        return TransitionPolicyVerdict { tier: TransitionTier::PlainCrossfade, reasons: vec!["beat-confidence"], beat_confidence: floor };
    }
    if !stretch_reachable(out_bpm, in_bpm) {
        reasons.push("tempo-distance");
    }
    if out_conf < MIN_BEATMATCH_CONFIDENCE || in_conf < MIN_BEATMATCH_CONFIDENCE {
        reasons.push("beat-confidence");
    }
    TransitionPolicyVerdict { tier: if reasons.is_empty() { TransitionTier::Beatmatched } else { TransitionTier::DjAssisted }, reasons, beat_confidence: floor }
}
