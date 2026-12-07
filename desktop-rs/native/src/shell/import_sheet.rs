// importing a playlist from spotify, apple music or a pasted song list (the phone's PlaylistImportDialog): a link or
// the clipboard goes in, the service's songs are read and found on youtube music, and a playlist of them is made

use super::sheet::{panel, scrim, TILE};
use super::Shell;
use crate::backend::{CollectionId, ImportNews, ImportOutcome};
use crate::gfx::{Color, Rect, Scene, TextSystem};
use crate::pages::Opened;
use crate::theme::{bold, font, TEXT, TEXT_SECONDARY, TEXT_TERTIARY};
use crate::ui::{col, div, icon, id, id_at, row, text, Curve, Ui};
use crate::widgets::{bounce, hover, text_field, TextFieldOpts};
use sonara_core::playlist_import::{self as import, Source};

const WIDTH: f32 = 440.0;
const PAD: f32 = 20.0;
const FIELD_H: f32 = 44.0;
const BUTTON_H: f32 = 46.0;
const WARN: Color = Color::hex(0xff8a80);

#[derive(Clone, Debug, Default)]
enum Phase {
    #[default]
    Idle,
    Reading { read: usize, total: Option<usize> },
    Matching { done: usize, total: usize },
    Done(ImportOutcome),
    Failed(String),
}

#[derive(Default)]
pub(crate) struct ImportSheet {
    open: bool,
    link: String,
    // a song list from the clipboard, kept whole because the field is one line
    pasted: Option<String>,
    // what the input was taken for, worked out when it changes rather than every frame
    found: Option<Source>,
    phase: Phase,
}

impl ImportSheet {
    pub fn is_open(&self) -> bool {
        self.open
    }

    pub fn close(&mut self) {
        self.open = false;
    }

    pub fn busy(&self) -> bool {
        matches!(self.phase, Phase::Reading { .. } | Phase::Matching { .. })
    }

    // the import's news, and a line to toast when it ends with the sheet put away
    pub fn accept(&mut self, news: ImportNews) -> Option<String> {
        match news {
            ImportNews::Reading { read, total } => self.phase = Phase::Reading { read, total },
            ImportNews::Matching { done, total } => self.phase = Phase::Matching { done, total },
            ImportNews::Finished(result) => {
                let note = match &result {
                    Ok(o) => format!("Imported \u{201c}{}\u{201d}: {} of {} songs found.", o.name, o.matched, o.read),
                    Err(e) => e.clone(),
                };
                self.phase = match result {
                    Ok(o) => Phase::Done(o),
                    Err(e) => Phase::Failed(e),
                };
                return (!self.open).then_some(note);
            }
        }
        None
    }

    fn recheck(&mut self) {
        let input = self.pasted.as_deref().unwrap_or(&self.link);
        self.found = import::detect(input);
    }
}

// opens the sheet, on the import still running or the last one's result if there is one
pub(super) fn open(shell: &mut Shell) {
    shell.sheet.close();
    let sheet = &mut shell.import_sheet;
    sheet.open = true;
    if matches!(sheet.phase, Phase::Done(_) | Phase::Failed(_)) {
        *sheet = ImportSheet { open: true, ..ImportSheet::default() };
    }
}

// for snapshots: the sheet open, with this link or song list already being imported
pub(super) fn open_with(shell: &mut Shell, input: Option<&str>) {
    open(shell);
    if let Some(input) = input {
        shell.import_sheet.link = input.to_string();
        shell.import_sheet.recheck();
        start(shell);
    }
}

fn start(shell: &mut Shell) {
    let sheet = &mut shell.import_sheet;
    let input = sheet.pasted.clone().unwrap_or_else(|| sheet.link.trim().to_string());
    sheet.phase = Phase::Reading { read: 0, total: None };
    shell.backend.import_playlist(input);
}

