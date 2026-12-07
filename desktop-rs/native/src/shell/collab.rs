// collaborative playlists in the shell (sonara's CollabPlaylistsUi): the library's collaborative shelf, a playlist's own
// page with its members and invite link, and the sheets to make one, join one, share it, rename it, stop sharing it,
// leave it or delete it. youtube music does the work; core/src/collab ports the kotlin manager

use super::sheet::{panel, scrim, TILE, TILE_LIT};
use super::Shell;
use crate::backend::{CollabAsk, CollabNews, CollectionId};
use crate::gfx::{Color, Rect, Scene, TextSystem};
use crate::pages::collection::CollabView;
use crate::pages::Opened;
use crate::theme::{bold, font, TEXT, TEXT_SECONDARY, TEXT_TERTIARY};
use crate::ui::{col, icon, id, row, text, El, Id, Ui};
use crate::widgets::{bounce, hover, text_field, TextFieldOpts};
use sonara_core::collab::{Detail, Me, Role, Summary};
use sonara_core::youtube::models::SongItem;
use std::time::{Duration, Instant};

const WIDTH: f32 = 440.0;
const PAD: f32 = 20.0;
const FIELD_H: f32 = 44.0;
const BUTTON_H: f32 = 46.0;
const ROW_H: f32 = 46.0;
const WARN: Color = Color::hex(0xff8a80);

// an open playlist is read again this often, its first page each time and every page each sixth, so what a friend adds
// on their phone shows up here while you look
const POLL: Duration = Duration::from_secs(5);
const FULL_EVERY: u32 = 6;
// the library's list is looked at again when it's this old and the library is showing
const RELIST: Duration = Duration::from_secs(120);

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum Confirm {
    StopSharing,
    Delete,
    Leave,
}

#[derive(Clone, Debug)]
enum Sheet {
    New { title: String, description: String, songs: Vec<SongItem>, source: Option<String>, error: Option<String> },
    Join { link: String, error: Option<String> },
    Invite { id: String, title: String, link: Option<String>, error: Option<String> },
    Edit { id: String, title: String, description: String, error: Option<String> },
    Manage { id: String },
    Confirm { id: String, title: String, what: Confirm },
}

#[derive(Default)]
pub(crate) struct CollabUi {
    me: Option<Me>,
    listed_at: Option<Instant>,
    listing: bool,
    open: bool,
    sheet: Option<Sheet>,
    // the sheet's request is out, and its answer closes it (or puts its error on it)
    busy: bool,
    poll: Option<(String, Instant, u32)>,
    poll_out: bool,
}

impl CollabUi {
    pub fn is_open(&self) -> bool {
        self.open
    }

    pub fn close(&mut self) {
        if !self.busy {
            self.open = false;
        }
    }
}

fn open_sheet(shell: &mut Shell, sheet: Sheet) {
    shell.sheet.close();
    shell.collab.sheet = Some(sheet);
    shell.collab.open = true;
    shell.collab.busy = false;
}

/// the sheet for a new collaborative playlist, with songs to start it with, or a copy of one of your playlists
pub(super) fn open_new(shell: &mut Shell, songs: Vec<SongItem>, source: Option<(String, String)>) {
    let (title, source) = match source {
        Some((id, name)) => (name, Some(id)),
        None => (String::new(), None),
    };
    open_sheet(shell, Sheet::New { title, description: String::new(), songs, source, error: None });
}

pub(super) fn open_join(shell: &mut Shell, link: Option<String>) {
    open_sheet(shell, Sheet::Join { link: link.unwrap_or_default(), error: None });
}

fn detail_of<'a>(shell: &'a Shell, id: &str) -> Option<&'a Detail> {
    shell.route.as_ref().and_then(|r| r.collab.as_ref()).map(|c| &c.detail).filter(|d| d.summary.id == id)
}

fn title_of(shell: &Shell, id: &str) -> String {
    detail_of(shell, id).map(|d| d.summary.title.clone()).or_else(|| shell.library.collab.playlists.iter().find(|p| p.id == id).map(|p| p.title.clone())).unwrap_or_default()
}

