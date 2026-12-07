/*
 * Ported from Orchard (https://github.com/SFG5453/Orchard) by way of Sonara's TransitionPlanner.kt, which merges
 * Orchard's TransitionPlanner.kt and WsolaPlanner.kt.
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

// where and how one song hands over to the next: when to start, how long to overlap, where the next song comes in,
// at what rate, with which filter, echo or bass swap, all from the two analyses

#![allow(clippy::too_many_arguments)]

use std::sync::OnceLock;

use regex::Regex;

use super::analysis::{EnergySample, TrackAnalysis};
use super::policy::*;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum CrossfadeMode {
    Standard,
    Smart,
}

#[derive(Clone, Debug, Default, PartialEq)]
pub struct TransitionTrackInfo {
    pub id: String,
    pub duration_ms: i64,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub album_id: String,
}

const AUTO_TRANSITION_MAX_BEATS: f64 = 16.0;
const AUTO_MIN_SECONDS: f64 = 4.0;
const AUTO_FAST_TRACK_MIN_SECONDS: f64 = 6.0;
const AUTO_TRANSITION_MAX_SECONDS: f64 = 12.0;
const AUTO_FALLBACK_SECONDS: f64 = 8.0;
const MIX_WINDOW_SECONDS: f64 = 30.0;
const MIN_SMART_DURATION_SECONDS: f64 = 45.0;
const MIN_INCOMING_CLEARANCE_SECONDS: f64 = 5.0;

fn key_index(name: &str) -> Option<i32> {
    Some(match name {
        "C" => 0,
        "C♯" | "D♭" => 1,
        "D" => 2,
        "D♯" | "E♭" => 3,
        "E" => 4,
        "F" => 5,
        "F♯" | "G♭" => 6,
        "G" => 7,
        "G♯" | "A♭" => 8,
        "A" => 9,
        "A♯" | "B♭" => 10,
        "B" => 11,
        _ => return None,
    })
}

fn spoken_text() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    R.get_or_init(|| Regex::new(r"(?i)\b(podcast|episode|audiobook|concert)\b").unwrap())
}

fn live_text() -> &'static Regex {
    static R: OnceLock<Regex> = OnceLock::new();
    R.get_or_init(|| {
        Regex::new(concat!(
            r"(?i)[(\[]\s*(?:[^)\]]*\s)?live(?:\s+(?:at|from|in|on|version|session|recording|performance|edit)\b[^)\]]*)?\s*[)\]]",
            r"|[-–—]\s*live(?:\s+(?:at|from|in|on|version|session|recording|performance|edit)\b.*)?\s*$",
            r"|^\s*live\s*(?::|\s(?:at|from|in|on)\b)",
        ))
        .unwrap()
    })
}

// a podcast, an audiobook or a live recording is played through as it is, never mixed
fn is_spoken_or_live(track: Option<&TransitionTrackInfo>) -> bool {
    let Some(track) = track else { return false };
    spoken_text().is_match(&item_text(Some(track))) || live_text().is_match(&track.title) || live_text().is_match(&track.album)
}

pub fn is_spoken_or_live_for_test(title: &str, artist: &str, album: &str) -> bool {
    is_spoken_or_live(Some(&TransitionTrackInfo { id: "t".into(), title: title.into(), artist: artist.into(), album: album.into(), ..Default::default() }))
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub enum TransitionStyle {
    #[default]
    EqualPower,
    Gapless,
    DjBlend,
    DjFilter,
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub enum FilterTransitionVariant {
    #[default]
    Sweep,
    BassHandoff,
    EchoRide,
}

pub const HANDOFF_FRACTION: f64 = 0.5;
pub const BED_POSITION: f64 = 0.5;

#[derive(Clone, Debug, PartialEq)]
pub struct TransitionPlan {
    pub should_start: bool,
    pub marker_visible: bool,
    pub blocked: bool,
    pub reason: String,
    pub transition_start: f64,
    pub transition_end: f64,
    pub fade_seconds: f64,
    pub transition_style: TransitionStyle,
    pub incoming_cue_time: f64,
    pub incoming_handoff_time: f64,
    pub incoming_playback_rate: f64,
    pub outgoing_playback_rate: f64,
    pub handoff_start_seconds: f64,
    pub handoff_duration: f64,
    pub pickup_seconds: f64,
    pub transition_beats: i32,
    pub bass_swap: bool,
    pub handoff_fraction: f64,
    pub bed_position: f64,
    pub bass_swap_fraction: f64,
    pub filter_sweep: f64,
    pub filter_variant: FilterTransitionVariant,
    pub vocal_overlap: f64,
    pub outgoing_bpm: f64,
    pub incoming_bpm: f64,
    pub beat_seconds: f64,
    pub phase_lock: bool,
    pub echo_seconds: f64,
    pub policy_reasons: Vec<String>,
}

impl Default for TransitionPlan {
    fn default() -> Self {
        Self {
            should_start: false,
            marker_visible: false,
            blocked: false,
            reason: String::new(),
            transition_start: 0.0,
            transition_end: 0.0,
            fade_seconds: 0.0,
            transition_style: TransitionStyle::EqualPower,
            incoming_cue_time: 0.0,
            incoming_handoff_time: 0.0,
            incoming_playback_rate: 1.0,
            outgoing_playback_rate: 1.0,
            handoff_start_seconds: 0.0,
            handoff_duration: 0.0,
            pickup_seconds: 0.0,
            transition_beats: 0,
            bass_swap: false,
            handoff_fraction: HANDOFF_FRACTION,
            bed_position: BED_POSITION,
            bass_swap_fraction: 0.7,
            filter_sweep: 0.0,
            filter_variant: FilterTransitionVariant::Sweep,
            vocal_overlap: 0.0,
            outgoing_bpm: 0.0,
            incoming_bpm: 0.0,
            beat_seconds: 0.0,
            phase_lock: false,
            echo_seconds: 0.0,
            policy_reasons: Vec::new(),
        }
    }
}

impl TransitionPlan {
    pub fn fade_ms(&self) -> i64 {
        (self.fade_seconds * 1000.0).round() as i64
    }
}

fn blocked(reason: &str, transition_start: f64, transition_end: f64) -> TransitionPlan {
    TransitionPlan { blocked: true, reason: reason.into(), transition_start, transition_end, ..Default::default() }
}

fn track_duration_seconds(track: Option<&TransitionTrackInfo>) -> f64 {
    match track {
        Some(t) if t.duration_ms > 0 => t.duration_ms as f64 / 1000.0,
        _ => 0.0,
    }
}

fn item_text(track: Option<&TransitionTrackInfo>) -> String {
    let Some(t) = track else { return String::new() };
    [t.title.as_str(), t.artist.as_str(), t.album.as_str()].into_iter().filter(|s| !s.trim().is_empty()).collect::<Vec<_>>().join(" ")
}

fn beat_of(analysis: &TrackAnalysis) -> f64 {
    let interval = or_zero(analysis.beat_interval);
    if interval > 0.0 {
        interval
    } else if or_zero(analysis.bpm) > 0.0 {
        60.0 / analysis.bpm
    } else {
        0.0
    }
}

// two songs too far apart in tempo to stretch, that also clash in key or both sing throughout
fn is_unmixable_pair(analysis: &TrackAnalysis, next: &TrackAnalysis) -> bool {
    let (current, next_bpm) = (or_zero(analysis.bpm), or_zero(next.bpm));
    if current <= 0.0 || next_bpm <= 0.0 || stretch_reachable(current, next_bpm) {
        return false;
    }
    let (left, right) = (trusted_key(analysis), trusted_key(next));
    let key_clash = !left.is_empty() && !right.is_empty() && !harmonically_compatible(&left, &right);
    let vocal_conflict = analysis.vocal_probability >= VOCAL_CONFLICT_PROBABILITY && next.vocal_probability >= VOCAL_CONFLICT_PROBABILITY;
    key_clash || vocal_conflict
}

const KICK_PRESENT: f64 = 0.5;

fn fallback_variant_for(analysis: &TrackAnalysis, next: &TrackAnalysis, exit_at: f64, beat_seconds: f64) -> FilterTransitionVariant {
    let window = ENERGY_WINDOW_BEATS as f64 * if beat_seconds > 0.0 { beat_seconds } else { 0.5 };
    let entry = incoming_start_point(next);
    let (Some(out_ref), Some(in_ref)) = (low_energy_reference(&analysis.low_energy_curve), low_energy_reference(&next.low_energy_curve)) else {
        return FilterTransitionVariant::Sweep;
    };
    let (Some(out), Some(into)) = (average_energy(&analysis.low_energy_curve, exit_at - window, exit_at), average_energy(&next.low_energy_curve, entry, entry + window)) else {
        return FilterTransitionVariant::Sweep;
    };
    if out / out_ref >= KICK_PRESENT && into / in_ref >= KICK_PRESENT {
        FilterTransitionVariant::BassHandoff
    } else {
        FilterTransitionVariant::Sweep
    }
}

fn same_album(left: Option<&TransitionTrackInfo>, right: Option<&TransitionTrackInfo>) -> bool {
    let (Some(l), Some(r)) = (left, right) else { return false };
    if !l.album_id.trim().is_empty() && l.album_id == r.album_id {
        return true;
    }
    !l.album.trim().is_empty() && l.album == r.album && l.artist == r.artist
}

fn normalized_tempo_ratio(current: f64, next: f64) -> f64 {
    if current <= 0.0 || next <= 0.0 {
        return 1.0;
    }
    let mut ratio = next / current;
    while ratio > 1.5 {
        ratio /= 2.0;
    }
    while ratio < 0.67 {
        ratio *= 2.0;
    }
    ratio
}

fn split_key(key: &str) -> (Option<i32>, Option<String>) {
    let parts: Vec<&str> = key.trim().split(' ').collect();
    (parts.first().and_then(|p| key_index(p)), parts.get(1).map(|m| m.to_string()))
}

#[allow(dead_code)]
fn key_distance(left: &str, right: &str) -> Option<i32> {
    let ((li, lm), (ri, rm)) = (split_key(left), split_key(right));
    let (li, ri) = (li?, ri?);
    let pitch = ((li - ri + 12) % 12).min((ri - li + 12) % 12);
    Some(pitch + i32::from(lm.is_some() && rm.is_some() && lm != rm))
}

pub fn harmonically_compatible(left: &str, right: &str) -> bool {
    let ((li, lm), (ri, rm)) = (split_key(left), split_key(right));
    let (Some(li), Some(ri)) = (li, ri) else { return false };
    let distance = ((li - ri + 12) % 12).min((ri - li + 12) % 12);
    if lm.is_some() && rm.is_some() && lm != rm {
        return distance <= 1;
    }
    distance <= 2 || distance == 5
}

fn trusted_key(analysis: &TrackAnalysis) -> String {
    if analysis.key.trim().is_empty() || analysis.key_confidence < 0.25 {
        String::new()
    } else {
        analysis.key.clone()
    }
}

fn nearest_timed_value(values: &[f64], target: f64, tolerance: f64, minimum: f64) -> Option<f64> {
    values.iter().copied().filter(|v| v.is_finite() && *v >= minimum && (v - target).abs() <= tolerance).min_by(|a, b| (a - target).abs().total_cmp(&(b - target).abs()))
}

fn timed_value_near_or_before(values: &[f64], target: f64, tolerance: f64, minimum: f64) -> Option<f64> {
    values.iter().copied().filter(|v| v.is_finite() && *v >= minimum && *v <= target && target - v <= tolerance).fold(None, |m: Option<f64>, v| Some(m.map_or(v, |m| m.max(v))))
}

fn aligned_transition_start(analysis: &TrackAnalysis, target: f64, end: f64, prefer_earlier: bool, minimum: f64) -> f64 {
    let interval = beat_of(analysis);
    let phrase_tolerance = (interval * 4.0).max(1.0);
    let downbeat_tolerance = (interval * 2.0).max(0.75);
    let pick = |values: &[f64], tolerance: f64| {
        if prefer_earlier {
            timed_value_near_or_before(values, target, tolerance, minimum)
        } else {
            nearest_timed_value(values, target, tolerance, minimum)
        }
    };
    let phrase = pick(&analysis.phrase_boundaries, phrase_tolerance);
    let downbeat = pick(&analysis.downbeats, downbeat_tolerance);
    clamp(phrase.or(downbeat).unwrap_or(target), minimum, end)
}

/// the next song may be entered at most this far in
pub const MAX_INCOMING_SKIP_FRACTION: f64 = 0.25;

pub fn latest_incoming_cue(length: f64) -> f64 {
    if length.is_finite() && length > 0.0 {
        length * MAX_INCOMING_SKIP_FRACTION
    } else {
        f64::INFINITY
    }
}

/// where the next song comes in: its best ranked mix-in, else the analysed mix-in, pickup or a phrase
pub fn incoming_cue_point(analysis: &TrackAnalysis, latest: f64) -> f64 {
    if let Some(c) = rank_mix_in_candidates(analysis).into_iter().find(|c| c.time <= latest) {
        return c.time;
    }
    let interval = beat_of(analysis);
    let downbeats = &analysis.downbeats;
    let within = |time: f64| if time <= latest { time } else { nearest_at_or_before(downbeats, latest).unwrap_or(latest) };
    let analysed = analysis.mix_in_time;
    if analysed.is_finite() && analysed > 0.0 {
        return within(nearest_timed_value(downbeats, analysed, (interval * 2.0).max(0.5), 0.0).unwrap_or(analysed));
    }
    let intro_end = or_zero(analysis.intro_end_time);
    let audible = or_zero(analysis.audible_start_time.or(analysis.pickup_time).unwrap_or(0.0));
    let pickup = if intro_end != 0.0 {
        intro_end
    } else if audible != 0.0 {
        audible
    } else {
        or_zero(analysis.first_beat)
    }
    .max(0.0);
    let duration = if or_zero(analysis.duration) != 0.0 { analysis.duration } else { 300.0 };
    if pickup > 0.0 && pickup < duration - 10.0 {
        if let Some(d) = downbeats.iter().copied().find(|d| *d >= pickup) {
            return within(d);
        }
    }
    let phrases = &analysis.phrase_boundaries;
    if phrases.len() > 1 && phrases[1] > 4.0 {
        return within(phrases[1]);
    }
    if downbeats.len() >= 8 {
        return within(or_zero(downbeats[8.min(downbeats.len() - 1)]));
    }
    within(pickup)
}

fn cap_incoming_skip(plan: TransitionPlan, next: &TrackAnalysis, next_length: f64) -> TransitionPlan {
    let latest = latest_incoming_cue(next_length);
    if plan.incoming_cue_time <= latest {
        return plan;
    }
    let beat = beat_of(next);
    let over = plan.incoming_cue_time - latest;
    let shift = if beat > 0.0 { (over / (4.0 * beat)).ceil() * 4.0 * beat } else { over };
    let cue = (plan.incoming_cue_time - shift).max(0.0);
    let moved = plan.incoming_cue_time - cue;
    TransitionPlan { incoming_cue_time: cue, incoming_handoff_time: cue.max(plan.incoming_handoff_time - moved), ..plan }
}

fn incoming_start_point(analysis: &TrackAnalysis) -> f64 {
    [analysis.audible_start_time, analysis.pickup_time, Some(analysis.first_beat)].into_iter().flatten().find(|t| t.is_finite() && *t >= 0.0).unwrap_or(0.0)
}

pub const PHRASE_BARS_SHORT: i32 = 8;
pub const PHRASE_BARS_LONG: i32 = 16;
const BEATS_PER_BAR: i32 = 4;
const MAX_PHRASE_OVERLAP_SECONDS: f64 = 64.0;

// the user's own choice of an 8 or 16 bar overlap, laid on the outgoing song's phrase grid
fn phrase_bar_plan(analysis: &TrackAnalysis, next: &TrackAnalysis, length: f64, next_length: f64, phrase_bars: i32, mix_anchor: f64, advanced: bool) -> Option<TransitionPlan> {
    let outgoing_bpm = or_zero(analysis.bpm);
    if !(MIN_BPM..=MAX_BPM).contains(&outgoing_bpm) {
        return None;
    }
    let beat_seconds = if or_zero(analysis.beat_interval) > 0.0 { analysis.beat_interval } else { 60.0 / outgoing_bpm };
    if beat_seconds <= 0.0 {
        return None;
    }
    let overlap_beats = phrase_bars * BEATS_PER_BAR;
    let requested = overlap_beats as f64 * beat_seconds;
    if requested <= 0.0 || requested > MAX_PHRASE_OVERLAP_SECONDS {
        return None;
    }
    let content_end = if or_zero(analysis.content_end_time) != 0.0 { analysis.content_end_time } else { length };
    let anchor = mix_anchor.min(content_end).min(length);
    let grid_trusted = or_zero(analysis.beat_confidence) >= MIN_DJ_CONFIDENCE;
    let mix_end = if grid_trusted { on_downbeat_before(analysis, anchor, BEATS_PER_BAR as f64 * beat_seconds) } else { anchor };
    if mix_end <= 0.0 {
        return None;
    }
    let latest_start = mix_end - requested;
    if latest_start < MIN_CLEARANCE_SECONDS {
        return None;
    }
    let transition_start = if grid_trusted { aligned_transition_start(analysis, latest_start, mix_end - 0.05, true, MIN_CLEARANCE_SECONDS) } else { latest_start };
    let transition_end = transition_start + requested;
    if transition_end > length + 0.05 {
        return None;
    }
    let overlap = transition_end - transition_start;
    if overlap <= 0.0 {
        return None;
    }
    let policy = assess_transition_tier(analysis, next);
    let beatmatched = policy.tier == TransitionTier::Beatmatched;
    let next_bpm = or_zero(next.bpm);
    let aligned_incoming_bpm = align_tempo_octave(outgoing_bpm, next_bpm);
    let tempo_far = next_bpm > 0.0 && !stretch_reachable(outgoing_bpm, next_bpm);
    let media_ratio = if next_bpm > 0.0 && !tempo_far { round_rate(1.0 / normalized_tempo_ratio(outgoing_bpm, next_bpm)) } else { 1.0 };
    let incoming_rate = incoming_rate_for(media_ratio, advanced);
    let outgoing_rate = outgoing_rate_for(media_ratio, advanced);
    let incoming_beat = if aligned_incoming_bpm > 0.0 { 60.0 / aligned_incoming_bpm } else { beat_seconds };
    let audible_start = incoming_start_point(next);
    let drop_time = incoming_cue_point(next, latest_incoming_cue(next_length));
    let cue = audible_start;
    let handoff = if next_length > 0.0 { drop_time.min(next_length - MIN_INCOMING_CLEARANCE_SECONDS).max(cue) } else { drop_time };
    let resume = cue + overlap * incoming_rate;
    if next_length > 0.0 && resume + MIN_INCOMING_CLEARANCE_SECONDS > next_length {
        return None;
    }
    let vocal_overlap = planned_vocal_overlap(analysis, next, transition_start, transition_end, cue, incoming_rate);
    let bass_swap_fraction = bass_swap_fraction_for(analysis, next, transition_start, cue, beat_seconds, incoming_beat, overlap, overlap_beats);
    let has_bass = !analysis.low_energy_curve.is_empty() || !next.low_energy_curve.is_empty();
    Some(TransitionPlan {
        marker_visible: true,
        transition_start,
        transition_end,
        fade_seconds: overlap,
        handoff_start_seconds: 0.0,
        handoff_duration: overlap,
        incoming_cue_time: cue,
        incoming_handoff_time: handoff,
        incoming_playback_rate: incoming_rate,
        outgoing_playback_rate: outgoing_rate,
        pickup_seconds: audible_start,
        transition_beats: overlap_beats,
        bass_swap: beatmatched || has_bass,
        handoff_fraction: HANDOFF_FRACTION,
        bed_position: BED_POSITION,
        bass_swap_fraction,
        filter_sweep: if beatmatched { 0.0 } else { FILTER_SWEEP },
        filter_variant: FilterTransitionVariant::Sweep,
        vocal_overlap,
        outgoing_bpm,
        incoming_bpm: aligned_incoming_bpm,
        beat_seconds: if grid_trusted { beat_seconds } else { 0.0 },
        phase_lock: false,
        echo_seconds: 0.0,
        transition_style: if beatmatched { TransitionStyle::DjBlend } else { TransitionStyle::DjFilter },
        reason: "smart-phrase-bars".into(),
        ..Default::default()
    })
}

const MIN_FADE_BEATS: i32 = 4;
const MAX_FADE_BEATS: i32 = 16;
const MAX_OVERLAP_SECONDS: f64 = 16.0;
pub const ARRANGEMENT_OVERLAP_BEATS: i32 = 8;
const DEFAULT_BASS_SWAP_FRACTION: f64 = 0.7;
const MAX_BASS_SWAP_FRACTION: f64 = 0.85;
const MIN_BASS_STRUCTURE_SCORE: f64 = 0.25;
const BASS_SWAP_MAX_SECONDS: f64 = 6.0;
pub const FILTER_SWEEP: f64 = 1.0;
const MIN_CLEARANCE_SECONDS: f64 = 5.0;

// mean energy over from..until on a time-sorted curve
fn average_energy(curve: &[EnergySample], from: f64, until: f64) -> Option<f64> {
    if until <= from {
        return None;
    }
    let mut index = curve.partition_point(|p| p.time < from);
    let (mut sum, mut count) = (0.0, 0);
    while index < curve.len() && curve[index].time < until {
        let p = curve[index];
        index += 1;
        if p.time.is_finite() && p.energy.is_finite() && p.energy >= 0.0 {
            sum += p.energy;
            count += 1;
        }
    }
    (count > 0).then(|| sum / count as f64)
}

fn low_energy_reference(curve: &[EnergySample]) -> Option<f64> {
    let mut energies: Vec<f64> = curve.iter().map(|p| p.energy).filter(|e| e.is_finite() && *e >= 0.0).collect();
    if energies.is_empty() {
        return None;
    }
    energies.sort_by(|a, b| a.total_cmp(b));
    let upper_decile = energies[((energies.len() - 1) as f64 * 0.9) as usize];
    let reference = upper_decile.max(energies[energies.len() - 1] * 0.25);
    (reference > 1e-9).then_some(reference)
}

fn low_energy_resolution(curve: &[EnergySample]) -> f64 {
    let mut gaps: Vec<f64> = curve.windows(2).map(|w| w[1].time - w[0].time).filter(|g| g.is_finite() && *g > 0.0).collect();
    gaps.sort_by(|a, b| a.total_cmp(b));
    gaps.get(gaps.len() / 2).copied().unwrap_or(0.0)
}

fn low_energy_change(curve: &[EnergySample], reference: Option<f64>, at: f64, window: f64) -> Option<f64> {
    let reference = reference?;
    if curve.is_empty() || window <= 0.0 {
        return None;
    }
    let before = average_energy(curve, at - window, at)?;
    let after = average_energy(curve, at, at + window)?;
    Some((after / reference).clamp(0.0, 1.5) - (before / reference).clamp(0.0, 1.5))
}

// where in the overlap the low end changes hands: on the beat where the incoming bass arrives and the outgoing one
// leaves, if the curves show one, else near the usual 70%
fn bass_swap_fraction_for(analysis: &TrackAnalysis, next: &TrackAnalysis, transition_start: f64, incoming_cue: f64, outgoing_beat: f64, incoming_beat: f64, overlap: f64, overlap_beats: i32) -> f64 {
    if overlap <= 0.0 {
        return DEFAULT_BASS_SWAP_FRACTION;
    }
    let latest_fraction = MAX_BASS_SWAP_FRACTION.min(BASS_SWAP_MAX_SECONDS / overlap).clamp(0.0, 1.0);
    let prior = DEFAULT_BASS_SWAP_FRACTION.min(latest_fraction);
    if overlap_beats < 2 {
        return prior;
    }
    let earliest_fraction = HANDOFF_FRACTION.min(latest_fraction);
    let earliest_beat = ((earliest_fraction * overlap_beats as f64 - 1e-9).ceil() as i32).clamp(1, overlap_beats - 1);
    let latest_beat = ((latest_fraction * overlap_beats as f64 + 1e-9).floor() as i32).clamp(earliest_beat, overlap_beats - 1);
    let candidates: Vec<i32> = (earliest_beat..=latest_beat).collect();
    let distance = |b: i32| (b as f64 / overlap_beats as f64 - prior).abs();
    let Some(fallback_beat) = candidates.iter().copied().min_by(|a, b| distance(*a).total_cmp(&distance(*b)).then((a % 4 != 0).cmp(&(b % 4 != 0)))) else {
        return prior;
    };
    let (out_ref, in_ref) = (low_energy_reference(&analysis.low_energy_curve), low_energy_reference(&next.low_energy_curve));
    let out_window = outgoing_beat.max(low_energy_resolution(&analysis.low_energy_curve) * 1.1);
    let in_window = incoming_beat.max(low_energy_resolution(&next.low_energy_curve) * 1.1);
    let strongest = candidates
        .iter()
        .filter_map(|&beat| {
            let incoming_change = low_energy_change(&next.low_energy_curve, in_ref, incoming_cue + beat as f64 * incoming_beat, in_window);
            let outgoing_change = low_energy_change(&analysis.low_energy_curve, out_ref, transition_start + beat as f64 * outgoing_beat, out_window);
            if incoming_change.is_none() && outgoing_change.is_none() {
                return None;
            }
            Some((beat, incoming_change.unwrap_or(0.0) - outgoing_change.unwrap_or(0.0)))
        })
        // the highest score, then a bar line, then nearest the usual fraction; the first of equals wins, as with
        // kotlin's maxWithOrNull (rust's max_by would keep the last)
        .fold(None, |best: Option<(i32, f64)>, x| {
            let order = |a: &(i32, f64), b: &(i32, f64)| a.1.total_cmp(&b.1).then(((a.0 % 4 == 0) as i32).cmp(&((b.0 % 4 == 0) as i32))).then((-distance(a.0)).total_cmp(&-distance(b.0)));
            match best {
                Some(b) if order(&b, &x) != std::cmp::Ordering::Less => Some(b),
                _ => Some(x),
            }
        });
    let chosen = strongest.filter(|s| s.1 >= MIN_BASS_STRUCTURE_SCORE).map(|s| s.0).unwrap_or(fallback_beat);
    chosen as f64 / overlap_beats as f64
}

fn planned_vocal_overlap(analysis: &TrackAnalysis, next: &TrackAnalysis, transition_start: f64, transition_end: f64, incoming_cue: f64, incoming_rate: f64) -> f64 {
    let span = transition_end - transition_start;
    if span <= 0.0 || !span.is_finite() {
        return 0.0;
    }
    let rate = if incoming_rate.is_finite() && incoming_rate > 0.0 { incoming_rate } else { 1.0 };
    simultaneous_vocal_fraction(analysis, next, transition_start, transition_end, incoming_cue, rate).unwrap_or(0.0)
}

fn nearest_at_or_before(values: &[f64], target: f64) -> Option<f64> {
    values.iter().copied().filter(|v| v.is_finite() && *v >= 0.0 && *v <= target).fold(None, |m: Option<f64>, v| Some(m.map_or(v, |m| m.max(v))))
}

#[derive(Clone, Debug, PartialEq)]
pub enum WsolaPlanResult {
    Refused(String),
    Planned(WsolaPlan),
}

#[derive(Clone, Debug, PartialEq)]
pub struct WsolaPlan {
    pub tier: TransitionTier,
    pub beat_confidence: f64,
    pub mix_out_type: String,
    pub vocal_clash: bool,
    pub transition_start: f64,
    pub transition_end: f64,
    pub overlap_seconds: f64,
    pub beats: i32,
    pub fade_beats: i32,
    pub handoff_fraction: f64,
    pub bed_position: f64,
    pub bass_swap_fraction: f64,
    pub filter_sweep: f64,
    pub outgoing_bpm: f64,
    pub incoming_bpm: f64,
    pub stretch_ratio: f64,
    pub incoming_cue_time: f64,
    pub incoming_drop_time: f64,
    pub incoming_handoff_time: f64,
    pub incoming_resume_time: f64,
}

/// the next song's analysed mix-in, snapped to a downbeat, no later than latest
pub fn incoming_mix_in_point(analysis: &TrackAnalysis, latest: f64) -> Option<f64> {
    let tolerance = (beat_of(analysis) * 2.0).max(0.5);
    let ranked = rank_mix_in_candidates(analysis).into_iter().find(|c| c.time <= latest).map(|c| c.time);
    let target = [ranked, Some(analysis.mix_in_time)].into_iter().flatten().find(|t| t.is_finite() && *t > 0.0 && *t <= latest)?;
    Some(nearest_value(&analysis.downbeats, target, tolerance).filter(|v| *v <= latest).unwrap_or(target))
}

pub fn incoming_audible_start(analysis: &TrackAnalysis) -> f64 {
    audible_start_of(analysis)
}

/// a beatmatched overlap that ends on the outgoing song's mix-out and lands the next song's drop on the handoff
pub fn plan_wsola_transition(analysis: &TrackAnalysis, next: &TrackAnalysis, duration: f64, next_duration: f64) -> WsolaPlanResult {
    let refused = |r: &str| WsolaPlanResult::Refused(r.into());
    let policy = assess_transition_tier(analysis, next);
    if policy.tier != TransitionTier::Beatmatched {
        return refused(policy.reasons.first().copied().unwrap_or("policy"));
    }
    let outgoing_bpm = or_zero(analysis.bpm);
    let incoming_bpm = align_tempo_octave(outgoing_bpm, or_zero(next.bpm));
    let stretch_ratio = outgoing_bpm / incoming_bpm;
    let outgoing_length = or_zero(duration).max(or_zero(analysis.duration));
    let incoming_length = or_zero(next_duration).max(or_zero(next.duration));
    if outgoing_length <= 0.0 || incoming_length <= 0.0 {
        return refused("missing-duration");
    }
    let incoming_beat = 60.0 / incoming_bpm;
    let outgoing_beat = 60.0 / outgoing_bpm;
    let drop = match incoming_mix_in_point(next, latest_incoming_cue(incoming_length)) {
        Some(d) if d.is_finite() && d >= 0.0 => d,
        _ => return refused("incoming-mix-in"),
    };
    let content_end = if or_zero(analysis.content_end_time) != 0.0 { analysis.content_end_time } else { outgoing_length };
    let anchor = resolve_mix_out_anchor(analysis, content_end, outgoing_length);
    let unshifted_end = outgoing_length.min(anchor.time);
    let arrangement_overlap = if anchor.kind == "content_end" { (ARRANGEMENT_OVERLAP_BEATS as f64 * outgoing_beat).min(MAX_DISCARDED_MUSIC_SECONDS) } else { 0.0 };
    let end_target = MIN_CLEARANCE_SECONDS.max(unshifted_end - arrangement_overlap);
    let audible_start = incoming_audible_start(next);
    let available_fade_beats = (drop - audible_start).max(0.0) / incoming_beat;
    let capped_by_overlap = ((MAX_OVERLAP_SECONDS / incoming_beat).floor() / 4.0).floor() as i32 * 4;
    if capped_by_overlap < MIN_FADE_BEATS {
        return refused("overlap-too-long");
    }
    let mut fade_beats = MAX_FADE_BEATS.min(capped_by_overlap).min((available_fade_beats / 4.0).floor() as i32 * 4).max(MIN_FADE_BEATS);
    let clash_over = |beats: i32| -> bool {
        let out_start = end_target - beats as f64 * outgoing_beat;
        let in_start = audible_start.max(drop - beats as f64 * incoming_beat);
        let out_vocal = vocal_activity_between(analysis, out_start, end_target);
        let in_vocal = vocal_activity_between(next, in_start, drop);
        let rate = if outgoing_beat > 0.0 { incoming_beat / outgoing_beat } else { 1.0 };
        if simultaneous_vocal_fraction(analysis, next, out_start, end_target, in_start, rate).is_some_and(|s| s > VOCAL_CLASH_TOLERANCE) {
            return true;
        }
        if is_vocal_clash(out_vocal, in_vocal) {
            return true;
        }
        if beats > 8 && out_vocal.is_some_and(|v| v >= VOCAL_ACTIVE_THRESHOLD) {
            let deep = vocal_activity_between(analysis, out_start, end_target - 8.0 * outgoing_beat);
            if deep.is_some_and(|v| v >= VOCAL_ACTIVE_THRESHOLD) {
                return true;
            }
        }
        false
    };
    let mut clash = clash_over(fade_beats);
    while clash && fade_beats > MIN_FADE_BEATS {
        fade_beats -= 4;
        clash = clash_over(fade_beats);
    }
    let coverable = ((drop - audible_start).max(0.0) / incoming_beat).floor() as i32;
    let overlap_beats = fade_beats.min(coverable);
    if overlap_beats < 1 {
        return refused("incoming-no-intro");
    }
    let outgoing_overlap = overlap_beats as f64 * outgoing_beat;
    let overlap = overlap_beats as f64 * incoming_beat;
    let requested_handoff = drop + ARRANGEMENT_OVERLAP_BEATS as f64 * incoming_beat;
    let max_handoff = incoming_length - MIN_CLEARANCE_SECONDS;
    if max_handoff < drop {
        return refused("incoming-too-short");
    }
    let handoff = requested_handoff.min(max_handoff);
    let cue = handoff - overlap;
    if cue < audible_start - 0.05 {
        return refused("incoming-no-runway");
    }
    let start_target = end_target - outgoing_overlap;
    let transition_start = nearest_at_or_before(&analysis.downbeats, start_target).unwrap_or(start_target);
    if transition_start < MIN_CLEARANCE_SECONDS {
        return refused("outgoing-too-short");
    }
    let transition_end = transition_start + outgoing_overlap;
    if transition_end > outgoing_length + 0.05 {
        return refused("outgoing-overlap-overruns");
    }
    let resume = cue + overlap;
    if resume + MIN_CLEARANCE_SECONDS > incoming_length {
        return refused("incoming-too-short");
    }
    WsolaPlanResult::Planned(WsolaPlan {
        tier: policy.tier,
        beat_confidence: policy.beat_confidence,
        mix_out_type: anchor.kind,
        vocal_clash: clash,
        transition_start,
        transition_end,
        overlap_seconds: overlap,
        beats: overlap_beats,
        fade_beats: overlap_beats,
        handoff_fraction: HANDOFF_FRACTION,
        bed_position: BED_POSITION,
        bass_swap_fraction: bass_swap_fraction_for(analysis, next, transition_start, cue, outgoing_beat, incoming_beat, overlap, overlap_beats),
        filter_sweep: FILTER_SWEEP,
        outgoing_bpm,
        incoming_bpm,
        stretch_ratio,
        incoming_cue_time: cue,
        incoming_drop_time: drop,
        incoming_handoff_time: handoff,
        incoming_resume_time: resume,
    })
}

// a beatmatched blend between harmonically compatible songs
fn phrase_switch(analysis: &TrackAnalysis, next: &TrackAnalysis, length: f64, next_length: f64, advanced: bool) -> Option<TransitionPlan> {
    if !harmonically_compatible(&trusted_key(analysis), &trusted_key(next)) {
        return None;
    }
    let WsolaPlanResult::Planned(planned) = plan_wsola_transition(analysis, next, length, next_length) else { return None };
    if !(MIN_INCOMING_RATE..=MAX_INCOMING_RATE).contains(&planned.stretch_ratio) {
        return None;
    }
    let overlap = planned.transition_end - planned.transition_start;
    let rate = incoming_rate_for(planned.stretch_ratio, advanced);
    Some(TransitionPlan {
        marker_visible: true,
        transition_start: planned.transition_start,
        transition_end: planned.transition_end,
        fade_seconds: overlap,
        handoff_start_seconds: 0.0,
        handoff_duration: overlap,
        incoming_cue_time: planned.incoming_cue_time,
        incoming_handoff_time: planned.incoming_handoff_time,
        incoming_playback_rate: rate,
        outgoing_playback_rate: outgoing_rate_for(planned.stretch_ratio, advanced),
        pickup_seconds: incoming_audible_start(next),
        transition_beats: planned.beats,
        bass_swap: true,
        handoff_fraction: planned.handoff_fraction,
        bed_position: planned.bed_position,
        bass_swap_fraction: planned.bass_swap_fraction,
        filter_sweep: 0.0,
        vocal_overlap: planned_vocal_overlap(analysis, next, planned.transition_start, planned.transition_end, planned.incoming_cue_time, rate),
        outgoing_bpm: planned.outgoing_bpm,
        incoming_bpm: planned.incoming_bpm,
        beat_seconds: 60.0 / planned.outgoing_bpm,
        phase_lock: false,
        transition_style: TransitionStyle::DjBlend,
        ..Default::default()
    })
}

fn incoming_rate_for(media_ratio: f64, _advanced: bool) -> f64 {
    round_rate(clamp(media_ratio, MIN_INCOMING_RATE, MAX_INCOMING_RATE))
}

fn outgoing_rate_for(_media_ratio: f64, _advanced: bool) -> f64 {
    1.0
}

// kotlin's roundToInt rounds half up
fn round_rate(rate: f64) -> f64 {
    (rate * 10000.0 + 0.5).floor() / 10000.0
}

const VOCAL_CONFLICT_PROBABILITY: f64 = 0.62;
const MAX_ADVANCED_BEATS: i32 = 32;
const CALM_MAX_SECONDS: f64 = 16.0;
const ENERGY_WINDOW_BEATS: i32 = 8;
const CALM_ENERGY: f64 = 0.7;
const VOCAL_REROUTE_OVERLAP: f64 = 0.3;
const VOCAL_SAFE_FALLBACK_THRESHOLD: f64 = 0.18;
const VOCAL_MASK_MISSING_PROTECTION: f64 = 0.55;
const VOCAL_REROUTE_GAIN: f64 = 0.5;
const MAX_REROUTE_CANDIDATES: usize = 3;

struct Overlap {
    overlap: f64,
    transition_beats: i32,
    incoming_rate: f64,
}

// what advanced automix knows about a pair before planning
struct PairTraits {
    tempo_far: bool,
    key_clash: bool,
    vocal_conflict: bool,
    phase_lockable: bool,
    outgoing_grid: bool,
    outgoing_mean_energy: f64,
    incoming_mean_energy: f64,
}

impl PairTraits {
    fn new(analysis: &TrackAnalysis, next: &TrackAnalysis) -> Self {
        let (current, next_bpm) = (or_zero(analysis.bpm), or_zero(next.bpm));
        let tempo_far = current > 0.0 && next_bpm > 0.0 && !stretch_reachable(current, next_bpm);
        let (left, right) = (trusted_key(analysis), trusted_key(next));
        Self {
            tempo_far,
            key_clash: !left.is_empty() && !right.is_empty() && !harmonically_compatible(&left, &right),
            vocal_conflict: analysis.vocal_probability >= VOCAL_CONFLICT_PROBABILITY && next.vocal_probability >= VOCAL_CONFLICT_PROBABILITY,
            phase_lockable: current > 0.0 && next_bpm > 0.0 && !tempo_far && or_zero(analysis.beat_confidence) >= MIN_BEATMATCH_CONFIDENCE && or_zero(next.beat_confidence) >= MIN_BEATMATCH_CONFIDENCE,
            outgoing_grid: current > 0.0 && or_zero(analysis.beat_confidence) >= MIN_DJ_CONFIDENCE,
            outgoing_mean_energy: mean_energy(&analysis.energy_curve),
            incoming_mean_energy: mean_energy(&next.energy_curve),
        }
    }
}

fn mean_energy(curve: &[EnergySample]) -> f64 {
    let valid: Vec<f64> = curve.iter().map(|p| p.energy).filter(|e| e.is_finite() && *e >= 0.0).collect();
    if valid.is_empty() {
        0.0
    } else {
        valid.iter().sum::<f64>() / valid.len() as f64
    }
}

// two calm ends get twice the overlap
fn energy_scale(analysis: &TrackAnalysis, next: &TrackAnalysis, traits: &PairTraits, exit_at: f64, beat_seconds: f64) -> f64 {
    if beat_seconds <= 0.0 || traits.outgoing_mean_energy <= 0.0 || traits.incoming_mean_energy <= 0.0 {
        return 1.0;
    }
    let window = ENERGY_WINDOW_BEATS as f64 * beat_seconds;
    let entry = incoming_start_point(next);
    let (Some(out), Some(into)) = (average_energy(&analysis.energy_curve, exit_at - window, exit_at), average_energy(&next.energy_curve, entry, entry + window)) else {
        return 1.0;
    };
    if out / traits.outgoing_mean_energy < CALM_ENERGY && into / traits.incoming_mean_energy < CALM_ENERGY {
        2.0
    } else {
        1.0
    }
}

fn whole_bars(seconds: f64, beat_seconds: f64, maximum: f64) -> f64 {
    if beat_seconds <= 0.0 {
        return seconds;
    }
    let bar = 4.0 * beat_seconds;
    // kotlin's round() is half-to-even
    let mut bars = (seconds / bar).round_ties_even();
    if bars * bar > maximum + 1e-6 {
        bars = (maximum / bar + 1e-6).floor();
    }
    if bars >= 1.0 {
        bars * bar
    } else {
        seconds
    }
}

fn on_downbeat_before(analysis: &TrackAnalysis, time: f64, tolerance: f64) -> f64 {
    timed_value_near_or_before(&analysis.downbeats, time, tolerance, 0.0).unwrap_or(time)
}

fn adaptive_overlap(analysis: &TrackAnalysis, next: &TrackAnalysis, traits: Option<&PairTraits>, energy: f64, variant: FilterTransitionVariant) -> Overlap {
    let (current, next_bpm) = (or_zero(analysis.bpm), or_zero(next.bpm));
    if current <= 0.0 || next_bpm <= 0.0 {
        return Overlap { overlap: AUTO_FALLBACK_SECONDS, transition_beats: 0, incoming_rate: 1.0 };
    }
    let ratio = normalized_tempo_ratio(current, next_bpm);
    let transition_beats = match traits {
        None => {
            let distance = key_distance(&trusted_key(analysis), &trusted_key(next));
            let vocal_conflict = analysis.vocal_probability >= VOCAL_CONFLICT_PROBABILITY && next.vocal_probability >= VOCAL_CONFLICT_PROBABILITY;
            if !vocal_conflict && ((1.0 - ratio).abs() > 0.07 || distance.is_some_and(|d| d > 4)) {
                16
            } else {
                8
            }
        }
        Some(t) => {
            let base = if t.tempo_far {
                if variant == FilterTransitionVariant::Sweep {
                    12
                } else {
                    8
                }
            } else if t.key_clash || t.vocal_conflict {
                8
            } else {
                16
            };
            ((base as f64 * energy + 0.5).floor() as i32).clamp(MIN_FADE_BEATS, MAX_ADVANCED_BEATS)
        }
    };
    let beat = 60.0 / current;
    let minimum = if current >= 140.0 { AUTO_FAST_TRACK_MIN_SECONDS } else { AUTO_MIN_SECONDS };
    let maximum = if traits.is_some() && energy > 1.0 { CALM_MAX_SECONDS } else { AUTO_TRANSITION_MAX_SECONDS };
    let overlap = clamp(transition_beats as f64 * beat, minimum, maximum);
    Overlap {
        overlap: if traits.is_some() { whole_bars(overlap, beat, maximum) } else { overlap },
        transition_beats,
        incoming_rate: match traits {
            Some(t) => {
                if t.tempo_far {
                    1.0
                } else {
                    round_rate(1.0 / ratio)
                }
            }
            None if (MIN_INCOMING_RATE..=MAX_INCOMING_RATE).contains(&(1.0 / ratio)) => round_rate(1.0 / ratio),
            None => 1.0,
        },
    }
}

pub const ECHO_REPEATS: i32 = 5;
pub const FILTER_ECHO_AT: f64 = 0.5;
pub const MAX_ECHO_SECONDS: f64 = 1.0;

pub fn echo_tail_seconds(echo_seconds: f64) -> f64 {
    echo_seconds * ECHO_REPEATS as f64
}

fn standard_transition(length: f64, playback_time: f64, fade_seconds: f64, min_fade_seconds: f64, reason: &str) -> TransitionPlan {
    let fade = clamp(fade_seconds, min_fade_seconds, 12.0);
    let transition_start = (length - fade).max(0.0);
    let started = playback_time >= transition_start;
    TransitionPlan {
        should_start: started,
        marker_visible: true,
        transition_start,
        transition_end: length,
        fade_seconds: fade,
        transition_style: TransitionStyle::EqualPower,
        reason: if started { reason.into() } else { format!("before-{reason}-window") },
        ..Default::default()
    }
}

fn analysis_ready_for_track(analysis: &TrackAnalysis, track: Option<&TransitionTrackInfo>) -> bool {
    if analysis.status.trim().is_empty() {
        return true;
    }
    if analysis.status != super::analysis::STATUS_READY {
        return false;
    }
    let track_id = track.map(|t| t.id.trim()).unwrap_or("");
    analysis.track_id.trim().is_empty() || track_id.is_empty() || analysis.track_id == track_id
}

/// everything plan_transition takes; Default gives kotlin's defaults
#[derive(Clone, Debug)]
pub struct PlanRequest<'a> {
    pub analysis: &'a TrackAnalysis,
    pub next_analysis: &'a TrackAnalysis,
    pub current_track: Option<&'a TransitionTrackInfo>,
    pub next_track: Option<&'a TransitionTrackInfo>,
    pub current_time: f64,
    pub duration: f64,
    pub fade_seconds: f64,
    pub min_fade_seconds: f64,
    pub mode: CrossfadeMode,
    pub album_sequential: bool,
    pub advanced: bool,
    /// 8 or 16 to lay the overlap on that many bars, anything else to let the planner choose
    pub phrase_bars: i32,
    /// keep the transition inside the last 30 s and the next song's cue inside its first 30 s
    pub mix_window: bool,
}

impl<'a> PlanRequest<'a> {
    pub fn new(analysis: &'a TrackAnalysis, next_analysis: &'a TrackAnalysis) -> Self {
        Self {
            analysis,
            next_analysis,
            current_track: None,
            next_track: None,
            current_time: 0.0,
            duration: 0.0,
            fade_seconds: 6.0,
            min_fade_seconds: 1.0,
            mode: CrossfadeMode::Standard,
            album_sequential: false,
            advanced: false,
            phrase_bars: 0,
            mix_window: false,
        }
    }
}

/// how and when the current song hands over to the next
pub fn plan_transition(request: &PlanRequest) -> TransitionPlan {
    let plan = plan_transition_inner(request);
    if !request.mix_window {
        return plan;
    }
    clamp_to_mix_window(plan, or_zero(request.duration).max(track_duration_seconds(request.current_track)), or_zero(request.current_time).max(0.0))
}

fn clamp_to_mix_window(plan: TransitionPlan, length: f64, playback_time: f64) -> TransitionPlan {
    if plan.blocked || length <= 0.0 {
        return plan;
    }
    let mut result = plan;
    let earliest = (length - MIX_WINDOW_SECONDS).max(0.0);
    if result.transition_start < earliest {
        let end = result.transition_end.max(earliest);
        result = TransitionPlan { should_start: playback_time >= earliest, transition_start: earliest, transition_end: end, fade_seconds: (end - earliest).max(0.0), ..result };
    }
    if result.incoming_cue_time > MIX_WINDOW_SECONDS {
        result.incoming_cue_time = MIX_WINDOW_SECONDS;
    }
    result
}

fn plan_transition_inner(r: &PlanRequest) -> TransitionPlan {
    let (analysis, next) = (r.analysis, r.next_analysis);
    let length = or_zero(r.duration).max(track_duration_seconds(r.current_track));
    let playback_time = or_zero(r.current_time).max(0.0);
    if length <= 0.0 {
        return blocked("no-duration", 0.0, 0.0);
    }
    let standard_fade = clamp(r.fade_seconds, r.min_fade_seconds, 12.0);
    if r.mode != CrossfadeMode::Smart {
        return standard_transition(length, playback_time, standard_fade, r.min_fade_seconds, "standard");
    }
    if length < MIN_SMART_DURATION_SECONDS {
        return blocked("short-duration-guard", length, length);
    }
    let analysed_end = if or_zero(analysis.content_end_time) != 0.0 { analysis.content_end_time } else { length };
    let final_anchor = if analysed_end > 0.0 && analysed_end <= length { analysed_end } else { length };
    let ranked_mix_outs = rank_mix_out_candidates(analysis, final_anchor, length);
    let mix_out_anchor = ranked_mix_outs
        .first()
        .map(|c| MixOutAnchor { time: c.time, kind: c.kind.clone(), discarded_music_seconds: c.discarded_music_seconds })
        .unwrap_or(MixOutAnchor { time: final_anchor, kind: "content_end".into(), discarded_music_seconds: 0.0 });
    let has_interior_mix_out = mix_out_anchor.time < final_anchor - 1.0;
    if r.album_sequential && same_album(r.current_track, r.next_track) && !has_interior_mix_out {
        let transition_start = (length - 0.45).max(0.0);
        let started = playback_time >= transition_start;
        return TransitionPlan {
            should_start: started,
            marker_visible: true,
            transition_start,
            transition_end: length,
            fade_seconds: 0.12,
            transition_style: TransitionStyle::Gapless,
            reason: if started { "same-album-gapless" } else { "before-gapless-window" }.into(),
            ..Default::default()
        };
    }
    if is_spoken_or_live(r.current_track) || is_spoken_or_live(r.next_track) {
        return blocked("blocked-speech-or-live", 0.0, 0.0);
    }
    if !analysis_ready_for_track(analysis, r.current_track) || !analysis_ready_for_track(next, r.next_track) {
        return standard_transition(length, playback_time, standard_fade, r.min_fade_seconds, "smart-analysis-fallback");
    }
    let preferred = length.min(mix_out_anchor.time);
    // already past an early mix-out (a seek): mix at the end instead
    let mix_anchor = if playback_time >= preferred - 0.05 && preferred < final_anchor - 1.0 { final_anchor } else { preferred };
    let policy = assess_transition_tier(analysis, next);
    let reasons: Vec<String> = policy.reasons.iter().map(|s| s.to_string()).collect();
    if policy.tier == TransitionTier::PlainCrossfade {
        let transition_start = (mix_anchor - standard_fade).max(0.0);
        let started = playback_time >= transition_start;
        return TransitionPlan {
            should_start: started,
            marker_visible: true,
            transition_start,
            transition_end: mix_anchor,
            fade_seconds: mix_anchor - transition_start,
            transition_style: TransitionStyle::EqualPower,
            incoming_cue_time: incoming_start_point(next),
            policy_reasons: reasons,
            reason: if started { "smart-plain-crossfade" } else { "before-plain-crossfade-window" }.into(),
            ..Default::default()
        };
    }
    let next_length = or_zero(next.duration).max(track_duration_seconds(r.next_track));
    if is_unmixable_pair(analysis, next) {
        let transition_start = (final_anchor - standard_fade).max(0.0);
        let cue = incoming_start_point(next);
        let started = playback_time >= transition_start;
        let mut policy_reasons = reasons;
        policy_reasons.push("unmixable-pair".into());
        return TransitionPlan {
            should_start: started,
            marker_visible: true,
            transition_start,
            transition_end: final_anchor,
            fade_seconds: final_anchor - transition_start,
            transition_style: TransitionStyle::EqualPower,
            incoming_cue_time: cue,
            incoming_handoff_time: cue,
            vocal_overlap: planned_vocal_overlap(analysis, next, transition_start, final_anchor, cue, 1.0),
            policy_reasons,
            reason: if started { "smart-unmixable-crossfade" } else { "before-unmixable-crossfade" }.into(),
            ..Default::default()
        };
    }
    if r.phrase_bars == PHRASE_BARS_SHORT || r.phrase_bars == PHRASE_BARS_LONG {
        if let Some(plan) = phrase_bar_plan(analysis, next, length, next_length, r.phrase_bars, mix_anchor, r.advanced) {
            if playback_time < plan.transition_end {
                let started = playback_time >= plan.transition_start;
                let bars = r.phrase_bars;
                let reason = if started { format!("smart-phrase-{bars}-bar") } else { format!("before-phrase-{bars}-bar") };
                return cap_incoming_skip(TransitionPlan { should_start: started, policy_reasons: reasons, reason, ..plan }, next, next_length);
            }
        }
    }
    if let Some(plan) = phrase_switch(analysis, next, length, next_length, r.advanced).filter(|p| playback_time < p.transition_end) {
        let started = playback_time >= plan.transition_start;
        let reason = if started { "smart-phrase-switch" } else { "before-phrase-switch" }.into();
        return cap_incoming_skip(TransitionPlan { should_start: started, policy_reasons: reasons, reason, ..plan }, next, next_length);
    }
    let traits = r.advanced.then(|| PairTraits::new(analysis, next));
    let primary = mix_plan(analysis, next, mix_anchor, &mix_out_anchor.kind, next_length, traits.as_ref());
    // a mix that sings over itself: try the next best exits for one that doesn't
    let plan = if traits.is_some() && primary.vocal_overlap > VOCAL_REROUTE_OVERLAP && playback_time < primary.transition_start {
        ranked_mix_outs
            .iter()
            .filter(|c| (c.time - mix_anchor).abs() > 1.0 && c.time <= length)
            .take(MAX_REROUTE_CANDIDATES)
            .map(|c| mix_plan(analysis, next, c.time, &c.kind, next_length, traits.as_ref()))
            .filter(|p| playback_time < p.transition_start)
            .fold(None, |best: Option<TransitionPlan>, p| match best {
                Some(b) if b.vocal_overlap <= p.vocal_overlap => Some(b),
                _ => Some(p),
            })
            .filter(|p| p.vocal_overlap <= primary.vocal_overlap * VOCAL_REROUTE_GAIN)
            .unwrap_or(primary)
    } else {
        primary
    };
    let started = playback_time >= plan.transition_start;
    let reason = if started { plan.reason.clone() } else { format!("before-{}", plan.reason) };
    cap_incoming_skip(TransitionPlan { should_start: started, policy_reasons: reasons, reason, ..plan }, next, next_length)
}

fn mix_plan(analysis: &TrackAnalysis, next: &TrackAnalysis, mix_anchor: f64, mix_out_type: &str, next_length: f64, traits: Option<&PairTraits>) -> TransitionPlan {
    let (current, next_bpm) = (or_zero(analysis.bpm), or_zero(next.bpm));
    let grid_beat = if traits.is_some_and(|t| t.outgoing_grid) { 60.0 / current } else { 0.0 };
    let variant = if traits.is_some() { fallback_variant_for(analysis, next, mix_anchor, if current > 0.0 { 60.0 / current } else { 0.0 }) } else { FilterTransitionVariant::Sweep };
    let energy = match traits {
        Some(t) => energy_scale(analysis, next, t, mix_anchor, grid_beat),
        None => 1.0,
    };
    let Overlap { overlap, transition_beats, incoming_rate } = adaptive_overlap(analysis, next, traits, energy, variant);
    let handoff_bpm = if current > 0.0 { current } else { next_bpm };
    let same_beat_blend = (traits.is_none() || incoming_rate >= 1.0)
        && ((current > 0.0 && next_bpm > 0.0 && (1.0 - normalized_tempo_ratio(current, next_bpm)).abs() <= 0.05 && (or_zero(analysis.beat_confidence) >= 0.2 || or_zero(next.beat_confidence) >= 0.2))
            || traits.is_some_and(|t| t.phase_lockable));
    let arrangement_overlap = if same_beat_blend && mix_out_type == "content_end" { (ARRANGEMENT_OVERLAP_BEATS as f64 * 60.0 / current).min(MAX_DISCARDED_MUSIC_SECONDS) } else { 0.0 };
    let arrangement_end = (mix_anchor - arrangement_overlap).max(0.0);
    let mix_end = if grid_beat > 0.0 { on_downbeat_before(analysis, arrangement_end, 4.0 * grid_beat) } else { arrangement_end };
    let max_beats = if traits.is_some() { MAX_ADVANCED_BEATS as f64 } else { AUTO_TRANSITION_MAX_BEATS };
    let fallback_max = if variant == FilterTransitionVariant::Sweep { 8.0 } else { 7.0 };
    let max_seconds = match traits {
        Some(_) if !same_beat_blend => fallback_max,
        Some(_) if energy > 1.0 => CALM_MAX_SECONDS,
        _ => AUTO_TRANSITION_MAX_SECONDS,
    };
    let maximum_overlap = (if handoff_bpm > 0.0 { max_beats * 60.0 / handoff_bpm } else { max_seconds }).min(max_seconds).min(mix_end * 0.4).min(if next_length > 0.0 { next_length * 0.4 } else { max_seconds });
    let handoff_beats = if same_beat_blend { 8.0 } else { 4.0 };
    let beat_seconds = if handoff_bpm > 0.0 { 60.0 / handoff_bpm } else { 0.5 };
    let handoff_seconds = if handoff_bpm > 0.0 { clamp(handoff_beats * 60.0 / handoff_bpm, 2.0, if same_beat_blend { 6.0 } else { 5.0 }) } else { 4.0 };
    let pickup_seconds = next.audible_start_time.or(next.pickup_time).filter(|p| p.is_finite() && *p >= 0.0).unwrap_or(0.0);
    let drop = incoming_cue_point(next, latest_incoming_cue(next_length));
    let aligned_incoming_bpm = align_tempo_octave(current, next_bpm);
    let requested_handoff = if same_beat_blend && aligned_incoming_bpm > 0.0 { drop + ARRANGEMENT_OVERLAP_BEATS as f64 * 60.0 / aligned_incoming_bpm } else { drop };
    let max_handoff = next_length - MIN_INCOMING_CLEARANCE_SECONDS;
    let handoff = if max_handoff >= drop { requested_handoff.min(max_handoff) } else { drop };
    let (transition_start, cue) = if same_beat_blend && beat_seconds > 0.0 {
        // the next song's run-up to its drop is the overlap, so the drop lands as the old song leaves
        let intro_drop = handoff / incoming_rate.max(0.8);
        let clamped = clamp(intro_drop, 12.0f64.min(maximum_overlap), maximum_overlap);
        let total = if traits.is_some() { whole_bars(clamped, beat_seconds, maximum_overlap) } else { clamped };
        let start = aligned_transition_start(analysis, (mix_end - total).max(0.0), mix_end - 0.05, true, (mix_end - maximum_overlap).max(0.0));
        (start, (handoff - (mix_end - start) * incoming_rate).max(0.0))
    } else {
        let clamped = clamp(overlap, handoff_seconds.min(maximum_overlap), maximum_overlap);
        let actual = if traits.is_some() { whole_bars(clamped, beat_seconds, maximum_overlap) } else { clamped };
        let start = aligned_transition_start(analysis, (mix_end - actual).max(0.0), mix_end - 0.05, false, (mix_end - maximum_overlap).max(0.0));
        (start, incoming_start_point(next))
    };
    let aligned_overlap = mix_end - transition_start;
    let has_bass = !analysis.low_energy_curve.is_empty() || !next.low_energy_curve.is_empty();
    let measured = planned_vocal_overlap(analysis, next, transition_start, mix_end, cue, incoming_rate);
    let mask_missing = traits.is_some_and(|t| t.vocal_conflict) && (analysis.vocal_activity_mask.is_empty() || next.vocal_activity_mask.is_empty());
    let vocal_overlap = measured.max(if mask_missing { VOCAL_MASK_MISSING_PROTECTION } else { 0.0 });
    let vocal_safe_fallback = !same_beat_blend && vocal_overlap >= VOCAL_SAFE_FALLBACK_THRESHOLD;
    let resolved_variant = if vocal_safe_fallback { FilterTransitionVariant::Sweep } else { variant };
    TransitionPlan {
        marker_visible: true,
        transition_start,
        transition_end: mix_end,
        fade_seconds: aligned_overlap,
        handoff_start_seconds: 0.0,
        handoff_duration: aligned_overlap,
        incoming_cue_time: cue,
        incoming_handoff_time: handoff,
        incoming_playback_rate: incoming_rate_for(incoming_rate, traits.is_some()),
        outgoing_playback_rate: outgoing_rate_for(incoming_rate, traits.is_some()),
        pickup_seconds,
        transition_beats,
        bass_swap: same_beat_blend || has_bass,
        transition_style: if same_beat_blend { TransitionStyle::DjBlend } else { TransitionStyle::DjFilter },
        filter_sweep: if same_beat_blend { 0.0 } else { FILTER_SWEEP },
        filter_variant: if same_beat_blend { FilterTransitionVariant::Sweep } else { resolved_variant },
        vocal_overlap,
        beat_seconds: grid_beat,
        phase_lock: false,
        echo_seconds: 0.0,
        reason: "smart-duration".into(),
        ..Default::default()
    }
}
