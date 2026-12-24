#!/usr/bin/env python3
"""Renders the Christmas theme's backplates: Christmas Eve, a few minutes to midnight.

    python3 scripts/christmas/render_backplates.py [out_dir]

Writes two WebP files (default: sharedUi/src/commonMain/composeResources/drawable/):

    christmas_eve_sky.webp     opaque: deep night, faint stars, the moon high in the middle, a warm
                               glow on the horizon where the village is
    christmas_eve_land.webp    with alpha: three ridges of snowy pines in thinning mist, a cabin
                               with lit windows, moonlit snow in front, big pines framing the sides

Everything is procedural and seeded, so the art is original and reproducible (CC0, see
app/src/main/assets/licenses/CHRISTMAS-ARTWORK.txt). The app draws, back to front: sky, live
stars, the sleigh crossing the moon, the landscape, the cabin windows' flicker, the snow and the
fairy lights. So the sky carries only what never moves, and the land is cut out so the sleigh
flies behind the trees.

Same size as Winter's plates, so the scene keeps its aspect: 1080 x 1380 (460 dp at 3x).
The live layers read the landmarks below (MOON, CABIN_WINDOWS) from ChristmasScene.kt: keep them
in step.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter

W, H = 1080, 1380
SS = 2  # supersampling for the vector parts
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "../../sharedUi/src/commonMain/composeResources/drawable")

# Landmarks, as shares of the plate. ChristmasScene.kt carries the same numbers.
MOON = (0.575, 0.118, 0.045)           # centre x, centre y, radius (of the width): between the Replay pill and the top-right buttons
CABIN = (0.255, 0.735)                 # foot centre x, ground y
CABIN_WINDOWS = [(0.232, 0.712), (0.281, 0.712)]


def rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


def vgradient(stops, height=H, width=W):
    ys = np.linspace(0, 1, height)
    out = np.zeros((height, 3))
    for (p0, c0), (p1, c1) in zip(stops, stops[1:]):
        m = (ys >= p0) & (ys <= p1)
        t = ((ys[m] - p0) / max(p1 - p0, 1e-6))[:, None]
        t = t * t * (3 - 2 * t)
        out[m] = rgb(c0) * (1 - t) + rgb(c1) * t
    return np.repeat(out[:, None, :], width, axis=1)


def value_noise(shape, scale, rng):
    gh, gw = int(shape[0] / scale) + 3, int(shape[1] / scale) + 3
    grid = rng.random((gh, gw))
    ys, xs = np.arange(shape[0]) / scale, np.arange(shape[1]) / scale
    y0, x0 = ys.astype(int), xs.astype(int)
    fy, fx = ys - y0, xs - x0
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    a, b = grid[y0][:, x0], grid[y0][:, x0 + 1]
    c, d = grid[y0 + 1][:, x0], grid[y0 + 1][:, x0 + 1]
    top = a + (b - a) * fx[None, :]
    bot = c + (d - c) * fx[None, :]
    return top + (bot - top) * fy[:, None]


def fbm(shape, scale, octaves, rng):
    total, amp, norm = np.zeros(shape), 1.0, 0.0
    for o in range(octaves):
        total += amp * value_noise(shape, max(scale / 2 ** o, 1.5), rng)
        norm += amp
        amp *= 0.5
    return total / norm


def glow(img, cx, cy, radius, color, strength):
    ys, xs = np.mgrid[0:H, 0:W]
    d = np.sqrt((xs - cx) ** 2 + (ys - cy) ** 2) / radius
    f = np.exp(-d * d) * strength
    img += f[:, :, None] * rgb(color)[None, None, :]


# ---------------------------------------------------------------- sky

def sky(rng):
    img = vgradient([
        (0.00, "#02060D"),
        (0.30, "#06111F"),
        (0.55, "#0C1C30"),
        (0.70, "#1A2638"),
        (1.00, "#1A2236"),
    ])
    # A faint haze band, so the sky isn't one flat gradient.
    haze = fbm((H, W), 260, 4, rng)
    img += (haze[:, :, None] - 0.5) * 0.035 * rgb("#7F9CC8")[None, None, :]
    # The village's light on the low cloud, warm, left of centre behind the cabin.
    glow(img, W * 0.27, H * 0.70, W * 0.42, "#FF9D52", 0.10)
    glow(img, W * 0.27, H * 0.72, W * 0.18, "#FFC27A", 0.08)
    # Faint stars; the bright ones are live (ChristmasScene).
    for _ in range(900):
        x, y = rng.integers(0, W), int(rng.random() ** 1.6 * H * 0.62)
        b = rng.random() ** 3 * 0.45 + 0.05
        img[y, x] += b * rgb("#DCE6FF")
    img = np.clip(img, 0, 1)
    # The moon: a soft halo, a wide bloom and a disc with faint maria.
    mx, my, mr = MOON[0] * W, MOON[1] * H, MOON[2] * W
    glow(img, mx, my, mr * 7.0, "#9DB7E6", 0.16)
    glow(img, mx, my, mr * 2.6, "#F4EBD8", 0.22)
    ys, xs = np.mgrid[0:H, 0:W]
    d = np.sqrt((xs - mx) ** 2 + (ys - my) ** 2)
    disc = np.clip((mr - d) / 1.6, 0, 1)
    maria = fbm((H, W), mr * 0.55, 3, rng)
    face = rgb("#FFF6E6")[None, None, :] * (0.88 + 0.12 * maria[:, :, None])
    shade = np.clip((xs - mx + mr * 0.2) / (mr * 2.4), 0, 1)[:, :, None]  # a touch darker to the right
    face = face * (1 - 0.10 * shade)
    img = img * (1 - disc[:, :, None]) + face * disc[:, :, None]
    return np.clip(img, 0, 1)


# ---------------------------------------------------------------- pines

def pine(draw, cx, base, height, width, body, snow, rng, tiers=None):
    """A spruce, branch by branch: drooping boughs that lengthen toward the foot, twigs hanging
    under them, and snow lying in clumps on their upper sides rather than outlining them."""
    tiers = tiers or max(9, int(height / (width * 0.11)))
    top = base - height
    trunk_w = max(width * 0.035, 1.0)
    draw.polygon([(cx - trunk_w, base), (cx - trunk_w * 0.4, top + height * 0.1),
                  (cx + trunk_w * 0.4, top + height * 0.1), (cx + trunk_w, base)], fill=body)
    # The leader at the top.
    draw.polygon([(cx, top - height * 0.02), (cx - width * 0.05, top + height * 0.08),
                  (cx + width * 0.05, top + height * 0.08)], fill=body)
    for i in range(tiers):
        f = (i + 1) / tiers
        y = top + height * (0.04 + 0.86 * f ** 0.95)
        for side in (-1, 1):
            length = width * 0.5 * (0.18 + 0.82 * f) * (0.78 + rng.random() * 0.3)
            droop = length * (0.28 + rng.random() * 0.18)
            thick = height * 0.022 * (0.6 + 0.6 * f)
            tip = (cx + side * length, y + droop)
            draw.polygon([(cx, y - thick * 1.4), tip, (cx, y + thick)], fill=body)
            # Twigs hanging under the bough, a ragged lower edge.
            for k in range(1, 6):
                u = k / 6
                bx, by = cx + side * length * u, y + droop * u
                tw = length * (0.10 + rng.random() * 0.06)
                draw.polygon([(bx - side * tw * 0.4, by), (bx + side * tw * 0.3, by + tw * (0.7 + rng.random() * 0.5)),
                              (bx + side * tw * 0.6, by)], fill=body)
            if snow is not None:
                # Clumps along the upper side, more toward the tip; some boughs bare.
                for k in range(2, 7):
                    if rng.random() < 0.38:
                        continue
                    u = k / 7
                    sx, sy = cx + side * length * u, y + droop * u - thick * (1.1 - 0.5 * u)
                    rx = length * (0.07 + rng.random() * 0.07)
                    ry = thick * (0.30 + rng.random() * 0.22)
                    # Lying along the bough's slope: a flat lens, not a ball.
                    slope = droop / max(length, 1e-3)
                    pts = []
                    for a in range(14):
                        t = a / 13 * math.pi
                        ex, ey = -math.cos(t) * rx, -math.sin(t) * ry
                        pts.append((sx + ex, sy + ey + side * ex * slope))
                    for a in range(14):
                        t = a / 13 * math.pi
                        ex, ey = math.cos(t) * rx, math.sin(t) * ry * 0.35
                        pts.append((sx + ex, sy + ey + side * ex * slope))
                    draw.polygon(pts, fill=snow)


def ridge_line(rng, y_share, amp, scale):
    xs = np.arange(W * SS)
    n = fbm((1, W * SS), scale * SS, 4, rng)[0]
    return (y_share * H + (n - 0.5) * 2 * amp * H) * SS


def forest(img_rgba, rng, y_share, amp, count, h_range, body, snow, mist, hill, blur=0.0):
    """A ridge: the hill, its pines and mist that fades it into the sky."""
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    line = ridge_line(rng, y_share, amp, 300)
    hill_poly = [(x, line[x]) for x in range(0, W * SS, 4)] + [(W * SS, H * SS), (0, H * SS)]
    d.polygon(hill_poly, fill=hill)
    xs = np.sort(rng.random(count)) * W * SS
    for x in xs:
        xi = int(min(max(x, 0), W * SS - 1))
        hgt = (h_range[0] + rng.random() * (h_range[1] - h_range[0])) * H * SS
        pine(d, x, line[xi] + hgt * 0.06, hgt, hgt * (0.42 + rng.random() * 0.12), body, snow, rng)
    layer = layer.resize((W, H), Image.LANCZOS)
    if blur:
        layer = layer.filter(ImageFilter.GaussianBlur(blur))
    if mist:
        arr = np.asarray(layer).astype(np.float64) / 255.0
        ys = np.linspace(0, 1, H)[:, None]
        m = np.clip((ys - (y_share - 0.02)) / 0.10, 0, 1) * mist  # mist at the ridge's feet
        tint = rgb("#41556F")
        arr[:, :, :3] = arr[:, :, :3] * (1 - m[:, :, None]) + tint * m[:, :, None]
        layer = Image.fromarray((arr * 255).astype(np.uint8), "RGBA")
    img_rgba.alpha_composite(layer)


def cabin(img_rgba):
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, gy = CABIN[0] * W * SS, CABIN[1] * H * SS
    bw, bh = 0.105 * W * SS, 0.040 * H * SS
    wall = (24, 16, 14, 255)
    d.rectangle([cx - bw / 2, gy - bh, cx + bw / 2, gy], fill=wall)
    # The roof, with a deep cap of snow and a chimney.
    roof_h = bh * 0.95
    d.polygon([(cx - bw * 0.62, gy - bh), (cx, gy - bh - roof_h), (cx + bw * 0.62, gy - bh)], fill=(18, 12, 12, 255))
    d.polygon([(cx - bw * 0.66, gy - bh + 2 * SS), (cx, gy - bh - roof_h - 5 * SS), (cx + bw * 0.66, gy - bh + 2 * SS),
               (cx + bw * 0.58, gy - bh - 5 * SS), (cx, gy - bh - roof_h + 4 * SS), (cx - bw * 0.58, gy - bh - 5 * SS)],
              fill=(214, 226, 240, 255))
    d.rectangle([cx + bw * 0.22, gy - bh - roof_h * 0.85, cx + bw * 0.32, gy - bh - roof_h * 0.35], fill=(20, 14, 13, 255))
    d.rectangle([cx + bw * 0.20, gy - bh - roof_h * 0.92, cx + bw * 0.34, gy - bh - roof_h * 0.82], fill=(214, 226, 240, 255))
    # The windows: lit, with crossbars. The flicker is live.
    for wx, wy in CABIN_WINDOWS:
        x, y = wx * W * SS, wy * H * SS
        s = 0.0115 * W * SS
        d.rectangle([x - s, y - s, x + s, y + s], fill=(255, 196, 107, 255))
        d.line([x, y - s, x, y + s], fill=(80, 40, 18, 255), width=2 * SS)
        d.line([x - s, y, x + s, y], fill=(80, 40, 18, 255), width=2 * SS)
    d.rectangle([cx - bw * 0.06, gy - bh * 0.62, cx + bw * 0.06, gy], fill=(36, 22, 16, 255))
    layer = layer.resize((W, H), Image.LANCZOS)
    img_rgba.alpha_composite(layer)
    # The light the windows throw on the snow.
    arr = np.asarray(img_rgba).astype(np.float64) / 255.0
    ys, xs = np.mgrid[0:H, 0:W]
    for wx, wy in CABIN_WINDOWS:
        d2 = ((xs - wx * W) / (W * 0.07)) ** 2 + ((ys - (CABIN[1] * H + 8)) / (H * 0.012)) ** 2
        pool = np.exp(-d2) * 0.32 * (ys > CABIN[1] * H - 2)
        arr[:, :, :3] += pool[:, :, None] * rgb("#FFB25C")
    img_rgba.paste(Image.fromarray((np.clip(arr, 0, 1) * 255).astype(np.uint8), "RGBA"))


def land(rng):
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    # Far ridge: small, hazy, moonlit blue.
    forest(img, rng, 0.640, 0.014, 170, (0.030, 0.062), (30, 46, 64, 255), (70, 88, 112, 255), 0.65, (28, 42, 60, 255), blur=1.4)
    # Middle ridge: darker, the snow caps catching the moon.
    forest(img, rng, 0.690, 0.010, 85, (0.055, 0.105), (12, 26, 28, 255), (104, 122, 146, 255), 0.30, (34, 48, 66, 255), blur=0.6)
    cabin(img)
    # The snowfield: moonlit, with soft drifts and blue shadows.
    field = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    arr = np.zeros((H, W, 4))
    ys = np.linspace(0, 1, H)[:, None]
    top = 0.735
    drift = fbm((H, W), 140, 4, rng)
    alpha = np.clip((ys - top) / 0.006, 0, 1) * np.ones((1, W))
    base = vgradient([(0.0, "#5E7290"), (top, "#5E7290"), (0.80, "#7E93AE"), (0.92, "#9AABC2"), (1.0, "#8D9EB6")])
    shade = (drift - 0.5) * 0.18
    col = base + shade[:, :, None] * rgb("#B8C8DD")[None, None, :]
    # Moonlight falls across the field toward the moon's side; the edges sink into shadow.
    xs = np.linspace(0, 1, W)[None, :]
    lit = np.exp(-((xs - 0.62) / 0.30) ** 2) * np.clip((ys - top) / 0.08, 0, 1) * np.clip((0.95 - ys) / 0.12, 0, 1)
    col = col * (0.82 + 0.30 * lit[:, :, None])
    edge = np.clip(np.abs(xs - 0.5) * 2, 0, 1) ** 2
    col = col * (1 - 0.35 * edge[:, :, None])
    # A sprinkle of glints where the moon catches the crust.
    glints = (rng.random((H, W)) > 0.9985) * lit * 0.9
    col = col + glints[:, :, None] * rgb("#F2F6FF")
    arr[:, :, :3] = np.clip(col, 0, 1)
    arr[:, :, 3] = alpha
    field = Image.fromarray((arr * 255).astype(np.uint8), "RGBA")
    field.alpha_composite(img.crop((0, 0, W, H)), (0, 0))
    img = field
    # The near pines framing the sides, dark, with heavy snow, partly off the edges.
    near = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(near)
    body, snow = (4, 11, 10, 255), (150, 165, 187, 255)
    for cx, base, h, w in [(-0.04, 0.95, 0.46, 0.27), (0.085, 0.99, 0.36, 0.22), (1.03, 0.94, 0.50, 0.29),
                           (0.92, 1.00, 0.34, 0.21), (0.60, 0.80, 0.13, 0.065), (0.66, 0.805, 0.10, 0.05)]:
        pine(d, cx * W * SS, base * H * SS, h * H * SS, w * W * SS, body, snow, rng)
    near = near.resize((W, H), Image.LANCZOS).filter(ImageFilter.GaussianBlur(0.7))
    img.alpha_composite(near)
    # The foot fades out: the app lays the page colour beneath and melts the plate into it.
    arr = np.asarray(img).astype(np.float64)
    fade = np.clip((1.0 - ys) / 0.10, 0, 1)
    arr[:, :, 3] *= fade
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def save(name, img, quality=84):
    path = os.path.join(OUT, name)
    img.save(path, "WEBP", quality=quality, method=6)
    print(f"{name}: {os.path.getsize(path) // 1024} KB")


def main():
    rng = np.random.default_rng(2412)
    s = sky(rng)
    save("christmas_eve_sky.webp", Image.fromarray((s * 255).astype(np.uint8), "RGB"))
    save("christmas_eve_land.webp", land(rng))


if __name__ == "__main__":
    main()