pub(super) fn open_invite(shell: &mut Shell, id: &str) {
    let link = detail_of(shell, id).and_then(|d| d.invite_url.clone()).filter(|u| u.contains("jct="));
    let title = title_of(shell, id);
    let ask = link.is_none();
    open_sheet(shell, Sheet::Invite { id: id.to_string(), title, link, error: None });
    if ask {
        shell.collab.busy = true;
        shell.backend.collab(CollabAsk::Invite { id: id.to_string(), fresh: false });
    }
}

pub(super) fn open_manage(shell: &mut Shell, id: &str) {
    open_sheet(shell, Sheet::Manage { id: id.to_string() });
}

/// opens a collaborative playlist's page, showing what was last read while it's read again
pub(super) fn open_playlist(shell: &mut Shell, id: String, title: String, cover: Option<String>) {
    shell.open(Opened { id: CollectionId::Collab(id), title, cover }, None);
}

/// asks for the playlist behind a collab page as it opens or is retried
pub(super) fn load(shell: &mut Shell, id: &str) {
    shell.backend.collab(CollabAsk::Open { id: id.to_string(), all_pages: true });
    shell.collab.poll = Some((id.to_string(), Instant::now(), 1));
    shell.collab.poll_out = true;
}

/// the playlists a song can be added to from its menu: the collaborative ones this account may add to, as "collab:<id>"
pub(super) fn add_targets(shell: &Shell) -> Vec<(String, String)> {
    if shell.integrations.youtube.is_none() {
        return Vec::new();
    }
    shell.library.collab.playlists.iter().filter(|p| p.can_add()).map(|p| (format!("collab:{}", p.id), p.title.clone())).collect()
}

/// adds songs to a collaborative playlist from a song's menu
pub(super) fn add(shell: &mut Shell, id: &str, name: &str, songs: Vec<SongItem>) {
    let count = songs.len();
    shell.backend.collab(CollabAsk::Add { id: id.to_string(), songs });
    shell.toast(if count == 1 { format!("Adding it to \u{201c}{name}\u{201d}.") } else { format!("Adding {count} songs to \u{201c}{name}\u{201d}.") });
}

/// "collab:<id>" for a song's menu on a collaborative page, when this account may take the song out
pub(super) fn removable(shell: &Shell, id: &str, song_id: &str) -> Option<String> {
    let c = shell.route.as_ref()?.collab.as_ref()?;
    let track = c.detail.tracks.iter().find(|t| t.song.id == song_id)?;
    c.detail.can_remove(c.me.as_ref(), track).then(|| format!("collab:{id}"))
}

pub(super) fn remove(shell: &mut Shell, id: &str, song_id: &str) {
    let entry = shell.route.as_ref().and_then(|r| r.collab.as_ref()).and_then(|c| c.detail.tracks.iter().find(|t| t.song.id == song_id)).map(|t| t.entry_id.clone());
    if let Some(entry_id) = entry {
        shell.backend.collab(CollabAsk::Remove { id: id.to_string(), entry_id });
        shell.toast("Taking it out of the playlist.".into());
    }
}

/// what the library shows, and the list fetched when it's stale and someone's looking
pub(super) fn tick(shell: &mut Shell, library_showing: bool) {
    let signed_in = shell.integrations.youtube.is_some();
    shell.library.collab.signed_out = !signed_in;
    shell.library.collab.loading = signed_in && shell.collab.listed_at.is_none();
    shell.library.collab.my_id = shell.collab.me.as_ref().map(|m| m.id.clone());
    let stale = shell.collab.listed_at.is_none_or(|t| t.elapsed() > RELIST);
    if signed_in && library_showing && stale && !shell.collab.listing {
        shell.collab.listing = true;
        shell.backend.collab(CollabAsk::Refresh);
    }
    // the open playlist, read again every few seconds
    let open_id = match shell.route.as_ref().map(|r| &r.opened.id) {
        Some(CollectionId::Collab(id)) => Some(id.clone()),
        _ => None,
    };
    match (open_id, shell.collab.poll.as_mut()) {
        (Some(id), Some((polled, at, n))) if *polled == id => {
            if !shell.collab.poll_out && at.elapsed() >= POLL && signed_in {
                *at = Instant::now();
                *n += 1;
                let all_pages = *n % FULL_EVERY == 0;
                shell.collab.poll_out = true;
                shell.backend.collab(CollabAsk::Open { id, all_pages });
            }
        }
        _ => shell.collab.poll = None,
    }
}

