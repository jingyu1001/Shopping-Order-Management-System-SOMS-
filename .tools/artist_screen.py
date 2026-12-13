# -*- coding: utf-8 -*-
"""artist r6 送核前自筛（vision-2 章程口径）
用法: python artist_screen.py <raw或cand路径> [category]
门槛：ring(8px边带)中位 L>=235、sat<=0.08、背景列剖面极差<=6
加项：keyboard=键缝掩膜 L<180 四边 margin>=5%（lead 处方 left/right>=5%）
      powerbank=蓝线像素(sat>0.30 且 hue200~250)占比<2%
"""
import sys
from PIL import Image


def ring8(im):
    g = im.convert("L").load()
    hsv = im.convert("HSV").load()
    w, h = im.size
    t = 8
    vals, sats = [], []
    for x in range(w):
        for y in list(range(t)) + list(range(h - t, h)):
            vals.append(g[x, y]); sats.append(hsv[x, y][1])
    for y in range(t, h - t):
        for x in list(range(t)) + list(range(w - t, w)):
            vals.append(g[x, y]); sats.append(hsv[x, y][1])
    vals.sort(); sats.sort()
    return vals[len(vals) // 2], round(sats[len(sats) // 2] / 255.0, 3)


def profile_bg(im):
    g = im.convert("L")
    w, h = g.size
    lc = g.crop((0, 0, int(w * 0.2), h))
    rc = g.crop((int(w * 0.8), 0, w, h))
    bg = Image.new("L", (lc.width + rc.width, h))
    bg.paste(lc, (0, 0)); bg.paste(rc, (lc.width, 0))
    small = bg.resize((bg.width, 60), Image.LANCZOS)
    px = small.load()
    meds = []
    for y in range(60):
        row = sorted(px[x, y] for x in range(bg.width))
        meds.append(row[bg.width // 2])
    return max(meds) - min(meds)


def keygap_margins(im):
    g = im.convert("L")
    w, h = g.size
    px = g.load()
    xs, ys = [], []
    for y in range(0, h, 2):
        for x in range(0, w, 2):
            if px[x, y] < 180:
                xs.append(x); ys.append(y)
    if not xs:
        return None
    x0, x1, y0, y1 = min(xs), max(xs), min(ys), max(ys)
    return {"L": round(x0 / w * 100, 1), "R": round((w - 1 - x1) / w * 100, 1),
            "T": round(y0 / h * 100, 1), "B": round((h - 1 - y1) / h * 100, 1)}


def blue_frac(im):
    hsv = im.convert("HSV")
    w, h = hsv.size
    px = hsv.load()
    n = 0; tot = 0
    for y in range(0, h, 2):
        for x in range(0, w, 2):
            hh, ss, vv = px[x, y]
            tot += 1
            if ss > 76 and 142 <= hh <= 177:  # sat>0.30, hue200~250 (PIL hue 0-255)
                n += 1
    return round(n / tot * 100, 2)


def main():
    path = sys.argv[1]
    cat = sys.argv[2] if len(sys.argv) > 2 else ""
    im = Image.open(path).convert("RGB")
    med, sat = ring8(im)
    pb = profile_bg(im)
    ok = med >= 235 and sat <= 0.08 and pb <= 6
    extra = {}
    if cat == "keyboard":
        m = keygap_margins(im)
        extra["keygap_margins"] = m
        ok = ok and m is not None and m["L"] >= 5 and m["R"] >= 5
    if cat == "powerbank":
        bf = blue_frac(im)
        extra["blue_frac_pct"] = bf
        ok = ok and bf < 2
    print(f"SCREEN {path} ring8_L={med} sat={sat} profile_bg={pb} extra={extra} GATE={'PASS' if ok else 'FAIL'}")


if __name__ == "__main__":
    main()
