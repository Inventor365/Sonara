#!/usr/bin/env python3
"""Writes the Vice theme's app icon as vector drawables: the Sonara mark as a sunset over the bay.

    python3 scripts/vice/render_icon.py [--svg out.svg]

The mark's three arcs, in the warm bands of a setting sun (cream, peach, coral), glow on a dusk
sky that runs from plum into rose; a calm sea at the foot catches the light in a few peach
strokes, and a palm leans in from the right in silhouette. One family of warm colours and no
neon: the earlier icon's cyan-and-hot-pink outlines on a bright gradient fought each other.
Original artwork; the arcs' geometry is the mark's own. Writes the adaptive icon's background and
foreground and a flattened preview; --svg also writes an SVG of the flattened icon for review.
"""
import math
import os
import sys

RES = os.path.join(os.path.dirname(__file__), "../../app/src/main/res/drawable")
CX, CY = 54.0, 22.0
ARCS = [  # radius, start colour, end colour (left to right)
    (22.0, "#FFFFF4DE", "#FFFFE2B8"),
    (36.0, "#FFFFD09A", "#FFFFAE78"),
    (50.0, "#FFFF9A84", "#FFF2737F"),
]
SWEEP = math.radians(38.0)
STROKE = 8.5
HORIZON = 80.0


def arc_path(r):
    x0, y0 = CX - r * math.sin(SWEEP), CY + r * math.cos(SWEEP)
    x1 = CX + r * math.sin(SWEEP)
    return f"M{x0:.2f},{y0:.2f}A{r:.0f},{r:.0f} 0 0 0 {x1:.2f},{y0:.2f}"


# ---- A tiny model of the shapes, written out as Android vector XML and as SVG ----------------------

class Linear:
    def __init__(self, sx, sy, ex, ey, stops):
        self.sx, self.sy, self.ex, self.ey, self.stops = sx, sy, ex, ey, stops


class Radial:
    def __init__(self, cx, cy, r, stops):
        self.cx, self.cy, self.r, self.stops = cx, cy, r, stops


class Shape:
    def __init__(self, d, fill=None, stroke=None, width=None, cap=None):
        self.d, self.fill, self.stroke, self.width, self.cap = d, fill, stroke, width, cap


def argb_to_svg(c):
    a = int(c[1:3], 16) / 255
    return f"#{c[3:]}", a


def xml_paint(attr, p):
    if isinstance(p, str):
        return f' android:{attr}="{p}"', ""
    items = "".join(f'<item android:offset="{o}" android:color="{c}" />' for o, c in p.stops)
    if isinstance(p, Linear):
        g = (f'<gradient android:type="linear" android:startX="{p.sx}" android:startY="{p.sy}" '
             f'android:endX="{p.ex}" android:endY="{p.ey}">{items}</gradient>')
    else:
        g = (f'<gradient android:type="radial" android:centerX="{p.cx}" android:centerY="{p.cy}" '
             f'android:gradientRadius="{p.r}">{items}</gradient>')
    return "", f'<aapt:attr name="android:{attr}">{g}</aapt:attr>'


def to_xml(shapes):
    out = []
    for s in shapes:
        attrs = f'android:pathData="{s.d}"'
        inner = ""
        if s.fill is not None:
            a, i = xml_paint("fillColor", s.fill)
            attrs += a
            inner += i
        else:
            attrs += ' android:fillColor="#00000000"'
        if s.stroke is not None:
            a, i = xml_paint("strokeColor", s.stroke)
            attrs += a + f' android:strokeWidth="{s.width}"'
            if s.cap:
                attrs += f' android:strokeLineCap="{s.cap}"'
            inner += i
        out.append(f"<path {attrs}>{inner}</path>" if inner else f"<path {attrs} />")
    return out


def to_svg(shapes):
    defs, body = [], []
    for n, s in enumerate(shapes):
        def paint(p, key):
            if isinstance(p, str):
                c, a = argb_to_svg(p)
                return f'{key}="{c}" {key}-opacity="{a:.3f}"'
            gid = f"g{n}{key[0]}"
            stops = "".join(f'<stop offset="{o}" stop-color="{argb_to_svg(c)[0]}" stop-opacity="{argb_to_svg(c)[1]:.3f}"/>' for o, c in p.stops)
            if isinstance(p, Linear):
                defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{p.sx}" y1="{p.sy}" x2="{p.ex}" y2="{p.ey}">{stops}</linearGradient>')
            else:
                defs.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" cx="{p.cx}" cy="{p.cy}" r="{p.r}">{stops}</radialGradient>')
            return f'{key}="url(#{gid})"'
        a = paint(s.fill, "fill") if s.fill is not None else 'fill="none"'
        if s.stroke is not None:
            a += " " + paint(s.stroke, "stroke") + f' stroke-width="{s.width}"' + (f' stroke-linecap="{s.cap}"' if s.cap else "")
        body.append(f'<path d="{s.d}" {a}/>')
    return ('<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 108 108">'
            f'<defs>{"".join(defs)}</defs>{"".join(body)}</svg>')


