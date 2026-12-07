// the library tab, the phone's and the tv's together, filter chips, a listening stats card, category cards with covers peeking out, pinned playlists and the chosen list, with covers picked per playlist

use super::artwork::{self, Art, CoverChoice, CoverStyle, Shape};
use super::shelves::Frame;
use super::{Covers, Opened};
use crate::backend::{Backend, CollectionId, PlaylistEdit, LOCAL_LIKED_ID};
use crate::gfx::Color;
use crate::theme::{bold, font, ACCENT, HOVER, SURFACE, TEXT, TEXT_SECONDARY, TEXT_TERTIARY};
use crate::ui::{col, div, icon, id, id_at, row, sub, text, Curve, El, Ui};
use crate::widgets::{bounce, hover};
use sonara_core::library::replay::{Period, ReplaySummary};
use sonara_core::library::{LibrarySnapshot, PlaylistSummary};
use sonara_core::youtube::models::{PlaylistItem, SongItem, YTItem};

// playlist tile measurements, slightly roomier than home shelves for a dedicated library grid
const TILE_W: f32 = 176.0;
const TILE_PAD: f32 = 8.0;
const ART_SIZE: f32 = TILE_W - TILE_PAD * 2.0;
const ART_RADIUS: f32 = 14.0;
const TILE_GAP: f32 = 14.0;

// cover picker popover measurements and dark panel colours, matching the song menu
const PANEL_BG: Color = Color::hex(0x232323);
const PANEL_TILE: Color = Color::hex(0x333333);
const PANEL_LIT: Color = Color::hex(0x414141);
const PICKER_PAD: f32 = 14.0;
const PREVIEW_GAP: f32 = 10.0;
const PREVIEW_SIZE: f32 = 134.0;
const PICKER_W: f32 = PICKER_PAD * 2.0 + PREVIEW_SIZE * 2.0 + PREVIEW_GAP;
const PICKER_ROW_H: f32 = 40.0;
const PICKER_EST_H: f32 = 456.0;

// turns a stored playlist cover value into a drawn style or a picked file path
pub fn parse_cover_choice(raw: Option<&str>) -> Option<CoverChoice> {
    let value = raw?.trim();
    if value.is_empty() {
        return None;
    }
    match CoverStyle::from_key(value) {
        Some(style) => Some(CoverChoice::Generated(style)),
        None => Some(CoverChoice::Picked(value.to_string())),
    }
}

// what clicking inside the library page asked the shell to do
#[derive(Clone, Debug)]
pub enum LibraryAction {
    None,
    Open(Opened),
    OpenPicker(String),
    ClosePicker,
    SetCover { playlist_id: String, cover: Option<String> },
    PickPicture { playlist_id: String },
    Filter(usize),
    // replay's this month, this year or all time
    ReplayPeriod(Period),
    Play(Vec<SongItem>, usize),
    // a right click on a song or a playlist, for its sheet
    Menu(YTItem),
    // the new playlist tile, which opens the playlist sheet
    NewPlaylist,
    ImportPlaylist,
    TogglePin(String),
    Delete(String),
    // collaborative playlists: open one, make one, join one from a link, or sign in to youtube music for them
    OpenCollab(String, String, Option<String>),
    NewCollab,
    JoinCollab,
    SignInForCollab,
}

/// what the library shows of collaborative playlists, handed over by the shell each frame
#[derive(Default)]
pub struct CollabShelf {
    pub playlists: Vec<sonara_core::collab::Summary>,
    pub signed_out: bool,
    // still waiting on the first list
    pub loading: bool,
    pub my_id: Option<String>,
}

// the chips along the top, the phone's library tabs
pub const FILTERS: [&str; 6] = ["All", "Playlists", "Liked", "History", "From devices", "Replay"];
const REPLAY: usize = 5;

#[derive(Default)]
pub struct LibraryPage {
    snapshot: Option<LibrarySnapshot>,
    // parsed once whenever a snapshot lands so every frame borrows from self with no allocation
    choices: Vec<Option<CoverChoice>>,
    device_choices: Vec<Option<CoverChoice>>,
    picker: Option<String>,
    filter: usize,
    // a delete waiting for its second press
    delete_armed: Option<String>,
    replay: Option<ReplaySummary>,
    replay_period: Option<Period>,
    pub collab: CollabShelf,
}

impl LibraryPage {
    pub fn new() -> Self {
        Self::default()
    }

    // replaces the shown library when a fresh snapshot arrives from the backend
    pub fn accept(&mut self, snapshot: LibrarySnapshot) {
        self.choices = snapshot.playlists.iter().map(|p| parse_cover_choice(p.cover.as_deref())).collect();
        self.device_choices = snapshot.device_playlists.iter().map(|p| parse_cover_choice(p.cover.as_deref())).collect();
        if let Some(open_id) = &self.picker {
            if !snapshot.playlists.iter().any(|p| &p.id == open_id) {
                self.picker = None;
            }
        }
        self.snapshot = Some(snapshot);
    }

    pub fn accept_replay(&mut self, summary: ReplaySummary) {
        if Some(summary.period) == self.replay_period {
            self.replay = Some(summary);
        }
    }

    /// the period replay shows, while it's the open view
    pub fn replay_shown(&self) -> Option<Period> {
        (self.filter == REPLAY).then(|| self.replay_period.unwrap_or(Period::ThisMonth))
    }

    pub fn snapshot(&self) -> Option<&LibrarySnapshot> {
        self.snapshot.as_ref()
    }

    pub fn picker_open(&self) -> bool {
        self.picker.is_some()
    }

    pub fn close_picker(&mut self) {
        self.picker = None;
    }

