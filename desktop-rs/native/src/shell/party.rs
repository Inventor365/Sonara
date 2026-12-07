// listen together on the desktop: the party sheet, and keeping this computer's player on the party (a port of
// sonara's DesktopPartySync). the party is the truth; what's done here goes out as controls and comes back as the
// party's state like everyone else's, so nobody runs on a guess

use super::sheet::{panel, scrim, TILE};
use super::Shell;
use crate::gfx::{Color, Rect, Scene, TextSystem};
use crate::theme::{bold, font, TEXT, TEXT_SECONDARY, TEXT_TERTIARY};
use crate::ui::{col, div, icon, id, id_at, row, text, El, Ui};
use crate::widgets::{bounce, hover, text_field, TextFieldOpts};
use serde_json::json;
use sonara_core::party::{self, Connection, Identity, DriftCorrector, PartyHandle, PartyState, PartyTrack};
use sonara_core::youtube::models::{ArtistRef, SongItem};

const WIDTH: f32 = 440.0;
const PAD: f32 = 20.0;
const BUTTON_H: f32 = 46.0;
const WARN: Color = Color::hex(0xff8a80);

// how long after a gesture here the party is left to catch up before it's followed again
const INTENT_QUIET_MS: i64 = 4_500;
const PUBLISH_DEBOUNCE_MS: i64 = 120;
const RECONCILE_EVERY_MS: i64 = 700;
const SEEK_REPORT_FLOOR_MS: i64 = 1_000;
const HISTORY_SHARED: usize = 10;

#[derive(Default)]
pub(crate) struct PartyUi {
    open: bool,
    code: String,
    busy: bool,
    error: Option<String>,
    // a name to join as without an account, only for headless snapshots
    stand_in: Option<String>,
}

#[derive(Default)]
pub(crate) struct PartySync {
    handle: Option<PartyHandle>,
    // set while the party's state is being applied here, so it isn't taken for something done here
    applying: bool,
    loading_id: Option<String>,
    // the control this computer last landed on; a newer one is landed on exactly, at once
    aligned_seq: i64,
    corrector: DriftCorrector,
    quiet_until: i64,
    publish_at: Option<i64>,
    // the seqs the controls sent will bring the party to; once it's there, it describes what was done here
    await_seqs: Option<(i64, i64)>,
    last_reconcile: i64,
    seen_seqs: (i64, i64),
}

impl PartySync {
    pub fn in_party(&self) -> bool {
        self.handle.is_some()
    }

    pub fn snapshot(&self) -> Option<PartyState> {
        self.handle.as_ref().map(PartyHandle::snapshot)
    }
}

// for headless snapshots: the sheet as someone signed in, and optionally joining a party straight away
pub(super) fn open_as(shell: &mut Shell, name: &str, join: Option<&str>) {
    open(shell);
    shell.party_ui.stand_in = Some(name.to_string());
    if let Some(code) = join.and_then(party::clean_code) {
        if let Some(who) = shell.party_identity() {
            shell.party_ui.busy = true;
            let server = shell.party_server();
            shell.backend.enter_party(server, Some(code), who);
        }
    }
}

pub(super) fn open(shell: &mut Shell) {
    shell.sheet.close();
    shell.party_ui.open = true;
    shell.party_ui.error = None;
}

impl PartyUi {
    pub fn is_open(&self) -> bool {
        self.open
    }

    pub fn close(&mut self) {
        self.open = false;
    }

    pub fn busy(&self) -> bool {
        self.busy
    }
}

fn to_song(t: &PartyTrack) -> SongItem {
    SongItem {
        id: t.video_id.clone(),
        title: t.title.clone(),
        artists: t.artist.split(", ").filter(|a| !a.is_empty()).map(|a| ArtistRef { name: a.to_string(), id: None }).collect(),
        album: None,
        duration: t.duration_ms.filter(|d| *d > 0).map(|d| d / 1000),
        thumbnail: t.thumbnail_url.clone().unwrap_or_default(),
        explicit: false,
        music_video_type: None,
        source: None,
    }
}

fn to_track(s: &SongItem, duration_secs: Option<f64>) -> PartyTrack {
    PartyTrack {
        video_id: s.id.clone(),
        title: s.title.clone(),
        artist: s.artist_names(),
        thumbnail_url: Some(s.thumbnail.clone()).filter(|t| !t.is_empty()),
        duration_ms: duration_secs.filter(|d| *d > 0.0).map(|d| (d * 1000.0) as i64).or(s.duration.map(|d| d * 1000)),
        from_autoplay: false,
    }
}

