"""Style « carnet dessiné » : trait à l'encre un peu tremblé, aplats de couleur, hachures d'ombre.

Transforme un SVG de build_art.py : dégradés aplatis, halos et reflets retirés, silhouettes cernées.
Les formes voisines de même couleur sont réunies sous un seul contour (laine, plumes, pattes…).
"""
import colorsys
import math
import re
import xml.etree.ElementTree as ET

from svg2vd import SVG, color, fmt, num, style_attrs

INK = (0x1F, 0x1D, 0x1A)


# ---------- couleurs ----------
def rgb(h):
    h = h.lstrip("#")
    if len(h) == 3:
        h = "".join(c * 2 for c in h)
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def hexa(c):
    return "#%02X%02X%02X" % tuple(max(0, min(255, round(v))) for v in c)


def mix(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


def lum(c):
    return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255


def tone(c, dark=INK):
    """Encres et gouaches : bleus tirés vers le canard, violets vers la prune, blancs vers le papier."""
    if lum(c) < 0.17:
        return dark
    h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in c))
    d = h * 360
    if 195 <= d < 252:
        d = 188 + (d - 195) * 0.32
        s *= 0.82
    elif 252 <= d < 315:
        d = 338 + (d - 252) * 0.25
        s *= 0.75
    v = max(v, 0.50)
    out = tuple(x * 255 for x in colorsys.hsv_to_rgb((d % 360) / 360, min(1, s), v))
    return mix(out, tuple(x * y for x, y in zip(out, (1.0, 0.96, 0.84))), 0.85)


# ---------- géométrie : tout devient une suite de courbes de Bézier ----------
def mul(m, n):
    a, b, c, d, e, f = m
    g, h, i, j, k, l = n
    return (a * g + c * h, b * g + d * h, a * i + c * j, b * i + d * j, a * k + c * l + e, b * k + d * l + f)


def apply(m, p):
    return (m[0] * p[0] + m[2] * p[1] + m[4], m[1] * p[0] + m[3] * p[1] + m[5])


def matrix(t):
    m = (1, 0, 0, 1, 0, 0)
    for fn, args in re.findall(r"(\w+)\(([^)]*)\)", t or ""):
        v = [float(x) for x in re.split(r"[ ,]+", args.strip())]
        if fn == "translate":
            m = mul(m, (1, 0, 0, 1, v[0], v[1] if len(v) > 1 else 0))
        elif fn == "scale":
            m = mul(m, (v[0], 0, 0, v[1] if len(v) > 1 else v[0], 0, 0))
        elif fn == "rotate":
            r = math.radians(v[0])
            cx, cy = (v[1], v[2]) if len(v) == 3 else (0, 0)
            m = mul(mul(mul(m, (1, 0, 0, 1, cx, cy)), (math.cos(r), math.sin(r), -math.sin(r), math.cos(r), 0, 0)), (1, 0, 0, 1, -cx, -cy))
    return m


def oval(cx, cy, rx, ry):
    k = 0.5523
    p = [(cx + rx, cy), (cx + rx, cy + ry * k), (cx + rx * k, cy + ry), (cx, cy + ry), (cx - rx * k, cy + ry), (cx - rx, cy + ry * k),
         (cx - rx, cy), (cx - rx, cy - ry * k), (cx - rx * k, cy - ry), (cx, cy - ry), (cx + rx * k, cy - ry), (cx + rx, cy - ry * k), (cx + rx, cy)]
    return [([tuple(p[i:i + 4]) for i in range(0, 12, 3)], True)]


def line(a, b):
    return (a, mix(a, b, 1 / 3), mix(a, b, 2 / 3), b)


