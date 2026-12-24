#!/usr/bin/env python3
"""Illustrations originales de Somnia (Brumi et créatures du rêve).

Génère art/svg/*.svg (source), les VectorDrawable Android dans app/src/main/res/drawable/art_*.xml,
et un aperçu art/preview.html. Usage : python3 tools/art/build_art.py
"""
import math
import re
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from ink import icon, ink  # noqa: E402
from svg2vd import convert  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
INK = "#1F1D1A"
WHITE = "#FFFFFF"
BLUSH = "#FF9EC4"
GOLD = "#FFD98A"
GOLD_DEEP = "#F2B84B"


# ---------- primitives ----------
def svg(body, defs="", w=256, h=256):
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %s %s"><defs>%s</defs>%s</svg>' % (w, h, defs, body))


def lin(gid, x1, y1, x2, y2, stops):
    s = "".join('<stop offset="%s" stop-color="%s" stop-opacity="%s"/>' % (o, c, a) for o, c, a in stops)
    return '<linearGradient id="%s" gradientUnits="userSpaceOnUse" x1="%s" y1="%s" x2="%s" y2="%s">%s</linearGradient>' % (gid, x1, y1, x2, y2, s)


def rad(gid, cx, cy, r, stops):
    s = "".join('<stop offset="%s" stop-color="%s" stop-opacity="%s"/>' % (o, c, a) for o, c, a in stops)
    return '<radialGradient id="%s" gradientUnits="userSpaceOnUse" cx="%s" cy="%s" r="%s">%s</radialGradient>' % (gid, cx, cy, r, s)


def circle(cx, cy, r, fill, op=1):
    return '<circle cx="%s" cy="%s" r="%s" fill="%s" opacity="%s"/>' % (cx, cy, r, fill, op)


def ellipse(cx, cy, rx, ry, fill, op=1, rot=None):
    e = '<ellipse cx="%s" cy="%s" rx="%s" ry="%s" fill="%s" opacity="%s"/>' % (cx, cy, rx, ry, fill, op)
    return '<g transform="rotate(%s %s %s)">%s</g>' % (rot, cx, cy, e) if rot else e


def path(d, fill="none", stroke=None, width=None, op=1):
    s = '<path d="%s" fill="%s" opacity="%s"' % (d, fill, op)
    if stroke:
        s += ' stroke="%s" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"' % (stroke, width)
    return s + "/>"


def glow(gid, cx, cy, r, c, a=0.45):
    return rad(gid, cx, cy, r, [(0, c, a), (0.6, c, a * 0.35), (1, c, 0)]), circle(cx, cy, r, "url(#%s)" % gid)


def sparkle(cx, cy, r, fill=GOLD, op=1):
    k = r * 0.18
    d = ("M{x},{t} Q{a},{b} {r_},{y} Q{a},{c} {x},{bt} Q{d},{c} {l},{y} Q{d},{b} {x},{t} Z"
         .format(x=cx, y=cy, t=cy - r, bt=cy + r, r_=cx + r, l=cx - r, a=cx + k, d=cx - k, b=cy - k, c=cy + k))
    return path(d, fill, op=op)


def pen(c):
    """Les traits du visage sont à l'encre, sauf les traits clairs sur un visage sombre."""
    return c if int(c[1:3], 16) + int(c[3:5], 16) + int(c[5:7], 16) > 450 else INK


ASLEEP = False  # vrai pendant le dessin des variantes endormies : yeux clos, sans ombre au sol


def eyes_open(cx, cy, dx, rx=10, ry=12, ink=INK, shine=WHITE):
    if ASLEEP:
        return eyes_closed(cx, cy, dx, ink=ink)
    return "".join(ellipse(x, cy, rx * 0.56, ry * 0.62, pen(ink)) for x in (cx - dx * 1.08, cx + dx * 1.08))


def eyes_closed(cx, cy, dx, w=11, ink=INK, width=5):
    out = ""
    for x in (cx - dx * 1.08, cx + dx * 1.08):
        out += path("M%s %s Q%s %s %s %s" % (x - w, cy - 2, x, cy + w * 0.8, x + w, cy - 2), stroke=pen(ink), width=width)
    return out


def blush(cx, cy, dx, rx=11, ry=7, c=BLUSH, op=0.5):
    return ""


def smile(cx, cy, w=8, ink=INK, width=4):
    """Petit museau : une truffe et une bouche en « w »."""
    c = pen(ink)
    y = cy - 5
    return (path("M%s %s L%s %s L%s %s Z" % (cx - 5, y - 4, cx + 5, y - 4, cx, y + 2), c, c, 2)
            + path("M%s %s Q%s %s %s %s Q%s %s %s %s" % (cx - w * 1.3, y + 5, cx - w * 0.7, y + 13, cx, y + 3, cx + w * 0.7, y + 13, cx + w * 1.3, y + 5),
                   stroke=c, width=width))


def ring(cx, cy, rx, ry, n, r, fill, a0=0, a1=360):
    out = ""
    for i in range(n):
        a = math.radians(a0 + (a1 - a0) * i / (n - 1 if a1 - a0 < 360 else n))
        out += circle(round(cx + rx * math.cos(a), 1), round(cy + ry * math.sin(a), 1), r, fill)
    return out


def mist_gradient(gid, top, bottom, y1, y2, mid=None):
    stops = [(0, top, 1)] + ([(0.5, mid, 1)] if mid else []) + [(1, bottom, 1)]
    return lin(gid, 128, y1, 128, y2, stops)


# ---------- Brumi ----------
def brumi_egg():
    gdef, g = glow("g", 128, 140, 116, "#A9B4FF")
    defs = gdef + mist_gradient("shell", "#F7F8FF", "#AEB8FF", 44, 224, "#DCE1FF")
    egg = "M128 40 C172 40 198 106 198 154 C198 200 168 226 128 226 C88 226 58 200 58 154 C58 106 84 40 128 40 Z"
    body = g + ellipse(128, 228, 56, 9, "#000000", 0.18)
    body += path(egg, "url(#shell)")
    body += ellipse(100, 92, 16, 28, WHITE, 0.45, rot=24)
    body += circle(102, 128, 8, GOLD, 0.9) + circle(156, 108, 6, "#8FE3D4", 0.9)
    body += circle(162, 176, 9, GOLD, 0.8) + circle(106, 190, 6, "#C7A8FF", 0.9) + circle(138, 150, 4, "#8FE3D4", 0.8)
    body += path("M60 160 C92 186 150 128 196 146", stroke=WHITE, width=7, op=0.55)
    body += path("M66 182 C100 204 150 168 186 184", stroke=WHITE, width=5, op=0.35)
    body += sparkle(196, 74, 12) + sparkle(62, 96, 8, WHITE, 0.8)
    return svg(body, defs)


PAPER = "#EDE5D0"      # pelage de Brumi
PAPER_DARK = "#CBC3AA"  # queue, dessous
BRUMI_BODY = ("M44 178 C22 176 20 158 32 148 C24 116 28 84 50 66 C42 44 52 30 66 36 C74 39 78 46 80 54 C94 49 112 49 122 54 "
              "C126 40 138 32 150 38 C162 45 160 60 152 70 C172 90 176 122 166 148 C182 158 176 178 158 177 C150 188 134 187 127 178 "
              "C118 188 100 188 92 178 C82 189 62 188 44 178 Z")


def brumi_face(closed, y=104):
    eyes = (path("M66 %s q8 7 17 1 M118 %s q9 6 17 -1" % (y + 2, y + 3), stroke=INK, width=4.2) if closed
            else ellipse(75, y, 4.8, 6.4, INK) + ellipse(127, y + 1, 4.8, 6.4, INK))
    nose = path("M95 {a} L102 {a} L98.5 {b} Z".format(a=y + 9, b=y + 14), INK, INK, 3)
    mouth = path("M98 {a} c-1 6 -8 7 -11 3 M98 {a} c1 6 8 6 11 2".format(a=y + 15), stroke=INK, width=3.8)
    return eyes + nose + mouth


def brumi_curl(fill=INK):
    return path("M100 52 C94 30 104 18 114 24 C122 30 114 40 107 34", stroke=fill, width=4.6)


ARMS = path("M50 136 c4 8 10 10 16 8 M152 134 c-4 8 -9 11 -15 9", stroke=INK, width=3.8)
TAIL = path("M158 152 C192 154 202 126 186 106 C184 126 176 134 160 132 Z", PAPER_DARK)


def brumi_wrap(body, k=1.2, dx=8, dy=1):
    return svg(ellipse(128, 226, 62 * k / 1.2, 9, "#000000", 0.17) + '<g transform="translate(%s %s) scale(%s)">%s</g>' % (dx, dy, k, body))


def brumi_sprout(closed=False):
    """Tout petit : une boule sans oreilles, une mèche trop grande pour lui."""
    b = path("M52 178 C28 176 28 158 38 150 C28 112 54 78 100 78 C146 78 172 112 162 150 C174 158 172 178 150 177 "
             "C142 187 128 187 120 178 C112 188 92 188 84 178 C76 187 62 187 52 178 Z", PAPER)
    b += path("M98 78 C90 48 106 30 120 40 C130 50 118 62 109 54", stroke=INK, width=5.4)
    return brumi_wrap(b + brumi_face(closed, 120), 0.96, 32, 45)


def brumi_young(closed=False):
    return brumi_wrap(TAIL + path(BRUMI_BODY, PAPER) + brumi_curl() + ARMS + brumi_face(closed), 1.1, 18, 20)


def brumi_grown(closed=False):
    """Adulte : même silhouette, avec un col de fourrure et un croissant doré sur le front."""
    ruff = path("M40 124 C48 142 56 130 62 144 C70 156 78 140 86 152 C94 164 104 164 112 152 C120 140 128 156 136 144 "
                "C142 130 152 142 158 122", stroke=INK, width=3.8)
    moon = path("M105 60 C90 62 88 82 104 85 C97 78 97 67 105 60 Z", GOLD_DEEP)
    return brumi_wrap(TAIL + path(BRUMI_BODY, PAPER) + brumi_curl() + ruff + moon + brumi_face(closed))


def brumi_astral(closed=False):
    """Astral : ailes de papillon de nuit, étoiles dans le pelage, petite couronne."""
    wings = ""
    for sx in (-1, 1):
        x = 98 + sx * 56
        wings += path("M{a} 112 C{b} 70 {c} 56 {d} 74 C{e} 94 {f} 116 {a} 138 Z".format(
            a=x, b=x + sx * 18, c=x + sx * 38, d=x + sx * 42, e=x + sx * 40, f=x + sx * 28), "#E6B455")
        wings += path("M%s 104 Q%s 88 %s 82" % (x + sx * 8, x + sx * 18, x + sx * 32), stroke=INK, width=3)
    stars = "".join(path("M%s %s h8 M%s %s v8" % (x - 4, y, x, y - 4), stroke="#B4772A", width=3.4)
                    for x, y in ((56, 128), (140, 136), (112, 160), (74, 158), (148, 92)))
    crown = path("M78 54 L74 34 L88 44 L99 24 L110 44 L125 34 L121 54 Q99 48 78 54 Z", "#E6B455")
    return brumi_wrap(wings + TAIL + path(BRUMI_BODY, PAPER) + stars + crown + brumi_face(closed))


# ---------- Créatures ----------
def plumeline():
    gdef, g = glow("g", 128, 140, 112, "#8FA4FF")
    defs = gdef + mist_gradient("fluff", "#F2F5FF", "#AEBEFF", 70, 210)
    defs += lin("feather", 0, -40, 0, 40, [(0, "#FFFFFF", 1), (1, "#BCCBFF", 1)])
    body = g + ellipse(128, 222, 54, 8, "#000000", 0.16)
    for sx in (-1, 1):
        for (dx, dy, rot) in ((50, 124, 55), (56, 144, 75), (52, 164, 100)):
            body += '<g transform="translate(%s %s) rotate(%s)">%s</g>' % (
                128 + sx * dx, dy, sx * rot, ellipse(0, -16, 12, 30, "url(#feather)"))
    for k, ang in enumerate((-25, 0, 25)):
        body += '<g transform="translate(%s %s) rotate(%s)">%s</g>' % (128 + ang * 0.8, 74 - (0 if ang else 6), ang, ellipse(0, -14, 7, 20, "url(#feather)"))
    body += ring(128, 140, 58, 54, 14, 17, "url(#fluff)")
    body += circle(128, 140, 60, "url(#fluff)")
    body += ellipse(104, 108, 16, 8, WHITE, 0.6, rot=-30)
    body += ellipse(128, 166, 30, 20, WHITE, 0.35)
    body += eyes_open(128, 134, 24, rx=10, ry=12)
    body += path("M120 150 L128 160 L136 150 Q128 146 120 150 Z", GOLD_DEEP)
    body += blush(128, 154, 40, 9, 6)
    body += sparkle(206, 84, 10, WHITE, 0.9) + sparkle(52, 196, 7, GOLD)
    return svg(body, defs)