    // applies a library action, sending cover updates to the backend and handing back any playlist to open
    pub fn handle(&mut self, action: LibraryAction, backend: &Backend) -> Option<Opened> {
        match action {
            LibraryAction::None => None,
            LibraryAction::Open(opened) => {
                self.picker = None;
                Some(opened)
            }
            LibraryAction::OpenPicker(id) => {
                self.picker = if self.picker.as_deref() == Some(id.as_str()) { None } else { Some(id) };
                None
            }
            LibraryAction::ClosePicker => {
                self.picker = None;
                None
            }
            LibraryAction::SetCover { playlist_id, cover } => {
                self.picker = None;
                backend.set_playlist_cover(playlist_id, cover);
                None
            }
            LibraryAction::PickPicture { playlist_id } => {
                self.picker = None;
                backend.pick_playlist_cover(playlist_id);
                None
            }
            LibraryAction::Filter(i) => {
                self.filter = i.min(FILTERS.len() - 1);
                if self.filter == REPLAY {
                    let period = self.replay_period.unwrap_or(Period::ThisMonth);
                    self.replay_period = Some(period);
                    backend.replay(period);
                }
                None
            }
            LibraryAction::ReplayPeriod(period) => {
                if self.replay_period != Some(period) {
                    self.replay_period = Some(period);
                    self.replay = None;
                    backend.replay(period);
                }
                None
            }
            LibraryAction::TogglePin(id) => {
                self.picker = None;
                backend.playlist(PlaylistEdit::TogglePin(id));
                None
            }
            LibraryAction::Delete(id) => {
                if self.delete_armed.as_deref() == Some(id.as_str()) {
                    self.picker = None;
                    self.delete_armed = None;
                    backend.playlist(PlaylistEdit::Delete(id));
                } else {
                    self.delete_armed = Some(id);
                }
                None
            }
            // playing and the song menu are the shell's to do
            // the shell answers these itself
            LibraryAction::Play(..)
            | LibraryAction::Menu(_)
            | LibraryAction::NewPlaylist
            | LibraryAction::ImportPlaylist
            | LibraryAction::OpenCollab(..)
            | LibraryAction::NewCollab
            | LibraryAction::JoinCollab
            | LibraryAction::SignInForCollab => None,
        }
    }

    pub fn view<'a>(&'a mut self, ui: &mut Ui, covers: &mut Covers<'_>, frame: &Frame) -> (El<'a>, LibraryAction) {
        let mut action = LibraryAction::None;
        for i in 0..FILTERS.len() {
            if ui.clicked(id_at("lib-chip", i)) {
                action = LibraryAction::Filter(i);
            }
        }
        // the new playlist field is the one thing here that types, so it goes before the page borrows the rest
        if ui.clicked(id("lib-new")) {
            action = LibraryAction::NewPlaylist;
        }
        if ui.clicked(id("lib-import")) {
            action = LibraryAction::ImportPlaylist;
        }
        if ui.clicked(id("lib-stats")) {
            action = LibraryAction::Filter(REPLAY);
        }
        if ui.clicked(id("lib-collab-new")) {
            action = if self.collab.signed_out { LibraryAction::SignInForCollab } else { LibraryAction::NewCollab };
        }
        if ui.clicked(id("lib-collab-join")) {
            action = if self.collab.signed_out { LibraryAction::SignInForCollab } else { LibraryAction::JoinCollab };
        }
        for (i, p) in Period::ALL.into_iter().enumerate() {
            if ui.clicked(id_at("replay-period", i)) {
                action = LibraryAction::ReplayPeriod(p);
            }
        }
        let this: &'a Self = self;
        let mut page = col().scroll_y(id("library")).w_full().h_full().pad(96.0, frame.gutter, 120.0, frame.content_x);
        let subtitle = match &this.snapshot {
            None => "Loading your library…".to_string(),
            Some(snap) => library_summary(snap),
        };
        page = page
            .child(text("Library", bold(44.0, TEXT).tracking(-0.05)))
            .child(text(subtitle, font(14.0, TEXT_SECONDARY)).margin(4.0, 0.0, 0.0, 0.0))
            .child(chips(ui, this.filter).margin(20.0, 0.0, 0.0, 0.0));
        let Some(snap) = &this.snapshot else {
            return (div().w_full().h_full().child(page.child(skeleton_grid())), action);
        };
        let width = frame.width - frame.content_x - frame.gutter;
        match this.filter {
            0 => {
                let lit = hover(ui, id("lib-stats"));
                page = page.child(stats_card(covers, snap, width).id(id("lib-stats")).opacity(1.0 - 0.08 * lit).margin(22.0, 0.0, 0.0, 0.0));
                page = page.child(category_cards(ui, covers, snap, &mut action).margin(18.0, 0.0, 0.0, 0.0));
                let pinned: Vec<(usize, &PlaylistSummary)> = snap.playlists.iter().enumerate().filter(|(_, p)| p.is_pinned).collect();
                if !pinned.is_empty() {
                    let mut tiles = row().wrap().align_start().gap(TILE_GAP);
                    for (i, p) in pinned.into_iter().take(12) {
                        tiles = tiles.child(this.tile(ui, covers, p, i, &mut action));
                    }
                    page = page.child(heading("Pinned")).child(tiles);
                }
                if !snap.recent_songs.is_empty() {
                    page = page.child(heading("Played lately")).child(song_list(ui, covers, &snap.recent_songs, 8, "lib-recent", &mut action));
                }
            }
            1 => {
                let mut tiles = row().wrap().align_start().gap(TILE_GAP).margin(22.0, 0.0, 0.0, 0.0);
                tiles = tiles.child(liked_tile(ui, covers, snap, &mut action)).child(new_tile(ui)).child(import_tile(ui));
                for (i, p) in snap.playlists.iter().enumerate() {
                    tiles = tiles.child(this.tile(ui, covers, p, i, &mut action));
                }
                page = page.child(tiles).child(collab_section(ui, covers, &this.collab, &mut action));
            }
            2 => {
                if ui.clicked(id("lib-liked-play")) && !snap.liked_songs.is_empty() {
                    action = LibraryAction::Play(snap.liked_songs.clone(), 0);
                }
                let play = row().id(id("lib-liked-play")).self_start().gap(8.0).px(20.0).py(10.0).radius(999.0).bg(Color::WHITE).margin(22.0, 0.0, 12.0, 0.0).child(icon("play", 13.0, Color::BLACK)).child(text("Play all", bold(14.0, Color::BLACK)));
                page = page.child_if(!snap.liked_songs.is_empty(), || play).child(song_list(ui, covers, &snap.liked_songs, 500, "lib-liked-row", &mut action));
                if snap.liked_songs.is_empty() {
                    page = page.child(text("Songs you like show up here.", font(14.0, TEXT_TERTIARY)).margin(22.0, 0.0, 0.0, 4.0));
                }
            }
            3 => {
                page = page.child(song_list(ui, covers, &snap.recent_songs, 200, "lib-history", &mut action).margin(22.0, 0.0, 0.0, 0.0));
                if snap.recent_songs.is_empty() {
                    page = page.child(text("What you play shows up here.", font(14.0, TEXT_TERTIARY)).margin(22.0, 0.0, 0.0, 4.0));
                }
            }
            REPLAY => {
                let shown = this.replay.as_ref().filter(|r| Some(r.period) == this.replay_period);
                page = page.child(replay_view(ui, covers, shown, this.replay_period.unwrap_or(Period::ThisMonth), width, &mut action).margin(22.0, 0.0, 0.0, 0.0));
            }
            _ => {
                let mut remote = row().wrap().align_start().gap(TILE_GAP).margin(22.0, 0.0, 0.0, 0.0);
                for (i, playlist) in snap.device_playlists.iter().enumerate() {
                    let choice = this.device_choices.get(i).and_then(Option::as_ref);
                    remote = remote.child(device_tile(ui, covers, playlist, choice, i, &mut action));
                }
                page = page.child(remote);
                if snap.device_playlists.is_empty() {
                    page = page.child(text("Pair your phone in Settings, Device integration, and its playlists show up here.", font(14.0, TEXT_TERTIARY)).margin(22.0, 0.0, 0.0, 4.0));
                }
            }
        }

        let active = this.active_picker();
        let open = ui.flag(id("cover-picker-open"), active.is_some(), 0.2);
        let armed = this.delete_armed.as_deref();
        let overlay = active.map(|(index, playlist, choice)| cover_picker(ui, covers, frame, index, playlist, choice, open.max(0.01), armed == Some(playlist.id.as_str()), &mut action));
        (div().w_full().h_full().child(page).child_opt(overlay), action)
    }

    fn tile<'a>(&'a self, ui: &mut Ui, covers: &mut Covers<'_>, playlist: &'a PlaylistSummary, i: usize, action: &mut LibraryAction) -> El<'a> {
        let choice = self.choices.get(i).and_then(Option::as_ref);
        let open_here = self.picker.as_deref() == Some(playlist.id.as_str());
        playlist_tile(ui, covers, playlist, choice, i, open_here, action)
    }

    fn active_picker(&self) -> Option<(usize, &PlaylistSummary, Option<&CoverChoice>)> {
        let target = self.picker.as_deref()?;
        let snap = self.snapshot.as_ref()?;
        let index = snap.playlists.iter().position(|p| p.id == target)?;
        let choice = self.choices.get(index).and_then(Option::as_ref);
        Some((index, &snap.playlists[index], choice))
    }
}

