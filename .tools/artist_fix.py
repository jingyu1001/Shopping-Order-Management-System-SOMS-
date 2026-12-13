# -*- coding: utf-8 -*-
"""artist 返工（vision-2 r3 处方）：organizer / pens / earphone_d
手段仅限：重裁 + pad + 均匀电平提亮（Pillow，不 inpaint、不发明像素）。
目标门槛（vision-2 新口径）：border ring 中位 L>=235 且 sat<=0.08。
输出 .tools/_cand/<name>_fix.jpg + ring 实测。
"""
import os
from PIL import Image, ImageStat

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, ".tools", "_raw")
CAND = os.path.join(ROOT, ".tools", "_cand")


def ring_stats(im):
    g = im.convert("L")
    w, h = g.size
    t = 12
    ring = Image.new("L", (w, h), 0)
    # 用四边条拼 ring 采样：直接取四条边像素列表
    px = g.load()
    vals = []
    for x in range(w):
        vals.append(px[x, 0]); vals.append(px[x, h - 1])
    for y in range(h):
        vals.append(px[0, y]); vals.append(px[w - 1, y])
    vals.sort()
    med = vals[len(vals) // 2]
    hsv = im.convert("HSV")
    sp = hsv.load()
    sats = []
    for x in range(0, w, 4):
        sats.append(sp[x, 0][1]); sats.append(sp[x, h - 1][1])
    for y in range(0, h, 4):
        sats.append(sp[0, y][1]); sats.append(sp[w - 1, y][1])
    sats.sort()
    return med, round(sats[len(sats) // 2] / 255.0, 3)


def lift(im, target=242.0):
    """均匀电平提亮：使 border ring 中位到 target（只乘系数+clip，不发明像素）"""
    med, _ = ring_stats(im)
    f = target / max(med, 1)
    return im.point(lambda v: min(255, int(v * f))), f


def border_color(im):
    return im.crop((0, 0, im.width, 8)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))


def save(im, name):
    out = im.resize((800, 800), Image.LANCZOS)
    dst = os.path.join(CAND, f"{name}_fix.jpg")
    out.save(dst, "JPEG", quality=82, optimize=True)
    med, sat = ring_stats(out)
    print(f"FIX {name} ring_L={med} ring_sat={sat} bytes={os.path.getsize(dst)}")


# ---- organizer：raw 主体 y1..2226、下方留白 173 → 提亮整图 + 大画布 pad（顶/侧留白）----
im = Image.open(os.path.join(RAW, "organizer.jpg")).convert("RGB")
im, f = lift(im)
crop = im.crop((0, 0, 1600, 2300))
S = 2850
canvas = Image.new("RGB", (S, S), border_color(crop))
canvas.paste(crop, ((S - 1600) // 2, (S - 2300) // 2))
save(canvas, "organizer")

# ---- pens：紧裁主体+余量 → 提亮 → pad 居中（构图沉底偏右修复）----
im = Image.open(os.path.join(RAW, "pens.jpg")).convert("RGB")
crop = im.crop((560, 876, 1018, 1510))
crop, f = lift(crop)
S = int(max(crop.size) * 1.3)
canvas = Image.new("RGB", (S, S), border_color(crop))
canvas.paste(crop, ((S - crop.width) // 2, (S - crop.height) // 2))
save(canvas, "pens")

# ---- earphone_d：整图提亮拉电平 + 原中心裁（主体在 cand 已证完整）----
im = Image.open(os.path.join(RAW, "earphone_d.jpg")).convert("RGB")
im, f = lift(im)
w, h = im.size
side = min(w, h)
sq = im.crop(((w - side) // 2, (h - side) // 2, (w - side) // 2 + side, (h - side) // 2 + side))
save(sq, "earphone_d")