/// a signed-in account changed: everything is looked at again
pub(super) fn account_changed(shell: &mut Shell) {
    shell.collab.listed_at = None;
    shell.collab.me = None;
    shell.library.collab.playlists.clear();
}

fn upsert(shell: &mut Shell, summary: Summary) {
    let list = &mut shell.library.collab.playlists;
    match list.iter_mut().find(|p| p.id == summary.id) {
        Some(slot) => *slot = summary,
        None => list.insert(0, summary),
    }
}

fn show_detail(shell: &mut Shell, detail: Detail) {
    upsert(shell, detail.summary.clone());
    let me = shell.collab.me.clone();
    if let Some(page) = shell.route.as_mut().filter(|p| p.opened.id == CollectionId::Collab(detail.summary.id.clone())) {
        let names = |d: &Detail| {
            let mut words = format!("{} · {}", d.summary.owner_name, if d.tracks.len() == 1 { "1 song".to_string() } else { format!("{} songs", d.tracks.len()) });
            if !d.summary.description.trim().is_empty() {
                words = format!("{} · {words}", d.summary.description.trim());
            }
            words
        };
        page.loaded = Some(Ok(crate::backend::Collection {
            title: detail.summary.title.clone(),
            subtitle: names(&detail),
            cover: detail.summary.artwork.clone(),
            songs: detail.tracks.iter().map(|t| t.song.clone()).collect(),
        }));
        page.collab = Some(CollabView { detail, me });
    }
}

pub(super) fn accept(shell: &mut Shell, me: Option<Me>, news: CollabNews) {
    if me.is_some() {
        shell.collab.me = me;
    }
    let waiting = std::mem::take(&mut shell.collab.busy);
    match news {
        CollabNews::SignedOut => {
            shell.collab.listing = false;
            shell.collab.poll_out = false;
            if waiting {
                set_error(shell, "Sign in to YouTube Music first (Settings → Integrations → YouTube Music).".into());
            }
        }
        CollabNews::List(result) => {
            shell.collab.listing = false;
            shell.collab.listed_at = Some(Instant::now());
            match result {
                Ok(list) => shell.library.collab.playlists = list,
                Err(e) => eprintln!("collab: listing failed: {e}"),
            }
            shell.collab.busy = waiting;
        }
        CollabNews::Detail { id, result, notice } => {
            let polled = shell.collab.poll.as_ref().is_some_and(|(p, _, _)| *p == id);
            if polled {
                shell.collab.poll_out = false;
            }
            match result {
                Ok(detail) => {
                    let id = detail.summary.id.clone();
                    let (title, cover) = (detail.summary.title.clone(), detail.summary.artwork.clone());
                    show_detail(shell, detail);
                    if waiting {
                        let made = matches!(shell.collab.sheet, Some(Sheet::New { .. }));
                        shell.collab.open = false;
                        if made {
                            open_playlist(shell, id.clone(), title, cover);
                            load_from_cache(shell, &id);
                            shell.toast("Made it. Invite friends with the Invite button.".into());
                        }
                    }
                    if let Some(n) = notice {
                        shell.toast(n);
                    }
                }
                Err(e) => {
                    if waiting {
                        set_error(shell, e);
                    } else if let Some(page) = shell.route.as_mut().filter(|p| p.opened.id == CollectionId::Collab(id.clone()) && p.loaded.is_none()) {
                        page.loaded = Some(Err(e));
                    } else if !polled {
                        shell.toast(e);
                    }
                }
            }
        }
        CollabNews::Invite { id, result } => match (&mut shell.collab.sheet, result) {
            (Some(Sheet::Invite { id: sid, link, error, .. }), r) if *sid == id => match r {
                Ok(url) => {
                    *link = Some(url.clone());
                    *error = None;
                    if let Some(c) = shell.route.as_mut().and_then(|p| p.collab.as_mut()).filter(|c| c.detail.summary.id == id) {
                        c.detail.invite_url = Some(url);
                        c.detail.summary.sharing = true;
                    }
                }
                Err(e) => *error = Some(e),
            },
            (_, Err(e)) => shell.toast(e),
            _ => {}
        },
        CollabNews::Joined(result) => match result {
            Ok((detail, already)) => {
                let (id, title, cover) = (detail.summary.id.clone(), detail.summary.title.clone(), detail.summary.artwork.clone());
                shell.collab.open = false;
                open_playlist(shell, id, title.clone(), cover);
                show_detail(shell, detail);
                shell.toast(if already { format!("You're already in \u{201c}{title}\u{201d}.") } else { format!("You joined \u{201c}{title}\u{201d}.") });
            }
            Err(e) => set_error(shell, e),
        },
        CollabNews::Gone { id, result } => match result {
            Ok(()) => {
                shell.collab.open = false;
                shell.library.collab.playlists.retain(|p| p.id != id);
                if shell.route.as_ref().is_some_and(|r| r.opened.id == CollectionId::Collab(id.clone())) {
                    shell.close_route();
                }
                shell.toast("Done.".into());
            }
            Err(e) => set_error(shell, e),
        },
    }
}

