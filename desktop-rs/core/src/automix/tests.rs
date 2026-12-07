// ports of Sonara's own commonTest SpokenOrLiveTest, PhraseBarAutomixTest and AdvancedAutomixPlannerTest, which test the
// orchard-derived planner (see LICENSE-NOTICE.md) and are themselves sonara's

use super::analysis::{EnergySample, MixCandidate, TrackAnalysis, STATUS_READY};
use super::planner::*;

fn close(a: f64, b: f64, tolerance: f64) -> bool {
    (a - b).abs() <= tolerance
}

// a synthetic, fully analysed track on a steady grid
fn track(id: &str, bpm: f64, key: &str, vocal: f64, bass: Option<f64>) -> TrackAnalysis {
    let duration = 200.0;
    let beat = 60.0 / bpm;
    let mut downbeats = Vec::new();
    let mut t = 0.5;
    while t < duration - 1.0 {
        downbeats.push(t);
        t += 4.0 * beat;
    }
    let energy: Vec<EnergySample> = (0..(duration * 2.0) as i32).map(|i| EnergySample { time: i as f64 / 2.0, energy: 1.0 }).collect();
    TrackAnalysis {
        status: STATUS_READY.into(),
        track_id: id.into(),
        duration,
        bpm,
        beat_interval: beat,
        beat_confidence: 0.9,
        phrase_boundaries: downbeats.iter().copied().step_by(8).collect(),
        mix_in_time: downbeats[4],
        downbeats,
        first_beat: 0.5,
        key: key.into(),
        key_confidence: 0.9,
        audible_start_time: Some(0.5),
        content_end_time: duration - 2.0,
        low_energy_curve: bass.map(|b| energy.iter().map(|e| EnergySample { time: e.time, energy: b }).collect()).unwrap_or_default(),
        energy_curve: energy,
        vocal_probability: vocal,
        ..Default::default()
    }
}

fn info(analysis: &TrackAnalysis) -> TransitionTrackInfo {
    TransitionTrackInfo { id: analysis.track_id.clone(), duration_ms: (analysis.duration * 1000.0) as i64, ..Default::default() }
}

fn plan_with(current: &TrackAnalysis, next: &TrackAnalysis, advanced: bool, phrase_bars: i32) -> TransitionPlan {
    let (a, b) = (info(current), info(next));
    plan_transition(&PlanRequest {
        current_track: Some(&a),
        next_track: Some(&b),
        current_time: 10.0,
        duration: current.duration,
        mode: CrossfadeMode::Smart,
        advanced,
        phrase_bars,
        ..PlanRequest::new(current, next)
    })
}

fn plan(current: &TrackAnalysis, next: &TrackAnalysis, advanced: bool) -> TransitionPlan {
    plan_with(current, next, advanced, 0)
}

// SpokenOrLiveTest

#[test]
fn ordinary_songs_with_live_in_the_title_still_mix() {
    assert!(!is_spoken_or_live_for_test("Live It Up (feat. Pitbull)", "Nicky Jam, Will Smith & Era Istrefi", ""));
    assert!(!is_spoken_or_live_for_test("Live Your Life", "T.I.", ""));
    assert!(!is_spoken_or_live_for_test("Live While We're Young", "One Direction", ""));
    assert!(!is_spoken_or_live_for_test("Live Forever", "Oasis", "Definitely Maybe"));
    assert!(!is_spoken_or_live_for_test("Lightning Crashes", "Live", "Throwing Copper"));
    assert!(!is_spoken_or_live_for_test("Performance", "Some Artist", ""));
}

#[test]
fn labelled_live_recordings_are_left_alone() {
    assert!(is_spoken_or_live_for_test("Bohemian Rhapsody (Live)", "Queen", ""));
    assert!(is_spoken_or_live_for_test("Creep [Live]", "Radiohead", ""));
    assert!(is_spoken_or_live_for_test("Yellow (Live at Glastonbury 2016)", "Coldplay", ""));
    assert!(is_spoken_or_live_for_test("Song (Acoustic Live)", "Artist", ""));
    assert!(is_spoken_or_live_for_test("Hello - Live", "Adele", ""));
    assert!(is_spoken_or_live_for_test("Hello – Live from the Royal Albert Hall", "Adele", ""));
    assert!(is_spoken_or_live_for_test("Song", "Artist", "Live at Wembley"));
    assert!(is_spoken_or_live_for_test("Song", "Artist", "Live: At The Hall"));
}

#[test]
fn spoken_word_is_left_alone() {
    assert!(is_spoken_or_live_for_test("Episode 12: Interview", "Some Podcast", ""));
    assert!(is_spoken_or_live_for_test("Chapter 1", "Narrator", "The Hobbit (Audiobook)"));
}

// PhraseBarAutomixTest

