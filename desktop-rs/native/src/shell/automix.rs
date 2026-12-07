// automix in the player: the playing and coming songs are measured once their downloads are whole, and the transition
// between them is planned from that and handed to the decoder, which mixes it when the moment comes

use super::settings_prefs::{automix_enabled, automix_phrase_bars};
use super::Shell;
use crate::automix::AnalysisState;
use sonara_core::automix::analysis::TrackAnalysis;
use sonara_core::automix::planner::{plan_transition, CrossfadeMode, PlanRequest, TransitionPlan, TransitionStyle, TransitionTrackInfo};
use sonara_core::youtube::models::SongItem;

// the blend's length when the analysis doesn't decide it, as on the kotlin desktop
const AUTOMIX_FALLBACK_SECONDS: f64 = 6.0;

// where on the seek bar the planned mix runs, as fractions of the song
#[derive(Clone, Copy, Debug, PartialEq)]
pub(crate) struct MixWindow {
    pub start: f32,
    pub end: f32,
}

fn track_info(song: &SongItem, duration: f64) -> TransitionTrackInfo {
    TransitionTrackInfo {
        id: song.id.clone(),
        duration_ms: (duration * 1000.0) as i64,
        title: song.title.clone(),
        artist: song.artist_names(),
        album: song.album.as_ref().map(|a| a.name.clone()).unwrap_or_default(),
        album_id: song.album.as_ref().map(|a| a.id.clone()).unwrap_or_default(),
    }
}

impl Shell {
    /// automix is picked and nothing rules it out: not in a party, where every member has to start the next song at the
    /// same moment, and not on repeat or with the sleep timer ending this song
    pub(crate) fn automix_active(&self) -> bool {
        automix_enabled(&self.settings) && !self.party.in_party() && !self.repeat && !self.sleep_timer.is_end_of_song() && self.steer.is_none()
    }

    /// asks for both songs to be measured, plans the transition and hands the plan to the decoder; every frame, hidden too
    pub(crate) fn tick_automix(&mut self) {
        if !self.automix_active() {
            self.player.set_plan(None);
            self.mix_window = None;
            return;
        }
        if let (Some(song), Some(buffer)) = (self.current.as_ref(), self.player.current_source()) {
            self.analyzer.request(&song.id, buffer);
        }
        let next = self.play.queued_id.clone().and_then(|id| self.queue.iter().find(|s| s.id == id).cloned());
        if let (Some(song), Some(buffer)) = (next.as_ref(), self.player.queued_source()) {
            self.analyzer.request(&song.id, buffer);
        }
        self.analyzer.tick();
        let plan = self.automix_plan(next.as_ref());
        self.mix_window = plan.as_ref().and_then(|p| self.window_for(p, next.as_ref()));
        // the moment and the shape are what matter; whether it has started yet only follows the clock
        self.player.set_plan(plan.map(|p| TransitionPlan { should_start: false, reason: String::new(), ..p }));
    }

    fn automix_plan(&self, next: Option<&SongItem>) -> Option<TransitionPlan> {
        let (current, next) = (self.current.as_ref()?, next?);
        let duration = self.player.duration();
        if duration <= 0.0 {
            return None;
        }
        let blank = |id: &str| TrackAnalysis { track_id: id.to_string(), ..Default::default() };
        let analysis = self.analyzer.get(&current.id).map(|a| (*a).clone()).unwrap_or_else(|| blank(&current.id));
        let next_analysis = self.analyzer.get(&next.id).map(|a| (*a).clone()).unwrap_or_else(|| blank(&next.id));
        let next_duration = self.player.queued_duration().filter(|d| *d > 0.0).or(next.duration.map(|d| d as f64)).unwrap_or(0.0);
        let (a, b) = (track_info(current, duration), track_info(next, next_duration));
        Some(plan_transition(&PlanRequest {
            current_track: Some(&a),
            next_track: Some(&b),
            current_time: self.player.position(),
            duration,
            fade_seconds: AUTOMIX_FALLBACK_SECONDS,
            mode: CrossfadeMode::Smart,
            advanced: true,
            phrase_bars: automix_phrase_bars(&self.settings),
            mix_window: true,
            ..PlanRequest::new(&analysis, &next_analysis)
        }))
    }

    // the seek bar marks the mix once both songs are measured, like the kotlin desktop
    fn window_for(&self, plan: &TransitionPlan, next: Option<&SongItem>) -> Option<MixWindow> {
        let duration = self.player.duration();
        let measured = |id: &str| self.analyzer.state(id) == AnalysisState::Ready;
        let both = self.current.as_ref().is_some_and(|s| measured(&s.id)) && next.is_some_and(|s| measured(&s.id));
        if plan.blocked || !plan.marker_visible || !both || duration <= 0.0 {
            return None;
        }
        Some(MixWindow { start: (plan.transition_start / duration).clamp(0.0, 1.0) as f32, end: (plan.transition_end / duration).clamp(0.0, 1.0) as f32 })
    }

    /// a line for the player about the coming transition, while automix is measuring or once it has a plan
    pub(crate) fn automix_status(&self) -> Option<String> {
        if !self.automix_active() {
            return None;
        }
        let ids = [self.current.as_ref().map(|s| s.id.clone()), self.play.queued_id.clone()];
        if ids.iter().flatten().any(|id| self.analyzer.state(id) == AnalysisState::Analysing) {
            return Some("Automix is listening to the songs".into());
        }
        let plan = self.player.plan()?;
        if plan.blocked {
            return None;
        }
        let style = match plan.transition_style {
            TransitionStyle::DjBlend => "Beatmatched blend",
            TransitionStyle::DjFilter => "Filter blend",
            TransitionStyle::Gapless => "Gapless",
            TransitionStyle::EqualPower => "Crossfade",
        };
        Some(format!("{style}, {:.0}s", plan.fade_seconds))
    }

    /// one line on what automix knows, for the headless run
    pub(crate) fn automix_report(&self) -> String {
        let name = |s: Option<&SongItem>| s.map_or("-".to_string(), |s| format!("{} ({:?})", s.title, self.analyzer.state(&s.id)));
        let next = self.play.queued_id.as_ref().and_then(|id| self.queue.iter().find(|s| &s.id == id));
        let plan = self.player.plan().map_or("no plan".to_string(), |p| {
            format!("{:?}/{:?} {:.1}-{:.1}s fade {:.1}s cue {:.1}s rate {:.3}{}", p.transition_style, p.filter_variant, p.transition_start, p.transition_end, p.fade_seconds, p.incoming_cue_time, p.incoming_playback_rate, if p.blocked { " blocked" } else { "" })
        });
        format!(
            "at {:.1}/{:.1}s now {} next {} | {plan} | window {:?} | {}",
            self.player.position(),
            self.player.duration(),
            name(self.current.as_ref()),
            name(next),
            self.mix_window.map(|w| (w.start, w.end)),
            self.automix_status().unwrap_or_default()
        )
    }
}
