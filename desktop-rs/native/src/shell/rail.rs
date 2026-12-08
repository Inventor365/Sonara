// sonara's sidebar, laid out the way apple music lays out its library: the mark, a search field, labelled rows for
// home, library and local files, then liked songs and listen together, your playlists, and settings with you at the foot.
// it floats as a glass panel over the page, so covers scrolling under it tint it the way they do the player bar

use super::{Metrics, Shell, Tab};
use crate::gfx::{Color, Rect, Scene, TextSystem};
use crate::theme::{bold, font, ACCENT, GLASS_BLUR, GLASS_SATURATION, RAIL_W, RAIL_X, TEXT, TEXT_SECONDARY, TEXT_TERTIARY};
use crate::ui::{col, div, icon, id, id_at, row, text, El, Id, Ui};
use crate::widgets::{bounce, hover};

// the panel's own glass is a little more see-through than the bar's
const RAIL_TINT: Color = Color::rgba(18.0 / 255.0, 18.0 / 255.0, 21.0 / 255.0, 0.72);
const ROW_H: f32 = 32.0;
// how many of your playlists the sidebar lists before the library takes over
const PLAYLISTS_SHOWN: usize = 40;

// the playlists the sidebar lists, pinned ones first, as indexes into the library's own list
pub(super) fn playlist_order(snap: &sonara_core::library::LibrarySnapshot) -> Vec<usize> {
    let mut order: Vec<usize> = (0..snap.playlists.len()).collect();
    order.sort_by_key(|&i| !snap.playlists[i].is_pinned);
    order.truncate(PLAYLISTS_SHOWN);
    order
}