impl Shell {
    pub(crate) fn in_party(&self) -> bool {
        self.party.in_party()
    }

    // one line on how this computer stands against the party, for headless checks
    pub(crate) fn party_report(&self) -> Option<String> {
        let handle = self.party.handle.as_ref()?;
        let state = handle.snapshot();
        Some(format!(
            "party {} live={} synced={} rtt={}ms lead={}ms | party: {} playing={} at {:?}ms | here: {} playing={} at {}ms",
            state.code,
            state.connection == Connection::Live,
            state.clock_synced,
            state.round_trip_ms,
            self.party.corrector.seek_lead_ms,
            state.playback.track.as_ref().map_or("-", |t| t.title.as_str()),
            state.playback.is_playing,
            handle.position_ms(),
            self.current.as_ref().map_or("-", |s| s.title.as_str()),
            self.playing(),
            (self.player.position() * 1000.0) as i64,
        ))
    }

    // who this computer joins as: the signed-in youtube account, or nobody, as on the phones
    fn party_identity(&mut self) -> Option<Identity> {
        if let (None, Some(name)) = (&self.integrations.youtube, &self.party_ui.stand_in) {
            return Some(Identity::new(&format!("snapshot:{name}"), &party::new_device_id(), name, None));
        }
        let account = self.integrations.youtube.clone()?;
        let device = match super::settings_prefs::pref_str(&self.settings, &["party", "deviceId"], "") {
            "" => {
                let fresh = party::new_device_id();
                super::settings_prefs::set_pref(&mut self.settings, &["party", "deviceId"], json!(fresh));
                self.backend.update_settings(self.settings.clone());
                fresh
            }
            known => known.to_string(),
        };
        let key = format!("youtube:{}", account.handle.clone().unwrap_or_else(|| account.name.clone()));
        let saved = super::settings_prefs::pref_str(&self.settings, &["profile", "name"], "").trim().to_string();
        let name = if saved.is_empty() { account.name.clone() } else { saved };
        Some(Identity::new(&key, &device, &name, account.photo.clone()))
    }

    fn party_server(&self) -> String {
        let custom = super::settings_prefs::pref_str(&self.settings, &["party", "server"], "");
        party::normalize_server(custom).unwrap_or_else(|| party::DEFAULT_SERVER.trim_end_matches('/').to_string())
    }

    pub(crate) fn party_entered(&mut self, result: Result<PartyHandle, String>) {
        self.party_ui.busy = false;
        match result {
            Ok(handle) => {
                let code = handle.snapshot().code;
                self.party = PartySync { handle: Some(handle), aligned_seq: -1, ..PartySync::default() };
                self.party_ui.error = None;
                self.party_ui.code.clear();
                // a party plays at its own pace, so a different speed here would drift away from it
                self.player.set_speed(1.0);
                self.notice(format!("You're in party {code}."));
            }
            Err(e) => self.party_ui.error = Some(e),
        }
    }

    fn leave_party(&mut self, note: Option<String>) {
        if let Some(handle) = std::mem::take(&mut self.party).handle {
            self.backend.leave_party(handle);
        }
        self.player.set_speed(super::settings_prefs::playback_speed(&self.settings));
        if let Some(note) = note {
            self.toast(note);
        }
    }

    // a song started here: news for the party unless it's the one the party is already on, as when a failed song is
    // tried again, which would otherwise send everyone back to its start
    pub(crate) fn party_song_started(&mut self, song_id: &str) {
        let on_it = self.party.handle.as_ref().is_some_and(|h| h.snapshot().playback.track.is_some_and(|t| t.video_id == song_id));
        if !on_it {
            self.party_intent();
        }
    }

    // something done here that the party should hear about: a song picked, play, pause, seek, next or previous
    pub(crate) fn party_intent(&mut self) {
        if self.party.applying {
            return;
        }
        let Some(handle) = &self.party.handle else { return };
        if handle.snapshot().controls_locked() {
            return;
        }
        let now = party::now_ms();
        self.party.quiet_until = now + INTENT_QUIET_MS;
        self.party.publish_at = Some(now + PUBLISH_DEBOUNCE_MS);
        self.party.await_seqs = None;
    }