def dormouflon():
    gdef, g = glow("g", 128, 140, 116, "#6C7BD9", 0.5)
    defs = gdef + mist_gradient("wool", "#E4E8FF", "#8E9AF0", 60, 220)
    defs += lin("face", 128, 110, 128, 190, [(0, "#4B5196", 1), (1, "#2C2F66", 1)])
    defs += lin("horn", 0, 0, 0, 40, [(0, "#FFE3A8", 1), (1, "#E7A94A", 1)])
    body = g + ellipse(128, 226, 64, 9, "#000000", 0.2)
    body += ellipse(98, 212, 10, 14, "#2C2F66") + ellipse(158, 212, 10, 14, "#2C2F66")
    for (x, y, r) in [(70, 150, 30), (186, 150, 30), (84, 110, 30), (172, 110, 30), (128, 92, 34), (96, 186, 30),
                      (160, 186, 30), (128, 196, 30), (64, 182, 22), (192, 182, 22), (106, 82, 22), (150, 82, 22)]:
        body += circle(x, y, r, "url(#wool)")
    body += circle(128, 146, 56, "url(#wool)")
    body += ellipse(104, 92, 16, 8, WHITE, 0.55, rot=-25)
    for sx in (-1, 1):
        x = 128 + sx * 44
        body += path("M{a} 128 C{b} 112 {c} 140 {d} 148 C{e} 156 {f} 140 {g} 138".format(
            a=x, b=x + sx * 34, c=x + sx * 40, d=x + sx * 22, e=x + sx * 8, f=x + sx * 6, g=x + sx * 16), stroke="#F2C97A", width=13)
    body += ellipse(128, 150, 42, 38, "url(#face)")
    body += circle(116, 112, 13, "url(#wool)") + circle(140, 112, 13, "url(#wool)") + circle(128, 106, 14, "url(#wool)")
    body += eyes_closed(128, 148, 17, w=9, ink="#E8EAFF", width=4)
    body += blush(128, 162, 24, 7, 4, op=0.55)
    body += path("M123 170 Q128 174 133 170", stroke="#E8EAFF", width=3)
    body += path("M188 58 L204 58 L188 74 L204 74", stroke="#E8EAFF", width=4, op=0.8)
    body += path("M210 34 L220 34 L210 44 L220 44", stroke="#E8EAFF", width=3, op=0.6)
    return svg(body, defs)


def tourbillot():
    gdef, g = glow("g", 128, 140, 112, "#F2A07B", 0.4)
    defs = gdef + mist_gradient("fur", "#FFE2D2", "#E5814F", 70, 210)
    body = g + ellipse(128, 222, 54, 8, "#000000", 0.18)
    body += path("M176 176 C214 180 228 140 206 122 C190 110 170 124 182 138 C190 146 200 138 196 132",
                 stroke="#E8875A", width=16)
    body += path("M118 74 C114 56 128 44 140 50 C150 56 144 68 136 64", stroke="#F6B08E", width=7)
    body += circle(136, 64, 7, "#FFD3BE")
    body += '<g transform="rotate(-8 128 142)">%s</g>' % ellipse(128, 142, 64, 62, "url(#fur)")
    body += ellipse(102, 110, 16, 8, WHITE, 0.55, rot=-35)
    body += path("M128 186 C122 186 121 179 127 178 C133 177 135 184 131 189 C125 196 116 191 117 183",
                 stroke="#FFF1E8", width=4, op=0.85)
    body += eyes_open(128, 132, 26, rx=10, ry=12, ink="#3A1E14")
    body += path("M102 114 L116 120", stroke="#3A1E14", width=4) + path("M154 114 L140 120", stroke="#3A1E14", width=4)
    body += path("M112 150 Q128 168 144 150 Q128 156 112 150 Z", "#3A1E14")
    body += ellipse(128, 157, 6, 3, "#FF8FA8")
    body += blush(128, 150, 42, 9, 6, op=0.45)
    body += path("M44 120 Q36 140 46 160", stroke=WHITE, width=4, op=0.5)
    body += path("M30 132 Q26 142 32 152", stroke=WHITE, width=3, op=0.35)
    body += path("M210 72 Q222 84 218 100", stroke=WHITE, width=4, op=0.5)
    return svg(body, defs)


def givrelin():
    gdef, g = glow("g", 128, 140, 116, "#9FD8FF", 0.5)
    defs = gdef + mist_gradient("ice", "#FFFFFF", "#8CCBF5", 70, 212, "#D8F1FF")
    defs += lin("crystal", 0, -34, 0, 0, [(0, "#FFFFFF", 1), (1, "#9FD8FF", 1)])
    body = g + ellipse(128, 222, 52, 8, "#000000", 0.16)
    for ang, l in ((-50, 24), (-25, 30), (0, 38), (25, 30), (50, 24)):
        body += '<g transform="translate(128 96) rotate(%s)">%s</g>' % (
            ang, path("M0 %s L8 -6 L0 4 L-8 -6 Z" % (-l - 8), "url(#crystal)"))
    body += ellipse(92, 186, 14, 10, "#CDEBFF") + ellipse(164, 186, 14, 10, "#CDEBFF")
    body += path("M128 84 C178 84 196 124 192 158 C188 194 160 208 128 208 C96 208 68 194 64 158 C60 124 78 84 128 84 Z", "url(#ice)")
    body += ellipse(100, 112, 16, 8, WHITE, 0.7, rot=-30)
    for a in (0, 60, 120):
        body += '<g transform="rotate(%s 128 176)">%s</g>' % (a, path("M128 162 L128 190 M122 166 L128 171 L134 166 M122 186 L128 181 L134 186", stroke=WHITE, width=3))
    body += eyes_open(128, 140, 24, rx=10, ry=12, ink="#1F3A5C")
    body += blush(128, 158, 40, 9, 6, c="#FFB8D2", op=0.5)
    body += smile(128, 156, 6, ink="#1F3A5C")
    body += sparkle(52, 90, 10, WHITE) + sparkle(206, 120, 8, WHITE) + sparkle(196, 196, 6, "#CDEBFF")
    body += circle(60, 160, 3, WHITE, 0.9) + circle(214, 70, 3, WHITE, 0.9) + circle(40, 200, 2, WHITE, 0.8)
    return svg(body, defs)


# ---------- Créatures (suite) ----------
def face(cx, ey, dx, ink=INK, closed=False, rx=10, ry=12, blush_c=BLUSH, mouth=True, shine=WHITE):
    out = eyes_closed(cx, ey, dx, ink=ink) if closed else eyes_open(cx, ey, dx, rx, ry, ink=ink, shine=shine)
    out += blush(cx, ey + 18, dx + 15, 9, 6, c=blush_c, op=0.45)
    if mouth:
        out += smile(cx, ey + 18, 6, ink=ink)
    return out


def base(glow_c, a=0.45, shadow_rx=52):
    gdef, g = glow("g", 128, 140, 114, glow_c, a)
    return gdef, g + ellipse(128, 222, shadow_rx, 8, "#000000", 0.17)


def frissonnette():
    gd, b = base("#6CC5CF")
    defs = gd + mist_gradient("m", "#F2FCFD", "#7FCFD9", 64, 214)
    b += path("M118 70 C116 54 128 46 136 52", stroke="#BDEFF3", width=5) + circle(137, 52, 6, "#FFFFFF")
    b += path("M64 150 C64 96 92 66 128 66 C164 66 192 96 192 150 L192 196 Q180 212 168 196 Q156 180 144 196 "
              "Q132 212 120 196 Q108 180 96 196 Q84 212 72 196 Q64 186 64 176 Z", "url(#m)")
    b += ellipse(100, 98, 16, 8, WHITE, 0.6, rot=-30)
    b += path("M80 168 Q100 158 120 168 T160 168", stroke=WHITE, width=4, op=0.5)
    b += face(128, 128, 24, ink="#1F4A52")
    b += sparkle(206, 88, 8, WHITE) + sparkle(48, 120, 6, "#BDEFF3")
    return svg(b, defs)


def veilleuse():
    gd, b = base("#FFC94D", 0.5)
    defs = gd + mist_gradient("m", "#FFF7DD", "#F5C65A", 70, 200)
    defs += rad("lamp", 128, 186, 44, [(0, "#FFFBE0", 1), (0.5, "#FFE48A", 1), (1, "#FFC94D", 1)])
    defs += lin("w", 0, -30, 0, 30, [(0, "#FFFFFF", 0.9), (1, "#FFF1C2", 0.35)])
    for sx in (-1, 1):
        b += '<g transform="translate(%s 104) rotate(%s)">%s</g>' % (128 + sx * 46, sx * 40, ellipse(0, -14, 22, 34, "url(#w)"))
    for sx in (-1, 1):
        b += path("M%s 88 C%s 64 %s 52 %s 48" % (128 + sx * 14, 128 + sx * 18, 128 + sx * 28, 128 + sx * 36), stroke="#5A4A2A", width=4)
        b += circle(128 + sx * 36, 48, 8, "#FFF4B8") + circle(128 + sx * 36, 48, 14, "#FFE48A", 0.35)
    b += circle(128, 186, 40, "#FFE48A", 0.35) + circle(128, 186, 32, "url(#lamp)")
    b += ellipse(128, 130, 50, 46, "url(#m)")
    b += ellipse(106, 106, 14, 7, WHITE, 0.6, rot=-30)
    b += face(128, 128, 20, ink="#4A3A1A", closed=True)
    return svg(b, defs)


def brumelot():
    gd, b = base("#9DB4CC", 0.4, 46)
    defs = gd + lin("m", 40, 120, 220, 160, [(0, "#C8D6E5", 1), (1, "#F4F7FB", 1)])
    b += path("M64 170 C34 176 18 150 34 134 C44 124 60 132 54 144", stroke="#C8D6E5", width=14)
    b += circle(96, 92, 16, "#DDE6F0") + circle(160, 92, 16, "#DDE6F0")
    b += path("M60 150 C60 104 92 84 132 84 C176 84 204 110 200 148 C196 186 164 200 128 200 C92 200 60 188 60 150 Z", "url(#m)")
    b += ellipse(150, 104, 18, 8, WHITE, 0.6, rot=-15)
    b += path("M84 182 Q112 192 140 184", stroke=WHITE, width=5, op=0.5)
    b += path("M106 136 Q116 130 126 136", stroke=INK, width=5) + path("M146 136 Q156 130 166 136", stroke=INK, width=5)
    b += eyes_closed(136, 140, 19) if ASLEEP else ellipse(116, 140, 7, 5, INK) + ellipse(156, 140, 7, 5, INK)
    b += blush(136, 158, 34, 9, 6, op=0.4) + smile(136, 158, 6)
    return svg(b, defs)


def songelune():
    gd, b = base("#B38CFF", 0.5)
    defs = gd + mist_gradient("m", "#FAF6FF", "#B9A0FF", 80, 214)
    defs += lin("w", 0, -30, 0, 30, [(0, "#FFFFFF", 0.9), (1, "#D7C4FF", 0.4)])
    for sx in (-1, 1):
        b += '<g transform="translate(%s 140) rotate(%s)">%s</g>' % (128 + sx * 62, sx * 60, ellipse(0, -20, 18, 34, "url(#w)"))
    b += ellipse(128, 150, 62, 58, "url(#m)")
    b += path("M92 92 C96 52 160 52 164 92 C150 70 106 70 92 92 Z", GOLD)
    b += path("M150 46 C134 46 126 64 136 76 C126 74 120 60 130 48 C136 44 144 44 150 46 Z", GOLD_DEEP)
    b += ellipse(104, 120, 15, 8, WHITE, 0.55, rot=-30)
    b += face(128, 150, 24, closed=True)
    for (x, y, r) in [(50, 70, 9), (210, 60, 11), (220, 190, 7), (40, 196, 6)]:
        b += sparkle(x, y, r, GOLD if r > 8 else WHITE)
    return svg(b, defs)