fn chips<'a>(ui: &mut Ui, on: usize) -> El<'a> {
    let mut strip = row().gap(10.0).wrap();
    for (i, label) in FILTERS.iter().enumerate() {
        let me = id_at("lib-chip", i);
        let lit = hover(ui, me);
        let press = bounce(ui, me, 1.03, 0.95);
        let active = i == on;
        strip = strip.child(row().id(me).h(38.0).px(20.0).radius(19.0).center().bg(if active { Color::WHITE } else { Color::hex(0x2c2c2c).lerp(Color::hex(0x3a3a3a), lit) }).scale(press).child(text(*label, bold(14.0, if active { Color::BLACK } else { TEXT }))));
    }
    strip
}

fn heading<'a>(words: &'static str) -> El<'a> {
    text(words, bold(20.0, Color::WHITE.with_alpha(0.75)).tracking(-0.04)).margin(30.0, 0.0, 12.0, 0.0)
}

// this month at a glance like the tv's recap card, plays and time, the most played artists and the top songs' covers
fn stats_card<'a>(covers: &mut Covers<'_>, snap: &'a LibrarySnapshot, width: f32) -> El<'a> {
    let recap = &snap.recap;
    let hours = recap.minutes / 60;
    let time = if hours > 0 { format!("{hours}h {}m", recap.minutes % 60) } else { format!("{}m", recap.minutes) };
    let big = |value: String, label: &'static str| col().gap(2.0).child(text(value, bold(34.0, TEXT).tracking(-0.04))).child(text(label, font(13.0, TEXT_SECONDARY)));
    let artists = recap.top_artists.iter().take(3).map(|a| a.name.as_str()).collect::<Vec<_>>().join(" · ");
    let mut stack = row().gap(-18.0).align_center();
    for (k, entry) in recap.top_songs.iter().take(5).enumerate() {
        let art = covers.get(&entry.song.thumbnail, 72.0, 72.0);
        let tile = match art {
            Some(img) => crate::ui::image(img).size(72.0, 72.0).radius(14.0),
            None => div().size(72.0, 72.0).radius(14.0).bg(SURFACE),
        };
        stack = stack.child(tile.stroke(2.0, Color::hex(0x1b1b1d)).shadow(6.0, 16.0, Color::BLACK.with_alpha(0.5)).offset(0.0, if k % 2 == 0 { 0.0 } else { 6.0 }));
    }
    let wide = width > 720.0;
    let numbers = row().gap(36.0).child(big(recap.plays.to_string(), "plays")).child(big(time, "listened"));
    let words = col()
        .grow(1.0)
        .min_w(0.0)
        .gap(14.0)
        .child(text(format!("{} so far", recap.month_label), bold(13.0, TEXT).tracking(0.02)))
        .child(numbers)
        .child_if(!artists.is_empty(), || text(format!("Most played: {artists}"), font(13.5, TEXT_SECONDARY).lines(1)));
    let body = if wide { row().w_full().gap(24.0).align_center().child(words).child(stack) } else { row().w_full().child(words) };
    col().w_full().p(24.0).radius(30.0).bg_vertical(Color::hex(0x232326), Color::hex(0x18181a)).child(body)
}

// the tv's category cards, what it is, how many, and a couple of covers peeking from the corner
fn category_cards<'a>(ui: &mut Ui, covers: &mut Covers<'_>, snap: &'a LibrarySnapshot, action: &mut LibraryAction) -> El<'a> {
    let cards: [(&'static str, String, Vec<&'a str>, usize); 4] = [
        ("Liked songs", song_count(snap.liked_songs.len()), snap.liked_songs.iter().take(2).map(|s| s.thumbnail.as_str()).collect(), 2),
        ("Playlists", format!("{} made here", snap.playlists.len()), snap.playlists.iter().filter_map(|p| p.covers.first().map(String::as_str)).take(2).collect(), 1),
        ("Played lately", song_count(snap.recent_songs.len()), snap.recent_songs.iter().take(2).map(|s| s.thumbnail.as_str()).collect(), 3),
        ("From devices", format!("{} playlists", snap.device_playlists.len()), snap.device_playlists.iter().filter_map(|p| p.covers.first().map(String::as_str)).take(2).collect(), 4),
    ];
    let mut grid = row().w_full().gap(14.0).wrap();
    for (k, (title, count, peeks, filter)) in cards.into_iter().enumerate() {
        let me = id_at("lib-cat", k);
        if ui.clicked(me) {
            *action = LibraryAction::Filter(filter);
        }
        let lit = hover(ui, me);
        let press = bounce(ui, me, 1.02, 0.97);
        let mut corner = div().absolute(None, Some(-14.0), Some(-18.0), None).size(110.0, 90.0);
        for (j, url) in peeks.iter().enumerate() {
            let tile = match covers.get(url, 64.0, 64.0) {
                Some(img) => crate::ui::image(img).size(64.0, 64.0).radius(12.0),
                None => div().size(64.0, 64.0).radius(12.0).bg(SURFACE),
            };
            corner = corner.child(tile.absolute(Some(if j == 0 { 4.0 } else { 22.0 }), Some(if j == 0 { 30.0 } else { 0.0 }), None, None).shadow(6.0, 14.0, Color::BLACK.with_alpha(0.45)));
        }
        grid = grid.child(
            col()
                .id(me)
                .w(0.0)
                .grow(1.0)
                .min_w(200.0)
                .h(118.0)
                .p(18.0)
                .gap(4.0)
                .radius(26.0)
                .clip()
                .bg(Color::hex(0x242426).lerp(Color::hex(0x303033), lit))
                .scale(press)
                .child(text(title, bold(17.0, TEXT).tracking(-0.03)))
                .child(text(count, font(13.0, TEXT_SECONDARY)))
                .child(corner.scale(1.0 + 0.04 * lit)),
        );
    }
    grid
}