    // tells the party what this computer is playing, the queue first so a track change never points into a running
    // order nobody has yet
    fn party_publish(&mut self) {
        let Some(handle) = &self.party.handle else { return };
        let state = handle.snapshot();
        let Some(song) = self.current.clone() else { return };
        if song.source.is_some() {
            return;
        }
        let duration = self.player.duration();
        let position = (self.player.position() * 1000.0).max(0.0) as i64;
        let playing = self.playing();
        let start = self.index.saturating_sub(HISTORY_SHARED);
        let end = (self.index + 1 + party::MAX_UPCOMING).min(self.queue.len());
        let shared: Vec<PartyTrack> = self.queue[start..end.max(start)]
            .iter()
            .filter(|s| s.source.is_none())
            .map(|s| to_track(s, (s.id == song.id).then_some(duration)))
            .collect();
        let share_at = shared.iter().position(|t| t.video_id == song.id);
        let (mut playback_sent, mut queue_sent) = (0, 0);
        let party_at = party::queue_index_of(&state.queue, &state.playback, &song.id);
        let same_upcoming = match (party_at, share_at) {
            (Some(p), Some(s)) => shared[s..].iter().map(|t| &t.video_id).eq(state.queue.items[p..].iter().map(|t| &t.video_id)),
            _ => false,
        };
        if let (Some(at), false) = (share_at, same_upcoming) {
            handle.control("setQueue", json!({"queue": shared, "queueIndex": at}));
            queue_sent += 1;
        }
        let track = to_track(&song, Some(duration));
        let party_pos = handle.position_ms().unwrap_or(position);
        if state.playback.track.as_ref().map(|t| t.video_id.as_str()) != Some(song.id.as_str()) {
            handle.control("setTrack", json!({"track": track, "positionMs": position, "isPlaying": playing}));
            playback_sent += 1;
        } else if playing && !state.playback.is_playing {
            handle.control("play", json!({"positionMs": position}));
            playback_sent += 1;
        } else if !playing && state.playback.is_playing {
            handle.control("pause", json!({"positionMs": position}));
            playback_sent += 1;
        } else if (position - party_pos).abs() > SEEK_REPORT_FLOOR_MS {
            handle.control("seek", json!({"positionMs": position}));
            playback_sent += 1;
        }
        if playback_sent + queue_sent == 0 {
            self.party.quiet_until = 0;
        } else {
            self.party.await_seqs = Some((state.playback.seq + playback_sent, state.queue.seq + queue_sent));
        }
    }

    // called every tick: notices the party ending, sends what was done here, and follows the party otherwise
    pub(crate) fn tick_party(&mut self) {
        let Some(handle) = &self.party.handle else { return };
        let state = handle.snapshot();
        if let Some(why) = state.ended.clone() {
            self.leave_party(Some(why));
            return;
        }
        let now = party::now_ms();
        if let Some((pb, q)) = self.party.await_seqs {
            if state.playback.seq >= pb && state.queue.seq >= q {
                self.party.await_seqs = None;
                self.party.quiet_until = 0;
            }
        }
        if let Some(at) = self.party.publish_at {
            // a song picked here plays once its stream is in, and until then its pause is no pause
            if now >= at && !self.buffering() {
                self.party.publish_at = None;
                self.party_publish();
            }
            return;
        }
        let seqs = (state.playback.seq, state.queue.seq);
        if seqs == self.party.seen_seqs && now - self.party.last_reconcile < RECONCILE_EVERY_MS {
            return;
        }
        self.party.seen_seqs = seqs;
        self.party.last_reconcile = now;
        if now < self.party.quiet_until {
            return;
        }
        self.party.applying = true;
        self.party_reconcile(&state, now);
        self.party.applying = false;
    }