// a just-opened page shows what was last read for it rather than nothing
fn load_from_cache(shell: &mut Shell, id: &str) {
    if let Some(page) = shell.route.as_mut().filter(|p| p.opened.id == CollectionId::Collab(id.to_string())) {
        if page.loaded.is_none() {
            shell.backend.collab(CollabAsk::Open { id: id.to_string(), all_pages: true });
        }
    }
}

fn set_error(shell: &mut Shell, message: String) {
    match &mut shell.collab.sheet {
        Some(Sheet::New { error, .. } | Sheet::Join { error, .. } | Sheet::Invite { error, .. } | Sheet::Edit { error, .. }) if shell.collab.open => *error = Some(message),
        _ => shell.toast(message),
    }
    if matches!(shell.collab.sheet, Some(Sheet::Confirm { .. } | Sheet::Manage { .. })) {
        shell.collab.open = false;
    }
}

pub(super) fn draw(shell: &mut Shell, ui: &mut Ui, scene: &mut Scene, text_system: &mut TextSystem, w: f32, h: f32, time: f32) {
    let showing = shell.collab.open;
    let open = ui.flag(id("collab-sheet"), showing, if showing { 0.32 } else { 0.22 });
    if open < 0.001 {
        return;
    }
    let Some(sheet) = shell.collab.sheet.clone() else { return };
    if !shell.collab.busy && (ui.clicked(id("co-scrim")) || ui.clicked(id("co-close"))) {
        shell.collab.open = false;
    }
    let (title, body, height) = match sheet {
        Sheet::New { .. } => new_body(shell, ui, time),
        Sheet::Join { .. } => join_body(shell, ui, time),
        Sheet::Invite { .. } => invite_body(shell, ui, time),
        Sheet::Edit { .. } => edit_body(shell, ui, time),
        Sheet::Manage { id } => manage_body(shell, ui, &id),
        Sheet::Confirm { id, title, what } => confirm_body(shell, ui, &id, &title, what, time),
    };
    let close = id("co-close");
    let close_lit = hover(ui, close);
    let head = row()
        .h(36.0)
        .align_center()
        .justify_between()
        .child(text(title, bold(17.0, TEXT)))
        .child(row().id(close).size(32.0, 32.0).radius(16.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.08 * close_lit)).opacity(if shell.collab.busy { 0.4 } else { 1.0 }).child(icon("close", 13.0, TEXT)));
    scrim(ui, scene, text_system, id("co-scrim"), open, w, h);
    let height = height + 36.0 + PAD * 2.0 + 14.0;
    let rect = Rect::new(((w - WIDTH) * 0.5).max(16.0), ((h - height) * 0.5).max(16.0), WIDTH, height);
    ui.render(scene, text_system, panel(id("co-panel"), open, 0.0, WIDTH, height, PAD).child(col().w_full().gap(14.0).child(head).child(body)), rect);
}