pub(super) fn draw(shell: &mut Shell, ui: &mut Ui, scene: &mut Scene, text_system: &mut TextSystem, w: f32, h: f32, time: f32) {
    let showing = shell.import_sheet.open;
    let open = ui.flag(id("import-sheet"), showing, if showing { 0.32 } else { 0.22 });
    if open < 0.001 {
        return;
    }
    if ui.clicked(id("im-scrim")) || ui.clicked(id("im-close")) || ui.clicked(id("im-done")) {
        shell.import_sheet.open = false;
    }
    if ui.clicked(id("im-paste")) {
        if let Some(clip) = crate::system::paste_text() {
            let sheet = &mut shell.import_sheet;
            // a link goes in the field; anything longer is a song list, kept whole
            if clip.trim().lines().count() > 1 {
                sheet.pasted = Some(clip);
                sheet.link.clear();
            } else {
                sheet.link = clip.trim().to_string();
                sheet.pasted = None;
            }
            sheet.recheck();
        }
    }
    if ui.clicked(id("im-clear-paste")) {
        shell.import_sheet.pasted = None;
        shell.import_sheet.recheck();
    }
    if ui.clicked(id("im-again")) {
        shell.import_sheet.phase = Phase::Idle;
    }
    if ui.clicked(id("im-open")) {
        if let Phase::Done(o) = &shell.import_sheet.phase {
            let opened = Opened { id: CollectionId::Playlist(o.playlist_id.clone()), title: o.name.clone(), cover: None };
            shell.import_sheet.open = false;
            shell.open(opened, None);
        }
    }

    let close = id("im-close");
    let close_lit = hover(ui, close);
    let head = row()
        .h(36.0)
        .align_center()
        .justify_between()
        .child(text("Import a playlist", bold(17.0, TEXT)))
        .child(row().id(close).size(32.0, 32.0).radius(16.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.08 * close_lit)).child(icon("close", 13.0, TEXT)));

    let phase = shell.import_sheet.phase.clone();
    let (body, height) = match phase {
        Phase::Idle | Phase::Failed(_) => {
            let failed = if let Phase::Failed(e) = &phase { Some(e.clone()) } else { None };
            idle_body(shell, ui, failed)
        }
        Phase::Reading { read, total } => busy_body(ui, time, "Reading the playlist", read, total),
        Phase::Matching { done, total } => busy_body(ui, time, "Finding the songs on YouTube Music", done, Some(total)),
        Phase::Done(o) => done_body(ui, &o),
    };

    scrim(ui, scene, text_system, id("im-scrim"), open, w, h);
    let height = height + 36.0 + PAD * 2.0 + 14.0;
    let rect = Rect::new(((w - WIDTH) * 0.5).max(16.0), ((h - height) * 0.5).max(16.0), WIDTH, height);
    ui.render(scene, text_system, panel(id("im-panel"), open, 0.0, WIDTH, height, PAD).child(col().w_full().gap(14.0).child(head).child(body)), rect);
}

fn primary<'a>(ui: &mut Ui, me: crate::ui::Id, label: &'static str, ready: bool) -> crate::ui::El<'a> {
    let lit = if ready { hover(ui, me) } else { 0.0 };
    let press = bounce(ui, me, 1.0, 0.97);
    row()
        .id(me)
        .h(BUTTON_H)
        .grow(1.0)
        .radius(BUTTON_H / 2.0)
        .center()
        .bg(if ready { Color::WHITE.with_alpha(0.9 + 0.1 * lit) } else { TILE })
        .scale(press)
        .child(text(label, bold(14.0, if ready { Color::BLACK } else { Color::WHITE.with_alpha(0.4) })))
}

fn secondary<'a>(ui: &mut Ui, me: crate::ui::Id, label: &'static str) -> crate::ui::El<'a> {
    let lit = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.97);
    row().id(me).h(BUTTON_H).grow(1.0).radius(BUTTON_H / 2.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.06 * lit)).scale(press).child(text(label, bold(14.0, TEXT)))
}

fn note<'a>(words: impl Into<std::borrow::Cow<'a, str>>, color: Color) -> crate::ui::El<'a> {
    text(words, font(12.5, color).line_height(1.4).lines(4)).w_full()
}