    fn party_reconcile(&mut self, state: &PartyState, now: i64) {
        let Some((want, until_start)) = self.party.handle.as_ref().map(|h| (h.position_ms(), h.ms_until_start())) else { return };
        let target = &state.playback;
        let Some(track) = target.track.clone() else {
            // a new party is empty, and its host seeds it with what's already playing
            if state.is_host() && state.connection == Connection::Live && self.current.is_some() {
                self.party_publish();
            }
            return;
        };
        // a song that failed here waits for the popup's answer, rather than being retried under it
        if self.alert.is_some() {
            return;
        }
        // a file on this computer is its own business; the party has no copy of it
        if self.current.as_ref().is_some_and(|s| s.source.is_some()) {
            return;
        }
        // before the first round trip the playhead is a guess
        if target.is_playing && !state.clock_synced {
            return;
        }
        if self.current.as_ref().map(|s| s.id.as_str()) != Some(track.video_id.as_str()) {
            if self.party.loading_id.as_deref() != Some(track.video_id.as_str()) {
                self.party.loading_id = Some(track.video_id.clone());
                match party::queue_index_of(&state.queue, target, &track.video_id) {
                    Some(at) => self.play_list_local(state.queue.items.iter().map(to_song).collect(), at),
                    None => self.play_list_local(vec![to_song(&track)], 0),
                }
            }
            return;
        }
        if self.party.loading_id.take().is_some() {
            // a song just loaded starts the corrector over
            self.party.corrector.reset();
        }
        self.party_follow_queue(state, &track.video_id);

        let here = (self.player.position() * 1000.0) as i64;
        if !target.is_playing {
            if self.playing() {
                self.pause_playback();
            }
            if (here - target.position_ms).abs() > party::PAUSED_TOLERANCE_MS {
                self.seek_here(target.position_ms as f64 / 1000.0);
            }
            self.party.aligned_seq = target.seq;
            return;
        }
        let Some(want) = want else { return };
        // the stream is still coming in: it'll be landed on once it plays
        if self.buffering() {
            return;
        }
        if !self.playing() {
            // a play scheduled slightly ahead starts when it says
            if until_start > 0 {
                return;
            }
            // a stream that has to buffer again comes in late, so it's aimed ahead by this computer's learned lead
            let to = self.party.corrector.seek_target(want, now, false);
            self.seek_here(to as f64 / 1000.0);
            self.resume_or_retry();
            self.party.aligned_seq = target.seq;
            return;
        }
        let drift = here - want;
        if target.seq != self.party.aligned_seq {
            // a new control: land on it exactly, at once
            self.party.aligned_seq = target.seq;
            if drift.abs() > party::ALIGN_TOLERANCE_MS {
                let to = self.party.corrector.seek_target(want, now, drift.abs() < 3_000);
                self.seek_here(to as f64 / 1000.0);
            }
            return;
        }
        if let Some(to) = self.party.corrector.decide(drift, want, now, true) {
            crate::diag::log(&format!("party: correcting {drift}ms (lead {}ms)", self.party.corrector.seek_lead_ms));
            self.seek_here(to as f64 / 1000.0);
        }
    }

    // what plays after this song is the party's
    fn party_follow_queue(&mut self, state: &PartyState, current_id: &str) {
        let Some(at) = party::queue_index_of(&state.queue, &state.playback, current_id) else { return };
        let upcoming: Vec<SongItem> = state.queue.items[at + 1..].iter().take(party::MAX_UPCOMING).map(to_song).collect();
        let here: Vec<&str> = self.queue.get(self.index + 1..).unwrap_or(&[]).iter().map(|s| s.id.as_str()).collect();
        if here.len() == upcoming.len() && here.iter().zip(&upcoming).all(|(a, b)| *a == b.id) {
            return;
        }
        self.queue.truncate(self.index + 1);
        self.queue.extend(upcoming);
    }
}

// ── the sheet ───────────────────────────────────────────────────────────────────────────────────

pub(super) fn draw(shell: &mut Shell, ui: &mut Ui, scene: &mut Scene, text_system: &mut TextSystem, w: f32, h: f32) {
    let showing = shell.party_ui.open;
    let open = ui.flag(id("party-sheet"), showing, if showing { 0.32 } else { 0.22 });
    if open < 0.001 {
        return;
    }
    if ui.clicked(id("pt-scrim")) || ui.clicked(id("pt-close")) {
        shell.party_ui.open = false;
    }
    let close = id("pt-close");
    let close_lit = hover(ui, close);
    let head = row()
        .h(36.0)
        .align_center()
        .justify_between()
        .child(text("Listen together", bold(17.0, TEXT)))
        .child(row().id(close).size(32.0, 32.0).radius(16.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.08 * close_lit)).child(icon("close", 13.0, TEXT)));
    let (body, height) = match shell.party.snapshot() {
        Some(state) => party_body(shell, ui, state),
        None => lobby_body(shell, ui),
    };
    scrim(ui, scene, text_system, id("pt-scrim"), open, w, h);
    let height = height + 36.0 + PAD * 2.0 + 14.0;
    let rect = Rect::new(((w - WIDTH) * 0.5).max(16.0), ((h - height) * 0.5).max(16.0), WIDTH, height);
    ui.render(scene, text_system, panel(id("pt-panel"), open, 0.0, WIDTH, height, PAD).child(col().w_full().gap(14.0).child(head).child(body)), rect);
}