#[test]
fn eight_bars_is_exactly_eight_bars_on_the_grid() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let next = track("b", 120.0, "C major", 0.1, None);
    let plan = plan_with(&current, &next, true, PHRASE_BARS_SHORT);
    assert_eq!(plan.transition_style, TransitionStyle::DjBlend, "matched tempi should beat-match");
    assert_eq!(plan.transition_beats, 32);
    let bars = plan.fade_seconds / (4.0 * 0.5);
    assert!(close(bars, 8.0, 1e-6), "overlap of {bars} bars");
    assert!(close(plan.fade_seconds, plan.transition_end - plan.transition_start, 1e-6));
    assert!(current.downbeats.iter().any(|d| (d - plan.transition_start).abs() < 1e-6), "opens off a downbeat: {}", plan.transition_start);
    assert!(plan.transition_end <= current.duration + 1e-6);
}

#[test]
fn sixteen_bars_is_exactly_sixteen_bars_on_the_grid() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let next = track("b", 120.0, "C major", 0.1, None);
    let plan = plan_with(&current, &next, true, PHRASE_BARS_LONG);
    assert_eq!(plan.transition_beats, 64);
    let bars = plan.fade_seconds / (4.0 * 0.5);
    assert!(close(bars, 16.0, 1e-6), "overlap of {bars} bars");
    assert!(plan.fade_seconds > 16.0, "a 16-bar mix at 120 BPM runs past the adaptive ceiling");
}

#[test]
fn a_slower_incoming_song_is_still_sped_up_under_phrase_mode() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let next = track("b", 111.0, "C major", 0.1, None);
    let plan = plan_with(&current, &next, true, PHRASE_BARS_SHORT);
    assert_eq!(plan.transition_style, TransitionStyle::DjBlend);
    assert!(close(plan.incoming_playback_rate, 120.0 / 111.0, 1e-3));
    assert_eq!(plan.outgoing_playback_rate, 1.0);
}

#[test]
fn choosing_no_phrase_leaves_the_adaptive_plan_untouched() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let next = track("b", 110.0, "G major", 0.1, None);
    let (a, b) = (TransitionTrackInfo { id: "a".into(), duration_ms: 200_000, ..Default::default() }, TransitionTrackInfo { id: "b".into(), duration_ms: 200_000, ..Default::default() });
    let adaptive = plan_transition(&PlanRequest { current_track: Some(&a), next_track: Some(&b), current_time: 10.0, duration: 200.0, mode: CrossfadeMode::Smart, advanced: true, ..PlanRequest::new(&current, &next) });
    assert_eq!(adaptive, plan_with(&current, &next, true, 0));
}

// AdvancedAutomixPlannerTest

#[test]
fn advanced_safety_defaults_remain_disabled() {
    let plan = plan(&track("a", 120.0, "C major", 0.1, None), &track("b", 124.0, "C major", 0.1, None), true);
    assert!(!plan.phase_lock);
    assert_eq!(plan.echo_seconds, 0.0);
    assert_eq!(plan.outgoing_playback_rate, 1.0);
}

#[test]
fn off_leaves_every_plan_as_it_was() {
    let current = track("a", 120.0, "C major", 0.9, None);
    let next = track("b", 94.0, "F♯ major", 0.9, None);
    let (a, b) = (TransitionTrackInfo { id: "a".into(), duration_ms: 200_000, ..Default::default() }, TransitionTrackInfo { id: "b".into(), duration_ms: 200_000, ..Default::default() });
    let basic = plan_transition(&PlanRequest { current_track: Some(&a), next_track: Some(&b), current_time: 10.0, duration: 200.0, mode: CrossfadeMode::Smart, ..PlanRequest::new(&current, &next) });
    assert_eq!(basic, plan(&current, &next, false));
}

#[test]
fn an_unmixable_pair_is_crossfaded_at_the_end_into_the_intro() {
    let current = track("a", 120.0, "C major", 0.9, None);
    let next = track("b", 94.0, "F♯ major", 0.9, None);
    let plan = plan(&current, &next, true);
    assert_eq!(plan.transition_style, TransitionStyle::EqualPower);
    assert!(close(plan.transition_end, current.content_end_time, 1e-6));
    assert!(close(plan.incoming_cue_time, 0.5, 1e-6));
    assert_eq!(plan.incoming_playback_rate, 1.0);
    assert_eq!(plan.echo_seconds, 0.0);
    assert!(plan.policy_reasons.iter().any(|r| r == "unmixable-pair"));
    assert_eq!(plan_with(&current, &next, false, 0).transition_style, TransitionStyle::EqualPower);
}

#[test]
fn a_tempo_only_mismatch_is_still_filtered() {
    let plan = plan(&track("a", 120.0, "C major", 0.1, None), &track("b", 94.0, "C major", 0.1, None), true);
    assert_eq!(plan.transition_style, TransitionStyle::DjFilter);
    assert!(plan.fade_seconds <= 8.0, "fallback should stay compact: {}s", plan.fade_seconds);
}

#[test]
fn the_fallback_gesture_follows_the_low_end() {
    let kicks = plan(&track("a", 120.0, "C major", 0.1, Some(1.0)), &track("b", 94.0, "C major", 0.1, Some(1.0)), true);
    assert_eq!(kicks.filter_variant, FilterTransitionVariant::BassHandoff);
    let sparse = plan(&track("a", 120.0, "C major", 0.1, Some(1.0)), &track("b", 94.0, "C major", 0.1, None), true);
    assert_eq!(sparse.filter_variant, FilterTransitionVariant::Sweep);
}

