// the onboarding hero: Sonara's mark, large, floating slowly over a soft glow that breathes in the accent
// (this replaces the animated character the Mochy Desktop code drew here; Sonara has no mascot)

use crate::gfx::{Color, Gpu, ImageId, Layer, Rect, Renderer, Scene};
use std::f32::consts::TAU;

// the box the onboarding lays the hero out in, as a frame of these proportions
pub(crate) const FRAME_WIDTH: f32 = 1000.0;
pub(crate) const FRAME_HEIGHT: f32 = 1300.0;

const MARK_BYTES: &[u8] = include_bytes!("../../assets/onboarding/sonara_mark.png");
// one slow breath, long enough that the motion reads as calm rather than busy
const LOOP_SECS: f32 = 7.0;

pub(crate) struct MarkTextures {
    mark: ImageId,
}

impl MarkTextures {
    pub(crate) fn load(gpu: &Gpu, renderer: &mut Renderer) -> Option<Self> {
        let img = image::load_from_memory(MARK_BYTES).ok()?.to_rgba8();
        let (w, h) = img.dimensions();
        let mut rgba = img.into_raw();
        premultiply(&mut rgba);
        Some(Self { mark: renderer.upload_image_premul(gpu, w, h, &rgba) })
    }

    pub(crate) fn dispose(self, renderer: &mut Renderer) {
        renderer.remove_image(self.mark);
    }
}

#[derive(Default)]
pub(crate) struct MarkMotion;

impl MarkMotion {
    // the mark sits in the upper part of the frame with the glow behind it; still when motion is off
    pub(crate) fn draw(&mut self, scene: &mut Scene, tex: &MarkTextures, bounds: Rect, t: f32, animated: bool, opacity: f32) {
        if opacity <= 0.001 {
            return;
        }
        let turn = if animated { TAU * (t / LOOP_SECS) } else { 0.0 };
        let size = bounds.w.min(bounds.h * 0.62) * 0.62;
        let cx = bounds.x + bounds.w * 0.5;
        let cy = bounds.y + bounds.h * 0.42;
        let float_y = if animated { turn.sin() * 8.0 } else { 0.0 };
        let breath = if animated { 0.5 + 0.5 * (turn * 1.0).sin() } else { 0.6 };

        // the glow: one wide accent disc, blurred hard so it reads as light rather than a shape
        let glow = size * (1.25 + 0.08 * breath);
        let glow_rect = Rect::new(cx - glow * 0.5, cy - glow * 0.5 + float_y, glow, glow);
        scene.push_layer(Layer::new(glow_rect.inset(-glow * 0.4)).blur(glow * 0.32).opacity(opacity * (0.50 + 0.25 * breath)));
        scene.fill(glow_rect, glow * 0.5, Color::hex(0xff2d55));
        scene.pop_layer();

        let rect = Rect::new(cx - size * 0.5, cy - size * 0.5 + float_y, size, size);
        scene.image(tex.mark, rect, size * 0.22, opacity);
    }
}

fn premultiply(rgba: &mut [u8]) {
    for px in rgba.chunks_exact_mut(4) {
        let a = px[3] as u32;
        if a == 255 {
            continue;
        }
        for c in &mut px[..3] {
            *c = ((*c as u32 * a + 127) / 255) as u8;
        }
    }
}

#[cfg(test)]
mod tests {
    #[test]
    fn the_mark_decodes() {
        assert!(image::load_from_memory(super::MARK_BYTES).is_ok());
    }
}
