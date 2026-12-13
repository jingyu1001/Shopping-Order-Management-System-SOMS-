# -*- coding: utf-8 -*-
"""artist 定稿入位：把 vision 通过的候选从 .tools/_cand/ 复制到 assets/products/<schema名>.jpg
用法: python artist_finalize.py '{"earphone": "earphone_d.jpg", ...}'
校验：800x800、≤200KB、文件名与 schema.sql 一致；打印入位清单。
"""
import json, os, shutil, sys
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CAND = os.path.join(ROOT, ".tools", "_cand")
OUT = os.path.join(ROOT, "assets", "products")
os.makedirs(OUT, exist_ok=True)
NAMES = ["earphone", "keyboard", "powerbank", "cup", "organizer", "se-book", "pens", "coffee"]

jobs = json.loads(sys.argv[1])
report = {}
for name, src in jobs.items():
    assert name in NAMES, f"bad schema name {name}"
    s = os.path.join(CAND, src)
    d = os.path.join(OUT, f"{name}.jpg")
    shutil.copyfile(s, d)
    im = Image.open(d)
    size = os.path.getsize(d)
    ok = im.size == (800, 800) and size <= 200 * 1024
    report[name] = {"src": src, "size": list(im.size), "bytes": size, "ok": ok}
print("FINALIZE " + json.dumps(report, ensure_ascii=False))
print("PRESENT " + json.dumps(sorted(os.listdir(OUT)), ensure_ascii=False))