def abyssin():
    gd, b = base("#4F7BD0", 0.5, 56)
    defs = gd + lin("m", 128, 84, 128, 200, [(0, "#6F8FD0", 1), (1, "#2A4580", 1)])
    b += path("M200 140 C222 112 240 112 238 126 C236 138 226 142 214 142 C226 146 236 152 236 162 C236 176 218 170 200 146 Z", "#4E6FB4")
    b += path("M118 92 C126 66 150 64 158 88 Z", "#5C7EC4")
    b += ellipse(128, 142, 80, 58, "url(#m)")
    b += path("M60 160 C90 196 166 196 196 160 C170 176 90 176 60 160 Z", "#A9C2F2", op=0.85)
    b += ellipse(96, 110, 18, 8, WHITE, 0.4, rot=-20)
    b += face(116, 134, 26, ink="#0F1D3D", shine="#DDE8FF")
    for (x, y, r) in [(54, 92, 7), (40, 70, 5), (60, 52, 4), (204, 76, 6)]:
        b += circle(x, y, r, "#BFD4FF", 0.25) + '<circle cx="%s" cy="%s" r="%s" fill="none" stroke="#DDE8FF" stroke-width="2" opacity="0.7"/>' % (x, y, r)
    return svg(b, defs)


def mousselin():
    gd, b = base("#4E8F7A", 0.5)
    defs = gd + mist_gradient("m", "#BFE6D6", "#3E7A66", 78, 214)
    b += circle(84, 102, 18, "#5FA38C") + circle(172, 102, 18, "#5FA38C") + circle(84, 102, 8, "#A8DCC9") + circle(172, 102, 8, "#A8DCC9")
    b += ring(128, 146, 64, 58, 16, 14, "url(#m)")
    b += circle(128, 146, 64, "url(#m)")
    for (x, y, rot) in [(112, 82, -30), (132, 78, 10), (150, 86, 40)]:
        b += ellipse(x, y, 8, 16, "#7FD08A", rot=rot)
    b += path("M150 82 C156 70 168 70 170 80 C164 78 158 80 150 82 Z", "#F2A6C8")
    b += circle(92, 176, 7, "#E8F5EF", 0.7) + circle(168, 168, 5, "#E8F5EF", 0.7) + circle(150, 196, 6, "#E8F5EF", 0.6)
    b += ellipse(104, 116, 16, 8, WHITE, 0.45, rot=-30)
    b += face(128, 142, 24, ink="#1E3A30", closed=True)
    return svg(b, defs)


def lentorne():
    gd, b = base("#7B5BD0", 0.5)
    defs = gd + mist_gradient("m", "#CBB6FA", "#4A2F8C", 70, 214)
    b += path("M172 182 C206 196 222 170 212 150", stroke="#5B3F9E", width=12) + circle(212, 148, 10, "#C0A8F5")
    for sx in (-1, 1):
        x = 128 + sx * 30
        b += path("M%s 92 C%s 60 %s 40 %s 44 C%s 56 %s 64 %s 70" % (x, x + sx * 6, x + sx * 30, x + sx * 40, x + sx * 30, x + sx * 26, x + sx * 34),
                  stroke="#E9DDB8", width=9)
        b += ellipse(128 + sx * 58, 112, 16, 9, "#8C6CD6", rot=sx * 30)
    b += ellipse(128, 146, 64, 60, "url(#m)")
    b += circle(92, 168, 7, "#E6DBFF", 0.6) + circle(166, 160, 6, "#E6DBFF", 0.6) + circle(150, 190, 5, "#E6DBFF", 0.5)
    b += ellipse(104, 118, 15, 7, WHITE, 0.45, rot=-30)
    b += face(128, 140, 24, ink="#1E1340", closed=True)
    return svg(b, defs)


def onirion():
    gd, b = base("#7B8CFF", 0.6, 64)
    defs = gd + mist_gradient("m", "#4B5FB8", "#141E4D", 60, 222)
    defs += lin("w", 128, 50, 128, 190, [(0, "#FFF4D6", 0.95), (1, "#7B8CFF", 0.3)])
    for sx in (-1, 1):
        x0 = 128 + sx * 50
        b += path("M{a} 130 C{b} 70 {c} 46 {d} 56 C{e} 80 {f} 110 {a} 160 Z".format(
            a=x0, b=x0 + sx * 30, c=x0 + sx * 64, d=x0 + sx * 72, e=x0 + sx * 66, f=x0 + sx * 44), "url(#w)")
    b += path("M170 194 C214 206 236 176 222 146", stroke="#2A3A80", width=14) + sparkle(222, 142, 10, GOLD)
    b += ellipse(128, 142, 74, 70, "url(#m)")
    for (x, y, r) in [(96, 160, 2.5), (164, 118, 3), (150, 182, 2), (104, 116, 2), (176, 158, 2.5), (120, 194, 2), (140, 100, 2)]:
        b += circle(x, y, r, "#FFF4D6", 0.85)
    b += path("M96 76 L106 52 L118 70 L128 44 L138 70 L150 52 L160 76 Z", GOLD)
    b += circle(128, 62, 5, "#8FE3D4")
    b += ellipse(98, 108, 18, 8, WHITE, 0.3, rot=-28)
    b += face(128, 140, 28, ink="#0A0F2A", shine="#FFE6A8", blush_c="#B79CFF")
    b += path("M118 146 C122 150 134 150 138 146", stroke=GOLD, width=3, op=0.6)
    for (x, y, r) in [(34, 40, 10), (226, 34, 12), (30, 200, 7), (232, 210, 8)]:
        b += sparkle(x, y, r, "#FFF4D6")
    return svg(b, defs)


def grignoton():
    gd, b = base("#D99A6C", 0.4)
    defs = gd + mist_gradient("m", "#FBE3CE", "#C47E4B", 74, 214)
    for sx in (-1, 1):
        b += circle(128 + sx * 52, 86, 22, "#C9895A") + circle(128 + sx * 52, 86, 12, "#F7C9C2")
    b += ellipse(128, 148, 70, 64, "url(#m)")
    b += ellipse(128, 172, 40, 30, "#FFF4EA", 0.8)
    b += ellipse(92, 160, 18, 14, "#F6CBB0") + ellipse(164, 160, 18, 14, "#F6CBB0")
    b += circle(118, 120, 7, "#F2D7C0", 0.6) + circle(150, 110, 5, "#F2D7C0", 0.6)
    b += face(128, 136, 24, ink="#3A2414", mouth=False)
    b += ellipse(128, 150, 6, 4, "#8A4A3A")
    b += path("M122 156 Q128 162 134 156", stroke="#8A4A3A", width=3)
    b += '<g transform="rotate(-15 128 196)">%s</g>' % (ellipse(128, 196, 16, 12, "#8FE3D4") + sparkle(128, 196, 8, WHITE))
    b += ellipse(104, 194, 9, 7, "#E8B48F") + ellipse(152, 194, 9, 7, "#E8B48F")
    return svg(b, defs)


def cliquetis():
    gd, b = base("#E8C468", 0.45)
    defs = gd + mist_gradient("m", "#FFF4D2", "#D9A93E", 74, 214)
    b += path("M128 78 C124 58 140 48 150 56 C158 62 152 72 144 68", stroke="#C99A2E", width=6)
    for sx in (-1, 1):
        b += path("M%s 98 L%s 70 L%s 96 Z" % (128 + sx * 30, 128 + sx * 44, 128 + sx * 52), "#C99A2E")
    b += ellipse(128, 146, 66, 62, "url(#m)")
    b += circle(128, 176, 18, "#FFFFFF", 0.35) + '<circle cx="128" cy="176" r="18" fill="none" stroke="#C99A2E" stroke-width="3"/>'
    b += path("M128 176 L128 164 M128 176 L137 180", stroke="#8A6A1E", width=3)
    b += ellipse(104, 116, 15, 8, WHITE, 0.6, rot=-30)
    b += face(128, 136, 24, ink="#3A2C0A")
    for (x1, y1, x2, y2) in [(46, 150, 30, 146), (50, 170, 34, 176), (210, 150, 226, 146), (206, 170, 222, 176)]:
        b += path("M%s %s L%s %s" % (x1, y1, x2, y2), stroke="#FFE7A0", width=4, op=0.7)
    return svg(b, defs)


def orageon():
    gd, b = base("#7D8AA6", 0.45)
    defs = gd + mist_gradient("m", "#E3E8F2", "#6A7794", 60, 200)
    b += path("M150 180 L134 208 L148 208 L136 236 L168 198 L152 198 L164 180 Z", "#FFD24A")
    for (x, y, r) in [(80, 136, 34), (176, 136, 34), (104, 102, 34), (156, 100, 30), (128, 92, 30), (128, 150, 46),
                      (70, 164, 24), (186, 164, 24), (100, 172, 28), (156, 172, 28)]:
        b += circle(x, y, r, "url(#m)")
    b += ellipse(100, 92, 16, 8, WHITE, 0.6, rot=-25)
    b += path("M100 118 L118 126", stroke="#2A3048", width=5) + path("M156 118 L138 126", stroke="#2A3048", width=5)
    b += face(128, 138, 22, ink="#2A3048", mouth=False)
    b += path("M118 162 Q128 154 138 162", stroke="#2A3048", width=4)
    for (x, y) in [(70, 206), (96, 220), (186, 212)]:
        b += path("M%s %s C%s %s %s %s %s %s Z" % (x, y - 12, x - 7, y, x + 7, y, x, y - 12), "#9FD8FF")
        b += circle(x, y - 1, 6, "#9FD8FF")
    return svg(b, defs)


def flocondor():
    gd, b = base("#5E8FD0", 0.5, 64)
    defs = gd + mist_gradient("m", "#F2F8FF", "#7FA8DD", 80, 214)
    b += path("M60 178 C40 150 60 112 92 118 C70 128 66 156 84 170", stroke="#B9D4F2", width=18)
    b += circle(176, 102, 18, "#A9C6EC") + circle(176, 102, 8, "#E6F0FF")
    b += ellipse(132, 158, 76, 56, "url(#m)")
    b += path("M64 176 C90 206 176 210 204 174 C190 196 90 198 64 176 Z", "#E6F0FF")
    b += path("M90 112 C100 90 160 86 176 110 C150 98 112 100 90 112 Z", WHITE)
    b += circle(110, 160, 6, "#E6F0FF", 0.7) + circle(164, 150, 5, "#E6F0FF", 0.7)
    b += ellipse(104, 132, 16, 7, WHITE, 0.6, rot=-20)
    b += face(140, 150, 22, ink="#1F3A5C", closed=True, blush_c="#FFB8D2")
    for a in (0, 60, 120):
        b += '<g transform="rotate(%s 214 66)">%s</g>' % (a, path("M214 52 L214 80", stroke=WHITE, width=3))
    for a in (0, 60, 120):
        b += '<g transform="rotate(%s 42 74)">%s</g>' % (a, path("M42 64 L42 84", stroke="#CDEBFF", width=3))
    return svg(b, defs)


def lanternelle():
    gd, b = base("#FF9F3D", 0.6)
    defs = gd + rad("m", 128, 150, 70, [(0, "#FFF7DD", 1), (0.6, "#FFC46B", 1), (1, "#F08A2E", 1)])
    defs += lin("w", 0, -30, 0, 30, [(0, "#FFFFFF", 0.9), (1, "#FFE0A8", 0.3)])
    for sx in (-1, 1):
        b += '<g transform="translate(%s 128) rotate(%s)">%s</g>' % (128 + sx * 60, sx * 55, ellipse(0, -18, 20, 36, "url(#w)"))
    b += path("M104 82 L152 82 L148 94 L108 94 Z", "#B5541A")
    b += path("M100 206 L156 206 L150 216 L106 216 Z", "#B5541A")
    b += ellipse(128, 150, 62, 58, "url(#m)")
    for x in (98, 128, 158):
        b += path("M%s 96 Q%s 150 %s 204" % (x, x + (x - 128) * 0.35, x), stroke="#E07A20", width=3, op=0.5)
    b += path("M106 60 L116 44 L128 58 L140 44 L150 60 Z", GOLD) + sparkle(128, 36, 8, "#FFF4D6")
    b += face(128, 146, 22, ink="#5A2A08", shine="#FFFBE6")
    for (x, y, r) in [(40, 80, 9), (218, 70, 10), (44, 196, 6), (214, 200, 7)]:
        b += sparkle(x, y, r, "#FFE7A8")
    return svg(b, defs)