// a list of songs as rows, a click plays from that one and a right click opens its menu
fn song_list<'a>(ui: &mut Ui, covers: &mut Covers<'_>, songs: &'a [SongItem], max: usize, key: &'static str, action: &mut LibraryAction) -> El<'a> {
    let mut list = col().w_full().gap(2.0);
    for (i, song) in songs.iter().enumerate().take(max) {
        let me = id_at(key, i);
        if ui.clicked(me) {
            *action = LibraryAction::Play(songs.to_vec(), i);
        }
        if ui.context_clicked(me) {
            *action = LibraryAction::Menu(YTItem::Song(song.clone()));
        }
        let lit = hover(ui, me);
        let art = match covers.get(&song.thumbnail, 48.0, 48.0) {
            Some(img) => crate::ui::image(img).size(48.0, 48.0).radius(10.0),
            None => div().size(48.0, 48.0).radius(10.0).bg(SURFACE).no_shrink(),
        };
        list = list.child(
            row()
                .id(me)
                .w_full()
                .gap(14.0)
                .p(6.0)
                .radius(14.0)
                .align_center()
                .bg(Color::WHITE.with_alpha(0.05 * lit))
                .child(art)
                .child(col().grow(1.0).min_w(0.0).gap(3.0).child(text(song.title.as_str(), bold(14.5, TEXT).lines(1))).child(text(song.artist_names(), font(12.5, TEXT_SECONDARY).lines(1)))),
        );
    }
    list
}

// the first tile of the playlists grid, a name to type and a button to make it
// a dashed tile with a plus that opens the sheet for making a playlist, like the phone's
fn new_tile<'a>(ui: &mut Ui) -> El<'a> {
    action_tile(ui, id("lib-new"), "plus", "New playlist")
}

// youtube music's collaborative playlists: the ones you own and the ones you've joined, with tiles to make or join one
fn collab_section<'a>(ui: &mut Ui, covers: &mut Covers<'_>, shelf: &'a CollabShelf, action: &mut LibraryAction) -> El<'a> {
    let note = if shelf.signed_out {
        "Sign in to YouTube Music to make playlists friends can add songs to."
    } else if shelf.loading && shelf.playlists.is_empty() {
        "Looking for your collaborative playlists…"
    } else {
        "Playlists on YouTube Music that friends add songs to, here and on their phones."
    };
    let mut tiles = row().wrap().align_start().gap(TILE_GAP).margin(4.0, 0.0, 0.0, 0.0);
    tiles = tiles.child(action_tile(ui, id("lib-collab-new"), "group", "New collaborative")).child(action_tile(ui, id("lib-collab-join"), "link", "Join with a link"));
    for (i, p) in shelf.playlists.iter().enumerate() {
        tiles = tiles.child(collab_tile(ui, covers, p, i, action));
    }
    col().child(heading("Collaborative")).child(text(note, font(13.0, TEXT_SECONDARY)).margin(-6.0, 0.0, 14.0, 0.0)).child(tiles)
}

fn collab_tile<'a>(ui: &mut Ui, covers: &mut Covers<'_>, p: &'a sonara_core::collab::Summary, index: usize, action: &mut LibraryAction) -> El<'a> {
    let me = id_at("lib-collab", index);
    let h = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    if ui.clicked(me) {
        *action = LibraryAction::OpenCollab(p.id.clone(), p.title.clone(), p.artwork.clone());
    }
    let cover = p.artwork.as_deref().and_then(|u| covers.get(u, ART_SIZE, ART_SIZE));
    let mut faces = row().gap(-7.0).absolute(None, None, Some(8.0), Some(8.0));
    for url in p.member_avatars.iter().take(3) {
        let face = covers.get(url, 24.0, 24.0);
        faces = faces.child(div().size(24.0, 24.0).radius(12.0).bg(SURFACE).stroke(1.5, Color::BLACK.with_alpha(0.5)).clip().child_opt(face.map(|f| crate::ui::image(f).size(24.0, 24.0))));
    }
    let art = div()
        .size(ART_SIZE, ART_SIZE)
        .no_shrink()
        .radius(ART_RADIUS)
        .bg(SURFACE)
        .clip()
        .shadow(8.0 + 4.0 * h, 22.0 + 6.0 * h, Color::BLACK.with_alpha(0.38 + 0.14 * h))
        .scale(1.0 + 0.025 * h)
        .child_opt(cover.map(|c| crate::ui::image(c).size(ART_SIZE, ART_SIZE)))
        .child_if(cover.is_none(), || div().absolute(Some(0.0), Some(0.0), Some(0.0), Some(0.0)).center().child(icon("group", 34.0, Color::WHITE.with_alpha(0.4))))
        .child(faces);
    let who = if p.is_owner() { "Yours".to_string() } else { format!("By {}", p.owner_name) };
    let line = if p.sharing { format!("{who} · {}", song_count(p.track_count)) } else { format!("{who} · not shared") };
    col()
        .id(me)
        .w(TILE_W)
        .no_shrink()
        .p(TILE_PAD)
        .radius(16.0)
        .bg(Color::WHITE.with_alpha(0.06 * h))
        .scale(press)
        .child(art)
        .child(col().margin(10.0, 0.0, 0.0, 0.0).min_w(0.0).child(text(p.title.as_str(), bold(13.5, TEXT).lines(1))).child(text(line, font(12.0, TEXT_SECONDARY).lines(1)).margin(2.0, 0.0, 0.0, 0.0)))
}

