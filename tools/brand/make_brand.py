"""MessWise brand art (Atif's logo, 4 Dec 2026): fork, plate and spoon with + − × = keys on the plate.

Draws everything from one set of shapes, so the app icon, the in-app logo, the notification icon and the
Play Store graphics always match:
  app/src/main/res/drawable/ic_launcher_background.xml   navy tile (adaptive icon background)
  app/src/main/res/drawable/ic_launcher_foreground.xml   white fork, plate, spoon; keys white, = amber
  app/src/main/res/drawable/ic_launcher_monochrome.xml   one colour, symbols cut out (themed icons)
  app/src/main/res/drawable/ic_notification.xml         24 dp status-bar icon
  app/src/main/res/drawable/mw_logo_mark.xml            the tile with the mark, for sign-in and About
  app/src/main/res/drawable/mw_wordmark.xml             "Mess" white + "Wise" orange (Poppins Bold outlines)
  store/icon-512.svg/.png, store/feature-graphic-1024x500.svg/.png
Run from the repo root: python3 tools/brand/make_brand.py
"""
import math
import pathlib
import subprocess

from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = pathlib.Path(__file__).resolve().parents[2]
DRAW = ROOT / "app/src/main/res/drawable"
STORE = ROOT / "store"
POPPINS = "/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf"

NAVY = "#0F2D5C"
NAVY_TOP = "#1A417F"
NAVY_BOTTOM = "#0A1A38"
ORANGE = "#F26B1D"
ORANGE_LIGHT = "#F7A541"
AMBER = "#F5A623"
WHITE = "#FFFFFF"


def f(v):
    return f"{v:.2f}".rstrip("0").rstrip(".")


# ---------------------------------------------------------------- shapes (108 x 108, centre 54,54)

def rrect(x, y, w, h, r, t):
    """Rounded rectangle as path data, through transform t (a function of a point)."""
    r = min(r, w / 2, h / 2)
    n = 4 if r < 3 else 16
    pts = []
    corners = [(x + w - r, y + r, -90), (x + w - r, y + h - r, 0), (x + r, y + h - r, 90), (x + r, y + r, 180)]
    for cx, cy, a0 in corners:
        for k in range(n + 1):
            a = math.radians(a0 + k * 90 / n)
            pts.append(t((cx + r * math.cos(a), cy + r * math.sin(a))))
    return "M" + " L".join(f"{f(px)},{f(py)}" for px, py in pts) + " Z"


def poly(points, t):
    return "M" + " L".join(f"{f(px)},{f(py)}" for px, py in (t(p) for p in points)) + " Z"


def ellipse(cx, cy, rx, ry, t, n=48):
    return poly([(cx + rx * math.cos(2 * math.pi * k / n), cy + ry * math.sin(2 * math.pi * k / n)) for k in range(n)], t)


def ring(cx, cy, r_out, r_in, t, n=96):
    out = [(cx + r_out * math.cos(2 * math.pi * k / n), cy + r_out * math.sin(2 * math.pi * k / n)) for k in range(n)]
    inn = [(cx + r_in * math.cos(-2 * math.pi * k / n), cy + r_in * math.sin(-2 * math.pi * k / n)) for k in range(n)]
    return poly(out, t) + " " + poly(inn, t)


def arc_band(cx, cy, r, w, a0, a1, t, n=40):
    """A thick arc (the swoosh inside the plate) from angle a0 to a1 in degrees, tapering at both ends."""
    pts_o, pts_i = [], []
    for k in range(n + 1):
        u = k / n
        a = math.radians(a0 + (a1 - a0) * u)
        half = w / 2 * math.sin(math.pi * u) ** 0.6
        pts_o.append((cx + (r + half) * math.cos(a), cy + (r + half) * math.sin(a)))
        pts_i.append((cx + (r - half) * math.cos(a), cy + (r - half) * math.sin(a)))
    return poly(pts_o + pts_i[::-1], t)


