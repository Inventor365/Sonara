#!/usr/bin/env python3
"""Renders the Doom theme's backplates: doomsday — a storm under an eclipsed sun.

    python3 scripts/doom/render_backplates.py [out_dir]

Writes (default: sharedUi/src/commonMain/composeResources/drawable/):

    doom_storm_sky.webp    opaque: churning storm cloud lit emerald around an eclipsed sun (top
                           right, beside the logo row), a burning glow along the horizon
    doom_storm_land.webp   with alpha: an iron citadel of spires on a cliff to the right, a
                           ruined city burning on the plain to the left, smoke, mist

Lightning, the corona's breathing, the citadel's windows, embers and ash are live (DoomScene.kt).
The windows' places are printed as a Kotlin array for DoomScene.kt's WINDOWS. Original,
procedural and seeded (CC0, see app/src/main/assets/licenses/DOOM-ARTWORK.txt): no emblem,
mask, crest or character of any franchise.

1080 x 1380, as the other looks. The greeting sits at about 19-45% of the height.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1080, 1380
SS = 2
OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(__file__), "../../sharedUi/src/commonMain/composeResources/drawable")

ECLIPSE = (0.575, 0.118, 0.042)  # DoomScene.kt matches: between the Replay pill and the top-right buttons
HORIZON = 0.585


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


def sky(rng):
    img = vgradient([(0.0, "#030605"), (0.20, "#08110E"), (0.42, "#0E1A16"), (0.54, "#1E1712"), (HORIZON, "#4A1E0E"), (1.0, "#0A0807")])
    yy, xx = np.mgrid[0:H, 0:W]
    ex, ey, er = ECLIPSE[0] * W, ECLIPSE[1] * H, ECLIPSE[2] * W
    d = np.sqrt((xx - ex) ** 2 + (yy - ey) ** 2)
    # Storm cloud: domain-warped noise, big rolling masses.
    warp = fbm((H, W), 220, 3, rng)
    n = fbm((H, W), 160, 6, rng)
    n2 = n + (warp - 0.5) * 0.35
    dens = np.clip((n2 - 0.40) * 3.4, 0, 1)
    # Billows: small-scale detail carved into the masses, so they roll rather than smear.
    billow = np.abs(fbm((H, W), 60, 4, rng) - 0.5) * 2
    # Light on the clouds: emerald from the eclipse, embers from the burning plain below.
    em = np.exp(-(d / (W * 0.42)) ** 2)[:, :, None]
    ys = (yy / H)[:, :, None]
    ember = np.clip((ys - 0.36) / 0.22, 0, 1) ** 2
    edge = np.clip((n2 - 0.50) * 6, 0, 1)[:, :, None] * (1 - np.clip((n2 - 0.62) * 6, 0, 1))[:, :, None]
    cloud = rgb("#0B1310") * (1 - em) + rgb("#1E4A36") * em
    cloud = cloud + edge * (em * rgb("#3CE69A") * 0.55 + ember * rgb("#FF6A2A") * 0.35)
    # Lit tops, shadowed bellies: brighter where the noise climbs, darker in the folds.
    relief = np.clip((n2 - 0.40) * 2.5, 0, 1)[:, :, None]
    cloud = cloud * (0.55 + 0.95 * relief) * (0.80 + 0.35 * billow[:, :, None])
    cloud = cloud + rgb("#1A2622") * relief * 0.6
    img = img * (1 - dens[:, :, None] * 0.85) + cloud * dens[:, :, None] * 0.85
    # The horizon burns.
    glow = np.exp(-((ys[:, :, 0] - HORIZON) / 0.05) ** 2) * (0.6 + 0.4 * fbm((H, W), 90, 3, rng))
    img += (glow * 0.55)[:, :, None] * rgb("#FF5A1F")
    # The eclipse: corona streamers, a halo, the diamond-bright rim, the black disc.
    ang = np.arctan2(yy - ey, xx - ex)
    streak = 0.5 + 0.5 * np.sin(ang * 9 + 1.3) * np.sin(ang * 5 - 0.7)
    corona = np.exp(-np.clip(d - er, 0, None) / (er * (1.2 + 1.8 * streak))) * (d > er)
    img += (corona * 0.55)[:, :, None] * rgb("#7CFFC4")
    img += (np.exp(-(np.clip(d - er, 0, None) / (er * 6.0)) ** 2) * 0.16)[:, :, None] * rgb("#2BE07F")
    rim = np.exp(-((d - er) / 1.6) ** 2)
    img += (rim * 0.9)[:, :, None] * rgb("#E8FFF2")
    disc = np.clip((er - d) / 1.4, 0, 1)
    img = img * (1 - disc[:, :, None]) + rgb("#010202") * disc[:, :, None]
    return np.clip(img, 0, 1)


def spire(d, x, base, w, h, body):
    """A tower: a shaft, a band of battlements, and a tall needle roof."""
    d.rectangle([x - w / 2, base - h, x + w / 2, base], fill=body)
    merlon = w / 5
    for i in range(5):
        if i % 2 == 0:
            d.rectangle([x - w / 2 + i * merlon, base - h - merlon, x - w / 2 + (i + 1) * merlon, base - h], fill=body)
    d.polygon([(x - w * 0.42, base - h - merlon * 0.4), (x, base - h - h * 0.65), (x + w * 0.42, base - h - merlon * 0.4)], fill=body)


def land(rng):
    img = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    S = SS
    hz = HORIZON * H * S
    # Depth: a far city first, small and lost in the haze, lit from below by the fires.
    x = 0
    far_hz = hz - 0.004 * H * S
    while x < 0.62 * W * S:
        bw = (0.008 + rng.random() * 0.016) * W * S
        bh = (0.012 + rng.random() * 0.05) * H * S * (1.0 if rng.random() < 0.8 else 1.7)
        top = far_hz - bh
        pts = [(x, hz), (x, top + rng.random() * bh * 0.2)]
        for k in range(1, 3):
            pts.append((x + bw * k / 3, top + rng.random() * bh * 0.35))
        pts += [(x + bw, top + rng.random() * bh * 0.3), (x + bw, hz)]
        d.polygon(pts, fill=(58, 36, 26, 150))
        x += bw + rng.random() * 0.004 * W * S
    # The plain, low and dark, its far edge broken by a ruined city.
    d.rectangle([0, hz, W * S, H * S], fill=(12, 10, 9, 255))
    x = 0
    fires = []
    while x < 0.56 * W * S:
        bw = (0.018 + rng.random() * 0.03) * W * S
        bh = (0.010 + rng.random() * 0.045) * H * S
        top = hz - bh
        # Broken tops: jagged, leaning.
        pts = [(x, hz), (x, top + rng.random() * bh * 0.3)]
        for k in range(1, 4):
            pts.append((x + bw * k / 4, top + rng.random() * bh * 0.5))
        pts += [(x + bw, top + rng.random() * bh * 0.4), (x + bw, hz)]
        d.polygon(pts, fill=(18, 14, 12, 255))
        if rng.random() < 0.35:
            fires.append((x + bw / 2, hz))
        x += bw + rng.random() * 0.01 * W * S
    # The cliff and the citadel on it, to the right.
    cliff = [(0.50 * W * S, hz)]
    for k in range(12):
        u = k / 11
        cliff.append(((0.50 + 0.08 * u) * W * S, (HORIZON - 0.13 * u ** 0.6) * H * S + rng.random() * 8 * S))
    cliff += [(W * S, 0.455 * H * S), (W * S, hz), (W * S, H * S), (0.50 * W * S, H * S)]
    body = (5, 8, 7, 255)
    d.polygon(cliff, fill=body)
    plateau = 0.458 * H * S
    windows = []
    towers = [
        (0.63, 0.040, 0.050), (0.70, 0.030, 0.085), (0.765, 0.055, 0.165), (0.835, 0.034, 0.105),
        (0.90, 0.040, 0.070), (0.96, 0.030, 0.120), (0.995, 0.036, 0.060),
    ]
    # Curtain walls between them.
    d.rectangle([0.60 * W * S, plateau - 0.030 * H * S, W * S, plateau + 2], fill=body)
    for i in range(int(0.40 * W * S / (10 * S))):
        if i % 2 == 0:
            xx = 0.60 * W * S + i * 10 * S
            d.rectangle([xx, plateau - 0.030 * H * S - 6 * S, xx + 5 * S, plateau - 0.030 * H * S], fill=body)
    for tx, tw, th in towers:
        spire(d, tx * W * S, plateau, tw * W * S, th * H * S, body)
        # Narrow lit windows down the shaft.
        rows = int(th * H * S / (16 * S))
        for r in range(1, rows):
            if rng.random() < 0.55:
                wx = tx * W * S + (rng.random() - 0.5) * tw * W * S * 0.4
                wy = plateau - th * H * S + r * 16 * S
                d.rectangle([wx - 1.5 * S, wy, wx + 1.5 * S, wy + 6 * S], fill=(60, 230, 150, 255))
                windows.append((wx / (W * S), (wy + 3 * S) / (H * S)))
    # A rim of emerald on the eclipse side of each spire.
    img = img.resize((W, H), Image.LANCZOS)
    arr = np.asarray(img).astype(np.float64) / 255.0
    a = arr[:, :, 3]
    edge = np.clip(a - np.roll(np.roll(a, 2, axis=1), -2, axis=0), 0, 1)
    arr[:, :, :3] += edge[:, :, None] * rgb("#3CE69A") * 0.6
    # Fires at the ruins' feet, and their smoke.
    ys, xs = np.mgrid[0:H, 0:W]
    for fx, fy in fires:
        fx, fy = fx / S, fy / S
        g = np.exp(-(((xs - fx) / 18) ** 2 + ((ys - fy) / 7) ** 2))
        arr[:, :, :3] += g[:, :, None] * rgb("#FF7A2A") * 0.9
        arr[:, :, 3] = np.maximum(arr[:, :, 3], g * 0.9)
    smoke = fbm((H, W), 40, 4, rng)
    plume = np.zeros((H, W))
    for fx, fy in fires[:6]:
        fx, fy = fx / S, fy / S
        rise = np.clip((fy - ys) / (H * 0.18), 0, 1)
        plume += np.exp(-((xs - fx - rise * 60) / (10 + rise * 60)) ** 2) * rise * (1 - rise) * 2.2 * (ys < fy)
    plume = np.clip(plume * (0.5 + smoke), 0, 0.55)
    arr[:, :, :3] = arr[:, :, :3] * (1 - plume[:, :, None]) + rgb("#2A2420") * plume[:, :, None]
    arr[:, :, 3] = np.maximum(arr[:, :, 3], plume)
    # Mist along the foot of the cliff.
    mist = np.exp(-((ys / H - (HORIZON + 0.01)) / 0.02) ** 2) * 0.35
    arr[:, :, :3] = arr[:, :, :3] * (1 - mist[:, :, None]) + rgb("#3A3A34") * mist[:, :, None]
    arr[:, :, 3] = np.maximum(arr[:, :, 3], mist)
    # The foot fades into the page.
    arr[:, :, 3] *= np.clip((1.0 - ys / H) / 0.10, 0, 1)
    return Image.fromarray((np.clip(arr, 0, 1) * 255).astype(np.uint8), "RGBA"), windows, [(fx / (W * S), fy / (H * S)) for fx, fy in fires]


def main():
    rng = np.random.default_rng(1666)
    s = sky(rng)
    Image.fromarray((s * 255).astype(np.uint8), "RGB").save(os.path.join(OUT, "doom_storm_sky.webp"), "WEBP", quality=86, method=6)
    l, windows, fires = land(rng)
    l.save(os.path.join(OUT, "doom_storm_land.webp"), "WEBP", quality=84, method=6)
    for n in ("doom_storm_sky.webp", "doom_storm_land.webp"):
        print(n, os.path.getsize(os.path.join(OUT, n)) // 1024, "KB", file=sys.stderr)
    print("private val WINDOWS = floatArrayOf(")
    for x, y in windows:
        print(f"    {x:.4f}f, {y:.4f}f,")
    print(")")
    print("private val FIRES = floatArrayOf(")
    for x, y in fires:
        print(f"    {x:.4f}f, {y:.4f}f,")
    print(")")


if __name__ == "__main__":
    main()