// a playlist from spotify, apple music or a pasted song list
fn import_tile<'a>(ui: &mut Ui) -> El<'a> {
    action_tile(ui, id("lib-import"), "link", "Import playlist")
}

fn action_tile<'a>(ui: &mut Ui, me: crate::ui::Id, glyph: &'static str, label: &'static str) -> El<'a> {
    let lit = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    col()
        .id(me)
        .w(TILE_W)
        .no_shrink()
        .p(TILE_PAD)
        .gap(10.0)
        .radius(16.0)
        .bg(Color::WHITE.with_alpha(0.06 * lit))
        .scale(press)
        .child(
            col()
                .size(ART_SIZE, ART_SIZE)
                .radius(ART_RADIUS)
                .center()
                .stroke(1.5, Color::WHITE.with_alpha(0.16 + 0.1 * lit))
                .child(row().size(48.0, 48.0).radius(24.0).center().bg(Color::WHITE.with_alpha(0.1 + 0.06 * lit)).child(icon(glyph, 18.0, TEXT))),
        )
        .child(text(label, bold(13.5, TEXT).lines(1)))
}

fn liked_tile<'a>(ui: &mut Ui, covers: &mut Covers<'_>, snap: &'a LibrarySnapshot, action: &mut LibraryAction) -> El<'a> {
    let me = id("lib-liked");
    let h = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    if ui.context_clicked(me) {
        *action = LibraryAction::Menu(playlist_item(LOCAL_LIKED_ID, "Liked songs"));
    }
    if ui.clicked(me) {
        let cover = snap.liked_songs.first().map(|s| s.thumbnail.clone()).filter(|u| !u.is_empty());
        *action = LibraryAction::Open(Opened {
            id: CollectionId::Playlist(LOCAL_LIKED_ID.to_string()),
            title: "Liked songs".into(),
            cover,
        });
    }
    let art = artwork::artwork(covers, artwork::liked_art(&snap.liked_songs), Shape::Rounded(ART_RADIUS), ART_SIZE, ART_SIZE)
        .shadow(8.0 + 4.0 * h, 22.0 + 6.0 * h, Color::BLACK.with_alpha(0.38 + 0.14 * h))
        .scale(1.0 + 0.025 * h);
    col()
        .id(me)
        .w(TILE_W)
        .no_shrink()
        .p(TILE_PAD)
        .radius(16.0)
        .bg(Color::WHITE.with_alpha(0.06 * h))
        .scale(press)
        .child(art)
        .child(
            col()
                .margin(10.0, 0.0, 0.0, 0.0)
                .min_w(0.0)
                .child(text("Liked songs", bold(13.5, TEXT).lines(1)))
                .child(text(song_count(snap.liked_songs.len()), font(12.0, TEXT_SECONDARY).lines(1)).margin(2.0, 0.0, 0.0, 0.0)),
        )
}

// a playlist of yours as an item, which is all its sheet needs to know
fn playlist_item(id: &str, name: &str) -> YTItem {
    YTItem::Playlist(PlaylistItem { id: id.to_string(), title: name.to_string(), author: None, song_count_text: None, thumbnail: None })
}

#[allow(clippy::too_many_arguments)]
fn playlist_tile<'a>(
    ui: &mut Ui,
    covers: &mut Covers<'_>,
    playlist: &'a PlaylistSummary,
    choice: Option<&'a CoverChoice>,
    index: usize,
    picker_here: bool,
    action: &mut LibraryAction,
) -> El<'a> {
    let me = id_at("lib-playlist", index);
    let more = id_at("lib-more", index);
    // pointer_in keeps the tile lit while the cursor moves onto its corner menu button
    let over = ui.pointer_in(me) || picker_here;
    let h = ui.anim(sub(me, 2), if over { 1.0 } else { 0.0 }, HOVER, Curve::Ease);
    let press = bounce(ui, me, 1.0, 0.97);
    let more_h = hover(ui, more);
    let more_press = bounce(ui, more, 1.06, 0.9);

    if ui.context_clicked(me) {
        *action = LibraryAction::Menu(playlist_item(&playlist.id, &playlist.name));
    }
    if ui.clicked(more) {
        *action = LibraryAction::OpenPicker(playlist.id.clone());
    } else if ui.clicked(me) {
        let cover = match choice {
            Some(CoverChoice::Picked(path)) => Some(path.clone()),
            _ => playlist.covers.first().cloned(),
        };
        *action = LibraryAction::Open(Opened {
            id: CollectionId::Playlist(playlist.id.clone()),
            title: playlist.name.clone(),
            cover,
        });
    }

    let more_btn = row()
        .id(more)
        .absolute(Some(8.0), Some(8.0), None, None)
        .size(30.0, 30.0)
        .radius(15.0)
        .center()
        .bg(Color::BLACK.with_alpha(0.56 + 0.24 * more_h))
        .stroke(0.75, Color::WHITE.with_alpha(0.14))
        .opacity(if picker_here { 1.0 } else { h })
        .scale(more_press)
        .child(icon("more", 15.0, TEXT));

    let art = div()
        .size(ART_SIZE, ART_SIZE)
        .no_shrink()
        .child(
            artwork::artwork(covers, artwork::summary_art(playlist, choice), Shape::Rounded(ART_RADIUS), ART_SIZE, ART_SIZE)
                .shadow(8.0 + 4.0 * h, 22.0 + 6.0 * h, Color::BLACK.with_alpha(0.38 + 0.14 * h))
                .scale(1.0 + 0.025 * h),
        )
        .child(more_btn);

    let sub_row = row()
        .gap(5.0)
        .margin(2.0, 0.0, 0.0, 0.0)
        .child_if(playlist.is_pinned, || icon("pin", 11.0, TEXT_SECONDARY))
        .child(text(song_count(playlist.song_ids.len()), font(12.0, TEXT_SECONDARY).lines(1)));

    col()
        .id(me)
        .w(TILE_W)
        .no_shrink()
        .p(TILE_PAD)
        .radius(16.0)
        .bg(Color::WHITE.with_alpha(0.06 * h))
        .scale(press)
        .child(art)
        .child(col().margin(10.0, 0.0, 0.0, 0.0).min_w(0.0).child(text(playlist.name.as_str(), bold(13.5, TEXT).lines(1))).child(sub_row))
}