fn primary<'a>(ui: &mut Ui, me: Id, label: &str, ready: bool, busy: bool, time: f32) -> El<'a> {
    let lit = if ready { hover(ui, me) } else { 0.0 };
    let press = bounce(ui, me, 1.0, 0.97);
    let words = if busy {
        let dots = ((time * 3.0) as usize % 3) + 1;
        format!("{}{}", label.trim_end_matches('…'), ".".repeat(dots))
    } else {
        label.to_string()
    };
    row()
        .id(me)
        .h(BUTTON_H)
        .grow(1.0)
        .radius(BUTTON_H / 2.0)
        .center()
        .bg(if ready || busy { Color::WHITE.with_alpha(0.9 + 0.1 * lit) } else { TILE })
        .scale(press)
        .child(text(words, bold(14.0, if ready || busy { Color::BLACK } else { Color::WHITE.with_alpha(0.4) })))
}

fn secondary<'a>(ui: &mut Ui, me: Id, label: &'static str) -> El<'a> {
    let lit = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    row().id(me).h(BUTTON_H).grow(1.0).radius(BUTTON_H / 2.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.06 * lit)).scale(press).child(text(label, bold(14.0, TEXT)))
}

fn note<'a>(words: impl Into<std::borrow::Cow<'a, str>>, color: Color, lines: usize) -> El<'a> {
    text(words, font(12.5, color).line_height(1.4).lines(lines)).w_full()
}

fn field_opts(placeholder: &str, max_len: usize) -> TextFieldOpts<'_> {
    TextFieldOpts { placeholder, max_len, height: FIELD_H, radius: 16.0, ..TextFieldOpts::default() }
}

fn label<'a>(words: &'static str) -> El<'a> {
    text(words, bold(12.5, TEXT_SECONDARY)).margin(0.0, 0.0, -6.0, 4.0)
}

fn new_body<'a>(shell: &mut Shell, ui: &mut Ui, time: f32) -> (&'static str, El<'a>, f32) {
    let busy = shell.collab.busy;
    let Some(Sheet::New { title, description, songs, source, error }) = shell.collab.sheet.as_mut() else { return ("", col(), 0.0) };
    let mut go = ui.clicked(id("co-new-go"));
    let (title_field, _, submitted) = text_field(ui, id("co-new-title"), title, field_opts("Road trip", 150));
    go |= submitted;
    let (desc_field, _, _) = text_field(ui, id("co-new-desc"), description, field_opts("What it's for (optional)", 300));
    let ready = !title.trim().is_empty() && !busy;
    let what = match (source.is_some(), songs.len()) {
        (true, n) => format!("A copy of this playlist with its {n} songs goes on YouTube Music, and anyone with the invite link can add to it. The playlist here stays as it is."),
        (false, 0) => "It's made on YouTube Music under your account. Share its invite link, and friends add songs from Sonara or YouTube Music.".to_string(),
        (false, 1) => "It's made on YouTube Music with this song in it. Share its invite link, and friends add songs from Sonara or YouTube Music.".to_string(),
        (false, n) => format!("It's made on YouTube Music with these {n} songs in it. Share its invite link, and friends add songs from Sonara or YouTube Music."),
    };
    let mut body = col().w_full().gap(12.0).child(note(what, TEXT_SECONDARY, 3)).child(label("Name")).child(title_field).child(label("About")).child(desc_field);
    let mut height = 54.0 + (16.0 + FIELD_H + 12.0) * 2.0 + 12.0;
    if let Some(e) = error.clone() {
        body = body.child(note(e, WARN, 4));
        height += 70.0;
    }
    let button = primary(ui, id("co-new-go"), if busy { "Making it…" } else { "Make it" }, ready, busy, time);
    body = body.child(row().w_full().child(button));
    height += BUTTON_H;
    if go && ready {
        *error = None;
        let ask = match source.clone() {
            Some(source_id) => CollabAsk::Convert { source_id, title: title.clone(), description: description.clone(), songs: songs.clone() },
            None => CollabAsk::Create { title: title.clone(), description: description.clone(), songs: songs.clone() },
        };
        shell.collab.busy = true;
        shell.backend.collab(ask);
    }
    ("New collaborative playlist", body, height)
}

