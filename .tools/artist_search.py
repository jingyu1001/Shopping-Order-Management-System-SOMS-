# -*- coding: utf-8 -*-
"""artist 检索收割：抓 Pexels 搜索页 HTML，正则提取 照片ID|alt描述。
用法: python artist_search.py "query1" "query2" ...
每查询重试 3 次；只输出含描述的结果（去重），供人工按描述挑白底棚拍。
"""
import json, re, sys, time, urllib.request, urllib.parse

UA = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36",
      "Accept-Language": "en-US,en;q=0.9"}


def grab(q):
    url = "https://www.pexels.com/search/" + urllib.parse.quote(q) + "/"
    last = None
    for i in range(3):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=60) as r:
                html = r.read().decode("utf-8", "ignore")
            return html
        except Exception as e:
            last = e
            time.sleep(2)
    raise RuntimeError(f"3 tries failed: {last}")


def pairs(html):
    out = {}
    # alt 在 src 前 / 后 两种顺序都收
    for m in re.finditer(r'<img[^>]*?alt="([^"]{15,})"[^>]*?src="https://images\.pexels\.com/photos/(\d+)/', html):
        out.setdefault(m.group(2), m.group(1))
    for m in re.finditer(r'<img[^>]*?src="https://images\.pexels\.com/photos/(\d+)/[^"]*"[^>]*?alt="([^"]{15,})"', html):
        out.setdefault(m.group(1), m.group(2))
    # 兜底：链接 slug + 邻近 alt
    for m in re.finditer(r'href="/photo/[^"]*?-(\d+)/"', html):
        out.setdefault(m.group(1), out.get(m.group(1), ""))
    return out


def main():
    for q in sys.argv[1:]:
        try:
            html = grab(q)
        except Exception as e:
            print(json.dumps({"query": q, "error": str(e)}, ensure_ascii=False))
            continue
        p = pairs(html)
        rows = [{"id": k, "alt": v} for k, v in p.items() if v][:10]
        print(json.dumps({"query": q, "count": len(rows), "rows": rows}, ensure_ascii=False))


if __name__ == "__main__":
    main()
