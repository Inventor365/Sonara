// Sonara Graphite: the app's colours, type, shapes and motion in one place, so every screen uses the same numbers
//
// Monochrome by design. Everything is a step on one graphite ramp, and colour comes from two places only:
// the artwork of whatever is playing, and Sonara's red, kept for the few things that mean "this is on / this is
// you" (a selected switch, the live progress, the mark). Glass is darker and less saturated than a frosted look,
// so artwork reads through it without tinting the text.

// the whole palette is here even where nothing native uses a colour yet
#![allow(dead_code)]

use crate::gfx::{Color, TextStyle, Weight};

// the graphite ramp, darkest first
pub const BG: Color = Color::hex(0x060607);
pub const PANEL: Color = Color::hex(0x101013);
pub const SURFACE: Color = Color::hex(0x1a1a1f);
pub const SURFACE_RAISED: Color = Color::hex(0x24242a);
pub const HAIRLINE: Color = Color::WHITE.with_alpha(0.08);
pub const SWITCH_ON: Color = Color::hex(0x2e2e35);

pub const TEXT: Color = Color::WHITE;
pub const TEXT_SECONDARY: Color = Color::WHITE.with_alpha(0.66);
pub const TEXT_TERTIARY: Color = Color::WHITE.with_alpha(0.40);

// sonara's red, from the mark; used sparingly
pub const ACCENT: Color = Color::hex(0xff2d55);
pub const ACCENT_SOFT: Color = Color::hex(0xff2d55).with_alpha(0.18);

// glass: a heavy blur, barely more saturation than the artwork itself, and a cool graphite tint
pub const GLASS_BLUR: f32 = 52.0;
pub const GLASS_SATURATION: f32 = 1.45;
pub const GLASS_TINT: Color = Color::rgba(16.0 / 255.0, 16.0 / 255.0, 20.0 / 255.0, 0.70);

// shapes: cards and the player's cover share one radius, pills are fully round
pub const RADIUS_CARD: f32 = 14.0;
pub const RADIUS_PANEL: f32 = 22.0;
pub const RADIUS_COVER: f32 = 16.0;

// sonara's sidebar, a floating glass panel with labelled rows the way apple music lays its library out, and the page starts past it
pub const RAIL_X: f32 = 8.0;
pub const RAIL_W: f32 = 216.0;
pub const CONTENT_X: f32 = RAIL_X + RAIL_W + 28.0;
pub const CONTENT_X_RAIL_HIDDEN: f32 = 32.0;
// the player bar across the top, glass the page scrolls under, with the transport, the song's display and the volume
pub const BAR_Y: f32 = 8.0;
pub const BAR_H: f32 = 52.0;
pub const BAR_BOTTOM: f32 = BAR_Y + BAR_H;
pub const RIGHT_PANE_W: f32 = 340.0;
pub const GUTTER: f32 = 32.0;

// motion, in seconds: hover and colour fades, a press, a panel or sheet opening, and a page change
pub const HOVER: f32 = 0.16;
pub const MOTION_PRESS: f32 = 0.12;
pub const MOTION_PANEL: f32 = 0.32;
pub const MOTION_PAGE: f32 = 0.42;

// body text is inter semibold at 13px, and every other size scales from it
pub fn font(size: f32, color: Color) -> TextStyle {
    TextStyle::new(size, Weight::SemiBold, color)
}

pub fn bold(size: f32, color: Color) -> TextStyle {
    TextStyle::new(size, Weight::Bold, color)
}

// sonara's display face (sora extra bold) for titles: page names, the hero, the song in the player
pub fn display(size: f32, color: Color) -> TextStyle {
    TextStyle::new(size, Weight::Display, color).tracking(-0.02)
}