def arc(p0, rx, ry, rot, large, sweep, p1):
    if p0 == p1:
        return []
    ph = math.radians(rot)
    dx, dy = (p0[0] - p1[0]) / 2, (p0[1] - p1[1]) / 2
    x, y = math.cos(ph) * dx + math.sin(ph) * dy, -math.sin(ph) * dx + math.cos(ph) * dy
    s = max(1, math.sqrt((x / rx) ** 2 + (y / ry) ** 2))
    rx, ry = rx * s, ry * s
    q = max(0, (rx * ry) ** 2 - (rx * y) ** 2 - (ry * x) ** 2) / ((rx * y) ** 2 + (ry * x) ** 2)
    k = math.sqrt(q) * (-1 if large == sweep else 1)
    cxp, cyp = k * rx * y / ry, -k * ry * x / rx
    m = (math.cos(ph), math.sin(ph), -math.sin(ph), math.cos(ph), (p0[0] + p1[0]) / 2, (p0[1] + p1[1]) / 2)
    a0 = math.atan2((y - cyp) / ry, (x - cxp) / rx)
    da = math.atan2((-y - cyp) / ry, (-x - cxp) / rx) - a0
    if sweep and da < 0:
        da += 2 * math.pi
    if not sweep and da > 0:
        da -= 2 * math.pi
    n = max(1, math.ceil(abs(da) / (math.pi / 2) - 1e-6))
    st = da / n
    t = 4 / 3 * math.tan(st / 4)
    out = []
    for i in range(n):
        a, b = a0 + i * st, a0 + (i + 1) * st
        pts = [(math.cos(a), math.sin(a)), (math.cos(a) - t * math.sin(a), math.sin(a) + t * math.cos(a)),
               (math.cos(b) + t * math.sin(b), math.sin(b) - t * math.cos(b)), (math.cos(b), math.sin(b))]
        out.append(tuple(apply(m, (cxp + rx * u, cyp + ry * v)) for u, v in pts))
    return out


def parse(d):
    tok = re.findall(r"[A-Za-z]|-?\d*\.?\d+(?:e-?\d+)?", d)
    subs, segs, cur, start, i, cmd, last = [], [], (0, 0), (0, 0), 0, None, None

    def take(n):
        nonlocal i
        v = [float(x) for x in tok[i:i + n]]
        i += n
        return v

    def flush(closed):
        nonlocal segs
        if segs:
            subs.append((segs, closed))
        segs = []

    while i < len(tok):
        if tok[i].isalpha():
            cmd = tok[i]
            i += 1
        rel, c = cmd.islower(), cmd.upper()
        o = cur if rel else (0, 0)
        if c == "Z":
            if math.dist(cur, start) > 0.01:
                segs.append(line(cur, start))
            flush(True)
            cur, last = start, None
            continue
        if c == "M":
            flush(False)
            x, y = take(2)
            cur = start = (o[0] + x, o[1] + y)
            cmd, last = ("l" if rel else "L"), None
            continue
        if c in "LHV":
            if c == "L":
                x, y = take(2)
                p = (o[0] + x, o[1] + y)
            elif c == "H":
                p = (o[0] + take(1)[0], cur[1])
            else:
                p = (cur[0], o[1] + take(1)[0])
            segs.append(line(cur, p))
            last = None
        elif c == "C":
            v = take(6)
            a, b, p = [(o[0] + v[k], o[1] + v[k + 1]) for k in (0, 2, 4)]
            segs.append((cur, a, b, p))
            last = None
        elif c in "QT":
            if c == "Q":
                v = take(4)
                q, p = (o[0] + v[0], o[1] + v[1]), (o[0] + v[2], o[1] + v[3])
            else:
                x, y = take(2)
                q = (2 * cur[0] - last[0], 2 * cur[1] - last[1]) if last else cur
                p = (o[0] + x, o[1] + y)
            segs.append((cur, mix(cur, q, 2 / 3), mix(p, q, 2 / 3), p))
            last = q
        elif c == "A":
            v = take(7)
            p = (o[0] + v[5], o[1] + v[6])
            segs += arc(cur, v[0], v[1], v[2], bool(v[3]), bool(v[4]), p)
            last = None
        else:
            raise ValueError("commande non gérée : " + cmd)
        cur = p
    flush(False)
    return subs


def split(s, n):
    out = []
    for k in range(n, 1, -1):
        t = 1 / k
        a, b, c = mix(s[0], s[1], t), mix(s[1], s[2], t), mix(s[2], s[3], t)
        d, e = mix(a, b, t), mix(b, c, t)
        f = mix(d, e, t)
        out.append((s[0], a, d, f))
        s = (f, e, c, s[3])
    return out + [s]