// the sidebar slid open by `open`, it comes in from the left and fades as it goes
pub(super) fn sidebar(shell: &mut Shell, ui: &mut Ui, scene: &mut Scene, text_system: &mut TextSystem, m: &Metrics, open: f32) {
    let rect = Rect::new(RAIL_X, RAIL_X, RAIL_W, m.height - RAIL_X * 2.0);
    // the mac's traffic lights sit in the panel's top corner, so the mark goes under them there
    let head_top = if shell.mac { 40.0 } else { 14.0 };

    let logo = id("corner-logo");
    let logo_scale = bounce(ui, logo, 1.04, 0.96);
    let head = row()
        .id(logo)
        .gap(9.0)
        .align_center()
        .pad(head_top, 10.0, 12.0, 12.0)
        .scale(logo_scale)
        .child(icon("sonara", 22.0, ACCENT))
        .child(text("Sonara", bold(17.0, TEXT).tracking(-0.02)));

    // the search field is a doorway to the search page, where the real field takes the typing
    let search = id("nav-search");
    let search_lit = hover(ui, search);
    let on_search = shell.tab == Tab::Search;
    let field = row()
        .id(search)
        .h(30.0)
        .gap(7.0)
        .align_center()
        .px(10.0)
        .margin(0.0, 0.0, 10.0, 0.0)
        .radius(9.0)
        .bg(Color::WHITE.with_alpha(0.07 + 0.04 * search_lit))
        .stroke(0.75, Color::WHITE.with_alpha(if on_search { 0.22 } else { 0.06 }))
        .child(icon("search", 14.0, TEXT_SECONDARY))
        .child(text("Search", font(13.0, TEXT_TERTIARY)));

    let tab = shell.tab;
    let routed = shell.route.is_some() || shell.artist.is_some();
    let here = |t: Tab| tab == t && !routed;
    let main_rows = col()
        .w_full()
        .gap(2.0)
        .child(nav_row(ui, id("nav-home"), if here(Tab::Home) { "homeFilled" } else { "home" }, "Home", here(Tab::Home)))
        .child(nav_row(ui, id("nav-library"), if here(Tab::Library) { "libraryFilled" } else { "library" }, "Library", here(Tab::Library)))
        .child(nav_row(ui, id("nav-local"), if here(Tab::Local) { "folderFilled" } else { "folder" }, "Local files", here(Tab::Local)));

    let in_party = shell.in_party();
    let library_rows = col()
        .w_full()
        .gap(2.0)
        .child(section("Library", None))
        .child(nav_row(ui, id("rail-liked"), "heartFilled", "Liked songs", false))
        .child(nav_row(ui, id("rail-party"), "group", if in_party { "Listening together" } else { "Listen together" }, in_party));

    // your playlists, the ones you pinned first, then the rest as the library keeps them
    let mut playlists = col().w_full().gap(2.0).child(section("Playlists", Some(id("rail-new"))));
    if let Some(snap) = shell.library.snapshot() {
        for (shown, i) in playlist_order(snap).into_iter().enumerate() {
            let p = &snap.playlists[i];
            let open_here = shell.route.as_ref().is_some_and(|r| matches!(&r.opened.id, crate::backend::CollectionId::Playlist(pid) if *pid == p.id));
            playlists = playlists.child(nav_row(ui, id_at("side-pl", shown), "playlistPlay", &p.name, open_here));
        }
        if snap.playlists.is_empty() {
            playlists = playlists.child(text("Playlists you make show up here.", font(12.0, TEXT_TERTIARY).lines(2)).margin(2.0, 10.0, 0.0, 10.0));
        }
    }

    let middle = col()
        .scroll_y(id("rail-scroll"))
        .grow(1.0)
        .min_h(0.0)
        .w_full()
        .gap(14.0)
        .pad(0.0, 0.0, 10.0, 0.0)
        .child(main_rows)
        .child(library_rows)
        .child(playlists);

    let profile = shell.profiles.active().map(|p| p.name.clone()).filter(|n| !n.trim().is_empty()).unwrap_or_else(|| "You".to_string());
    let initial = profile.chars().next().map(|c| c.to_uppercase().to_string()).unwrap_or_default();
    let me = id("rail-profile");
    let me_lit = hover(ui, me);
    let you = row()
        .id(me)
        .h(40.0)
        .gap(9.0)
        .align_center()
        .px(6.0)
        .radius(10.0)
        .bg(Color::WHITE.with_alpha(0.07 * me_lit))
        .child(
            row()
                .size(28.0, 28.0)
                .radius(14.0)
                .center()
                .no_shrink()
                .bg_vertical(Color::rgba(0.894, 0.894, 0.91, 0.96), Color::rgba(0.569, 0.569, 0.596, 0.92))
                .child(text(initial, bold(12.5, Color::rgba(0.06, 0.06, 0.07, 0.9)))),
        )
        .child(text(profile, font(13.0, TEXT).lines(1)).min_w(0.0).grow(1.0));
    let footer = col()
        .w_full()
        .gap(2.0)
        .pad(8.0, 0.0, 0.0, 0.0)
        .child(div().h(1.0).w_full().margin(0.0, 0.0, 8.0, 0.0).bg(Color::WHITE.with_alpha(0.07)))
        .child(nav_row(ui, id("rail-settings"), "settings", "Settings", shell.settings_ui.open))
        .child(you);

    let panel = col()
        .pad(0.0, 8.0, 8.0, 8.0)
        .radius(18.0)
        .glass(GLASS_BLUR, GLASS_SATURATION)
        .bg(RAIL_TINT)
        .stroke(0.75, Color::WHITE.with_alpha(0.08))
        .shadow(14.0, 36.0, Color::BLACK.with_alpha(0.42))
        .clip()
        .opacity(open)
        .offset(-24.0 * (1.0 - open), 0.0)
        .child(head)
        .child(field)
        .child(middle)
        .child(footer);
    ui.render(scene, text_system, panel, rect);
}

// a labelled row, the icon in sonara's red and a grey pill behind it when it's the page you're on
fn nav_row<'a>(ui: &mut Ui, me: Id, glyph: &'static str, label: &str, selected: bool) -> El<'a> {
    let h = hover(ui, me);
    let press = bounce(ui, me, 1.0, 0.98);
    let tint = if selected { ACCENT } else { Color::WHITE.with_alpha(0.72 + 0.28 * h) };
    row()
        .id(me)
        .h(ROW_H)
        .w_full()
        .gap(10.0)
        .align_center()
        .px(10.0)
        .radius(9.0)
        .no_shrink()
        .bg(Color::WHITE.with_alpha(if selected { 0.12 } else { 0.06 * h }))
        .scale(press)
        .child(icon(glyph, 16.0, tint))
        .child(text(label.to_string(), font(13.0, if selected { TEXT } else { Color::WHITE.with_alpha(0.84 + 0.16 * h) }).lines(1)).min_w(0.0).grow(1.0))
}

// a small grey heading over a group of rows, with a plus beside it for the playlists
fn section<'a>(label: &'static str, add: Option<Id>) -> El<'a> {
    let mut head = row().h(24.0).w_full().justify_between().align_center().pad(6.0, 6.0, 2.0, 10.0).child(text(label, bold(11.0, TEXT_TERTIARY)));
    if let Some(me) = add {
        head = head.child(row().id(me).size(22.0, 22.0).radius(11.0).center().child(icon("plus", 12.0, TEXT_SECONDARY)));
    }
    head
}