fn join_body<'a>(shell: &mut Shell, ui: &mut Ui, time: f32) -> (&'static str, El<'a>, f32) {
    let busy = shell.collab.busy;
    if ui.clicked(id("co-join-paste")) {
        if let (Some(clip), Some(Sheet::Join { link, error })) = (crate::system::paste_text(), shell.collab.sheet.as_mut()) {
            *link = clip.trim().to_string();
            *error = None;
        }
    }
    let Some(Sheet::Join { link, error }) = shell.collab.sheet.as_mut() else { return ("", col(), 0.0) };
    let mut go = ui.clicked(id("co-join-go"));
    let (field, changed, submitted) = text_field(ui, id("co-join-link"), link, field_opts("music.youtube.com/playlist?list=…&jct=…", 1000));
    if changed {
        *error = None;
    }
    go |= submitted;
    let valid = sonara_core::collab::invite::parse(link).is_some();
    let mut body = col().w_full().gap(12.0).child(note("Paste the invite link a friend sent you. You join as the YouTube Music account you're signed in with, and the playlist shows up here and in YouTube Music.", TEXT_SECONDARY, 3));
    let mut height = 54.0;
    let paste = secondary(ui, id("co-join-paste"), "Paste");
    body = body.child(row().w_full().gap(10.0).align_center().child(field.grow(1.0).min_w(0.0)).child(paste.grow(0.0).w(90.0)));
    height += FIELD_H.max(BUTTON_H) + 12.0;
    if !link.trim().is_empty() && !valid {
        body = body.child(note("That isn't a YouTube Music invite link. It has list= and jct= in it.", WARN, 2));
        height += 34.0;
    }
    if let Some(e) = error.clone() {
        body = body.child(note(e, WARN, 5));
        height += 86.0;
    }
    if busy {
        body = body.child(note("YouTube Music can take up to twenty seconds to let a new member in.", TEXT_TERTIARY, 2));
        height += 34.0;
    }
    body = body.child(row().w_full().child(primary(ui, id("co-join-go"), if busy { "Joining…" } else { "Join" }, valid && !busy, busy, time)));
    height += BUTTON_H;
    if go && valid && !busy {
        *error = None;
        let link = link.clone();
        shell.collab.busy = true;
        shell.backend.collab(CollabAsk::Join(link));
    }
    ("Join a collaborative playlist", body, height)
}

fn invite_body<'a>(shell: &mut Shell, ui: &mut Ui, time: f32) -> (&'static str, El<'a>, f32) {
    let busy = shell.collab.busy;
    let Some(Sheet::Invite { id: pid, title, link, error }) = shell.collab.sheet.clone() else { return ("", col(), 0.0) };
    if ui.clicked(id("co-inv-copy")) {
        if let Some(url) = &link {
            let copied = crate::system::copy_text(url.clone());
            shell.toast(if copied { "Invite link copied.".into() } else { "Couldn't copy the link. Try again in a moment.".into() });
        }
    }
    if ui.clicked(id("co-inv-new")) && !busy {
        shell.collab.busy = true;
        if let Some(Sheet::Invite { error, .. }) = shell.collab.sheet.as_mut() {
            *error = None;
        }
        shell.backend.collab(CollabAsk::Invite { id: pid.clone(), fresh: true });
    }
    let mut body = col().w_full().gap(12.0).child(note(format!("Anyone with this link can add songs to \u{201c}{title}\u{201d}, from Sonara or YouTube Music."), TEXT_SECONDARY, 2));
    let mut height = 36.0;
    let shown = match (&link, busy) {
        (Some(url), _) => url.clone(),
        (None, true) => {
            let dots = ((time * 3.0) as usize % 3) + 1;
            format!("YouTube Music is making the link{}", ".".repeat(dots))
        }
        (None, false) => "No link yet.".into(),
    };
    body = body.child(row().w_full().h(FIELD_H).px(14.0).radius(16.0).align_center().bg(TILE).child(text(shown, font(13.0, if link.is_some() { TEXT } else { TEXT_TERTIARY }).lines(1)).min_w(0.0)));
    height += FIELD_H + 12.0;
    if let Some(e) = error {
        body = body.child(note(e, WARN, 4));
        height += 70.0;
    }
    body = body.child(note("A new link stops the old one working for anyone who hasn't joined yet.", TEXT_TERTIARY, 2));
    height += 34.0;
    let copy = primary(ui, id("co-inv-copy"), "Copy link", link.is_some(), false, time);
    body = body.child(row().w_full().gap(10.0).child(secondary(ui, id("co-inv-new"), "New link")).child(copy));
    height += BUTTON_H;
    ("Invite friends", body, height)
}