def citrouillon():
    gd, b = base("#E0701A", 0.5)
    defs = gd + mist_gradient("m", "#FFC88A", "#E06A12", 80, 214)
    b += path("M128 86 C126 70 132 60 140 56", stroke="#5E7A3A", width=8)
    b += path("M138 64 C150 52 168 56 170 66 C158 70 146 70 138 64 Z", "#7FBF5A")
    for (x, rx) in [(84, 34), (172, 34), (106, 36), (150, 36), (128, 40)]:
        b += ellipse(x, 150, rx, 60, "url(#m)")
    for x in (106, 150):
        b += path("M%s 96 Q%s 150 %s 206" % (x, x + (x - 128) * 0.3, x), stroke="#C9580E", width=3, op=0.6)
    b += ellipse(106, 116, 14, 7, WHITE, 0.5, rot=-30)
    b += face(128, 142, 26, ink="#3A1A06", mouth=False)
    b += path("M110 164 Q119 172 128 164 Q137 172 146 164", stroke="#3A1A06", width=4)
    b += sparkle(212, 92, 8, GOLD) + sparkle(46, 104, 6, GOLD)
    return svg(b, defs)


def brumoire():
    gd, b = base("#7E5FC4", 0.6)
    defs = gd + mist_gradient("m", "#8E78C8", "#2E2450", 70, 214)
    defs += lin("w", 128, 60, 128, 180, [(0, "#B7A4E0", 0.8), (1, "#4A3B6B", 0.2)])
    for sx in (-1, 1):
        x0 = 128 + sx * 48
        b += path("M{a} 120 L{b} 70 L{c} 100 L{d} 86 L{e} 122 L{f} 116 L{a} 150 Z".format(
            a=x0, b=x0 + sx * 50, c=x0 + sx * 56, d=x0 + sx * 76, e=x0 + sx * 66, f=x0 + sx * 76), "url(#w)")
        b += path("M%s 90 C%s 70 %s 58 %s 56" % (128 + sx * 24, 128 + sx * 26, 128 + sx * 36, 128 + sx * 44), stroke="#B7A4E0", width=9)
    b += path("M66 150 C66 102 94 80 128 80 C162 80 190 102 190 150 L190 200 Q178 186 166 200 Q154 214 142 200 "
              "Q128 186 114 200 Q102 214 90 200 Q78 186 66 200 Z", "url(#m)")
    b += ellipse(104, 110, 14, 7, WHITE, 0.3, rot=-30)
    b += face(128, 140, 24, ink="#E9E0FF", shine="#2E2450", blush_c="#B38CFF")
    b += sparkle(46, 60, 7, "#B7A4E0") + sparkle(212, 196, 6, "#B7A4E0")
    return svg(b, defs)


def bourgeonnet():
    gd, b = base("#6DBF57", 0.45)
    defs = gd + mist_gradient("m", "#EFFBE8", "#7CC765", 82, 214)
    b += path("M128 92 C128 76 128 66 128 58", stroke="#4E9A3E", width=6)
    b += path("M128 72 C108 56 90 62 88 74 C104 80 118 80 128 72 Z", "#7FD08A")
    b += path("M128 64 C146 46 166 50 170 62 C154 70 140 70 128 64 Z", "#6DBF57")
    b += ellipse(128, 52, 9, 12, "#F7B9D3")
    b += ellipse(128, 150, 62, 58, "url(#m)")
    b += ellipse(92, 200, 13, 9, "#A8DC8F") + ellipse(164, 200, 13, 9, "#A8DC8F")
    b += ellipse(104, 120, 15, 8, WHITE, 0.6, rot=-30)
    b += face(128, 146, 22, ink="#1E3A14")
    b += sparkle(206, 80, 8, "#FFF4B8") + sparkle(50, 116, 6, WHITE)
    return svg(b, defs)


def petalune():
    gd, b = base("#DB78A8", 0.45)
    defs = gd + mist_gradient("m", "#FFF0F7", "#E59AC0", 92, 206)
    defs += lin("p", 0, -60, 0, 0, [(0, "#FFE3F0", 1), (1, "#F2A6C8", 1)])
    for a in range(0, 360, 45):
        b += '<g transform="translate(128 150) rotate(%s)">%s</g>' % (a, ellipse(0, -52, 24, 34, "url(#p)"))
    b += circle(128, 150, 52, "url(#m)")
    b += path("M108 98 L116 82 L128 94 L140 82 L148 98 Z", GOLD)
    b += ellipse(110, 128, 13, 7, WHITE, 0.6, rot=-30)
    b += face(128, 148, 20, ink="#4A1A30", closed=True, blush_c="#FF7FAF")
    return svg(b, defs)


def solsticelle():
    gd, b = base("#FFC02E", 0.55)
    defs = gd + mist_gradient("m", "#FFFBE6", "#FFC94A", 84, 210)
    defs += lin("w", 0, -30, 0, 30, [(0, "#FFFFFF", 0.9), (1, "#FFE9A0", 0.35)])
    for a in range(0, 360, 30):
        b += '<g transform="rotate(%s 128 148)">%s</g>' % (a, path("M120 74 L128 58 L136 74 Z", "#FFD24A"))
    for sx in (-1, 1):
        b += '<g transform="translate(%s 134) rotate(%s)">%s</g>' % (128 + sx * 66, sx * 60, ellipse(0, -16, 16, 30, "url(#w)"))
    b += circle(128, 148, 66, "#FFE07A", 0.5) + circle(128, 148, 58, "url(#m)")
    b += path("M118 82 C114 70 124 62 132 66", stroke="#F2B84B", width=5)
    b += ellipse(106, 122, 14, 7, WHITE, 0.65, rot=-30)
    b += face(128, 144, 22, ink="#5A3A06")
    return svg(b, defs)


def meduzephyr():
    gd, b = base("#45B5C4", 0.5)
    defs = gd + lin("m", 128, 70, 128, 160, [(0, "#E8FBFD", 0.95), (1, "#7FD6E0", 0.85)])
    for i, x in enumerate((92, 112, 132, 152, 168)):
        w = -10 if i % 2 else 10
        b += path("M%s 150 C%s 176 %s 188 %s 214" % (x, x + w, x - w, x + w * 0.6), stroke="#9FE3EA", width=6, op=0.8)
    b += path("M60 150 C60 98 92 70 128 70 C164 70 196 98 196 150 Q180 162 162 152 Q146 164 128 152 Q110 164 94 152 Q76 162 60 150 Z", "url(#m)")
    b += path("M76 130 C92 112 164 112 180 130", stroke=WHITE, width=4, op=0.5)
    b += ellipse(100, 96, 16, 8, WHITE, 0.7, rot=-30)
    b += face(128, 120, 22, ink="#0F3A42", blush_c="#FFB3C7")
    for (x, y, r) in [(46, 70, 6), (212, 90, 7), (204, 200, 5)]:
        b += '<circle cx="%s" cy="%s" r="%s" fill="none" stroke="#C8F2F6" stroke-width="2" opacity="0.8"/>' % (x, y, r)
    return svg(b, defs)


# ---------- Décor : la chambre (360 × 240) ----------
def room():
    defs = lin("wall", 180, 0, 180, 200, [(0, "#141A45", 1), (1, "#2B3070", 1)])
    defs += lin("sky", 265, 30, 265, 130, [(0, "#070B22", 1), (1, "#28307A", 1)])
    defs += lin("floor", 180, 190, 180, 240, [(0, "#1A1F4D", 1), (1, "#0E1230", 1)])
    defs += lin("wood", 145, 104, 145, 200, [(0, "#6E5BC0", 1), (1, "#3D3285", 1)])
    defs += lin("quilt", 145, 160, 145, 224, [(0, "#9AA6F7", 1), (1, "#5A66CF", 1)])
    defs += lin("curtain", 0, 20, 0, 150, [(0, "#B9A8FF", 1), (1, "#7B68D8", 1)])
    defs += rad("lampglow", 52, 92, 60, [(0, "#FFD98A", 0.55), (0.5, "#FFD98A", 0.15), (1, "#FFD98A", 0)])
    defs += rad("moonglow", 286, 60, 40, [(0, "#FFF4D6", 0.5), (1, "#FFF4D6", 0)])
    b = path("M0 0 H360 V240 H0 Z", "url(#wall)")
    for (x, y) in [(20, 30), (70, 18), (120, 40), (160, 14), (30, 150), (190, 60), (180, 150), (340, 160), (110, 90), (345, 20)]:
        b += sparkle(x, y, 3, "#3E4690")
    b += path("M0 186 H360 V240 H0 Z", "url(#floor)")
    b += ellipse(170, 226, 150, 12, "#3A3F8C", 0.55)
    # fenêtre
    b += path("M208 134 V76 A57 57 0 0 1 322 76 V134 Z", "#3A3F7A")
    b += path("M216 128 V78 A49 49 0 0 1 314 78 V128 Z", "url(#sky)")
    b += circle(286, 60, 40, "url(#moonglow)")
    b += path("M294 44 C278 42 266 56 268 72 C270 86 284 94 298 90 C286 86 278 76 280 64 C282 54 288 48 294 44 Z", "#FFE6A8")
    for (x, y, r) in [(236, 66, 3.5), (252, 96, 2.5), (300, 112, 3), (232, 110, 2), (262, 50, 2)]:
        b += sparkle(x, y, r * 1.6, WHITE)
    b += path("M265 26 V128 M216 92 H314", stroke="#3A3F7A", width=5)
    b += path("M204 136 H326", stroke="#4A4F90", width=8)
    # rideaux
    b += path("M196 14 C206 60 200 110 214 150 L190 150 C184 104 184 50 186 14 Z", "url(#curtain)")
    b += path("M334 14 C324 60 330 110 316 150 L340 150 C346 104 346 50 344 14 Z", "url(#curtain)")
    b += path("M180 12 H350", stroke="#C9B9FF", width=5)
    # étagère, plante et veilleuse
    b += circle(52, 92, 60, "url(#lampglow)")
    b += path("M18 112 H108", stroke="#4A3C90", width=6)
    b += path("M40 112 L44 94 H60 L64 112 Z", "#FFD98A") + path("M50 94 V84", stroke="#E7A94A", width=3)
    b += path("M80 112 L84 98 H100 L104 112 Z", "#5C6BC4")
    for (x, y, rot) in [(86, 92, -30), (92, 88, 0), (98, 92, 30)]:
        b += ellipse(x, y, 4, 9, "#7FD08A", rot=rot)
    # lit
    b += path("M40 204 V128 Q40 108 60 108 H230 Q250 108 250 128 V204 Z", "url(#wood)")
    b += path("M145 120 C130 120 122 134 128 146 C116 142 112 126 124 118 C132 112 140 114 145 120 Z", "#FFD98A", op=0.8)
    b += path("M52 196 V130 Q52 120 62 120 H228 Q238 120 238 130 V196 Z", "#000000", op=0.12)
    b += ellipse(92, 160, 44, 18, "#EEF0FF") + ellipse(84, 154, 22, 6, WHITE, 0.7)
    b += path("M28 198 Q28 168 58 166 H232 Q262 168 262 198 V214 Q262 224 252 224 H38 Q28 224 28 214 Z", "url(#quilt)")
    b += path("M28 198 Q28 168 58 166 H130 Q100 196 112 224 H38 Q28 224 28 214 Z", "#B4BEFF", op=0.35)
    for (x, y) in [(150, 186), (190, 200), (230, 184), (176, 214), (70, 206)]:
        b += path("M%s %s C%s %s %s %s %s %s C%s %s %s %s %s %s Z" % (x + 4, y - 5, x - 4, y - 6, x - 6, y + 4, x + 2, y + 6,
                                                                       x - 2, y + 2, x - 2, y - 2, x + 4, y - 5), "#FFE6A8", op=0.7)
    b += path("M28 200 Q145 190 262 200", stroke=WHITE, width=2, op=0.3)
    b += path("M44 224 V236 M246 224 V236", stroke="#2E2770", width=8)
    return svg(b, defs, 360, 240)