# ---- The icon ---------------------------------------------------------------------------------------

def palm():
    """A palm leaning in from the lower right: a curved, tapering trunk and seven drooping fronds."""
    shapes = []
    ink = "#FF1E0C26"
    # Trunk: two curves, wider at the foot.
    shapes.append(Shape("M104,108 C101,88 98,66 92.5,47 L95.5,46.4 C101.5,65 105,87 109,108 Z", fill=ink))
    cx, cy = 93.6, 45.6
    for deg, length in [(-172, 30), (-150, 27), (-128, 23), (-100, 18), (-68, 17), (-38, 21), (-8, 22), (22, 18), (160, 20)]:
        a = math.radians(deg)
        tx, ty = cx + math.cos(a) * length, cy + math.sin(a) * length * 0.55 + length * 0.42
        # Control points: the frond rises from the crown, then hangs toward its tip.
        mx, my = cx + math.cos(a) * length * 0.5, cy + math.sin(a) * length * 0.5 - length * 0.12
        nx, ny = -(ty - cy), (tx - cx)
        nl = math.hypot(nx, ny) or 1
        nx, ny = nx / nl * length * 0.17, ny / nl * length * 0.17
        shapes.append(Shape(
            f"M{cx:.2f},{cy:.2f} Q{mx + nx:.2f},{my + ny:.2f} {tx:.2f},{ty:.2f} Q{mx - nx:.2f},{my - ny:.2f} {cx:.2f},{cy:.2f} Z",
            fill=ink))
    return shapes


def background():
    shapes = [
        Shape("M0,0h108v108h-108z", fill=Linear(54, 0, 54, HORIZON, [
            (0, "#FF22103A"), (0.45, "#FF4A1A52"), (0.80, "#FF8E3566"), (1, "#FFC85A6E")])),
        # The sun's glow, low behind the mark.
        Shape("M0,0h108v108h-108z", fill=Radial(54, 58, 52, [
            (0, "#66FFB27A"), (0.40, "#33FF8A6A"), (1, "#00FF8A6A")])),
        # The bay: dark, calm, a little lighter at the horizon.
        Shape(f"M0,{HORIZON}h108v{108 - HORIZON}h-108z", fill=Linear(54, HORIZON, 54, 108, [
            (0, "#FF4A1E50"), (0.35, "#FF2C1240"), (1, "#FF190A28")])),
    ]
    # The sun's road on the water: short peach strokes, wider toward the viewer.
    for i, (y, half, a) in enumerate([(83, 7, "AA"), (87.5, 10, "88"), (92.5, 13, "66"), (98.5, 17, "44"), (105, 21, "2A")]):
        off = (-1.5, 1.2, -0.8, 1.6, -1.0)[i]
        shapes.append(Shape(f"M{54 - half + off:.1f},{y}H{54 + half + off:.1f}", stroke=f"#{a}FFC08A", width=1.4, cap="round"))
    shapes += palm()
    return shapes


def foreground():
    shapes = []
    for r, c0, c1 in ARCS:
        x0 = CX - r * math.sin(SWEEP)
        x1 = CX + r * math.sin(SWEEP)
        shapes.append(Shape(arc_path(r), stroke=Linear(round(x0, 2), 50, round(x1, 2), 50, [(0, c0), (1, c1)]), width=STROKE, cap="round"))
    return shapes


def vector(comment, body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- {comment} Generated by scripts/vice/render_icon.py. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    xmlns:aapt="http://schemas.android.com/aapt"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n    '
            + "\n    ".join(to_xml(body)) + "\n</vector>\n")


def main():
    what = "Vice icon: the Sonara mark as a sunset over the bay, a palm in silhouette. Original artwork; the arcs' geometry is the mark's own."
    files = {
        "ic_theme_vice_background.xml": vector(what + " Background layer.", background()),
        "ic_theme_vice_foreground.xml": vector(what + " Foreground layer.", foreground()),
        "ic_theme_vice_preview.xml": vector(what + " Flattened for in-app previews (Compose cannot draw adaptive icons).", background() + foreground()),
    }
    for name, text in files.items():
        with open(os.path.join(RES, name), "w") as f:
            f.write(text)
        print(name, len(text))
    if "--svg" in sys.argv:
        with open(sys.argv[sys.argv.index("--svg") + 1], "w") as f:
            f.write(to_svg(background() + foreground()))


if __name__ == "__main__":
    main()