#[test]
fn an_unmatched_pair_never_echoes_and_enters_at_its_intro() {
    let mut current = track("a", 120.0, "C major", 0.1, None);
    current.content_end_time = current.duration - 20.0;
    current.vocal_activity_mask = vec![0.0; current.energy_curve.len()];
    for index in 0..24 {
        let mut next = track(&format!("echo-{index}"), 94.0, "C major", 0.1, Some(1.0));
        next.vocal_activity_mask = vec![0.0; next.energy_curve.len()];
        let plan = plan(&current, &next, true);
        assert_eq!(plan.transition_style, TransitionStyle::DjFilter);
        assert_eq!(plan.echo_seconds, 0.0);
        assert_ne!(plan.filter_variant, FilterTransitionVariant::EchoRide);
        assert!(close(plan.incoming_cue_time, 0.5, 1e-6), "cued into the intro, not the drop");
    }
}

#[test]
fn two_vocal_tracks_override_the_gesture_with_a_vocal_safe_sweep() {
    let current = track("vocal-out", 120.0, "C major", 0.9, Some(1.0));
    let mut next = track("vocal-in", 130.0, "C major", 0.9, Some(1.0));
    next.beat_confidence = 0.4;
    let plan = plan(&current, &next, true);
    assert_eq!(plan.transition_style, TransitionStyle::DjFilter);
    assert_eq!(plan.filter_variant, FilterTransitionVariant::Sweep);
    assert!(plan.vocal_overlap >= 0.5, "missing masks must be treated conservatively");
    assert_eq!(plan.echo_seconds, 0.0);
}

#[test]
fn a_slower_incoming_song_is_sped_up_to_match() {
    let plan = plan(&track("a", 120.0, "C major", 0.1, None), &track("b", 111.0, "C major", 0.1, None), true);
    assert_eq!(plan.transition_style, TransitionStyle::DjBlend, "8% apart should beat-match");
    assert!(close(plan.incoming_playback_rate, 120.0 / 111.0, 1e-3));
    assert_eq!(plan.outgoing_playback_rate, 1.0);
}

#[test]
fn a_faster_incoming_song_does_not_retempo_the_outgoing_deck() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let plan = plan(&current, &track("b", 135.0, "C major", 0.1, None), true);
    assert_eq!(plan.transition_style, TransitionStyle::DjFilter);
    assert_eq!(plan.incoming_playback_rate, 1.0);
    assert_eq!(plan.outgoing_playback_rate, 1.0);
    let near = track("c", 130.0, "C major", 0.1, None);
    assert!(plan_with(&current, &near, false, 0).incoming_playback_rate < 1.0);
    assert_eq!(plan_with(&current, &near, true, 0).outgoing_playback_rate, 1.0);
}

#[test]
fn tempi_past_the_stretch_window_are_not_beatmatched() {
    let plan = plan(&track("a", 120.0, "C major", 0.1, None), &track("b", 136.0, "C major", 0.1, None), true);
    assert_ne!(plan.transition_style, TransitionStyle::DjBlend);
    assert_eq!(plan.incoming_playback_rate, 1.0);
    assert_eq!(plan.outgoing_playback_rate, 1.0);
}

#[test]
fn a_blend_never_echoes() {
    assert_eq!(plan(&track("a", 120.0, "C major", 0.9, None), &track("b", 120.0, "C major", 0.9, None), true).echo_seconds, 0.0);
}

#[test]
fn never_skips_more_than_a_quarter_of_the_incoming_song() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let mut next = track("b", 120.0, "C major", 0.1, None);
    let drop = next.downbeats[70];
    next.mix_in_candidates = vec![MixCandidate { time: drop, score: 1.0, kind: "main_drop".into() }];
    next.mix_in_time = drop;
    assert!(drop > 0.25 * next.duration);
    for advanced in [false, true] {
        let plan = plan(&current, &next, advanced);
        assert!(plan.incoming_cue_time <= 0.25 * next.duration + 1e-6, "advanced={advanced} cued at {}s", plan.incoming_cue_time);
    }
}

#[test]
fn an_advanced_overlap_is_whole_bars() {
    let plan = plan(&track("a", 120.0, "C major", 0.1, None), &track("b", 110.0, "G major", 0.1, None), true);
    assert!(plan.beat_seconds > 0.0);
    let bars = plan.fade_seconds / (4.0 * plan.beat_seconds);
    assert!(close(bars, bars.trunc(), 1e-6), "overlap of {bars} bars");
    assert!(!plan.phase_lock);
}

// a standard crossfade just fades the last few seconds
#[test]
fn standard_mode_fades_the_tail() {
    let current = track("a", 120.0, "C major", 0.1, None);
    let plan = plan_transition(&PlanRequest { duration: 200.0, current_time: 195.0, ..PlanRequest::new(&current, &current) });
    assert!(plan.should_start);
    assert_eq!(plan.transition_start, 194.0);
    assert_eq!(plan.fade_ms(), 6000);
}