# ---------- Chambre modulaire (calques 360 × 240 superposés dans l'app) ----------
ROOM_DEFS = (lin("wall", 180, 0, 180, 200, [(0, "#141A45", 1), (1, "#2B3070", 1)])
             + lin("sky", 265, 30, 265, 130, [(0, "#070B22", 1), (1, "#28307A", 1)])
             + lin("floor", 180, 190, 180, 240, [(0, "#1A1F4D", 1), (1, "#0E1230", 1)])
             + lin("wood", 145, 104, 145, 200, [(0, "#6E5BC0", 1), (1, "#3D3285", 1)]))
QUILT_SHAPE = "M28 198 Q28 168 58 166 H232 Q262 168 262 198 V214 Q262 224 252 224 H38 Q28 224 28 214 Z"
QUILT_FOLD = "M28 198 Q28 168 58 166 H130 Q100 196 112 224 H38 Q28 224 28 214 Z"


def room_back():
    b = path("M0 0 H360 V240 H0 Z", "url(#wall)")
    for (x, y) in [(20, 30), (70, 18), (120, 40), (160, 14), (30, 150), (190, 60), (180, 150), (340, 160), (110, 90), (345, 20)]:
        b += sparkle(x, y, 3, "#3E4690")
    b += path("M216 128 V78 A49 49 0 0 1 314 78 V128 Z", "url(#sky)")
    for (x, y, r) in [(236, 66, 3.5), (252, 96, 2.5), (300, 112, 3), (232, 110, 2), (262, 50, 2)]:
        b += sparkle(x, y, r * 1.6, WHITE)
    return svg(b, ROOM_DEFS, 360, 240)


def room_window():
    b = path("M208 134 V76 A57 57 0 0 1 322 76 V134 Z M216 128 V78 A49 49 0 0 1 314 78 V128 Z", "#3A3F7A")
    b = b.replace('<path ', '<path fill-rule="evenodd" ', 1)
    b += path("M265 30 V128 M216 92 H314", stroke="#3A3F7A", width=5)
    b += path("M204 136 H326", stroke="#4A4F90", width=8)
    b += path("M180 12 H350", stroke="#C9B9FF", width=5)
    b += path("M0 186 H360 V240 H0 Z", "url(#floor)")
    b += path("M18 112 H108", stroke="#4A3C90", width=6)
    return svg(b, ROOM_DEFS, 360, 240)


def room_bed():
    b = ellipse(150, 230, 120, 8, "#000000", 0.25)
    b += path("M40 204 V128 Q40 108 60 108 H230 Q250 108 250 128 V204 Z", "url(#wood)")
    b += path("M145 120 C130 120 122 134 128 146 C116 142 112 126 124 118 C132 112 140 114 145 120 Z", "#FFD98A", op=0.8)
    b += path("M52 196 V130 Q52 120 62 120 H228 Q238 120 238 130 V196 Z", "#000000", op=0.12)
    b += ellipse(92, 160, 44, 18, "#EEF0FF") + ellipse(84, 154, 22, 6, WHITE, 0.7)
    b += path("M44 222 V236 M246 222 V236", stroke="#2E2770", width=8)
    return svg(b, ROOM_DEFS, 360, 240)


def layer(body, defs=""):
    return svg(body, defs, 360, 240)


def quilt(top, bottom, fold, motif):
    defs = lin("q", 145, 160, 145, 224, [(0, top, 1), (1, bottom, 1)])
    b = path(QUILT_SHAPE, "url(#q)") + path(QUILT_FOLD, fold, op=0.35) + motif
    b += path("M28 200 Q145 190 262 200", stroke=WHITE, width=2, op=0.3)
    return layer(b, defs)


def moon_motif(x, y, c="#FFE6A8", op=0.7):
    return path("M%s %s C%s %s %s %s %s %s C%s %s %s %s %s %s Z" % (x + 4, y - 5, x - 4, y - 6, x - 6, y + 4, x + 2, y + 6,
                                                                 x - 2, y + 2, x - 2, y - 2, x + 4, y - 5), c, op=op)


def decor_layers():
    pts = [(150, 186), (190, 200), (230, 184), (176, 214), (70, 206)]
    out = {}
    out["quilt_moons"] = quilt("#9AA6F7", "#5A66CF", "#B4BEFF", "".join(moon_motif(x, y) for x, y in pts))
    out["quilt_dawn"] = quilt("#FFC2D9", "#B88AE0", "#FFE3EE",
                              "".join(circle(x, y, 4, WHITE, 0.6) + circle(x + 5, y + 1, 3, WHITE, 0.6) for x, y in pts))
    out["quilt_forest"] = quilt("#8FD6A0", "#3E8A5C", "#C8F0CF",
                                "".join(ellipse(x, y, 4, 8, "#E6FBE9", 0.65, rot=35) for x, y in pts))
    out["quilt_stars"] = quilt("#3B4AA8", "#1B2160", "#5B6BD0", "".join(sparkle(x, y, 6, GOLD) for x, y in pts + [(120, 200), (210, 212)]))

    def curtains(top, bottom, tie=None):
        defs = lin("c", 0, 20, 0, 150, [(0, top, 1), (1, bottom, 1)])
        b = path("M196 14 C206 60 200 110 214 150 L190 150 C184 104 184 50 186 14 Z", "url(#c)")
        b += path("M334 14 C324 60 330 110 316 150 L340 150 C346 104 346 50 344 14 Z", "url(#c)")
        b += path("M192 30 C196 70 194 110 200 146", stroke=WHITE, width=2, op=0.25)
        if tie:
            b += path("M190 100 Q200 106 210 100", stroke=tie, width=4) + path("M320 100 Q330 106 340 100", stroke=tie, width=4)
        return layer(b, defs)

    out["curtains_lilac"] = curtains("#B9A8FF", "#7B68D8")
    out["curtains_velvet"] = curtains("#3A4AA8", "#1A2060", GOLD)
    out["curtains_peach"] = curtains("#FFD3B8", "#F2A08A", "#D9785E")

    def glowdef(c):
        return rad("lg", 52, 92, 60, [(0, c, 0.55), (0.5, c, 0.15), (1, c, 0)])

    out["lamp_classic"] = layer(circle(52, 92, 60, "url(#lg)") + path("M40 112 L44 94 H60 L64 112 Z", "#FFD98A")
                                + path("M50 94 V84", stroke="#E7A94A", width=3), glowdef("#FFD98A"))
    out["lamp_paper"] = layer(circle(52, 92, 64, "url(#lg)") + path("M52 66 V74", stroke="#8A6A3A", width=2)
                              + ellipse(52, 92, 14, 18, "#FFB86B") + path("M40 92 H64 M42 84 H62 M42 100 H62", stroke="#E0883A", width=2, op=0.6)
                              + path("M46 74 H58 M46 110 H58", stroke="#8A4A1A", width=4), glowdef("#FFB86B"))
    out["lamp_fireflies"] = layer(circle(52, 92, 64, "url(#lg)") + path("M38 112 V86 Q38 80 44 80 H60 Q66 80 66 86 V112 Z", "#BFE9FF", op=0.35)
                                  + path("M40 78 H64", stroke="#8A6A3A", width=5)
                                  + "".join(circle(x, y, 2.5, "#F6FF8A") + circle(x, y, 6, "#F6FF8A", 0.3) for x, y in [(46, 100), (56, 92), (52, 106), (60, 102), (48, 90)]),
                                  glowdef("#DFFF7A"))
    pot = path("M80 112 L84 98 H100 L104 112 Z", "#5C6BC4")
    out["plant_sprout"] = layer(pot + "".join(ellipse(x, y, 4, 9, "#7FD08A", rot=r) for x, y, r in [(86, 92, -30), (92, 88, 0), (98, 92, 30)]))
    out["plant_fern"] = layer(pot + "".join('<g transform="rotate(%s 92 98)">%s</g>' % (r, ellipse(92, 78, 5, 20, "#5FBF77"))
                                            for r in (-50, -25, 0, 25, 50)))
    out["plant_mushrooms"] = layer(pot + circle(92, 92, 22, "#8FE3D4", 0.25)
                                   + path("M86 98 V90", stroke="#E6FFF8", width=3) + path("M78 90 Q86 78 94 90 Z", "#8FE3D4")
                                   + path("M98 98 V86", stroke="#E6FFF8", width=3) + path("M90 86 Q98 72 106 86 Z", "#B8F0E8")
                                   + circle(84, 86, 1.5, WHITE) + circle(99, 80, 1.5, WHITE))
    out["rug_moon"] = layer(ellipse(306, 214, 46, 13, "#8C7BE0") + ellipse(306, 214, 36, 9, "#A99CF0")
                            + moon_motif(306, 214, "#FFE6A8", 0.9))
    out["rug_cloud"] = layer("".join(ellipse(x, 214, 18, 10, "#DCE4FF") for x in (278, 298, 318, 336)) + ellipse(306, 218, 48, 8, "#C9D3FF"))
    out["mobile_stars"] = layer(path("M120 0 V40 M150 0 V58 M180 0 V34", stroke="#C9B9FF", width=1.5, op=0.8)
                                + path("M114 6 H186", stroke="#8C7BE0", width=3)
                                + sparkle(120, 46, 9, GOLD) + sparkle(150, 64, 10, GOLD) + moon_motif(180, 40, GOLD, 1))
    out["mobile_dreamcatcher"] = layer(path("M150 0 V20", stroke="#C9B9FF", width=1.5)
                                       + '<circle cx="150" cy="40" r="20" fill="none" stroke="#E7C38A" stroke-width="3"/>'
                                       + path("M134 30 L166 50 M166 30 L134 50 M150 20 V60 M130 40 H170", stroke="#E6E1FF", width=1, op=0.7)
                                       + "".join(path("M%s 60 V76" % x, stroke="#C9B9FF", width=1) + ellipse(x, 82, 4, 9, "#B9A8FF") for x in (138, 150, 162)))
    bulbs = ""
    for i in range(11):
        x = 6 + i * 17
        y = 14 + 16 * math.sin(math.pi * i / 10)
        c = ["#FFD98A", "#FF9EC4", "#8FE3D4", "#B9A8FF"][i % 4]
        bulbs += circle(round(x, 1), round(y + 4, 1), 7, c, 0.3) + circle(round(x, 1), round(y + 4, 1), 3.5, c)
    out["wall_garland"] = layer(path("M0 12 Q90 46 180 12", stroke="#4A3C90", width=2) + bulbs)
    stars = [(28, 30), (52, 22), (74, 40), (96, 30), (40, 70), (70, 76), (100, 64), (140, 26), (160, 48)]
    out["wall_constellations"] = layer(
        path("M28 30 L52 22 L74 40 L96 30 M40 70 L70 76 L100 64 M140 26 L160 48", stroke="#8C9BFF", width=1.2, op=0.6)
        + "".join(sparkle(x, y, 4, "#DDE2FF") for x, y in stars))
    return out


def opaline():
    gd, b = glow("g", 128, 140, 116, "#B8F0E8", 0.5)
    defs = gd + rad("pearl", 112, 118, 80, [(0, "#FFFFFF", 1), (0.55, "#E6DEFF", 1), (1, "#A9E6DD", 1)])
    defs += lin("halo", 128, 30, 128, 130, [(0, "#FFF4D6", 0.9), (1, "#FFD98A", 0.2)])
    b += ellipse(128, 222, 50, 8, "#000000", 0.16)
    b += path("M60 120 C60 70 96 40 128 40 C160 40 196 70 196 120 C186 82 160 60 128 60 C96 60 70 82 60 120 Z", "url(#halo)")
    b += circle(128, 146, 62, "url(#pearl)")
    for (x, y, r) in [(108, 92, 5), (128, 86, 6), (148, 92, 5)]:
        b += circle(x, y, r, "#FFFFFF") + circle(x - 1.5, y - 1.5, r * 0.4, "#E6DEFF")
    b += ellipse(104, 122, 16, 8, WHITE, 0.8, rot=-30)
    b += path("M92 170 Q128 190 164 170", stroke="#C8F2EC", width=3, op=0.6)
    b += eyes_closed(128, 146, 22, ink="#4A3F7A")
    b += blush(128, 164, 38, 9, 6, c="#FFB8D9", op=0.45) + smile(128, 164, 6, ink="#4A3F7A")
    for (x, y, r) in [(44, 70, 9), (214, 64, 11), (40, 190, 7), (218, 196, 8)]:
        b += sparkle(x, y, r, "#FFF4D6")
    return svg(b, defs)


