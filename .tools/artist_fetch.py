# -*- coding: utf-8 -*-
"""artist 商品图获取：Pexels CDN 下载（重试3次）→ 中心正方形裁剪 800x800 → JPG ≤200KB
用法: python artist_fetch.py '{"earphone": 28956233, ...}'
raw 存 .tools/_raw/，成品候选存 assets/products/<name>.jpg，打印尺寸/大小/四角背景亮度。
"""
import json, os, sys, time, urllib.request
from PIL import Image, ImageStat

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(ROOT, ".tools", "_raw")
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(ROOT, "assets", "products")
if not os.path.isabs(OUT):
    OUT = os.path.join(ROOT, OUT)
os.makedirs(RAW, exist_ok=True)
os.makedirs(OUT, exist_ok=True)

UA = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) SOMS-artist/1.0"}


def fetch(pid, dst):
    if isinstance(pid, str) and pid.startswith("http"):
        url = pid
    else:
        url = f"https://images.pexels.com/photos/{pid}/pexels-photo-{pid}.jpeg?auto=compress&cs=tinysrgb&w=1600"
    last = None
    for i in range(3):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
            with open(dst, "wb") as f:
                f.write(data)
            return url, len(data)
        except Exception as e:  # connection reset 等偶发网络错误
            last = e
            time.sleep(2)
    raise RuntimeError(f"download failed after 3 tries: {last}")


def corner_light(im):
    g = im.convert("L")
    w, h = g.size
    vals = []
    for box in ((0, 0, 12, 12), (w - 12, 0, w, 12), (0, h - 12, 12, h), (w - 12, h - 12, w, h)):
        vals.append(round(ImageStat.Stat(g.crop(box)).mean[0], 1))
    return vals


def main():
    jobs = json.loads(sys.argv[1])
    report = {}
    for name, pid in jobs.items():
        raw = os.path.join(RAW, f"{name}.jpg")
        try:
            url, nbytes = fetch(pid, raw)
        except Exception as e:
            report[name] = {"error": str(e)}
            continue
        im = Image.open(raw).convert("RGB")
        w, h = im.size
        side = min(w, h)
        left, top = (w - side) // 2, (h - side) // 2
        sq = im.crop((left, top, left + side, top + side)).resize((800, 800), Image.LANCZOS)
        dst = os.path.join(OUT, f"{name}.jpg")
        q = 82
        while True:
            sq.save(dst, "JPEG", quality=q, optimize=True)
            if os.path.getsize(dst) <= 200 * 1024 or q <= 60:
                break
            q -= 7
        report[name] = {
            "pexels_id": pid, "source_url": url,
            "raw_size": [w, h], "raw_bytes": nbytes,
            "final": [800, 800], "final_bytes": os.path.getsize(dst), "quality": q,
            "corner_light": corner_light(sq),
        }
    print("FETCH_REPORT " + json.dumps(report, ensure_ascii=False))


if __name__ == "__main__":
    main()