def cross(cx, cy, L, th, angle, t):
    pts = [(-th, -L), (th, -L), (th, -th), (L, -th), (L, th), (th, th), (th, L), (-th, L), (-th, th), (-L, th), (-L, -th), (-th, -th)]
    a = math.radians(angle)
    return poly([(cx + x * math.cos(a) - y * math.sin(a), cy + x * math.sin(a) + y * math.cos(a)) for x, y in pts], t)


def bar(cx, cy, L, th, t):
    return rrect(cx - L, cy - th, 2 * L, 2 * th, th, t)


def mark(t, cut=False):
    """[(path, fill)] for the fork, plate, keys and spoon. cut=True: one colour, symbols as holes (even-odd)."""
    out = []
    # Fork: three tines, a shoulder and a handle (x 28..34, y 36..72).
    for x in (28.0, 30.3, 32.6):
        out.append((rrect(x, 35.6, 1.4, 10.4, 0.7, t), WHITE))
    out.append((poly([(28, 44.6), (34, 44.6), (34, 46.6), (33.2, 49.2), (32.4, 50.4), (32.4, 70.9), (31.9, 71.8), (31, 72.1),
                      (30.1, 71.8), (29.6, 70.9), (29.6, 50.4), (28.8, 49.2), (28, 46.6)], t), WHITE))
    # Spoon: bowl and handle (x 73..81).
    out.append((ellipse(77, 43.4, 3.9, 6.6, t), WHITE))
    out.append((rrect(75.8, 47.5, 2.4, 24.6, 1.2, t), WHITE))
    # Plate ring and the amber swoosh inside it.
    out.append((ring(54, 54, 17.1, 14.5, t), WHITE))
    out.append((arc_band(54, 54, 12.9, 1.5, -40, 55, t), AMBER if not cut else WHITE))
    # Keys: + − on top, × = below; 8 x 8 with a 2 gap.
    keys = [(45, 45, "+"), (55, 45, "-"), (45, 55, "x"), (55, 55, "=")]
    for x, y, s in keys:
        cx, cy = x + 4, y + 4
        sym = {"+": [cross(cx, cy, 2.35, 0.65, 0, t)], "x": [cross(cx, cy, 2.35, 0.65, 45, t)],
               "-": [bar(cx, cy, 2.35, 0.65, t)], "=": [bar(cx, cy - 1.15, 2.35, 0.6, t), bar(cx, cy + 1.15, 2.35, 0.6, t)]}[s]
        key = rrect(x, y, 8, 8, 1.8, t)
        if cut:
            out.append((key + " " + " ".join(sym), "evenodd"))
        else:
            out.append((key, AMBER if s == "=" else WHITE))
            out.extend((p, NAVY) for p in sym)
    return out


def scale_about(s, cx=54, cy=54, dx=0, dy=0):
    return lambda p: (cx + (p[0] - cx) * s + dx, cy + (p[1] - cy) * s + dy)


# ---------------------------------------------------------------- Android vector drawables

HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by tools/brand/make_brand.py; edit that, not this. -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:aapt="http://schemas.android.com/aapt"\n')


def vd_path(d, fill):
    if fill == "evenodd":
        return f'    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{d}" />\n'
    return f'    <path android:fillColor="{fill}" android:pathData="{d}" />\n'


def vd_gradient_path(d, x0, y0, x1, y1, c0, c1):
    return (f'    <path android:pathData="{d}">\n        <aapt:attr name="android:fillColor">\n'
            f'            <gradient android:type="linear" android:startX="{f(x0)}" android:startY="{f(y0)}" android:endX="{f(x1)}" android:endY="{f(y1)}"\n'
            f'                android:startColor="{c0}" android:endColor="{c1}" />\n        </aapt:attr>\n    </path>\n')


def write_vd(name, w_dp, h_dp, vw, vh, body, comment):
    xml = HEAD.replace("-->\n", f"-->\n<!-- {comment} -->\n", 1)
    xml += f'    android:width="{f(w_dp)}dp" android:height="{f(h_dp)}dp"\n    android:viewportWidth="{f(vw)}" android:viewportHeight="{f(vh)}">\n'
    xml += body + "</vector>\n"
    (DRAW / name).write_text(xml)