# ---------- Ambiances de la journée (fond de chambre et lumière) ----------
def room_back_variant(wall_top, wall_bottom, sky_stops, celestial="", wall_dots="#3E4690", sky_stars=False):
    defs = lin("wallv", 180, 0, 180, 200, [(0, wall_top, 1), (1, wall_bottom, 1)])
    defs += lin("skyv", 265, 30, 265, 130, sky_stops)
    b = path("M0 0 H360 V240 H0 Z", "url(#wallv)")
    for (x, y) in [(20, 30), (70, 18), (120, 40), (160, 14), (30, 150), (190, 60), (180, 150), (340, 160), (110, 90), (345, 20)]:
        b += sparkle(x, y, 3, wall_dots)
    b += path("M216 128 V78 A49 49 0 0 1 314 78 V128 Z", "url(#skyv)")
    b += celestial
    if sky_stars:
        for (x, y, r) in [(236, 60, 2.5), (300, 52, 2), (252, 74, 1.8)]:
            b += sparkle(x, y, r * 1.6, WHITE, 0.7)
    return svg(b, defs, 360, 240)


def sun(x, y, r, core, glow_c, gid):
    return (rad(gid, x, y, r * 3, [(0, glow_c, 0.7), (0.4, glow_c, 0.25), (1, glow_c, 0)]),
            circle(x, y, r * 3, "url(#%s)" % gid) + circle(x, y, r, core))


def ambience_layers():
    out = {}
    gd, g = sun(288, 62, 15, "#FFF2B0", "#FFE48A", "sund")
    clouds = "".join(ellipse(x, y, rx, ry, WHITE, 0.85) for x, y, rx, ry in [(236, 96, 16, 6), (248, 92, 12, 6), (300, 108, 14, 5), (310, 104, 10, 5)])
    day = room_back_variant("#3F4C93", "#5A66A8", [(0, "#7CC6F5", 1), (1, "#D4EFFF", 1)], g + clouds, "#6B78C0")
    out["art_room_back_day"] = day.replace("<defs>", "<defs>" + gd, 1)
    gd, g = sun(280, 122, 17, "#FFD27A", "#FF9E6B", "sunr")
    dawn = room_back_variant("#33295E", "#574683", [(0, "#7B6BD6", 1), (0.55, "#F2A3B3", 1), (1, "#FFC48A", 1)], g, "#5A4A90", True)
    out["art_room_back_dawn"] = dawn.replace("<defs>", "<defs>" + gd, 1)
    gd, g = sun(246, 124, 16, "#FFB36B", "#FF7E5F", "suns")
    dusk = room_back_variant("#241F55", "#40316B", [(0, "#2E2A78", 1), (0.5, "#9A5FA8", 1), (1, "#FF8A6B", 1)], g, "#4A3E8A", True)
    out["art_room_back_dusk"] = dusk.replace("<defs>", "<defs>" + gd, 1)
    # Rayons de lumière à travers la fenêtre (jour : blanc chaud ; aube/crépuscule : orangé).
    for name, c, a in (("art_room_light_day", "#FFF4D6", 0.16), ("art_room_light_warm", "#FFB38A", 0.14)):
        defs = lin("beam", 265, 128, 200, 240, [(0, c, a * 1.6), (1, c, 0)])
        defs += rad("wash", 265, 80, 170, [(0, c, a), (1, c, 0)])
        b = circle(265, 80, 170, "url(#wash)")
        b += path("M216 128 L314 128 L270 240 L110 240 Z", "url(#beam)")
        out[name] = svg(b, defs, 360, 240)
    return out


# ---------- Tenues de Brumi (128 × 96, posées au sommet de la tête) ----------
def acc(body, defs=""):
    return svg(body, defs, 128, 96)


def accessories():
    out = {}
    # Bonnet de nuit rayé qui retombe sur le côté, avec pompon
    d = lin("cap", 0, 30, 0, 96, [(0, "#8C9BFF", 1), (1, "#5A66CF", 1)])
    cap = path("M22 86 C24 50 52 26 84 28 C104 30 118 40 120 58 C110 50 98 48 92 56 C86 66 92 80 104 86 Z", "url(#cap)")
    stripes = path("M38 62 C56 48 76 42 96 44 M30 76 C50 62 76 56 100 62", stroke="#E6EBFF", width=6, op=0.8)
    band = path("M18 82 Q64 70 110 82 L110 92 Q64 80 18 92 Z", "#E6EBFF")
    out["art_acc_nightcap"] = acc(cap + stripes + band + circle(116, 62, 10, "#FFFFFF") + circle(113, 59, 4, "#FFFFFF", 0.6), d)
    # Bonnet de laine avec revers et pompon
    d = lin("wool", 0, 20, 0, 90, [(0, "#FF9EAE", 1), (1, "#E0607A", 1)])
    beanie = path("M22 80 C22 40 42 22 64 22 C86 22 106 40 106 80 Z", "url(#wool)")
    ribs = "".join(path("M%s 30 L%s 78" % (x, x), stroke="#FFC2CC", width=3, op=0.6) for x in (40, 52, 64, 76, 88))
    fold = path("M16 74 Q64 64 112 74 L112 90 Q64 80 16 90 Z", "#F7B6C2")
    out["art_acc_beanie"] = acc(beanie + ribs + fold + circle(64, 16, 13, "#FFE3E8") + circle(60, 12, 4, "#FFFFFF", 0.7), d)
    # Couronne de fleurs
    flowers = path("M14 80 Q64 64 114 80", stroke="#6DBF57", width=6)
    for i, (x, c) in enumerate([(22, "#FFB3D9"), (40, "#FFE07A"), (58, "#B9A8FF"), (76, "#FFB3D9"), (94, "#8FE3D4"), (110, "#FFE07A")]):
        y = 80 - 14 * (1 - abs(x - 64) / 50)
        for a in range(0, 360, 72):
            import math as _m
            flowers += circle(round(x + 6 * _m.cos(_m.radians(a)), 1), round(y + 6 * _m.sin(_m.radians(a)), 1), 5, c)
        flowers += circle(x, y, 3.5, "#FFF4D6")
    out["art_acc_flowers"] = acc(flowers)
    # Serre-tête avec deux étoiles sur ressorts
    band = path("M18 88 C26 60 102 60 110 88", stroke="#B9A8FF", width=7)
    springs = path("M40 68 C30 56 46 48 36 36 M88 68 C98 56 82 48 92 36", stroke="#C9B9FF", width=3)
    out["art_acc_stars"] = acc(band + springs + sparkle(36, 30, 14, GOLD) + sparkle(92, 30, 14, GOLD) + circle(36, 30, 4, WHITE) + circle(92, 30, 4, WHITE))
    # Couronne de lune dorée
    d = lin("gold", 0, 30, 0, 90, [(0, "#FFF0B8", 1), (1, "#E7A94A", 1)])
    crown = path("M24 86 L28 50 L46 66 L64 36 L82 66 L100 50 L104 86 Z", "url(#gold)")
    moon = path("M70 10 C58 10 50 22 54 34 C46 30 44 16 54 8 C60 4 66 6 70 10 Z", "#FFF4D6")
    gems = circle(46, 76, 5, "#8FE3D4") + circle(64, 74, 6, "#B9A8FF") + circle(82, 76, 5, "#FFB3D9")
    out["art_acc_moon_crown"] = acc(crown + gems + moon + sparkle(90, 18, 6, WHITE), d)
    return out


ART = {
    "art_brumi_egg": brumi_egg(),
    "art_brumi_sprout": brumi_sprout(),
    "art_brumi_sprout_sleep": brumi_sprout(closed=True),
    "art_brumi_young": brumi_young(),
    "art_brumi_young_sleep": brumi_young(closed=True),
    "art_brumi_grown": brumi_grown(),
    "art_brumi_grown_sleep": brumi_grown(closed=True),
    "art_brumi_astral": brumi_astral(),
    "art_brumi_astral_sleep": brumi_astral(closed=True),
    "art_plumeline": plumeline(),
    "art_dormouflon": dormouflon(),
    "art_tourbillot": tourbillot(),
    "art_givrelin": givrelin(),
    "art_frissonnette": frissonnette(),
    "art_veilleuse": veilleuse(),
    "art_brumelot": brumelot(),
    "art_songelune": songelune(),
    "art_abyssin": abyssin(),
    "art_mousselin": mousselin(),
    "art_lentorne": lentorne(),
    "art_onirion": onirion(),
    "art_grignoton": grignoton(),
    "art_cliquetis": cliquetis(),
    "art_orageon": orageon(),
    "art_flocondor": flocondor(),
    "art_lanternelle": lanternelle(),
    "art_citrouillon": citrouillon(),
    "art_brumoire": brumoire(),
    "art_bourgeonnet": bourgeonnet(),
    "art_petalune": petalune(),
    "art_solsticelle": solsticelle(),
    "art_meduzephyr": meduzephyr(),
    "art_room": room(),
    "art_opaline": opaline(),
    "art_room_back": room_back(),
    "art_room_window": room_window(),
    "art_room_bed": room_bed(),
}
TEA_COLORS = {c: c for c in ("#FFF6DE", "#EDB23F", "#8E86C9", "#6C9A62", "#7FB79A", "#5E9B80", "#E9A93C", "#F6D27A", "#C9793F", "#F2C64F", "#D98A5B", "#F1C9A0", "#C0714A", "#A9C99A")}


def tea():
    """Ingrédients de la tisanière et théière, sur 256 × 256."""
    out = {}
    stem = lambda d, w=9: path(d, stroke="#6C9A62", width=w)
    petals = "".join('<g transform="rotate(%s 128 100)">%s</g>' % (a, path("M128 92 C104 78 106 34 128 30 C150 34 152 78 128 92 Z", "#FFF6DE")) for a in range(0, 360, 45))
    out["camomille"] = stem("M128 130 C132 170 118 200 126 238") + path("M124 196 C96 200 82 182 78 164 C104 160 122 172 124 196 Z", "#A9C99A") + petals + circle(128, 100, 27, "#EDB23F")
    buds = "".join(path("M%s %s C%s %s %s %s %s %s C%s %s %s %s %s %s Z" % (x, y, x - 24, y - 6, x - 20, y - 34, x, y - 36, x + 20, y - 34, x + 24, y - 6, x, y), "#8E86C9")
                   for x, y in ((106, 150), (150, 150), (104, 118), (152, 118), (108, 88), (148, 88), (128, 62)))
    out["lavande"] = stem("M128 60 V238") + path("M128 214 C96 214 82 196 76 178 C104 174 126 188 128 214 Z", "#A9C99A") + path("M128 200 C156 200 172 184 178 166 C152 162 130 176 128 200 Z", "#A9C99A") + buds
    leaf = lambda t: '<g transform="%s">%s%s</g>' % (t, path("M128 140 C80 128 66 78 92 34 C104 44 112 40 128 26 C144 40 152 44 164 34 C190 78 176 128 128 140 Z", "#7FB79A"), path("M128 134 V60 M128 104 L106 84 M128 104 L150 84", stroke="#2C2A24", width=5))
    out["menthe"] = stem("M128 150 V240") + leaf("rotate(-62 128 160) translate(6 34) scale(.86)") + leaf("rotate(62 128 160) translate(30 34) scale(.86)") + leaf("translate(8 0) scale(.94)")
    out["miel"] = (path("M62 92 H194 C214 120 214 200 190 226 H66 C42 200 42 120 62 92 Z", "#E9A93C") + path("M54 70 H202 V96 H54 Z", "#F1C9A0")
                   + path("M150 132 C122 134 114 178 146 194 C120 204 92 188 94 160 C96 136 124 122 150 132 Z", "#FFF6DE") + path("M128 70 C118 50 134 40 128 22", stroke="#C9793F", width=9))
    out["zeste"] = (path("M128 24 L152 92 L224 96 L168 140 L188 210 L128 170 L68 210 L88 140 L32 96 L104 92 Z", "#F2C64F")
                    + path("M104 128 q8 9 17 1 M137 129 q8 8 17 -1", stroke="#2C2A24", width=6))
    pot = (path("M196 120 C246 100 250 180 190 184", stroke="#2C2A24", width=22) + path("M196 120 C246 100 250 180 190 184", stroke="#C0714A", width=11)
           + path("M66 150 C44 146 40 112 18 102 L30 88 C62 96 66 118 80 126 Z", "#D98A5B")
           + path("M72 110 H190 C216 140 214 196 180 220 H82 C48 196 46 140 72 110 Z", "#D98A5B")
           + path("M78 110 C82 84 180 84 184 110 Z", "#F1C9A0") + circle(131, 78, 13, "#F2C64F")
           + path("M150 148 C126 148 118 182 144 194 C120 202 98 186 100 164 C102 146 130 136 150 148 Z", "#FFF6DE"))
    out["theiere"] = pot
    return {"art_tea_" + k: svg(ellipse(128, 238, 60, 8, "#000000", 0.15) + v) for k, v in out.items()}