fn device_tile<'a>(ui: &mut Ui, covers: &mut Covers<'_>, playlist: &'a PlaylistSummary, choice: Option<&'a CoverChoice>, index: usize, action: &mut LibraryAction) -> El<'a> {
    let me = id_at("lib-device-playlist", index);
    if ui.context_clicked(me) {
        *action = LibraryAction::Menu(playlist_item(&playlist.id, &playlist.name));
    }
    let h = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    if ui.clicked(me) {
        let cover = match choice {
            Some(CoverChoice::Picked(path)) => Some(path.clone()),
            _ => playlist.covers.first().cloned(),
        };
        *action = LibraryAction::Open(Opened {
            id: CollectionId::Playlist(playlist.id.clone()),
            title: playlist.name.clone(),
            cover,
        });
    }
    let art = artwork::artwork(covers, artwork::summary_art(playlist, choice), Shape::Rounded(ART_RADIUS), ART_SIZE, ART_SIZE)
        .shadow(8.0 + 4.0 * h, 22.0 + 6.0 * h, Color::BLACK.with_alpha(0.38 + 0.14 * h))
        .scale(1.0 + 0.025 * h);
    let detail = match playlist.device_name.as_deref() {
        Some(device) => format!("{device} · {}", song_count(playlist.song_ids.len())),
        None => song_count(playlist.song_ids.len()),
    };
    col()
        .id(me)
        .w(TILE_W)
        .no_shrink()
        .p(TILE_PAD)
        .radius(16.0)
        .bg(Color::WHITE.with_alpha(0.06 * h))
        .scale(press)
        .child(art)
        .child(
            col()
                .margin(10.0, 0.0, 0.0, 0.0)
                .min_w(0.0)
                .child(text(playlist.name.as_str(), bold(13.5, TEXT).lines(1)))
                .child(text(detail, font(12.0, TEXT_SECONDARY).lines(1)).margin(2.0, 0.0, 0.0, 0.0)),
        )
}

#[allow(clippy::too_many_arguments)]
#[allow(clippy::too_many_arguments)]
fn cover_picker<'a>(
    ui: &mut Ui,
    covers: &mut Covers<'_>,
    frame: &Frame,
    index: usize,
    playlist: &'a PlaylistSummary,
    choice: Option<&'a CoverChoice>,
    open: f32,
    delete_armed: bool,
    action: &mut LibraryAction,
) -> El<'a> {
    let pin = id("cover-picker-pin");
    let delete = id("cover-picker-delete");
    if ui.clicked(pin) {
        *action = LibraryAction::TogglePin(playlist.id.clone());
    }
    if ui.clicked(delete) {
        *action = LibraryAction::Delete(playlist.id.clone());
    }
    let scrim = id("cover-picker-scrim");
    let close = id("cover-picker-close");
    let pick_picture = id("cover-picker-file");
    let clear_cover = id("cover-picker-clear");

    if ui.clicked(scrim) || ui.clicked(close) {
        *action = LibraryAction::ClosePicker;
    }
    if ui.clicked(pick_picture) {
        *action = LibraryAction::PickPicture { playlist_id: playlist.id.clone() };
    }
    if ui.clicked(clear_cover) {
        *action = LibraryAction::SetCover { playlist_id: playlist.id.clone(), cover: None };
    }

    let anchor = ui.rect(id_at("lib-more", index)).or_else(|| ui.rect(id_at("lib-playlist", index)));
    let bounds = ui.rect(id("library"));
    let view_w = bounds.map_or(frame.width, |r| r.w);
    let view_h = bounds.map_or(720.0, |r| r.h);
    let (left, top) = match anchor {
        Some(r) => {
            let x = (r.right() - PICKER_W).clamp(16.0, (view_w - PICKER_W - 16.0).max(16.0));
            let y = (r.bottom() + 8.0).clamp(84.0, (view_h - PICKER_EST_H - 20.0).max(84.0));
            (x, y)
        }
        None => (((view_w - PICKER_W) * 0.5).max(16.0), 120.0),
    };

    let close_h = hover(ui, close);
    let head = row()
        .justify_between()
        .gap(8.0)
        .child(
            col()
                .grow(1.0)
                .min_w(0.0)
                .child(text("Playlist cover", bold(15.0, TEXT).lines(1)))
                .child(text(playlist.name.as_str(), font(12.0, TEXT_SECONDARY).lines(1)).margin(1.0, 0.0, 0.0, 0.0)),
        )
        .child(
            row()
                .id(close)
                .size(28.0, 28.0)
                .radius(14.0)
                .center()
                .bg(Color::WHITE.with_alpha(0.08 + 0.1 * close_h))
                .child(icon("close", 12.0, Color::WHITE.with_alpha(0.85))),
        );

    let top_art = playlist.covers.first().map(String::as_str);
    let mut grid = row().wrap().gap(PREVIEW_GAP);
    for (s_idx, style) in CoverStyle::ALL.into_iter().enumerate() {
        let preview_id = id_at("cover-style", s_idx);
        let selected = matches!(choice, Some(CoverChoice::Generated(s)) if *s == style);
        let press = bounce(ui, preview_id, 1.02, 0.96);
        if ui.clicked(preview_id) {
            *action = LibraryAction::SetCover {
                playlist_id: playlist.id.clone(),
                cover: Some(style.key().to_string()),
            };
        }
        let art = Art::Generated { style, title: &playlist.name, seed: &playlist.id, artwork: top_art };
        let preview = artwork::artwork(covers, art, Shape::Rounded(12.0), PREVIEW_SIZE, PREVIEW_SIZE)
            .stroke(if selected { 2.0 } else { 0.75 }, if selected { ACCENT } else { Color::WHITE.with_alpha(0.08) });
        grid = grid.child(
            col()
                .id(preview_id)
                .w(PREVIEW_SIZE)
                .gap(5.0)
                .scale(press)
                .child(preview)
                .child(text(style_label(style), font(11.5, if selected { TEXT } else { TEXT_SECONDARY }).lines(1))),
        );
    }

    let using_picked = matches!(choice, Some(CoverChoice::Picked(_)));
    let using_songs = choice.is_none();
    let actions = col()
        .radius(14.0)
        .bg(PANEL_TILE)
        .clip()
        .child(picker_row(ui, pick_picture, "album", "Choose a picture…", using_picked))
        .child(div().h(1.0).w_full().bg(Color::WHITE.with_alpha(0.06)))
        .child(picker_row(ui, clear_cover, "music", "Use the songs' covers", using_songs))
        .child(div().h(1.0).w_full().bg(Color::WHITE.with_alpha(0.06)))
        .child(picker_row(ui, pin, "pin", if playlist.is_pinned { "Unpin" } else { "Pin to the top" }, false))
        .child(div().h(1.0).w_full().bg(Color::WHITE.with_alpha(0.06)))
        .child(picker_row(ui, delete, "close", if delete_armed { "Press again to delete" } else { "Delete playlist" }, delete_armed));

    let panel = col()
        .absolute(Some(top), None, None, Some(left))
        .w(PICKER_W)
        .p(PICKER_PAD)
        .gap(12.0)
        .radius(22.0)
        .bg(PANEL_BG)
        .stroke(0.75, Color::WHITE.with_alpha(0.08))
        .shadow(16.0, 40.0, Color::BLACK.with_alpha(0.5))
        .opacity(open)
        .scale(0.95 + 0.05 * open)
        .child(head)
        .child(grid)
        .child(actions);

    div()
        .absolute(Some(0.0), Some(0.0), Some(0.0), Some(0.0))
        .child(div().id(scrim).absolute(Some(0.0), Some(0.0), Some(0.0), Some(0.0)).bg(Color::BLACK.with_alpha(0.32 * open)))
        .child(panel)
}

