// the system media controls on windows (smtc, the volume flyout and lock screen) and macos (now playing in control
// centre), steered by the same snapshots and commands as linux's mpris

use std::ffi::c_void;
use std::sync::{mpsc, Arc};
use std::time::Duration;

use souvlaki::{MediaControlEvent, MediaControls, MediaMetadata, MediaPlayback, MediaPosition, PlatformConfig, SeekDirection};

use crate::media_types::{format_art_url, MprisCommand, MprisPlayback, MprisSnapshot, MprisTrack};

// how far the controls' own skip buttons move, when they don't say
const SEEK_STEP: f64 = 10.0;

pub struct MprisService {
    controls: Option<MediaControls>,
    commands: mpsc::Receiver<MprisCommand>,
    shown_track: Option<MprisTrack>,
}

impl MprisService {
    // windows needs the window's handle; when the controls can't start, sonara plays on without them
    pub fn start(wake: Arc<dyn Fn() + Send + Sync>, hwnd: Option<*mut c_void>) -> Self {
        let (tx, commands) = mpsc::channel();
        let controls = MediaControls::new(PlatformConfig { display_name: "Sonara", dbus_name: "sonara", hwnd }).ok().and_then(|mut c| {
            c.attach(move |event| {
                if let Some(cmd) = command_for(event) {
                    let _ = tx.send(cmd);
                    wake();
                }
            })
            .ok()
            .map(|_| c)
        });
        Self { controls, commands, shown_track: None }
    }

    pub fn poll_commands(&mut self) -> impl Iterator<Item = MprisCommand> + '_ {
        std::iter::from_fn(move || self.commands.try_recv().ok())
    }

    pub fn publish(&mut self, snapshot: MprisSnapshot) {
        let Some(controls) = self.controls.as_mut() else { return };
        if snapshot.track != self.shown_track {
            let track = snapshot.track.clone().unwrap_or_default();
            let artist = track.artists.join(", ");
            let cover = format_art_url(&track.art_url);
            let _ = controls.set_metadata(MediaMetadata {
                title: Some(track.title.as_str()).filter(|t| !t.is_empty()),
                artist: Some(artist.as_str()).filter(|a| !a.is_empty()),
                album: Some(track.album.as_str()).filter(|a| !a.is_empty()),
                cover_url: cover.as_deref(),
                duration: track.duration_secs.filter(|d| d.is_finite() && *d > 0.0).map(Duration::from_secs_f64),
            });
            self.shown_track = snapshot.track.clone();
        }
        let _ = controls.set_playback(playback_for(&snapshot));
    }
}

fn playback_for(snapshot: &MprisSnapshot) -> MediaPlayback {
    let at = snapshot.position_secs;
    let progress = Some(MediaPosition(Duration::from_secs_f64(if at.is_finite() { at.max(0.0) } else { 0.0 })));
    match snapshot.playback {
        MprisPlayback::Stopped => MediaPlayback::Stopped,
        MprisPlayback::Playing => MediaPlayback::Playing { progress },
        MprisPlayback::Paused => MediaPlayback::Paused { progress },
    }
}

fn command_for(event: MediaControlEvent) -> Option<MprisCommand> {
    let signed = |dir: SeekDirection, by: f64| if dir == SeekDirection::Forward { by } else { -by };
    Some(match event {
        MediaControlEvent::Play => MprisCommand::Play,
        MediaControlEvent::Pause => MprisCommand::Pause,
        MediaControlEvent::Toggle => MprisCommand::PlayPause,
        MediaControlEvent::Next => MprisCommand::Next,
        MediaControlEvent::Previous => MprisCommand::Previous,
        MediaControlEvent::Stop => MprisCommand::Stop,
        MediaControlEvent::Seek(dir) => MprisCommand::SeekOffset(signed(dir, SEEK_STEP)),
        MediaControlEvent::SeekBy(dir, by) => MprisCommand::SeekOffset(signed(dir, by.as_secs_f64())),
        MediaControlEvent::SetPosition(MediaPosition(at)) => MprisCommand::SeekTo(at.as_secs_f64()),
        MediaControlEvent::SetVolume(v) => MprisCommand::SetVolume(v),
        MediaControlEvent::SetShuffle(on) => MprisCommand::SetShuffle(on),
        MediaControlEvent::Raise => MprisCommand::Raise,
        MediaControlEvent::Quit => MprisCommand::Quit,
        _ => return None,
    })
}