fn idle_body<'a>(shell: &mut Shell, ui: &mut Ui, failed: Option<String>) -> (crate::ui::El<'a>, f32) {
    let sheet = &mut shell.import_sheet;
    let mut body = col().w_full().gap(12.0);
    let mut height = 0.0;
    body = body.child(note("Paste a public Spotify or Apple Music playlist link. For Amazon Music, select the songs on the playlist page in a browser, copy them and paste them here.", TEXT_SECONDARY));
    height += 54.0;

    let input = if let Some(pasted) = &sheet.pasted {
        let lines = pasted.trim().lines().count();
        let clear = id("im-clear-paste");
        let lit = hover(ui, clear);
        row()
            .h(FIELD_H)
            .grow(1.0)
            .min_w(0.0)
            .px(14.0)
            .gap(10.0)
            .radius(16.0)
            .align_center()
            .bg(TILE)
            .child(icon("list", 15.0, TEXT_SECONDARY))
            .child(text(format!("Pasted text, {lines} lines"), font(13.5, TEXT).lines(1)).grow(1.0).min_w(0.0))
            .child(row().id(clear).size(24.0, 24.0).radius(12.0).center().bg(Color::WHITE.with_alpha(0.08 + 0.08 * lit)).child(icon("close", 10.0, TEXT)))
    } else {
        let (field, changed, submitted) = text_field(ui, id("im-link"), &mut sheet.link, TextFieldOpts { placeholder: "open.spotify.com/playlist/…", max_len: 400, height: FIELD_H, radius: 16.0, ..TextFieldOpts::default() });
        if changed {
            sheet.recheck();
        }
        if submitted && sheet.found.as_ref().is_some_and(|f| *f != Source::AmazonLink) {
            start(shell);
            return (col(), 0.0);
        }
        div().grow(1.0).min_w(0.0).child(field)
    };
    let sheet = &mut shell.import_sheet;
    let paste = id("im-paste");
    let lit = hover(ui, paste);
    body = body.child(
        row()
            .w_full()
            .gap(8.0)
            .align_center()
            .child(input)
            .child(row().id(paste).h(FIELD_H).px(16.0).radius(16.0).center().bg(Color::WHITE.with_alpha(0.09 + 0.08 * lit)).child(text("Paste", bold(13.0, TEXT)))),
    );
    height += FIELD_H + 12.0;

    let (status, color) = match (&sheet.found, &failed) {
        (_, Some(e)) => (e.clone(), WARN),
        (Some(Source::Spotify(_)), _) => ("A Spotify playlist.".into(), TEXT_SECONDARY),
        (Some(Source::Apple(_)), _) => ("An Apple Music playlist.".into(), TEXT_SECONDARY),
        (Some(Source::Text(t)), _) => (format!("{} {} to look for.", t.len(), if t.len() == 1 { "song" } else { "songs" }), TEXT_SECONDARY),
        (Some(Source::AmazonLink), _) => ("Amazon Music doesn't let apps read a playlist from its link. Copy the songs from the playlist page and paste them instead.".into(), WARN),
        (None, _) if sheet.link.trim().is_empty() && sheet.pasted.is_none() => (String::new(), TEXT_TERTIARY),
        (None, _) => ("That isn't a playlist link or a list of songs.".into(), TEXT_TERTIARY),
    };
    if !status.is_empty() {
        body = body.child(note(status, color));
        height += 38.0;
    }
    let ready = sheet.found.as_ref().is_some_and(|f| *f != Source::AmazonLink);
    let go = id("im-go");
    if ready && ui.clicked(go) {
        start(shell);
    }
    body = body.child(row().w_full().margin(6.0, 0.0, 0.0, 0.0).child(primary(ui, go, "Import", ready)));
    height += BUTTON_H + 18.0;
    (body, height)
}

