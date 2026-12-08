// sonara's player bar across the top, the apple music toolbar: the sidebar toggle and the transport on the left, the
// song's display in the middle (its cover, title and artist, and the progress along its foot), and the volume, lyrics and
// queue on the right. it's glass, so the page scrolling under it shows through

use super::{Metrics, PaneTab, Shell};
use crate::gfx::{Color, Rect, Scene, TextSystem};
use crate::theme::{font, ACCENT, GLASS_BLUR, GLASS_SATURATION, GLASS_TINT, SURFACE, TEXT, TEXT_SECONDARY};
use crate::transport::{play_glyph, skip_glyph};
use crate::ui::{col, div, icon, id, image, row, text, El, Id, Ui};
use crate::widgets::{bounce, hover};

const LCD_H: f32 = 40.0;
const BUTTON: f32 = 30.0;

pub(super) fn draw(shell: &mut Shell, ui: &mut Ui, scene: &mut Scene, text_system: &mut TextSystem, bar: Rect, m: &Metrics) {
    // narrow windows keep the transport and the display, and leave shuffle, repeat and the volume to the full player
    let roomy = bar.w >= 760.0;
    let glass = div().radius(16.0).glass(GLASS_BLUR, GLASS_SATURATION).bg(GLASS_TINT).stroke(0.75, Color::WHITE.with_alpha(0.07)).shadow(10.0, 28.0, Color::BLACK.with_alpha(0.4));
    ui.render(scene, text_system, glass, bar);

    // the left: the sidebar toggle, then shuffle, back, play, forward and repeat
    let toggle = id("corner-toggle");
    let toggle_lit = hover(ui, toggle);
    let toggle_btn = row()
        .id(toggle)
        .size(BUTTON, BUTTON)
        .radius(BUTTON * 0.5)
        .center()
        .no_shrink()
        .margin(0.0, 6.0, 0.0, 0.0)
        .bg(Color::WHITE.with_alpha(0.1 * toggle_lit))
        .scale(bounce(ui, toggle, 1.0, 0.9))
        .child(icon(if shell.sidebar_open { "sidebar" } else { "sidebarExpand" }, 16.0, Color::WHITE.with_alpha(0.72 + 0.28 * toggle_lit)));
    let play_id = id("pill-play");
    let play_lit = hover(ui, play_id);
    let play_button = row()
        .id(play_id)
        .size(34.0, 34.0)
        .radius(17.0)
        .center()
        .no_shrink()
        .bg(Color::WHITE.with_alpha(0.11 * play_lit))
        .scale(bounce(ui, play_id, 1.06, 0.88))
        .child(play_glyph(ui, play_id, shell.playing(), (14.0, 16.0), Color::WHITE));
    let mut left = row().gap(2.0).align_center().no_shrink().child(toggle_btn);
    if roomy {
        left = left.child(mode_button(ui, id("pill-shuffle"), "shuffle", shell.shuffle, false));
    }
    left = left.child(skip_button(ui, id("pill-prev"), true)).child(play_button).child(skip_button(ui, id("pill-next"), false));
    if roomy {
        left = left.child(mode_button(ui, id("pill-repeat"), "repeat", shell.repeat, false));
    }
    let left_w = if roomy { 6.0 + BUTTON + 6.0 + BUTTON * 4.0 + 34.0 + 2.0 * 5.0 } else { 6.0 + BUTTON + 6.0 + BUTTON * 2.0 + 34.0 + 2.0 * 3.0 };
    ui.render(scene, text_system, left.pad(0.0, 0.0, 0.0, 8.0), Rect::new(bar.x, bar.y, left_w + 8.0, bar.h));

    // the right: the volume, then the lyrics and the queue, lit while their pane is open
    let pane = shell.pane;
    let pane_on = |tab: PaneTab| pane == Some(tab);
    let mut right = row().gap(2.0).align_center().justify_end().no_shrink();
    let vol_w = if bar.w >= 1000.0 { 92.0 } else { 64.0 };
    if roomy {
        right = right.child(super::volume::mini(shell, ui, vol_w).margin(0.0, 10.0, 0.0, 0.0));
    }
    right = right
        .child(mode_button(ui, id("pill-lyrics"), "lyrics", false, pane_on(PaneTab::Lyrics)))
        .child(mode_button(ui, id("pill-queue"), "queue", false, pane_on(PaneTab::Queue)));
    let right_w = if roomy { 14.0 + 8.0 + vol_w + 10.0 + BUTTON * 2.0 + 2.0 * 2.0 } else { BUTTON * 2.0 + 2.0 };
    ui.render(scene, text_system, right.pad(0.0, 10.0, 0.0, 0.0), Rect::new(bar.right() - right_w - 10.0, bar.y, right_w + 10.0, bar.h));

    // the display sits in the middle of the bar, narrower when the window is
    let room = bar.w - left_w - right_w - 8.0 - 10.0 - 32.0;
    let lcd_w = room.min(560.0).max(160.0);
    let lcd_x = (bar.x + (bar.w - lcd_w) * 0.5).max(bar.x + left_w + 8.0 + 16.0).min(bar.right() - right_w - 10.0 - 16.0 - lcd_w);
    let lcd = Rect::new(lcd_x, bar.y + (bar.h - LCD_H) * 0.5, lcd_w, LCD_H);
    let display = display(shell, ui, scene.scale(), m);
    ui.render(scene, text_system, display, lcd);
}