def wobble(seed, amp, scale=1.0):
    """Main qui tremble un peu : un champ de déplacement lisse, le même pour le trait et la couleur."""
    p = [(seed * 7.31 + k * 2.17) % 6.283 for k in range(8)]

    def f(q):
        x, y = q[0] / scale, q[1] / scale
        dx = math.sin(y / 17 + p[0]) + 0.6 * math.sin(x / 11 + y / 23 + p[1]) + 0.35 * math.sin(y / 6.1 + p[2])
        dy = math.sin(x / 19 + p[3]) + 0.6 * math.sin(y / 12 - x / 25 + p[4]) + 0.35 * math.sin(x / 6.7 + p[5])
        return (q[0] + amp * dx * 0.6, q[1] + amp * dy * 0.6)
    return f


def shake(subs, m, w, step):
    out = []
    for segs, closed in subs:
        new = []
        for s in segs:
            s = tuple(apply(m, p) for p in s)
            n = max(1, round(sum(math.dist(s[k], s[k + 1]) for k in range(3)) / step))
            new += [tuple(w(p) for p in q) for q in split(s, n)]
        out.append((new, closed))
    return out


def data(subs):
    out = []
    for segs, closed in subs:
        out.append("M%s %s" % (fmt1(segs[0][0][0]), fmt1(segs[0][0][1])))
        out += ["C" + " ".join("%s %s" % (fmt1(x), fmt1(y)) for x, y in s[1:]) for s in segs]
        if closed:
            out.append("Z")
    return " ".join(out)


def icon(d, seed, solid=""):
    """Icône 24 × 24 au trait, teintée par l'app."""
    w = wobble(seed, 0.42, 0.16)
    out = '<path d="%s" fill="none" stroke="#000000" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>' % data(shake(parse(d), (1, 0, 0, 1, 0, 0), w, 5))
    if solid:
        out += '<path d="%s" fill="#000000"/>' % data(shake(parse(solid), (1, 0, 0, 1, 0, 0), w, 5))
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">%s</svg>' % out


def fmt1(x):
    return fmt(round(x, 2))


def bbox(subs):
    pts = [p for segs, _ in subs for s in segs for p in s]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    return min(xs), min(ys), max(xs), max(ys)


