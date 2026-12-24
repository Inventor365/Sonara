#!/usr/bin/env python3
"""Renders the Vice theme's backplates: Ocean Drive at dusk, the sun half into the sea.

    python3 scripts/vice/render_backplates.py [out_dir]

Writes (default: sharedUi/src/commonMain/composeResources/drawable/):

    vice_dusk_sky.webp     opaque: indigo to magenta to coral, long stratus lit from below, the
                           sun half set, faint stars at the top
    vice_dusk_land.webp    with alpha: the sea with the sun's road on it, a strip of beach and a
                           row of art-deco hotels, their windows lit

The palms, the neon, the water's shimmer, the stars and the banner plane are live (ViceScene.kt),
so they are not painted here. The neon runs along the hotels' rooflines: this script prints those
lines as a Kotlin array for ViceScene.kt's NEON, so the two stay in step. Original, procedural and
seeded (CC0, see app/src/main/assets/licenses/VICE-ARTWORK.txt).

Same size as the other looks' plates: 1080 x 1380. The greeting sits at about 19-45% of the
height and the first shelf starts at 53%, so the horizon is set just under the greeting.
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1080, 1380
SS = 2
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "../../sharedUi/src/commonMain/composeResources/drawable")

HORIZON = 0.512
ROAD_Y = 0.566  # Ocean Drive, along the hotels' feet: ViceScene's traffic runs here
SUN = (0.64, HORIZON, 0.105)  # centre x, centre y, radius (of the width); ViceScene.kt matches


def rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64) / 255.0


def vgradient(stops):
    ys = np.linspace(0, 1, H)
    out = np.zeros((H, 3))
    for (p0, c0), (p1, c1) in zip(stops, stops[1:]):
        m = (ys >= p0) & (ys <= p1)
        t = ((ys[m] - p0) / max(p1 - p0, 1e-6))[:, None]
        t = t * t * (3 - 2 * t)
        out[m] = rgb(c0) * (1 - t) + rgb(c1) * t
    return np.repeat(out[:, None, :], W, axis=1)


def value_noise(shape, sy, sx, rng):
    gh, gw = int(shape[0] / sy) + 3, int(shape[1] / sx) + 3
    grid = rng.random((gh, gw))
    ys, xs = np.arange(shape[0]) / sy, np.arange(shape[1]) / sx
    y0, x0 = ys.astype(int), xs.astype(int)
    fy, fx = ys - y0, xs - x0
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    a, b = grid[y0][:, x0], grid[y0][:, x0 + 1]
    c, d = grid[y0 + 1][:, x0], grid[y0 + 1][:, x0 + 1]
    top = a + (b - a) * fx[None, :]
    bot = c + (d - c) * fx[None, :]
    return top + (bot - top) * fy[:, None]


def fbm(shape, sy, sx, octaves, rng):
    total, amp, norm = np.zeros(shape), 1.0, 0.0
    for o in range(octaves):
        total += amp * value_noise(shape, max(sy / 2 ** o, 1.5), max(sx / 2 ** o, 1.5), rng)
        norm += amp
        amp *= 0.5
    return total / norm


def glow(img, cx, cy, rx, ry, color, strength):
    ys, xs = np.mgrid[0:H, 0:W]
    d = ((xs - cx) / rx) ** 2 + ((ys - cy) / ry) ** 2
    img += (np.exp(-d) * strength)[:, :, None] * rgb(color)[None, None, :]


def sky(rng):
    img = vgradient([
        (0.00, "#0E0826"), (0.16, "#1E0E45"), (0.28, "#4A1668"), (0.38, "#9A2A7C"),
        (0.45, "#E2476F"), (0.49, "#FF8A5C"), (0.512, "#FFC07A"), (0.53, "#2A0F3E"), (1.0, "#0B0716"),
    ])
    sx, sy, sr = SUN[0] * W, SUN[1] * H, SUN[2] * W
    # The afterglow: wide and warm along the horizon, a rosier halo higher up.
    glow(img, sx, sy, W * 0.75, H * 0.10, "#FF9A5A", 0.45)
    glow(img, sx, sy - H * 0.04, W * 0.45, H * 0.16, "#FF4F8B", 0.20)
    # Faint stars where the sky is still night.
    ys = np.linspace(0, 1, H)[:, None]
    for _ in range(420):
        x, y = rng.integers(0, W), int(rng.random() ** 1.8 * H * 0.26)
        img[y, x] += (rng.random() ** 3 * 0.5 + 0.08) * (1 - y / (H * 0.26)) * rgb("#FFE6F6")
    # Long stratus, stretched along the horizon, lit from below: coral undersides, violet tops.
    n = fbm((H, W), 26, 300, 5, rng)
    band = np.exp(-((ys - 0.40) / 0.075) ** 2) + 0.55 * np.exp(-((ys - 0.30) / 0.05) ** 2)
    cover = np.clip((n - 0.50) * 4.0, 0, 1) * band
    lit = np.clip((ys - 0.26) / 0.20, 0, 1)
    under = rgb("#FF7A63") * (0.5 + 0.5 * lit[:, :, None]) + rgb("#FFC38A") * (lit[:, :, None] ** 3) * 0.6
    tops = rgb("#3A145E")
    shade = np.clip((n - 0.62) * 5, 0, 1)[:, :, None]  # the thick parts darker on top
    cloud = under * (1 - shade * 0.55) + tops * shade * 0.55
    img = img * (1 - cover[:, :, None] * 0.85) + cloud * cover[:, :, None] * 0.85
    # The sun: a soft disc, yellow at the top, deepening to rose at its foot, with a bloom.
    yy, xx = np.mgrid[0:H, 0:W]
    d = np.sqrt((xx - sx) ** 2 + (yy - sy) ** 2)
    glow(img, sx, sy, sr * 2.6, sr * 2.2, "#FFB86B", 0.35)
    disc = np.clip((sr - d) / 1.8, 0, 1)
    t = np.clip((yy - (sy - sr)) / sr, 0, 1)[:, :, None]
    face = rgb("#FFF1A8") * (1 - t) + rgb("#FF6F7D") * t
    img = img * (1 - disc[:, :, None]) + face * disc[:, :, None]
    return np.clip(img, 0, 1)


def sea_and_beach(rng):
    arr = np.zeros((H, W, 4))
    ys = np.linspace(0, 1, H)[:, None]
    xs = np.linspace(0, 1, W)[None, :]
    sea = vgradient([(0.0, "#1A0C33"), (HORIZON, "#6B2A6E"), (0.56, "#3A1650"), (0.75, "#1A0A2C"), (1.0, "#0D0619")])
    # The sun's road: a column of light, broken into ripples, widening toward the viewer.
    width = 0.05 + (ys - HORIZON).clip(0) * 0.6
    road = np.exp(-((xs - SUN[0]) / width) ** 2) * np.clip(1 - (ys - HORIZON) / 0.30, 0, 1)
    ripple = fbm((H, W), 2.2, 40, 3, rng)
    road = road * np.clip((ripple - 0.42) * 3.5, 0, 1)
    sea = sea + road[:, :, None] * rgb("#FFB36E") * 0.9
    # Miami's water: turquoise where the sea meets the sky away from the sun, the way the bay
    # holds the day's colour after the sky has turned.
    teal = np.exp(-((ys - (HORIZON + 0.025)) / 0.03) ** 2) * (1 - np.exp(-((xs - SUN[0]) / 0.16) ** 2))
    sea = sea * (1 - teal[:, :, None] * 0.55) + teal[:, :, None] * rgb("#2FB8B0") * 0.55
    # Faint swell lines everywhere else.
    swell = fbm((H, W), 1.8, 90, 2, rng)
    sea = sea + (np.clip((swell - 0.62) * 3, 0, 1) * 0.10)[:, :, None] * rgb("#FF8FC8")
    arr[:, :, :3] = np.clip(sea, 0, 1)
    arr[:, :, 3] = np.clip((ys - HORIZON) * H / 1.5, 0, 1) * np.ones((1, W))
    img = Image.fromarray((arr * 255).astype(np.uint8), "RGBA")
    # The beach: a low strip on the left, sand catching the last light.
    d = ImageDraw.Draw(img)
    beach_top = int(0.556 * H)
    d.polygon([(0, beach_top), (W * 0.50, beach_top + 6), (W * 0.58, beach_top + 22), (0, beach_top + 30)], fill=(52, 20, 60, 255))
    d.polygon([(0, beach_top + 26), (W * 0.58, beach_top + 20), (W * 0.63, beach_top + 34), (0, beach_top + 46)], fill=(150, 70, 96, 255))
    return img


def hotels(img, rng):
    """A row of streamline-deco hotels on the beach strip: rounded corners, ledges that run round
    them, ribbon windows, a fin or two, the sunward faces warm with the last light. Returns the
    neon lines as shares of the plate, for the live layer."""
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    base = 0.562 * H * SS
    x = -0.02 * W * SS
    neon = []
    k = 0
    while x < 0.50 * W * SS:
        bw = (0.07 + rng.random() * 0.06) * W * SS
        fade = 1.0 - 0.55 * (x / (0.50 * W * SS))
        bh = (0.035 + rng.random() * 0.06) * H * SS * fade
        top = base - bh
        r = bw * 0.10
        # The façade: dusk violet, rose where it faces the sun, a vertical gradient by drawing bands.
        for i in range(int(bh)):
            t = i / max(bh, 1)
            c = (int(46 + 40 * (1 - t)), int(18 + 10 * (1 - t)), int(58 + 14 * (1 - t)), 255)
            d.line([x, top + i, x + bw, top + i], fill=c)
        # Round the top corners, streamline style, by cutting them back to the sky.
        d.pieslice([x - 1, top - 1, x + 2 * r, top + 2 * r], 180, 270, fill=(0, 0, 0, 0))
        d.pieslice([x + bw - 2 * r, top - 1, x + bw + 1, top + 2 * r], 270, 360, fill=(0, 0, 0, 0))
        d.rectangle([x + r, top, x + bw - r, top + r], fill=(86, 28, 72, 255))
        d.ellipse([x, top, x + 2 * r, top + 2 * r], fill=(86, 28, 72, 255))
        d.ellipse([x + bw - 2 * r, top, x + bw, top + 2 * r], fill=(86, 28, 72, 255))
        # Ledges and ribbon windows, alternating down the façade.
        y = top + r * 1.6
        band = max(int(7 * SS * fade), 5)
        while y < base - band:
            d.rectangle([x + bw * 0.06, y, x + bw * 0.94, y + 1.4 * SS], fill=(140, 60, 110, 255))
            y += band * 0.55
            for seg in range(3):
                if rng.random() < 0.55:
                    sx0 = x + bw * (0.10 + seg * 0.28)
                    col = (255, 205, 140, 230) if rng.random() < 0.75 else (140, 225, 255, 230)
                    d.rectangle([sx0, y, sx0 + bw * 0.22, y + 1.6 * SS], fill=col)
            y += band * 0.45
        # The sunward edge catches the light.
        d.rectangle([x + bw - 2 * SS, top + r, x + bw, base], fill=(230, 110, 130, 255))
        if rng.random() < 0.5:
            # A central fin, the kind that carries a hotel's name in neon.
            fw = bw * 0.09
            fh = bh * 0.40
            d.rounded_rectangle([x + bw / 2 - fw / 2, top - fh, x + bw / 2 + fw / 2, top + r], radius=fw / 2, fill=(70, 24, 66, 255))
            neon.append(((x + bw / 2) / (W * SS), (top - fh + fw / 2) / (H * SS), (x + bw / 2) / (W * SS), (top + r * 0.5) / (H * SS), k % 4))
            k += 1
        # A neon line along the roof's straight run.
        neon.append(((x + r) / (W * SS), (top + 1.0) / (H * SS), (x + bw - r) / (W * SS), (top + 1.0) / (H * SS), k % 4))
        k += 1
        x += bw + (0.004 + rng.random() * 0.010) * W * SS
    layer = layer.resize((W, H), Image.LANCZOS)
    img.alpha_composite(layer)
    return neon


def ocean_drive(img):
    """Ocean Drive under the hotels: a row of streetlamps, warm, and on the sand a pastel
    lifeguard stand, art deco on stilts. Drawn after the hotels with no random draws, so the
    hotels and their neon stay as they are."""
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    S = SS
    # The road's kerb, a faint line just under the hotels' feet.
    d.line([0, ROAD_Y * H * S + 5 * S, 0.54 * W * S, ROAD_Y * H * S + 4 * S], fill=(120, 50, 96, 200), width=int(1.2 * S))
    # Lamps: a post, and a warm head that the live layer leaves be.
    for i in range(9):
        lx = (0.03 + i * 0.058) * W * S
        ly = (ROAD_Y - 0.010) * H * S
        d.line([lx, ly, lx, ROAD_Y * H * S + 4 * S], fill=(40, 16, 46, 255), width=int(1.0 * S))
        d.ellipse([lx - 2.2 * S, ly - 2.2 * S, lx + 2.2 * S, ly + 2.2 * S], fill=(255, 214, 160, 255))
    # The lifeguard stand: a rounded hut in mint with a coral band, on stilts, its ramp to the sand.
    hx, hy = 0.44 * W * S, 0.578 * H * S
    hw, hh = 0.034 * W * S, 0.014 * H * S
    for k in (0.15, 0.85):
        d.line([hx + hw * k, hy, hx + hw * k, hy + 0.009 * H * S], fill=(60, 30, 60, 255), width=int(1.3 * S))
    d.line([hx + hw * 0.9, hy + 0.003 * H * S, hx + hw * 1.6, hy + 0.010 * H * S], fill=(90, 50, 80, 255), width=int(1.5 * S))
    d.rounded_rectangle([hx, hy - hh, hx + hw, hy], radius=hh * 0.45, fill=(132, 214, 196, 255))
    d.rectangle([hx, hy - hh * 0.42, hx + hw, hy - hh * 0.22], fill=(255, 128, 140, 255))
    d.rectangle([hx + hw * 0.18, hy - hh * 0.80, hx + hw * 0.44, hy - hh * 0.50], fill=(40, 26, 60, 255))
    d.pieslice([hx - hw * 0.05, hy - hh * 1.55, hx + hw * 1.05, hy - hh * 0.55], 180, 360, fill=(255, 196, 120, 255))
    d.line([hx + hw * 0.5, hy - hh * 1.55, hx + hw * 0.5, hy - hh * 2.4], fill=(60, 30, 60, 255), width=int(1.0 * S))
    d.polygon([(hx + hw * 0.5, hy - hh * 2.4), (hx + hw * 0.85, hy - hh * 2.15), (hx + hw * 0.5, hy - hh * 1.95)], fill=(255, 90, 120, 255))
    layer = layer.resize((W, H), Image.LANCZOS)
    img.alpha_composite(layer)


def main():
    rng = np.random.default_rng(1986)
    s = sky(rng)
    Image.fromarray((s * 255).astype(np.uint8), "RGB").save(os.path.join(OUT, "vice_dusk_sky.webp"), "WEBP", quality=86, method=6)
    land = sea_and_beach(rng)
    neon = hotels(land, rng)
    ocean_drive(land)
    # The plate's foot fades out into the page.
    a = np.asarray(land).astype(np.float64)
    ys = np.linspace(0, 1, H)[:, None]
    a[:, :, 3] *= np.clip((1.0 - ys) / 0.10, 0, 1)
    Image.fromarray(a.astype(np.uint8), "RGBA").save(os.path.join(OUT, "vice_dusk_land.webp"), "WEBP", quality=84, method=6)
    for n in ("vice_dusk_sky.webp", "vice_dusk_land.webp"):
        print(n, os.path.getsize(os.path.join(OUT, n)) // 1024, "KB", file=sys.stderr)
    print("private val NEON = floatArrayOf(")
    for x0, y0, x1, y1, c in neon:
        print(f"    {x0:.4f}f, {y0:.4f}f, {x1:.4f}f, {y1:.4f}f, {c}f,")
    print(")")


if __name__ == "__main__":
    main()
