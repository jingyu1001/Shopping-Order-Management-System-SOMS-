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


def curve(im, pts):
    """全局单调分段色阶（同一映射作用于全图含主体，满足 vision-2 C 关）"""
    lut = []
    for v in range(256):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if x0 <= v <= x1:
                lut.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0))))
                break
        else:
            lut.append(v)
    return im.point(lut * 3 if im.mode == "RGB" else lut)


def profile_range(im):
    """逐行中位亮度剖面极差（vision-2 B 关 <=6）"""
    g = im.convert("L")
    w, h = g.size
    small = g.resize((w, 60), Image.LANCZOS)
    px = small.load()
    meds = []
    for y in range(60):
        row = sorted(px[x, y] for x in range(w))
        meds.append(row[w // 2])
    return max(meds) - min(meds)


def border_color(im):
    """左右纯背景列取样（避免顶边混入主体）"""
    w, h = im.size
    left = im.crop((0, 0, 8, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
    right = im.crop((w - 8, 0, w, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
    return tuple((a + b) // 2 for a, b in zip(left, right))


def save(im, name):
    out = im.resize((800, 800), Image.LANCZOS)
    dst = os.path.join(CAND, f"{name}_fix.jpg")
    out.save(dst, "JPEG", quality=82, optimize=True)
    med, sat = ring_stats(out)
    # 背景-only 剖面：左右外 20% 列像素拼成窄图再取行中位（不能留黑底，否则中位恒 0 假过）
    w, h = out.size
    g = out.convert("L")
    lc = g.crop((0, 0, int(w * 0.2), h))
    rc = g.crop((int(w * 0.8), 0, w, h))
    bg = Image.new("L", (lc.width + rc.width, h))
    bg.paste(lc, (0, 0))
    bg.paste(rc, (lc.width, 0))
    pb = profile_range(bg)
    ok = med >= 235 and sat <= 0.08 and pb <= 6
    print(f"FIX {name} ring_L={med} ring_sat={sat} profile_full={profile_range(out)} profile_bg={pb} GATE={'PASS' if ok else 'FAIL'} bytes={os.path.getsize(dst)}")


# ---- organizer：raw 主体 y1..2226、下方留白 173 → 提亮整图 + 大画布 pad（顶/侧留白）----
im = Image.open(os.path.join(RAW, "organizer.jpg")).convert("RGB")
im, f = lift(im, target=246.0)
crop = im.crop((0, 0, 1600, 2300))
S = 2850
canvas = Image.new("RGB", (S, S), border_color(crop))
canvas.paste(crop, ((S - 1600) // 2, (S - 2300) // 2))
save(canvas, "organizer")

# ---- pens v5：v3 窗 (214,752,1363,1901)（占高 65%，vision 60~70 区间）+ 全局单调曲线 ----
# lead 窗 (284,1222,1292,2230) 实测背景列 y2122 暗反射带 196 vs 228（极差 32）B 关不可修，
# 证据见 r5 送核消息；v3 窗极差 11 → 曲线后 4 全关过。笔杆/绿筒暗部 <180 逐值不变；不 pad
im = Image.open(os.path.join(RAW, "pens.jpg")).convert("RGB")
crop = im.crop((214, 752, 1363, 1901))
crop = curve(crop, [(0, 0), (180, 180), (215, 240), (235, 246), (255, 255)])
save(crop, "pens")

# ---- keyboard_f：5185151 原白底 ring239 但光渐变极差 20 → 全局单调曲线压带 225..245→240..246 ----
# 键帽缝隙暗部 <180 不变；无牌空白/字符键帽待 vision F/G 关；不做乘性提亮避免 clip
im = Image.open(os.path.join(CAND, "keyboard_f.jpg")).convert("RGB")
im = curve(im, [(0, 0), (180, 180), (215, 240), (245, 246), (255, 255)])
save(im, "keyboard_f")

# ---- earphone_d：全局单调曲线压背景渐变带（200..232→240..246）+ 原中心裁 ----
# 主体暗部 <180 不变；同一映射作用全图（C 关单调映射检验）；不发明像素
im = Image.open(os.path.join(RAW, "earphone_d.jpg")).convert("RGB")
im = curve(im, [(0, 0), (180, 180), (200, 240), (232, 246), (255, 255)])
w, h = im.size
side = min(w, h)
sq = im.crop(((w - side) // 2, (h - side) // 2, (w - side) // 2 + side, (h - side) // 2 + side))
save(sq, "earphone_d")

# ---- keyboard_d：白键盘白桌 L215 → 全局色阶提亮到达标（主体自然色，全局电平允许）----
im = Image.open(os.path.join(CAND, "keyboard_d.jpg")).convert("RGB")
im, f = lift(im, target=244.0)
save(im, "keyboard_d")
