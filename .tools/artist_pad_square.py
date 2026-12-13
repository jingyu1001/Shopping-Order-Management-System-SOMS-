# -*- coding: utf-8 -*-
"""artist r6：非方图 → 方画布 pad（画布色=四边背景均值，插画纯白底无缝）→ 800×800
用法: python artist_pad_square.py <in> <out_name>
仅 pad+resize，不改主体像素；输出后请跑 artist_screen.py 自筛。
"""
import os, sys
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
src, name = sys.argv[1], sys.argv[2]
im = Image.open(src).convert("RGB")
w, h = im.size
side = max(w, h)
# 画布色：四边 8px 条均值（纯白插画底=255；摄影底取背景均值）
strips = [im.crop((0, 0, w, 8)), im.crop((0, h - 8, w, h)),
          im.crop((0, 0, 8, h)), im.crop((w - 8, 0, w, h))]
cols = [s.resize((1, 1), Image.LANCZOS).getpixel((0, 0)) for s in strips]
bg = tuple(sum(c[i] for c in cols) // 4 for i in range(3))
canvas = Image.new("RGB", (side, side), bg)
canvas.paste(im, ((side - w) // 2, (side - h) // 2))
out = canvas.resize((800, 800), Image.LANCZOS)
dst = os.path.join(ROOT, ".tools", "_cand", f"{name}.jpg")
out.save(dst, "JPEG", quality=82, optimize=True)
print("PAD_SQUARE", name, "canvas", side, "bg", bg, "bytes", os.path.getsize(dst))