fn picker_row<'a>(ui: &mut Ui, me: crate::ui::Id, glyph: &'static str, label: &'static str, active: bool) -> El<'a> {
    let lit = hover(ui, me);
    row()
        .id(me)
        .h(PICKER_ROW_H)
        .px(12.0)
        .gap(10.0)
        .align_center()
        .bg(PANEL_LIT.with_alpha(lit))
        .child(icon(glyph, 16.0, if active { ACCENT } else { Color::WHITE.with_alpha(0.85) }))
        .child(text(label, font(13.5, if active { ACCENT } else { TEXT })))
}

fn skeleton_grid<'a>() -> El<'a> {
    let block = |w: f32, h: f32, r: f32| div().size(w, h).no_shrink().radius(r).bg(SURFACE);
    let mut grid = row().wrap().align_start().gap(TILE_GAP).margin(22.0, 0.0, 0.0, 0.0);
    for _ in 0..6 {
        grid = grid.child(
            col()
                .w(TILE_W)
                .p(TILE_PAD)
                .gap(8.0)
                .child(block(ART_SIZE, ART_SIZE, ART_RADIUS))
                .child(block(112.0, 12.0, 6.0))
                .child(block(68.0, 10.0, 5.0)),
        );
    }
    grid
}

fn style_label(style: CoverStyle) -> &'static str {
    match style {
        CoverStyle::GradientTop => "Gradient",
        CoverStyle::GradientBottom => "Title below",
        CoverStyle::Bloom => "Bloom",
        CoverStyle::Backdrop => "Backdrop",
    }
}

fn song_count(count: usize) -> String {
    match count {
        0 => "No songs yet".into(),
        1 => "1 song".into(),
        n => format!("{n} songs"),
    }
}