fn edit_body<'a>(shell: &mut Shell, ui: &mut Ui, time: f32) -> (&'static str, El<'a>, f32) {
    let busy = shell.collab.busy;
    let Some(Sheet::Edit { id: pid, title, description, error }) = shell.collab.sheet.as_mut() else { return ("", col(), 0.0) };
    let mut go = ui.clicked(id("co-edit-go"));
    let (title_field, _, submitted) = text_field(ui, id("co-edit-title"), title, field_opts("Name", 150));
    go |= submitted;
    let (desc_field, _, _) = text_field(ui, id("co-edit-desc"), description, field_opts("What it's for (optional)", 300));
    let ready = !title.trim().is_empty() && !busy;
    let mut body = col().w_full().gap(12.0).child(label("Name")).child(title_field).child(label("About")).child(desc_field);
    let mut height = (16.0 + FIELD_H + 12.0) * 2.0;
    if let Some(e) = error.clone() {
        body = body.child(note(e, WARN, 4));
        height += 70.0;
    }
    body = body.child(row().w_full().child(primary(ui, id("co-edit-go"), if busy { "Saving…" } else { "Save" }, ready, busy, time)));
    height += BUTTON_H;
    if go && ready {
        *error = None;
        let ask = CollabAsk::Edit { id: pid.clone(), title: title.clone(), description: description.clone() };
        shell.collab.busy = true;
        shell.backend.collab(ask);
    }
    ("Rename", body, height)
}