fn button<'a>(ui: &mut Ui, me: crate::ui::Id, label: impl Into<std::borrow::Cow<'a, str>>, solid: bool, enabled: bool) -> El<'a> {
    let lit = if enabled { hover(ui, me) } else { 0.0 };
    let press = bounce(ui, me, 1.0, 0.97);
    let (bg, fg) = match (solid, enabled) {
        (_, false) => (TILE, Color::WHITE.with_alpha(0.4)),
        (true, true) => (Color::WHITE.with_alpha(0.9 + 0.1 * lit), Color::BLACK),
        (false, true) => (Color::WHITE.with_alpha(0.08 + 0.06 * lit), TEXT),
    };
    row().id(me).h(BUTTON_H).grow(1.0).radius(BUTTON_H / 2.0).center().bg(bg).scale(press).child(text(label, bold(14.0, fg)))
}

fn note<'a>(words: impl Into<std::borrow::Cow<'a, str>>, color: Color) -> El<'a> {
    text(words, font(12.5, color).line_height(1.4).lines(4)).w_full()
}

fn lobby_body<'a>(shell: &mut Shell, ui: &mut Ui) -> (El<'a>, f32) {
    let signed_in = shell.integrations.youtube.is_some() || shell.party_ui.stand_in.is_some();
    let mut body = col().w_full().gap(12.0);
    let mut height = 0.0;
    body = body.child(note("Up to five devices play the same song at the same moment, Sonara on phones included. Start a party and share its code, or join one.", TEXT_SECONDARY));
    height += 40.0;
    if !signed_in {
        if ui.clicked(id("pt-signin")) {
            shell.party_ui.open = false;
            shell.open_settings(Some("integrations"), Some("youtube"));
        }
        body = body
            .child(note("A party is joined as your YouTube Music account, so the others see who you are. Sign in first.", WARN))
            .child(row().w_full().child(button(ui, id("pt-signin"), "Sign in to YouTube Music", true, true)));
        return (body, height + 22.0 + BUTTON_H + 24.0);
    }
    let busy = shell.party_ui.busy;
    let (field, _, submitted) = text_field(ui, id("pt-code"), &mut shell.party_ui.code, TextFieldOpts { placeholder: "Party code or invite link", max_len: 200, height: 44.0, radius: 16.0, ..TextFieldOpts::default() });
    let code = party::clean_code(&shell.party_ui.code);
    if !busy && (ui.clicked(id("pt-start")) || (code.is_some() && (submitted || ui.clicked(id("pt-join"))))) {
        let joining = if ui.clicked(id("pt-start")) { None } else { code.clone() };
        if let Some(who) = shell.party_identity() {
            shell.party_ui.busy = true;
            shell.party_ui.error = None;
            let server = shell.party_server();
            shell.backend.enter_party(server, joining, who);
        }
    }
    body = body.child(row().w_full().child(button(ui, id("pt-start"), if busy { "Connecting…" } else { "Start a party" }, true, !busy)));
    height += BUTTON_H + 12.0;
    body = body.child(text("or join one", bold(12.5, TEXT_TERTIARY)).margin(4.0, 0.0, 0.0, 4.0));
    height += 28.0;
    body = body.child(row().w_full().gap(8.0).align_center().child(div().grow(1.0).min_w(0.0).child(field)).child(div().w(96.0).child(button(ui, id("pt-join"), "Join", false, code.is_some() && !busy))));
    height += BUTTON_H + 12.0;
    if let Some(e) = shell.party_ui.error.clone() {
        body = body.child(note(e, WARN));
        height += 34.0;
    }
    (body, height)
}