ident = lambda p: p  # noqa: E731

write_vd("ic_launcher_background.xml", 108, 108, 108, 108,
         vd_gradient_path("M0,0 H108 V108 H0 Z", 54, 0, 54, 108, NAVY_TOP, NAVY_BOTTOM), "MessWise icon: navy tile.")
write_vd("ic_launcher_foreground.xml", 108, 108, 108, 108, "".join(vd_path(d, c) for d, c in mark(ident)),
         "MessWise icon: fork, plate with + − × = keys, spoon (Atif's logo).")
write_vd("ic_launcher_monochrome.xml", 108, 108, 108, 108, "".join(vd_path(d, c if c == "evenodd" else WHITE) for d, c in mark(ident, cut=True)),
         "MessWise themed icon: one colour.")
# Notification: the mark fills a 24 dp box (content spans x 28..81, y 35.6..72.1).
nt = lambda p: ((p[0] - 26.2) * 24 / 56.5, (p[1] - 26.0) * 24 / 56.5 + 0.0)  # noqa: E731
write_vd("ic_notification.xml", 24, 24, 24, 24, "".join(vd_path(d, c if c == "evenodd" else WHITE) for d, c in mark(nt, cut=True)),
         "MessWise status-bar icon.")
# The tile with the mark, used inside the app (no launcher mask, so the mark is drawn larger).
tile = vd_gradient_path(rrect(0, 0, 108, 108, 28, ident), 54, 0, 54, 108, NAVY_TOP, NAVY_BOTTOM)
tile += f'    <path android:strokeColor="#26FFFFFF" android:strokeWidth="1" android:pathData="{rrect(0.5, 0.5, 107, 107, 27.5, ident)}" />\n'
write_vd("mw_logo_mark.xml", 108, 108, 108, 108, tile + "".join(vd_path(d, c) for d, c in mark(scale_about(1.42))),
         "MessWise logo tile for sign-in and About.")

# ---------------------------------------------------------------- wordmark (Poppins Bold outlines)

font = TTFont(POPPINS)
gs, cmap, hmtx = font.getGlyphSet(), font.getBestCmap(), font["hmtx"]
upm = font["head"].unitsPerEm
cap = font["OS/2"].sCapHeight


def word_paths(text, x0, size, baseline):
    s = size / upm
    x, paths = x0, []
    for ch in text:
        g = cmap[ord(ch)]
        pen = SVGPathPen(gs)
        gs[g].draw(TransformPen(pen, (s, 0, 0, -s, x, baseline)))
        paths.append(pen.getCommands())
        x += hmtx[g][0] * s
    return paths, x


def word_bounds(text, size):
    s = size / upm
    x, lo, hi = 0, 1e9, -1e9
    for ch in text:
        g = cmap[ord(ch)]
        bp = BoundsPen(gs)
        gs[g].draw(bp)
        if bp.bounds:
            lo, hi = min(lo, bp.bounds[1] * s), max(hi, bp.bounds[3] * s)
        x += hmtx[g][0] * s
    return x, lo, hi


SIZE = 100.0
w_mess, lo1, hi1 = word_bounds("Mess", SIZE)
w_wise, lo2, hi2 = word_bounds("Wise", SIZE)
lo, hi = min(lo1, lo2), max(hi1, hi2)
pad = 2.0
VW, VH = w_mess + w_wise + 2 * pad, (hi - lo) + 2 * pad
base = pad + hi
mess, _ = word_paths("Mess", pad, SIZE, base)
wise, _ = word_paths("Wise", pad + w_mess, SIZE, base)
body = "".join(vd_path(d, WHITE) for d in mess if d)
body += "".join(vd_gradient_path(d, pad + w_mess, 0, VW, 0, ORANGE, ORANGE_LIGHT) for d in wise if d)
write_vd("mw_wordmark.xml", VW * 0.36, VH * 0.36, VW, VH, body, "MessWise wordmark: Mess white, Wise orange (Poppins Bold, SIL OFL).")

# ---------------------------------------------------------------- Play Store graphics (SVG, then PNG)