fn manage_body<'a>(shell: &mut Shell, ui: &mut Ui, pid: &str) -> (&'static str, El<'a>, f32) {
    let detail = detail_of(shell, pid).cloned();
    let summary = detail.as_ref().map(|d| d.summary.clone()).or_else(|| shell.library.collab.playlists.iter().find(|p| p.id == pid).cloned());
    let Some(summary) = summary else { return ("Playlist", note("This playlist is still loading.", TEXT_SECONDARY, 1), 20.0) };
    let owner = summary.role == Role::Owner;
    let mut items: Vec<(&'static str, &'static str, &'static str)> = Vec::new();
    if owner {
        items.push(("co-m-rename", "list", "Rename"));
    }
    if summary.sharing && summary.role != Role::Viewer {
        items.push(("co-m-invite", "group", "Invite link"));
    }
    items.push(("co-m-open", "link", "Copy YouTube Music link"));
    if owner && summary.sharing {
        items.push(("co-m-stop", "lock", "Stop sharing"));
    }
    items.push(if owner { ("co-m-delete", "close", "Delete") } else { ("co-m-leave", "close", "Leave") });
    let mut list = col().w_full().radius(16.0).bg(TILE).clip();
    for (key, glyph, words) in &items {
        let me = id(key);
        let lit = hover(ui, me);
        let danger = matches!(*key, "co-m-delete" | "co-m-leave" | "co-m-stop");
        list = list.child(row().id(me).h(ROW_H).px(14.0).gap(12.0).align_center().bg(TILE_LIT.with_alpha(lit)).child(icon(glyph, 15.0, if danger { WARN } else { TEXT })).child(text(*words, font(13.5, if danger { WARN } else { TEXT }))));
    }
    // members, the owner first
    let mut people = col().w_full().gap(8.0);
    let mut people_h = 0.0;
    if let Some(d) = &detail {
        for m in d.members.iter().take(6) {
            let role = match m.role {
                Role::Owner => "Owner",
                Role::Editor => "Can add songs",
                Role::Viewer => "Can listen",
            };
            people = people.child(row().gap(10.0).align_center().child(icon("profile", 14.0, TEXT_SECONDARY)).child(text(m.name.clone(), bold(13.0, TEXT).lines(1)).grow(1.0).min_w(0.0)).child(text(role, font(12.0, TEXT_TERTIARY))));
            people_h += 26.0;
        }
        if d.summary.member_count > d.members.len().min(6) {
            people = people.child(text(format!("and {} more", d.summary.member_count - d.members.len().min(6)), font(12.0, TEXT_TERTIARY)));
            people_h += 22.0;
        }
    }
    let clicked = items.iter().map(|(k, _, _)| *k).find(|k| ui.clicked(id(k)));
    match clicked {
        Some("co-m-rename") => {
            let description = summary.description.clone();
            open_sheet(shell, Sheet::Edit { id: pid.to_string(), title: summary.title.clone(), description, error: None });
        }
        Some("co-m-invite") => open_invite(shell, pid),
        Some("co-m-open") => {
            // the plain link, to listen; joining takes the invite link
            let copied = crate::system::copy_text(format!("https://music.youtube.com/playlist?list={pid}"));
            shell.collab.open = false;
            shell.toast(if copied { "Link copied. It lets people listen; the invite link lets them add songs.".into() } else { "Couldn't copy the link. Try again in a moment.".into() });
        }
        Some("co-m-stop") => open_sheet(shell, Sheet::Confirm { id: pid.to_string(), title: summary.title.clone(), what: Confirm::StopSharing }),
        Some("co-m-delete") => open_sheet(shell, Sheet::Confirm { id: pid.to_string(), title: summary.title.clone(), what: Confirm::Delete }),
        Some("co-m-leave") => open_sheet(shell, Sheet::Confirm { id: pid.to_string(), title: summary.title.clone(), what: Confirm::Leave }),
        _ => {}
    }
    let height = people_h + if people_h > 0.0 { 14.0 } else { 0.0 } + items.len() as f32 * ROW_H;
    let body = col().w_full().gap(14.0).child_if(people_h > 0.0, || people).child(list);
    ("Playlist", body, height)
}

fn confirm_body<'a>(shell: &mut Shell, ui: &mut Ui, pid: &str, title: &str, what: Confirm, time: f32) -> (&'static str, El<'a>, f32) {
    let busy = shell.collab.busy;
    let (head, words, button) = match what {
        Confirm::StopSharing => ("Stop sharing?", format!("Nobody else can add to \u{201c}{title}\u{201d} after this, and its invite link stops working. The songs stay, and it becomes private."), "Stop sharing"),
        Confirm::Delete => ("Delete it?", format!("\u{201c}{title}\u{201d} is deleted from YouTube Music, for everyone in it."), "Delete"),
        Confirm::Leave => ("Leave it?", format!("You won't be able to add to \u{201c}{title}\u{201d} any more, and it leaves your library. Songs you added stay."), "Leave"),
    };
    if ui.clicked(id("co-cf-cancel")) && !busy {
        shell.collab.open = false;
    }
    if ui.clicked(id("co-cf-go")) && !busy {
        shell.collab.busy = true;
        shell.backend.collab(match what {
            Confirm::StopSharing => CollabAsk::StopSharing(pid.to_string()),
            Confirm::Delete => CollabAsk::Delete(pid.to_string()),
            Confirm::Leave => CollabAsk::Leave(pid.to_string()),
        });
    }
    let go = primary(ui, id("co-cf-go"), button, !busy, busy, time);
    let body = col().w_full().gap(14.0).child(note(words, TEXT_SECONDARY, 3)).child(row().w_full().gap(10.0).child(secondary(ui, id("co-cf-cancel"), "Cancel")).child(go));
    (head, body, 54.0 + 14.0 + BUTTON_H)
}
