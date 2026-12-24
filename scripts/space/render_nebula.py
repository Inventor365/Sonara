#!/usr/bin/env python3
"""Renders Space's Home sky light: the Milky Way's band across the dark beside the black hole.

    python3 scripts/space/render_nebula.py [--preview out.png]

Writes sharedUi/src/commonMain/composeResources/drawable/space_home_nebula.webp, 1152 x 1500, in the
same frame as space_home.webp (the hole at (1010, 856), 26 px per M). It is light only, on black:
SpaceScene draws it over the plate with a Screen blend, so black leaves the plate as it is. The
band runs from the lower left up toward the top, past the greeting: star clouds in warm starlight,
a cooler blue at its edges, a dark dust lane winding along it, and it fades out well before the
hole, whose lensed sky the plate already holds exactly. The theme picker's still is screened with
it at draw time too (drawSpaceStill), so nothing else is re-baked. Original, procedural: no
photographs.
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

DRAW = os.path.join(os.path.dirname(__file__), "../../sharedUi/src/commonMain/composeResources/drawable")
W, H = 1152, 1500
HOLE = (1010.0, 856.0)
UNIT = 26.0


def fbm(rng, sigma0, octaves):
    out = np.zeros((H, W))
    amp, total = 1.0, 0.0
    for o in range(octaves):
        n = gaussian_filter(rng.standard_normal((H, W)), sigma0 / (2 ** o))
        n /= n.std() + 1e-9
        out += n * amp
        total += amp
        amp *= 0.55
    out /= total
    return (out - out.min()) / (out.max() - out.min())


def main():
    rng = np.random.default_rng(7051)
    ys, xs = np.mgrid[0:H, 0:W].astype(np.float64)
    # The band's spine: from below the left edge up toward the top, bowing a little.
    x0, y0, x1, y1 = -120.0, 1180.0, 820.0, 200.0
    dx, dy = x1 - x0, y1 - y0
    length = np.hypot(dx, dy)
    ux, uy = dx / length, dy / length
    along = ((xs - x0) * ux + (ys - y0) * uy) / length
    across = (xs - x0) * -uy + (ys - y0) * ux
    across -= 60 * np.sin(along * np.pi * 1.3)
    clouds = fbm(rng, 46, 5)
    fine = fbm(rng, 9, 3)
    width = 150 + 60 * clouds
    band = np.exp(-(across / width) ** 2) * np.clip(np.sin(np.clip(along, 0, 1) * np.pi) * 1.4, 0, 1)
    # Star clouds: the band is made of them, lumpy, brighter where they gather.
    body = band * (0.35 + 0.9 * clouds ** 1.6) * (0.75 + 0.5 * fine)
    # The dust lane, winding just off the spine, eating the light.
    lane = np.exp(-((across - 28 - 30 * (clouds - 0.5)) / (26 + 18 * fine)) ** 2)
    body *= 1 - 0.78 * lane * band
    # Colour: warm starlight in the core, cool blue at the edges.
    core = np.exp(-(across / (width * 0.45)) ** 2)
    warm = np.array([1.00, 0.86, 0.66])
    cool = np.array([0.55, 0.70, 1.00])
    col = core[:, :, None] * warm + (1 - core[:, :, None]) * cool
    img = body[:, :, None] * col * 0.46
    # A faint violet emission knot in the band, low on the left.
    knot = np.exp(-(((xs - 230) / 140) ** 2 + ((ys - 930) / 90) ** 2)) * (0.5 + clouds)
    img += knot[:, :, None] * np.array([0.55, 0.30, 0.75]) * 0.06
    # The band's own stars: many, faint, crowded into it.
    stars = rng.random((H, W)) < (0.0008 + 0.010 * band)
    mag = rng.random((H, W)) ** 4
    spark = gaussian_filter((stars * (0.25 + 1.4 * mag)).astype(np.float64), 0.6) * 2.2
    img += spark[:, :, None] * (0.6 * col + 0.4)
    # Away from the hole: the plate holds its lensed sky exactly, so the band fades by 16 M from it.
    d = np.hypot(xs - HOLE[0], ys - HOLE[1]) / UNIT
    img *= np.clip((d - 13.0) / 7.0, 0, 1)[:, :, None]
    img = np.clip(img, 0, 1)
    out = Image.fromarray((img * 255).astype(np.uint8), "RGB")
    out.save(os.path.join(DRAW, "space_home_nebula.webp"), "WEBP", quality=88, method=6)
    print("space_home_nebula.webp", os.path.getsize(os.path.join(DRAW, "space_home_nebula.webp")) // 1024, "KB", file=sys.stderr)
    if "--preview" in sys.argv:
        plate = np.asarray(Image.open(os.path.join(DRAW, "space_home.webp")).convert("RGB")).astype(np.float64) / 255
        n2 = np.asarray(out.resize((plate.shape[1], plate.shape[0]))).astype(np.float64) / 255
        prev = 1 - (1 - plate) * (1 - n2)
        Image.fromarray((prev * 255).astype(np.uint8)).resize((576, 750)).save(sys.argv[sys.argv.index("--preview") + 1])


if __name__ == "__main__":
    main()