fn party_body<'a>(shell: &mut Shell, ui: &mut Ui, state: PartyState) -> (El<'a>, f32) {
    if ui.clicked(id("pt-copy")) {
        let link = party::invite_url(&state.server, &state.code);
        let copied = crate::system::copy_text(link);
        if copied {
            shell.notice("Invite link copied.".into());
        } else {
            shell.toast(format!("Couldn't copy the link. The code is {}.", state.code));
        }
    }
    if ui.clicked(id("pt-leave")) {
        shell.leave_party(None);
        shell.notice("You left the party.".into());
        return (col(), 0.0);
    }
    if state.is_host() && ui.clicked(id("pt-lock")) {
        if let Some(h) = &shell.party.handle {
            h.control("setHostOnlyControl", json!({"enabled": !state.host_only_control}));
        }
    }
    let status = match state.connection {
        Connection::Live if state.clock_synced => format!("Live · {} ms to the server", state.round_trip_ms),
        Connection::Live => "Live · setting the clock…".into(),
        Connection::Connecting => "Reconnecting…".into(),
    };
    let copy = id("pt-copy");
    let copy_lit = hover(ui, copy);
    let mut body = col().w_full().gap(12.0);
    let mut height = 0.0;
    body = body.child(
        row()
            .w_full()
            .align_center()
            .justify_between()
            .child(col().gap(4.0).child(text(state.code.clone(), bold(30.0, TEXT).tracking(0.12))).child(text(status, font(12.5, TEXT_SECONDARY))))
            .child(row().id(copy).h(38.0).px(16.0).gap(8.0).radius(19.0).center().bg(Color::WHITE.with_alpha(0.09 + 0.08 * copy_lit)).child(icon("link", 13.0, TEXT)).child(text("Copy invite", bold(13.0, TEXT)))),
    );
    height += 62.0;
    let mut members = col().w_full().gap(8.0);
    for (i, m) in state.members.iter().enumerate() {
        let me = state.you.as_ref().is_some_and(|y| y.member_id == m.member_id);
        let initial = m.display_name.chars().next().unwrap_or('?').to_uppercase().to_string();
        let mut tags = String::new();
        if m.is_host {
            tags.push_str("Host");
        }
        if me {
            tags.push_str(if tags.is_empty() { "You" } else { " · You" });
        }
        if !m.connected {
            tags.push_str(if tags.is_empty() { "Away" } else { " · Away" });
        }
        members = members.child(
            row()
                .id(id_at("pt-member", i))
                .w_full()
                .gap(12.0)
                .align_center()
                .opacity(if m.connected { 1.0 } else { 0.5 })
                .child(row().size(34.0, 34.0).radius(17.0).center().bg(crate::theme::ACCENT.with_alpha(0.85)).child(text(initial, bold(14.0, TEXT))))
                .child(text(m.display_name.clone(), bold(14.0, TEXT).lines(1)).grow(1.0).min_w(0.0))
                .child(text(tags, font(12.5, TEXT_TERTIARY))),
        );
    }
    body = body.child(text(format!("In the party · {} of {}", state.members.len(), state.max_members), bold(12.5, TEXT_SECONDARY))).child(div().w_full().p(12.0).radius(14.0).bg(TILE).child(members));
    height += 26.0 + state.members.len() as f32 * 42.0 + 24.0;
    if state.is_host() {
        let lock = id("pt-lock");
        let lit = hover(ui, lock);
        body = body.child(
            row()
                .id(lock)
                .w_full()
                .h(44.0)
                .px(14.0)
                .radius(14.0)
                .align_center()
                .justify_between()
                .bg(Color::WHITE.with_alpha(0.05 + 0.04 * lit))
                .child(text("Only I can change the music", bold(13.5, TEXT)))
                .child(text(if state.host_only_control { "On" } else { "Off" }, bold(13.0, if state.host_only_control { TEXT } else { TEXT_TERTIARY }))),
        );
        height += 56.0;
    } else if state.controls_locked() {
        body = body.child(note("The host has kept the music to themselves. Pausing here only pauses this computer.", TEXT_TERTIARY));
        height += 34.0;
    }
    if let Some(e) = state.error.clone() {
        body = body.child(note(e, WARN));
        height += 34.0;
    }
    body = body.child(row().w_full().margin(4.0, 0.0, 0.0, 0.0).child(button(ui, id("pt-leave"), "Leave party", false, true)));
    height += BUTTON_H + 16.0;
    (body, height)
}