fn library_summary(snap: &LibrarySnapshot) -> String {
    let playlists = match snap.playlists.len() {
        0 => None,
        1 => Some("1 playlist".to_string()),
        n => Some(format!("{n} playlists")),
    };
    let liked = match snap.liked_songs.len() {
        0 => None,
        1 => Some("1 liked song".to_string()),
        n => Some(format!("{n} liked songs")),
    };
    match (playlists, liked) {
        (Some(p), Some(l)) => format!("{p} · {l}"),
        (Some(p), None) => p,
        (None, Some(l)) => l,
        (None, None) => "Your playlists and liked songs".into(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn stored_cover_parses_styles_and_paths() {
        assert_eq!(parse_cover_choice(None), None);
        assert_eq!(parse_cover_choice(Some("   ")), None);
        assert_eq!(parse_cover_choice(Some("gt")), Some(CoverChoice::Generated(CoverStyle::GradientTop)));
        assert_eq!(parse_cover_choice(Some("bd")), Some(CoverChoice::Generated(CoverStyle::Backdrop)));
        assert_eq!(parse_cover_choice(Some("/covers/img.1.jpg")), Some(CoverChoice::Picked("/covers/img.1.jpg".into())));
    }
}

// replay: time listened in a period, when in the day, the busiest day, and the songs, artists and albums heard most
fn replay_view<'a>(ui: &mut Ui, covers: &mut Covers<'_>, summary: Option<&'a ReplaySummary>, period: Period, width: f32, action: &mut LibraryAction) -> El<'a> {
    let mut chips = row().gap(8.0);
    for (i, p) in Period::ALL.into_iter().enumerate() {
        let me = id_at("replay-period", i);
        let lit = hover(ui, me);
        let on = p == period;
        chips = chips.child(
            row()
                .id(me)
                .h(32.0)
                .px(16.0)
                .radius(16.0)
                .center()
                .bg(if on { TEXT } else { Color::WHITE.with_alpha(0.06 + 0.05 * lit) })
                .child(text(p.chip(), bold(13.0, if on { Color::BLACK } else { TEXT }))),
        );
    }
    let mut view = col().w_full().gap(18.0).child(chips);
    let Some(r) = summary else {
        return view.child(div().w_full().h(220.0).radius(30.0).bg(SURFACE));
    };
    if r.is_empty() {
        let line = match period {
            Period::ThisMonth => "Nothing heard this month yet.",
            Period::ThisYear => "Nothing heard this year yet.",
            Period::AllTime => "Nothing heard yet.",
        };
        return view.child(
            col()
                .w_full()
                .p(28.0)
                .gap(6.0)
                .radius(30.0)
                .bg(SURFACE)
                .child(text(line, bold(18.0, TEXT)))
                .child(text("Every song you listen to for more than a few seconds counts towards Replay.", font(13.5, TEXT_SECONDARY))),
        );
    }

    // the summary card: the period, the time, and the counts beside it
    let big = |value: String, label: &'static str| col().gap(2.0).child(text(value, bold(30.0, TEXT).tracking(-0.04))).child(text(label, font(12.5, TEXT_SECONDARY)));
    let mut facts = Vec::new();
    if let Some(h) = r.peak_hour() {
        facts.push(format!("Most around {}", hour_label(h)));
    }
    if let Some((day, ms)) = r.busiest_label() {
        facts.push(format!("Busiest day {day} · {}", listened(ms)));
    }
    if let (Period::AllTime, Some(since)) = (period, r.since_label()) {
        facts.push(format!("Counting since {since}"));
    }
    // the top songs' covers fanned out beside the numbers, when there's room
    let mut stack = row().gap(-22.0).align_center();
    for (k, s) in r.songs.iter().take(5).enumerate() {
        let tile = match covers.get(&s.song.thumbnail, 96.0, 96.0) {
            Some(img) => crate::ui::image(img).size(96.0, 96.0).radius(18.0),
            None => div().size(96.0, 96.0).radius(18.0).bg(SURFACE),
        };
        stack = stack.child(tile.stroke(2.0, Color::hex(0x1d1d21)).shadow(8.0, 20.0, Color::BLACK.with_alpha(0.5)).offset(0.0, if k % 2 == 0 { 0.0 } else { 10.0 }));
    }
    let words = col()
        .grow(1.0)
        .min_w(0.0)
        .gap(18.0)
        .child(text(r.label.to_uppercase(), bold(12.5, ACCENT).tracking(0.12)))
        .child(text(listened(r.total_ms), crate::theme::display(56.0, TEXT)))
        .child(
            row()
                .gap(34.0)
                .wrap()
                .child(big(r.total_plays.to_string(), "plays"))
                .child(big(r.songs.len().to_string(), "songs"))
                .child(big(r.artists.len().to_string(), "artists"))
                .child(big(r.albums.len().to_string(), "albums")),
        )
        .child_if(!facts.is_empty(), || text(facts.join("   ·   "), font(13.5, TEXT_SECONDARY)));
    let body = if width > 820.0 { row().w_full().gap(28.0).align_center().child(words).child(stack) } else { row().w_full().child(words) };
    let card = col().w_full().p(26.0).radius(30.0).bg_vertical(Color::hex(0x26262b), Color::hex(0x161619)).child(body);
    view = view.child(card);

    // when in the day, one bar an hour, the peak in the accent
    if r.hour_of_day.iter().any(|ms| *ms > 0) {
        let most = *r.hour_of_day.iter().max().unwrap_or(&1) as f32;
        let peak = r.peak_hour();
        let chart_h = 96.0;
        let mut bars = row().w_full().h(chart_h).gap(4.0).align_end();
        for (h, ms) in r.hour_of_day.iter().enumerate() {
            let t = (*ms as f32 / most.max(1.0)).clamp(0.0, 1.0);
            let colour = if Some(h) == peak { ACCENT } else { Color::WHITE.with_alpha(0.16 + 0.34 * t) };
            bars = bars.child(div().w(0.0).grow(1.0).h((chart_h * t).max(3.0)).radius(4.0).bg(colour));
        }
        let mut ticks = row().w_full().justify_between();
        for h in [0, 6, 12, 18, 23] {
            ticks = ticks.child(text(hour_label(h), font(11.5, TEXT_TERTIARY)));
        }
        view = view.child(heading("When you listen")).child(col().w_full().p(20.0).gap(10.0).radius(24.0).bg(SURFACE).child(bars).child(ticks));
    }

    // the top songs, ranked, playable from here as a list
    let top: Vec<SongItem> = r.songs.iter().take(10).map(|s| s.song.clone()).collect();
    let mut songs = col().w_full().gap(2.0);
    for (i, s) in r.songs.iter().take(10).enumerate() {
        let me = id_at("replay-song", i);
        if ui.clicked(me) {
            *action = LibraryAction::Play(top.clone(), i);
        }
        if ui.context_clicked(me) {
            *action = LibraryAction::Menu(YTItem::Song(s.song.clone()));
        }
        let lit = hover(ui, me);
        let art = match covers.get(&s.song.thumbnail, 48.0, 48.0) {
            Some(img) => crate::ui::image(img).size(48.0, 48.0).radius(10.0),
            None => div().size(48.0, 48.0).radius(10.0).bg(SURFACE).no_shrink(),
        };
        songs = songs.child(
            row()
                .id(me)
                .w_full()
                .gap(14.0)
                .p(6.0)
                .radius(14.0)
                .align_center()
                .bg(Color::WHITE.with_alpha(0.05 * lit))
                .child(text(format!("{}", i + 1), bold(15.0, if i == 0 { ACCENT } else { TEXT_TERTIARY })).w(26.0))
                .child(art)
                .child(col().grow(1.0).min_w(0.0).gap(3.0).child(text(s.song.title.clone(), bold(14.5, TEXT).lines(1))).child(text(s.song.artist_names(), font(12.5, TEXT_SECONDARY).lines(1))))
                .child(col().gap(2.0).align_end().child(text(listened(s.listened_ms), bold(13.5, TEXT))).child(text(plays(s.plays), font(12.0, TEXT_TERTIARY)))),
        );
    }
    view = view.child(heading("Top songs")).child(songs);

    // artists and albums, as cover tiles in a row that wraps
    let tile_w = if width > 900.0 { 150.0 } else { 128.0 };
    for (title, entries, round) in [("Top artists", &r.artists, true), ("Top albums", &r.albums, false)] {
        if entries.is_empty() {
            continue;
        }
        let mut tiles = row().w_full().gap(18.0).wrap().align_start();
        for (i, e) in entries.iter().take(6).enumerate() {
            let radius = if round { tile_w / 2.0 } else { 16.0 };
            let art = match e.artwork.as_deref().and_then(|u| covers.get(u, tile_w, tile_w)) {
                Some(img) => crate::ui::image(img).size(tile_w, tile_w).radius(radius),
                None => div().size(tile_w, tile_w).radius(radius).bg(SURFACE),
            };
            tiles = tiles.child(
                col()
                    .w(tile_w)
                    .gap(4.0)
                    .child(art.margin(0.0, 0.0, 6.0, 0.0))
                    .child(text(format!("{}. {}", i + 1, e.name), bold(14.0, TEXT).lines(1)))
                    .child(text(listened(e.listened_ms), font(12.5, TEXT_SECONDARY))),
            );
        }
        view = view.child(heading(title)).child(tiles);
    }
    view
}

// "3h 12m", "45m", or under a minute
fn listened(ms: i64) -> String {
    let minutes = ms / 60_000;
    match (minutes / 60, minutes % 60) {
        (0, 0) => "Under a minute".into(),
        (0, m) => format!("{m}m"),
        (h, m) => format!("{h}h {m}m"),
    }
}

fn plays(n: u32) -> String {
    if n == 1 { "1 play".into() } else { format!("{n} plays") }
}

fn hour_label(h: usize) -> String {
    match h {
        0 => "12 AM".into(),
        12 => "12 PM".into(),
        h if h < 12 => format!("{h} AM"),
        h => format!("{} PM", h - 12),
    }
}

#[cfg(test)]
mod replay_tests {
    use super::*;

    #[test]
    fn times_and_hours_read_naturally() {
        assert_eq!(listened(30_000), "Under a minute");
        assert_eq!(listened(45 * 60_000), "45m");
        assert_eq!(listened(192 * 60_000), "3h 12m");
        assert_eq!(hour_label(0), "12 AM");
        assert_eq!(hour_label(21), "9 PM");
        assert_eq!(plays(1), "1 play");
    }
}
