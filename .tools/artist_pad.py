# -*- coding: utf-8 -*-
"""artist 后期：cup 白底 pad 修复（vision-1 r2 处方）
原图 1600x2400，瓶完整范围 y665..2270 x541..1056；中心裁剪切瓶底 → 改 pad：
取瓶 bbox + 小余量，贴到 瓶高*1.24 的近白方形画布（画布色=原图顶部背景中位数，避免接缝），
水平垂直居中，再缩 800x800。输出 .tools/_cand/cup_pad.jpg + 四角亮度。
"""
import os
from PIL import Image, ImageStat

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
raw = Image.open(os.path.join(ROOT, ".tools", "_raw", "cup.jpg")).convert("RGB")

# 瓶 bbox（vision-1 实测）+ 8px 余量
box = (541 - 8, 665 - 8, 1056 + 8, 2270 + 8)
subj = raw.crop(box)
sw, sh = subj.size

# 画布色：原图顶部背景条中位数（近白，无缝）
bg_strip = raw.crop((0, 0, 1600, 300)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
side = int(sh * 1.24)
canvas = Image.new("RGB", (side, side), bg_strip)
canvas.paste(subj, ((side - sw) // 2, (side - sh) // 2))
out = canvas.resize((800, 800), Image.LANCZOS)
dst = os.path.join(ROOT, ".tools", "_cand", "cup_pad.jpg")
out.save(dst, "JPEG", quality=82, optimize=True)

g = out.convert("L")
w, h = g.size
corners = [round(ImageStat.Stat(g.crop(b)).mean[0], 1) for b in
           ((0, 0, 12, 12), (w - 12, 0, w, 12), (0, h - 12, 12, h), (w - 12, h - 12, w, h))]
print("PAD_OK", os.path.getsize(dst), "canvas", side, "bg", bg_strip, "corners", corners)