# ---------- transformation ----------
def ink(svg_text, seed=1, amp=2.0, line_w=5.0, step=16.0, hatch=True, colors=None, min_size=17.0, dark=INK):
    root = ET.fromstring(svg_text)
    grads = {g.get("id"): g for g in root.iter() if g.tag in (SVG + "linearGradient", SVG + "radialGradient")}
    colors = {k.upper(): v for k, v in (colors or {}).items()}
    w = wobble(seed, amp)

    def flat(v):
        """(couleur, opacité, identité) ; None pour un halo."""
        m = re.match(r"url\(#(.+)\)", v)
        if not m:
            c = rgb(v)
            return (rgb(colors[v.upper()]) if v.upper() in colors else tone(c, dark)), 1.0, v
        stops = [(rgb(a.get("stop-color")), float(a.get("stop-opacity", 1))) for a in map(style_attrs, grads[m.group(1)].findall(SVG + "stop"))]
        if grads[m.group(1)].tag == SVG + "radialGradient" and stops[-1][1] == 0:
            return None
        gid = "@" + m.group(1)
        c = rgb(colors[gid.upper()]) if gid.upper() in colors else None
        if c is None:
            c = mix(stops[0][0], stops[-1][0], 0.42)
            c = tone(c, dark)
        return c, max(0.9, sum(a for _, a in stops) / len(stops)) if len(stops) else 1, gid

    items, flat_back = [], []
    vb = [float(x) for x in root.get("viewBox").split()]

    def walk(el, m, inherited, op):
        for ch in el:
            tag = ch.tag.replace(SVG, "")
            st = style_attrs(ch)
            a = dict(inherited)
            a.update({k: v for k, v in st.items() if k not in ("opacity", "transform", "d", "id")})
            o = op * float(st.get("opacity", 1))
            if tag == "g":
                walk(ch, mul(m, matrix(ch.get("transform"))), a, o)
                continue
            if tag == "path":
                subs = parse(ch.get("d"))
            elif tag in ("circle", "ellipse"):
                rx = num(ch.get("r") or ch.get("rx"))
                subs = oval(num(ch.get("cx")), num(ch.get("cy")), rx, num(ch.get("r") or ch.get("ry")))
            else:
                continue
            fill, stroke = a.get("fill", "#000"), a.get("stroke", "none")
            f = flat(fill) if fill != "none" else None
            s = flat(stroke) if stroke != "none" else None
            if not f and not s:
                continue
            fo, so = o * float(a.get("fill-opacity", 1)), o * float(a.get("stroke-opacity", 1))
            # Reflets blancs : c'est ce qui donnait l'air de plastique.
            if f and not s and fill.upper() == "#FFFFFF" and fo < 0.75:
                continue
            x0, y0, x1, y1 = bbox(subs)
            if tag == "path" and f and x1 - x0 >= vb[2] - 1:
                flat_back.append(len(items))  # fond plein cadre : ni tremblé ni cerné
            subs = shake(subs, m, (lambda q: q) if flat_back and flat_back[-1] == len(items) else w, step)
            items.append((subs, f, fo, s, so, num(a.get("stroke-width"), 1), a.get("fill-rule")))

    walk(root, (1, 0, 0, 1, 0, 0), {}, 1.0)

    out, group = [], []
    ink_c = hexa(INK)
    best = [0, None]

    def shape(d, fill, fo=1.0, stroke=None, sw=0, rule=None):
        s = '<path d="%s" fill="%s" fill-opacity="%s"' % (d, fill, fmt(fo))
        if stroke:
            s += ' stroke="%s" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"' % (stroke, fmt(sw))
        if rule:
            s += ' fill-rule="%s"' % rule
        out.append(s + "/>")

    def flush():
        if not group:
            return
        ds = [data(g[0]) for g in group]
        for d, g in zip(ds, group):
            shape(d, ink_c, 1, ink_c, 2 * line_w, g[6])
        for d, g in zip(ds, group):
            shape(d, hexa(g[1][0]), 1, None, 0, g[6])
        boxes = [bbox(g[0]) for g in group]
        i = max(range(len(boxes)), key=lambda k: (boxes[k][2] - boxes[k][0]) * (boxes[k][3] - boxes[k][1]))
        x0, y0, x1, y1 = boxes[i]
        area = (x1 - x0) * (y1 - y0)
        if hatch and area > 5200 and lum(group[i][1][0]) > 0.3:
            c = hexa(mix(group[i][1][0], tuple(v * 0.66 for v in group[i][1][0]), 0.62))
            cx, cy, rx, ry = (x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) / 2, (y1 - y0) / 2
            for r, a0, a1 in ((0.86, -28, 42), (0.72, 4, 50), (0.57, 34, 60)):
                pts = [(cx + rx * r * math.cos(math.radians(a0 + (a1 - a0) * k / 4)), cy + ry * r * math.sin(math.radians(a0 + (a1 - a0) * k / 4))) for k in range(5)]
                d = "M%s %s" % tuple(map(fmt1, w(pts[0]))) + "".join(
                    " Q%s %s %s %s" % tuple(map(fmt1, w(pts[k]) + w(pts[k + 1]))) for k in (1, 3))
                shape(d, "none", 1, c, line_w)
        group.clear()

    for n, it in enumerate(items):
        subs, f, fo, s, so, sw, rule = it
        x0, y0, x1, y1 = bbox(subs)
        if n in flat_back:
            flush()
            shape(data(subs), hexa(f[0]), fo)
            continue
        if f and not s and fo >= 0.8 and min(x1 - x0, y1 - y0) >= min_size and f[0] != INK:
            if group and group[-1][1][2] != f[2]:
                flush()
            group.append(it)
            continue
        flush()
        d = data(subs)
        if f:
            shape(d, hexa(f[0]), fo, None, 0, rule)
        if s:
            if sw >= 6 and s[0] != INK and so > 0.6:
                shape(d, "none", 1, ink_c, sw + 2 * line_w)
                shape(d, "none", 1, hexa(s[0]), sw)
            else:
                shape(d, "none", 1, hexa(s[0]) if so > 0.8 else hexa(mix(s[0], INK, 0.12)), sw)
    flush()
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="%s">%s</svg>' % (root.get("viewBox"), "".join(out))