# Chaque créature existe aussi endormie (croquis, nuits dans le paysage, clignements).
CREATURES = [n for n in ART if "brumi_" not in n and "room" not in n]
ASLEEP = True
for n in CREATURES:
    drawing = re.sub(r'<ellipse[^>]*fill="#000000"[^>]*/>', "", globals()[n[4:]]())
    ART[n + "_sleep"] = drawing
ASLEEP = False
ART.update({"art_decor_" + k: v for k, v in decor_layers().items()})
ART.update(ambience_layers())
ART.update(accessories())
ART.update(tea())

# Réglages par famille : Brumi a un trait fin, les créatures (affichées plus petites) un trait plus épais.
BRUMI = {c: c for c in (PAPER, PAPER_DARK, "#E6B455", "#B4772A", GOLD_DEEP)}
BRUMI["@SHELL"] = PAPER
ROOM_DARK = (0x22, 0x3C, 0x39)


def inked(name, s, i):
    if name.startswith("art_room_light"):
        return s  # simple voile de lumière
    if "brumi_" in name:
        return ink(s, i, line_w=5, colors=BRUMI, min_size=20)
    if name.startswith("art_tea"):
        return ink(s, i, amp=1.8, line_w=9, hatch=False, colors=TEA_COLORS, min_size=14)
    if name.startswith("art_acc"):
        return ink(s, i, amp=1.4, line_w=3.6, hatch=False, min_size=8)
    if name.startswith("art_room") or name.startswith("art_decor"):
        return ink(s, i, amp=1.0, line_w=1.7, hatch=False, min_size=7.5, dark=ROOM_DARK)
    return ink(s, i, amp=2.3, line_w=6.2)


SEEDS = {n: i for i, n in enumerate(k for k in ART if k[:-6] not in CREATURES)}  # même tremblé éveillé et endormi
ART = {n: inked(n, s, SEEDS[n[:-6] if n[:-6] in CREATURES else n]) for n, s in ART.items()}

ICONS = {
    "scroll": ("M6 4 H17 V17 A3 3 0 0 0 20 20 H8 A3 3 0 0 1 5 17 V5.5 M9 8 H13.5 M9 12 H13.5", ""),
    "mail": ("M3 6 H21 V18.5 H3 Z M3.5 7 L12 13.5 L20.5 7", ""),
    "hill": ("M2 19.5 L9 8 L14 15.5 L17 11.5 L22 19.5 Z", "M16 5.5 a1.6 1.6 0 1 0 3.2 0 a1.6 1.6 0 1 0 -3.2 0 Z"),
    "moon": ("M19.5 14.5 A8.5 8.5 0 1 1 10 4 A7 7 0 0 0 19.5 14.5 Z", ""),
    "sun": ("M8 12 a4 4 0 1 0 8 0 a4 4 0 1 0 -8 0 Z M12 2.5 V4.5 M12 19.5 V21.5 M2.5 12 H4.5 M19.5 12 H21.5 M5.2 5.2 L6.7 6.7 "
            "M17.3 17.3 L18.8 18.8 M18.8 5.2 L17.3 6.7 M6.7 17.3 L5.2 18.8", ""),
    "eye": ("M2 12 C6 5.5 18 5.5 22 12 C18 18.5 6 18.5 2 12 Z", "M9.2 12 a2.8 2.8 0 1 0 5.6 0 a2.8 2.8 0 1 0 -5.6 0 Z"),
    "stats": ("M5 20 V14 M12 20 V5 M19 20 V10", ""),
    "book": ("M5 4 H16.5 A2.5 2.5 0 0 1 19 6.5 V20 H7 A2 2 0 0 1 5 18 Z M9 8.5 H15 M5.5 17 H18.5", ""),
    "chat": ("M4 5 H20 V16 H11.5 L7.5 20 V16 H4 Z M8 9 H16 M8 12 H13", ""),
    "sliders": ("M4 7.5 H12 M17 7.5 H20 M4 16.5 H7 M12 16.5 H20 M12.2 7.5 a2.4 2.4 0 1 0 4.8 0 a2.4 2.4 0 1 0 -4.8 0 "
                "M7.2 16.5 a2.4 2.4 0 1 0 4.8 0 a2.4 2.4 0 1 0 -4.8 0", ""),
    "flame": ("M12 3 C13 7 18 9.5 18 15 A6 6 0 0 1 6 15 C6 12 8 11 8.5 8.5 C10 9.5 10.5 10.5 10.5 11.5 C12 9 12.5 6 12 3 Z", ""),
    "calendar": ("M4 6 H20 V20 H4 Z M4 10.5 H20 M8.5 3.5 V7 M15.5 3.5 V7", "M8 14 H12 V17 H8 Z"),
    "dust": ("M12 3 C12.8 9 15 11.2 21 12 C15 12.8 12.8 15 12 21 C11.2 15 9 12.8 3 12 C9 11.2 11.2 9 12 3 Z", ""),
    "wheel": ("M3.5 12 a8.5 8.5 0 1 0 17 0 a8.5 8.5 0 1 0 -17 0 Z M12 3.5 V20.5 M3.5 12 H20.5 M6 6 L18 18 M18 6 L6 18", ""),
    "face": ("M3.5 12 a8.5 8.5 0 1 0 17 0 a8.5 8.5 0 1 0 -17 0 Z M8.5 14.5 Q12 18 15.5 14.5 M9 9 V10.5 M15 9 V10.5", ""),
    "alarm": ("M5 13 a7 7 0 1 0 14 0 a7 7 0 1 0 -14 0 Z M12 9 V13 L15 15 M3 7 L6.5 3.8 M21 7 L17.5 3.8", ""),
    "bell_off": ("M6 17 C7.5 15 7 12 7.5 9.5 A4.6 4.6 0 0 1 16.5 9.5 C17 12 16.5 15 18 17 Z M10.5 20 H13.5 M4 4 L20 20", ""),
    "cup": ("M5 9 H16 V14 A5 5 0 0 1 11 19 H10 A5 5 0 0 1 5 14 Z M16 10.5 H18 A2.5 2.5 0 0 1 18 15.5 H16 M8.5 3 V5.5 M12.5 3 V5.5", ""),
    "phone": ("M7 3 H17 V21 H7 Z M11 18 H13", ""),
    "bed": ("M3 6 V19 M3 16 H21 V19 M21 16 V13 A3 3 0 0 0 18 10 H11 V16", "M5.2 12.5 a1.8 1.8 0 1 0 3.6 0 a1.8 1.8 0 1 0 -3.6 0 Z"),
    "gift": ("M4 9 H20 V13 H4 Z M5.5 13 V20.5 H18.5 V13 M12 9 V20.5 M12 9 C9 9 7 7.5 7.5 5.5 C8.5 3.5 11.5 5 12 9 C12.5 5 15.5 3.5 16.5 5.5 C17 7.5 15 9 12 9", ""),
    "compass": ("M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 Z M15.5 8.5 L13.5 13.5 L8.5 15.5 L10.5 10.5 Z", ""),
    "hourglass": ("M7 3 H17 M7 21 H17 M8 3 C8 9 11 10.5 12 12 C13 10.5 16 9 16 3 M8 21 C8 15 11 13.5 12 12 C13 13.5 16 15 16 21", ""),
    "snow": ("M12 3 V21 M4.2 7.5 L19.8 16.5 M19.8 7.5 L4.2 16.5 M9.5 4.5 L12 7 L14.5 4.5 M9.5 19.5 L12 17 L14.5 19.5", ""),
    "shield": ("M12 3 L19 6 C19 13 17 18 12 21 C7 18 5 13 5 6 Z", ""),
    "owl": ("M5 4.5 L8.5 6.5 H15.5 L19 4.5 V14 A7 7 0 0 1 5 14 Z M10.8 15 L12 17 L13.2 15", "M7.5 11 a1.5 1.5 0 1 0 3.0 0 a1.5 1.5 0 1 0 -3.0 0 Z M13.5 11 a1.5 1.5 0 1 0 3.0 0 a1.5 1.5 0 1 0 -3.0 0 Z"),
    "target": ("M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 Z M7.4 12 a4.6 4.6 0 1 0 9.2 0 a4.6 4.6 0 1 0 -9.2 0 Z", "M10.6 12 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0 Z"),
    "tag": ("M4 4 H12 L20 12 L12 20 L4 12 Z", "M6.6 8 a1.4 1.4 0 1 0 2.8 0 a1.4 1.4 0 1 0 -2.8 0 Z"),
    "warn": ("M12 4 L21 19.5 H3 Z M12 10 V13.5", "M10.8 16.7 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z"),
    "lock": ("M6 11 H18 V20 H6 Z M8.5 11 V8 A3.5 3.5 0 0 1 15.5 8 V11", ""),
    "rain": ("M7 14 A3.8 3.8 0 0 1 7 6.5 A5 5 0 0 1 16.5 7 A3.6 3.6 0 0 1 17 14 Z M8 17 L7 20 M12 17 L11 20 M16 17 L15 20", ""),
    "repeat": ("M5 12 A7 7 0 0 1 17 7 L19 9 M19 4.5 V9 H14.5 M19 12 A7 7 0 0 1 7 17 L5 15 M5 19.5 V15 H9.5", ""),
    "run": ("M14 8 L10.5 13.5 L14 16.5 L13 21 M10.5 13.5 L9 17.5 L5 18 M14 8 L9 8.5 L7 11.5 M14 8 L16.5 11.5 L19.5 11", "M14 4.6 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z"),
    "note": ("M15 9 V3.5 H5 V20.5 H10 M8 8 H12 M8 12 H11 M19.5 11 L13 18.5 L12.5 21 L15 20 L21 12.5 Z", ""),
    "read": ("M12 6 C9 4 6 4 3 5 V19 C6 18 9 18 12 20 C15 18 18 18 21 19 V5 C18 4 15 4 12 6 Z M12 6 V20", ""),
    "up": ("M4 4 V20 H20 M7 15 L11 10.5 L14 13 L19.5 6.5 M15.5 6.5 H19.5 V10.5", ""),
    "down": ("M4 4 V20 H20 M7 7 L11 11.5 L14 9 L19.5 15.5 M15.5 15.5 H19.5 V11.5", ""),
    "sprout": ("M12 21 V11 M12 13 C12 8 8 6 4 6.5 C4 11 7.5 13.5 12 13 M12 11 C12 7 15 4 20 4.5 C20 9 17 11.5 12 11", ""),
    "sad": ("M3.5 12 a8.5 8.5 0 1 0 17.0 0 a8.5 8.5 0 1 0 -17.0 0 Z M8.5 16.5 Q12 13 15.5 16.5 M9 9 V10.5 M15 9 V10.5", ""),
    "trophy": ("M7 4 H17 V9 A5 5 0 0 1 7 9 Z M7 5.5 H4 V7 A3 3 0 0 0 7 10 M17 5.5 H20 V7 A3 3 0 0 1 17 10 M12 14 V18 M8.5 20.5 H15.5", ""),
    "bath": ("M3 12 H21 V14 A5 5 0 0 1 16 19 H8 A5 5 0 0 1 3 14 Z M6 12 V6 A2 2 0 0 1 10 6 M7 19 V21 M17 19 V21", ""),
    "flask": ("M9.5 3.5 H14.5 M10.5 3.5 V9.5 L5 19.5 H19 L13.5 9.5 V3.5 M7.5 15 H16.5", ""),
    "heart": ("M12 20 C5 15 3.5 11.5 3.5 8.5 C3.5 4 9.5 3.5 12 8 C14.5 3.5 20.5 4 20.5 8.5 C20.5 11.5 19 15 12 20 Z", ""),
    "bulb": ("M9 17 C9 14 6 13 6 9 A6 6 0 0 1 18 9 C18 13 15 14 15 17 Z M9.5 20.5 H14.5", ""),
    "fog": ("M4 8 C7 6 9 10 12 8 C15 6 17 10 20 8 M4 13 C7 11 9 15 12 13 C15 11 17 15 20 13 M4 18 C7 16 9 20 12 18 C15 16 17 20 20 18", ""),
    "wave": ("M3 14 C6 14 7 7 12 6 C17 5.5 19 9 17 11.5 C15.5 13 13.5 12 14 10 M3 18.5 C6 16.5 9 20.5 12 18.5 C15 16.5 18 20.5 21 18.5", ""),
    "sound": ("M4 10 V14 M8 7 V17 M12 4 V20 M16 8 V16 M20 10.5 V13.5", ""),
    "crown": ("M4 18 L3.5 7 L8.5 11.5 L12 5 L15.5 11.5 L20.5 7 L20 18 Z", ""),
    "wind": ("M3 9 H14 A2.7 2.7 0 1 0 11.5 5.5 M3 13.5 H18.5 A2.7 2.7 0 1 1 16 17 M3 17.5 H10", ""),
    "battery": ("M3 8 H18 V16 H3 Z M21 11 V13 M6.5 11 V13 M10 11 V13", ""),
    "wine": ("M7 3.5 H17 C17.5 10 15.5 13 12 13 C8.5 13 6.5 10 7 3.5 Z M12 13 V20.5 M8.5 20.5 H15.5 M7 8 H17", ""),
    "meal": ("M7 3.5 V9 A2 2 0 0 0 11 9 V3.5 M9 3.5 V20.5 M17 3.5 C14.5 5 14.5 11 15 13 H17 M17 3.5 V20.5", ""),
    "bag": ("M4 8 H20 V20 H4 Z M9 8 V5 H15 V8 M4 13.5 H20", ""),
    "candle": ("M9 11 H15 V20.5 H9 Z M12 11 V8.5 M12 3 C13.5 5 14 6 12 8 C10 6 10.5 5 12 3 Z", ""),
    "star": ("M12 3.5 L14.5 9 L20.5 9.7 L16 13.7 L17.3 19.7 L12 16.5 L6.7 19.7 L8 13.7 L3.5 9.7 L9.5 9 Z", ""),
    "flag": ("M6 21 V4 C10 2 13 6 18 4 V13 C13 15 10 11 6 13", ""),
    "teapot": ("M6 9 H16 C18 12 18 17 15 19.5 H7 C4 17 4 12 6 9 Z M7 9 C7.5 6.5 14.5 6.5 15 9 M11 6.5 V5 M4.8 14 C3 13 3.5 10.5 1.8 9.5 M17 11.5 C21.5 10 21.5 16.5 17 16.5", ""),
    "zzz": ("M4 11 H11 L4 19 H11 M14 4 H20 L14 11 H20", ""),
    "rewind": ("M11 6 L4 12 L11 18 Z M20 6 L13 12 L20 18 Z", ""),
    "full_moon": ("M4 12 a8 8 0 1 0 16 0 a8 8 0 1 0 -16 0 Z M9 9.5 h0.2 M14.5 14.5 h0.2 M14 8 h0.2", ""),
    "paw": ("M7.5 17 C7.5 13.5 10 11.5 12 11.5 C14 11.5 16.5 13.5 16.5 17 C16.5 20 13.5 19 12 19 C10.5 19 7.5 20 7.5 17 Z", "M4 10.5 a1.6 2 0 1 0 3.2 0 a1.6 2 0 1 0 -3.2 0 Z M8 6.5 a1.6 2.1 0 1 0 3.2 0 a1.6 2.1 0 1 0 -3.2 0 Z M12.8 6.5 a1.6 2.1 0 1 0 3.2 0 a1.6 2.1 0 1 0 -3.2 0 Z M16.8 10.5 a1.6 2 0 1 0 3.2 0 a1.6 2 0 1 0 -3.2 0 Z"),
    "check": ("M4.5 12.5 L10 18 L20 6.5", ""),
    "feather": ("M5 20 C8 13 12 9 17 6 M7.5 15.5 C5 9 11 3.5 20 3.5 C20.5 12 15 18 8.5 17 M11 11 L10 7.5 M13 13.5 L17 13", ""),
    "flower": ("M9.8 9 a2.4 2.4 0 1 0 4.8 0 a2.4 2.4 0 1 0 -4.8 0 Z M10 7.6 C7 5 10.5 1.8 12.2 6.4 C14 1.8 17.5 5 14.4 7.8 C19 8 17.8 12.4 14 10.8 C14 15 10.2 15 10.4 10.8 C6.4 12.4 5.4 8 10 7.6 Z M12.2 13.8 V21 M12.2 18.5 C14 16 16 16 17.5 16.5", ""),
    "acorn": ("M5 10 C5 5.5 19 5.5 19 10 C19 11.5 5 11.5 5 10 Z M6.5 11.3 C7 16 9.5 19 12 21 C14.5 19 17 16 17.5 11.3 M12 6.5 C12 5 12.5 4 14 3", ""),
    "leaf": ("M4.5 19.5 C3.5 9 10 4 20 4 C20.5 14 15 20.5 4.5 19.5 Z M4.5 19.5 C8 15 11 12 15.5 8.5 M9.5 14 L9 10.5 M11.5 12.3 L15 13", ""),
    "mushroom": ("M3.5 12.5 C3.5 2.5 20.5 2.5 20.5 12.5 Z M9.5 12.5 C10 16 9.5 18 9 20.5 H15 C14.5 18 14 16 14.5 12.5", "M8 9 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z M13.5 7.8 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z"),
    "shell": ("M9.5 19.5 L4 12 C2.8 6 8 3.8 12 3.8 C16 3.8 21.2 6 20 12 L14.5 19.5 Z M12 19.5 V4 M10.5 19.5 L7 5.8 M13.5 19.5 L17 5.8", ""),
    "bottle": ("M10 3.5 H14 V8 C17 9.5 17.5 11 17.5 13 V20.5 H6.5 V13 C6.5 11 7 9.5 10 8 Z M9.5 13 H14.5 V17 H9.5 Z", ""),
    "music": ("M9 17.5 V5.5 L19 3.5 V15.5 M9 9 L19 7", "M4 18 a2.6 2.2 0 1 0 5.2 0 a2.6 2.2 0 1 0 -5.2 0 Z M14 16 a2.6 2.2 0 1 0 5.2 0 a2.6 2.2 0 1 0 -5.2 0 Z"),
    "bolt": ("M13.5 3 L5.5 13.5 H11 L9.5 21 L18.5 9.8 H12.5 Z", ""),
    "umbrella": ("M3 12.5 C3 2 21 2 21 12.5 C19 11 17 11 15 12.5 C13 11 11 11 9 12.5 C7 11 5 11 3 12.5 Z M12 11.5 V18.5 C12 21.5 8.5 21.5 8.5 19 M12 4.5 V3", ""),
    "cloud": ("M7 18.5 C2.5 18.5 2.5 12.5 6.5 12 C6.5 6.5 14.5 5.5 16 10.5 C21.5 10 22 18.5 17 18.5 Z", ""),
    "key": ("M4 8.5 a4 4 0 1 0 8 0 a4 4 0 1 0 -8 0 Z M11 11.3 L19.5 19.8 M16 16.3 L18.5 13.8 M18.7 19 L21 16.7", ""),
    "balloon": ("M12 16 C7 14 5.5 10.5 5.5 8.5 C5.5 1.5 18.5 1.5 18.5 8.5 C18.5 10.5 17 14 12 16 Z M10.8 17.8 L12 16 L13.2 17.8 Z M12 18 C10 19.5 14 20.5 12 22", ""),
    "button": ("M4 12 a8 8 0 1 0 16 0 a8 8 0 1 0 -16 0 Z", "M8.3 9.5 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z M13.3 9.5 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z M8.3 14.5 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z M13.3 14.5 a1.2 1.2 0 1 0 2.4 0 a1.2 1.2 0 1 0 -2.4 0 Z"),
    "lantern": ("M8 8.5 H16 L17.5 19 H6.5 Z M7 8.5 C8 5 16 5 17 8.5 M12 5.8 V3 M6 21 H18 M12 11 C13.8 13 13.8 16 12 16.5 C10.2 16 10.2 13 12 11 Z", ""),
    "bell": ("M5 17.5 C7.5 15 6.5 5.5 12 5.5 C17.5 5.5 16.5 15 19 17.5 Z M12 5.5 V3.5 M10.2 18 C10.2 21 13.8 21 13.8 18", ""),
    "egg": ("M12 3 C16 3 19.5 10 19.5 14 A7.5 7 0 0 1 4.5 14 C4.5 10 8 3 12 3 Z M5 12.5 L8.5 10.5 L11 13.5 L14 10.5 L16.5 13 L19.2 11.5", ""),
    "constellation": ("M4.5 8 L10 12.5 L16 9 L20 14.5 L13.5 19 L10 12.5",
                      "M2.7 7.6 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 Z M8.1 12.5 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 Z M14.1 8.8 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 Z "
                      "M18.3 14.6 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 Z M11.6 19.2 a1.9 1.9 0 1 0 3.8 0 a1.9 1.9 0 1 0 -3.8 0 Z"),
    "lighthouse": ("M9.5 9 H14.5 L16.5 21 H7.5 Z M9.8 5.5 H14.2 V9 H9.8 Z M9 5.5 C9.5 3 14.5 3 15 5.5 M8.8 13.5 H15.2 M8.2 17.3 H15.8 M6.5 6 L3 5 M6.5 8.5 L3 9.5 M17.5 6 L21 5 M17.5 8.5 L21 9.5", ""),
}