// the song's display, its cover at the left edge, the title and artist centred, and the progress line along its foot
fn display<'a>(shell: &mut Shell, ui: &mut Ui, scale: f32, _m: &Metrics) -> El<'a> {
    let song = shell.current.clone();
    let cover = song.as_ref().and_then(|s| shell.covers(scale).get(&s.thumbnail, LCD_H, LCD_H));
    let (title, artist, title_color) = match &song {
        Some(s) => {
            let album = s.album.as_ref().map(|a| a.name.clone()).unwrap_or_default();
            let artists = s.artist_names();
            (s.title.clone(), if album.is_empty() { artists } else { format!("{artists} — {album}") }, TEXT)
        }
        None => ("Sonara".to_string(), "Nothing playing".to_string(), TEXT_SECONDARY),
    };
    let art = match cover {
        Some(c) => image(c).size(LCD_H, LCD_H),
        None => row().size(LCD_H, LCD_H).center().no_shrink().bg(SURFACE).child(icon("music", 16.0, TEXT_SECONDARY)),
    };
    // while the song is still arriving the cover dims and breathes instead of showing a spinner
    let breath = ui.flag(id("pill-buffering"), shell.buffering(), 0.3);
    let pulse = 0.5 + 0.5 * (ui.time() * 4.0).sin();
    let art = div()
        .size(LCD_H, LCD_H)
        .no_shrink()
        .clip()
        .child(art)
        .child(div().absolute(Some(0.0), Some(0.0), Some(0.0), Some(0.0)).bg(Color::BLACK.with_alpha(breath * (0.3 + 0.25 * pulse))));

    let chip_id = id("pill-chip");
    let chip_lit = hover(ui, chip_id);
    let chip = row()
        .id(chip_id)
        .grow(1.0)
        .min_w(0.0)
        .h_full()
        .align_center()
        .child(art)
        .child(
            col()
                .grow(1.0)
                .min_w(0.0)
                .align_center()
                .gap(1.0)
                .pad(0.0, 10.0, 3.0, 10.0)
                .child(text(title, font(12.5, title_color).lines(1)).min_w(0.0))
                .child(text(artist, font(11.0, Color::WHITE.with_alpha(0.56 + 0.12 * chip_lit)).lines(1)).min_w(0.0)),
        );

    // the line is thin until the pointer comes near, and a click on it jumps there
    let duration = shell.duration();
    let progress = if duration > 0.0 { (shell.position() / duration) as f32 } else { 0.0 };
    let seek = id("pill-seek");
    let thick = 2.5 + 1.5 * hover(ui, seek);
    let line = div().absolute(None, Some(0.0), Some(0.0), Some(0.0)).h(thick).bg(Color::WHITE.with_alpha(0.1)).child(
        div().absolute(Some(0.0), None, Some(0.0), Some(0.0)).w_pct(progress.clamp(0.0, 1.0)).bg(Color::WHITE.with_alpha(0.8)),
    );
    let foot = div().id(seek).absolute(None, Some(0.0), Some(0.0), Some(LCD_H)).h(8.0).child(line);

    row()
        .id(id("pill-body"))
        .h(LCD_H)
        .w_full()
        .radius(9.0)
        .bg(Color::BLACK.with_alpha(0.22 - 0.06 * chip_lit))
        .stroke(0.75, Color::WHITE.with_alpha(0.08))
        .clip()
        .scale(bounce(ui, chip_id, 1.0, 0.985))
        .child(chip)
        .child(foot)
}

// shuffle, repeat, lyrics and queue: red while they're on, a soft disc while their pane is open, a lighter one under the pointer
fn mode_button<'a>(ui: &mut Ui, me: Id, name: &'static str, on: bool, pane: bool) -> El<'a> {
    let h = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.88);
    let tint = if on { ACCENT } else { Color::WHITE.with_alpha(if pane { 1.0 } else { 0.7 + 0.3 * h }) };
    row()
        .id(me)
        .size(BUTTON, BUTTON)
        .radius(BUTTON * 0.5)
        .center()
        .no_shrink()
        .bg(Color::WHITE.with_alpha(if pane { 0.16 } else { 0.1 * h }))
        .scale(press)
        .child(icon(name, 14.0, tint))
}

// back and forward, the triangles run one step per press on a disc that lights under the pointer
fn skip_button<'a>(ui: &mut Ui, me: Id, backwards: bool) -> El<'a> {
    let lit = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.88);
    let pressed = ui.clicked(me);
    let glyph = skip_glyph(ui, me, backwards, pressed, (17.0, 12.0), Color::WHITE.with_alpha(0.78 + 0.22 * lit));
    row().id(me).size(BUTTON, BUTTON).radius(BUTTON * 0.5).center().no_shrink().bg(Color::WHITE.with_alpha(0.1 * lit)).scale(press).child(glyph)
}