fn busy_body<'a>(ui: &mut Ui, time: f32, label: &'static str, done: usize, total: Option<usize>) -> (crate::ui::El<'a>, f32) {
    let track_w = WIDTH - PAD * 2.0;
    let fraction = match total {
        Some(t) if t > 0 => (done as f32 / t as f32).clamp(0.0, 1.0),
        _ => 0.0,
    };
    let shown = ui.anim(id("im-progress"), fraction, 0.4, Curve::Ios);
    let count = match total {
        Some(t) => format!("{done} of {t}"),
        None if done > 0 => format!("{done} so far"),
        None => String::new(),
    };
    // with no total yet, a short band slides along so the sheet doesn't look stuck
    let bar = if total.is_some() {
        div().w(track_w * shown).h_full().radius(3.0).bg(Color::WHITE.with_alpha(0.9))
    } else {
        let x = ((time * 0.8).fract()) * (track_w + 80.0) - 80.0;
        div().w(80.0).h_full().radius(3.0).bg(Color::WHITE.with_alpha(0.7)).offset(x, 0.0)
    };
    ui.keep_moving();
    let body = col()
        .w_full()
        .gap(10.0)
        .child(row().w_full().justify_between().child(text(label, bold(14.0, TEXT))).child(text(count, font(13.0, TEXT_SECONDARY))))
        .child(div().w_full().h(6.0).radius(3.0).clip().bg(Color::WHITE.with_alpha(0.1)).child(bar))
        .child(note("You can close this. The import keeps going and says when it's done.", TEXT_TERTIARY));
    (body, 92.0)
}

fn done_body<'a>(ui: &mut Ui, o: &ImportOutcome) -> (crate::ui::El<'a>, f32) {
    let mut body = col().w_full().gap(10.0);
    let mut height = 0.0;
    body = body.child(
        row()
            .gap(12.0)
            .align_center()
            .child(row().size(40.0, 40.0).radius(20.0).center().bg(Color::WHITE.with_alpha(0.1)).child(icon("check", 16.0, TEXT)))
            .child(
                col()
                    .grow(1.0)
                    .min_w(0.0)
                    .gap(3.0)
                    .child(text(o.name.clone(), bold(15.0, TEXT).lines(1)))
                    .child(text(format!("{} of {} songs found on YouTube Music", o.matched, o.read), font(12.5, TEXT_SECONDARY).lines(1))),
            ),
    );
    height += 44.0;
    if o.missing > 0 {
        let why = match &o.stopped_by {
            Some(_) => format!("{} more {} couldn't be read from {}.", o.missing, if o.missing == 1 { "song" } else { "songs" }, o.service),
            None => format!("{} {} in this playlist {} available in your country.", o.missing, if o.missing == 1 { "song" } else { "songs" }, if o.missing == 1 { "isn't" } else { "aren't" }),
        };
        body = body.child(note(why, TEXT_TERTIARY));
        height += 22.0;
    }
    if !o.unmatched.is_empty() {
        let shown = o.unmatched.len().min(40);
        let rows = shown + usize::from(o.unmatched.len() > shown);
        let list_h = (rows as f32 * 22.0 - 6.0).min(140.0);
        let mut list = col().w_full().gap(6.0).scroll_y(id("im-unmatched")).h(list_h);
        for (i, t) in o.unmatched.iter().take(shown).enumerate() {
            let line = if t.artist.is_empty() { t.title.clone() } else { format!("{} \u{2014} {}", t.title, t.artist) };
            list = list.child(text(line, font(12.5, TEXT_SECONDARY).lines(1)).id(id_at("im-miss", i)));
        }
        if o.unmatched.len() > shown {
            list = list.child(text(format!("and {} more", o.unmatched.len() - shown), font(12.5, TEXT_TERTIARY)));
        }
        body = body
            .child(text("Not found", bold(12.5, TEXT_SECONDARY)).margin(6.0, 0.0, 0.0, 0.0))
            .child(div().w_full().p(12.0).radius(14.0).bg(TILE).child(list));
        height += list_h + 24.0 + 28.0;
    }
    body = body.child(row().w_full().gap(10.0).margin(8.0, 0.0, 0.0, 0.0).child(secondary(ui, id("im-done"), "Done")).child(primary(ui, id("im-open"), "Open playlist", true)));
    height += BUTTON_H + 18.0;
    (body, height)
}