if __name__ == "__main__":
    svg_dir = os.path.join(ROOT, "art", "svg")
    res_dir = os.path.join(ROOT, "app", "src", "main", "res", "drawable")
    os.makedirs(svg_dir, exist_ok=True)
    cards = []
    for name, s in ART.items():
        open(os.path.join(svg_dir, name + ".svg"), "w", encoding="utf-8").write(s)
        open(os.path.join(res_dir, name + ".xml"), "w", encoding="utf-8").write(convert(s))
        cards.append('<figure><img src="svg/%s.svg"><figcaption>%s</figcaption></figure>' % (name, name[4:]))
    for i, (name, (d, solid)) in enumerate(ICONS.items()):
        s = icon(d, i + 3, solid)
        open(os.path.join(svg_dir, "ic_ink_%s.svg" % name), "w", encoding="utf-8").write(s)
        open(os.path.join(res_dir, "ic_ink_%s.xml" % name), "w", encoding="utf-8").write(convert(s))
        cards.append('<figure style="background:#FBF3DF"><img src="svg/ic_ink_%s.svg" style="width:90px;height:90px"></figure>' % name)
    # Icône de l'app : Brumi endormi sur sa colline.
    body = ART["art_brumi_young_sleep"].split(">", 1)[1].rsplit("</svg>", 1)[0]
    face = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><g transform="translate(20.5 17) scale(0.262)">%s</g></svg>' % body
    back = ink('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">%s</svg>' % (
        path("M0 0 H108 V108 H0 Z", "#2A5450") + path("M78 20 C70 22 67 33 74 38 C80 42 87 39 89 33 C82 36 75 29 78 20 Z", "#F0D9A0")
        + path("M-6 74 C30 62 70 80 116 66 V116 H-6 Z", "#7FA45C")), 2, amp=0.6, line_w=1.1, hatch=False, min_size=6,
        colors={c: c for c in ("#2A5450", "#F0D9A0", "#7FA45C")})
    for name, s in (("ic_launcher_foreground", face), ("ic_launcher_background", back)):
        open(os.path.join(svg_dir, name + ".svg"), "w", encoding="utf-8").write(s)
        open(os.path.join(res_dir, name + ".xml"), "w", encoding="utf-8").write(convert(s))
    cards.append('<figure style="position:relative;width:216px;height:216px;overflow:hidden"><img src="svg/ic_launcher_background.svg" style="position:absolute;left:0;top:0;width:216px;height:216px">'
                 '<img src="svg/ic_launcher_foreground.svg" style="position:absolute;left:0;top:0;width:216px;height:216px"></figure>')
    open(os.path.join(ROOT, "art", "preview.html"), "w", encoding="utf-8").write(
        "<!doctype html><meta charset=utf-8><style>body{background:#44704F;color:#F2E6C8;font:13px sans-serif;"
        "display:flex;flex-wrap:wrap;gap:12px;padding:16px;margin:0}figure{margin:0;"
        "border-radius:20px;padding:8px;text-align:center}img{width:200px;height:200px;display:block}"
        "img[src*=room]{width:420px;height:280px}</style>"
        + "".join(cards))
    print("ok", len(ART))