def svg_paths(items, extra=""):
    out = []
    for d, c in items:
        out.append(f'<path d="{d}" fill="{c}"{extra}/>')
    return "\n".join(out)


GRAD = (f'<linearGradient id="navy" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{NAVY_TOP}"/>'
        f'<stop offset="1" stop-color="{NAVY_BOTTOM}"/></linearGradient>'
        f'<linearGradient id="wise" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="{ORANGE_LIGHT}"/>'
        f'<stop offset="1" stop-color="{ORANGE}"/></linearGradient>')

s512 = lambda p: (p[0] * 512 / 108 * 1.18 - 54 * 512 / 108 * 0.18, p[1] * 512 / 108 * 1.18 - 54 * 512 / 108 * 0.18)  # noqa: E731
icon = (f'<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512"><defs>{GRAD}</defs>'
        f'<rect width="512" height="512" fill="url(#navy)"/>\n{svg_paths(mark(s512))}\n</svg>\n')
(STORE / "icon-512.svg").write_text(icon)

# Feature graphic: navy night, orange glow, tile on the left, wordmark and tagline on the right.
ft = lambda p: (p[0] * 2.3 + 96, p[1] * 2.3 + 126)  # noqa: E731  (108 -> 248 px tile at 96,126)
tile_svg = (f'<path d="{rrect(0, 0, 108, 108, 28, ft)}" fill="url(#navy)" stroke="#FFFFFF" stroke-opacity="0.15" stroke-width="2"/>\n'
            + svg_paths(mark(lambda p: ft(scale_about(1.42)(p)))))
wm_scale = 520 / VW
wm = lambda d: f'<path d="{d}" transform="translate(408 150) scale({f(wm_scale)})"'  # noqa: E731
words = "\n".join(wm(d) + f' fill="{WHITE}"/>' for d in mess if d) + "\n" + "\n".join(wm(d) + ' fill="url(#wiseU)"/>' for d in wise if d)
feature = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">
<defs>{GRAD}
<linearGradient id="night" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#13203D"/><stop offset="1" stop-color="#060A14"/></linearGradient>
<linearGradient id="wiseU" gradientUnits="userSpaceOnUse" x1="{f(pad + w_mess)}" y1="0" x2="{f(VW)}" y2="0"><stop offset="0" stop-color="{ORANGE}"/><stop offset="1" stop-color="{ORANGE_LIGHT}"/></linearGradient>
<radialGradient id="glow" cx="0.2" cy="0.55" r="0.55"><stop offset="0" stop-color="{ORANGE}" stop-opacity="0.35"/><stop offset="1" stop-color="{ORANGE}" stop-opacity="0"/></radialGradient>
</defs>
<rect width="1024" height="500" fill="url(#night)"/>
<rect width="1024" height="500" fill="url(#glow)"/>
{tile_svg}
{words}
<text x="410" y="{f(150 + VH * wm_scale + 52)}" font-family="Poppins" font-weight="500" font-size="34" fill="#E6EBF5">Smart Mess. Clear Accounts.</text>
<rect x="412" y="{f(150 + VH * wm_scale + 84)}" width="64" height="4" rx="2" fill="{ORANGE}"/>
<text x="410" y="{f(150 + VH * wm_scale + 124)}" font-family="Poppins" font-weight="400" font-size="22" fill="#A7B3C9">Tea &amp; kitchen bills for hostels and offices</text>
<text x="410" y="{f(150 + VH * wm_scale + 158)}" font-family="Poppins" font-weight="500" font-size="18" fill="#7F8BA3">by KodaWick</text>
</svg>
'''
(STORE / "feature-graphic-1024x500.svg").write_text(feature)
for name, w, h in (("icon-512", 512, 512), ("feature-graphic-1024x500", 1024, 500)):
    subprocess.run(["rsvg-convert", "-w", str(w), "-h", str(h), "-o", str(STORE / f"{name}.png"), str(STORE / f"{name}.svg")], check=True)
print("brand art written; wordmark viewport", f(VW), "x", f(VH))
