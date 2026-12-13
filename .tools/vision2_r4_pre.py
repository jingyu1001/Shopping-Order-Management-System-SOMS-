# vision-2 · r4 前置量测：源图真实主体范围 vs artist 裁窗；LUT/系数单调性与斜率极值
import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw')
CAND = os.path.join(BASE, '_cand')


def arr(p):
    return np.asarray(Image.open(p).convert('RGB')).astype(float)


def hsv(a):
    mx = a.max(2); mn = a.min(2); d = np.maximum(mx - mn, 1e-9)
    rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
    h = np.zeros_like(mx)
    m = mx == a[..., 0]; h[m] = (bc - gc)[m]
    m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
    h *= 60.0; h[h < 0] += 360.0
    return h, np.where(mx > 0, (mx - mn) / np.maximum(mx, 1e-9), 0.0), mx / 255.0


print('=== 1) _raw/pens.jpg 真实主体（绿筒 + 黑笔）范围 ===')
a = arr(os.path.join(RAW, 'pens.jpg')); H, W = a.shape[:2]
h, s, v = hsv(a); L = a.mean(2)
green = (s > 0.15) & (h > 90) & (h < 200)
darkpen = L < 120
ink = green | darkpen
# 平滑去噪：9x9 密度
p = np.pad(ink.astype(float), 9); ii = p.cumsum(0).cumsum(1)
ys, xs = np.mgrid[0:H, 0:W]
dens = (ii[ys + 18, xs + 18] - ii[ys, xs + 18] - ii[ys + 18, xs] + ii[ys, xs]) / 324.0
main = dens > 0.15
rws = np.where(main.sum(1) >= 8)[0]; cls = np.where(main.sum(0) >= 8)[0]
print('raw size', W, H)
print('ink(main) bbox  x %d..%d   y %d..%d' % (cls[0], cls[-1], rws[0], rws[-1]))
print('green-only bbox  y %d..%d  x %d..%d' % (np.where(green.any(1))[0][[0, -1]][0],
                                               np.where(green.any(1))[0][[-1]][0],
                                               np.where(green.any(0))[0][0], np.where(green.any(0))[0][-1]))
print('cup bottom rows: green px per row y=1480..1560 ->', [int(green[i].sum()) for i in range(1480, 1561, 10)])
print('ARTIST CROP (560,876,1018,1510)  -> 裁窗底 y=1510，主体底 y=%d  %s' % (
    rws[-1], '被切!' if rws[-1] > 1510 else '完整'))
print('裁窗内主体占高 = %.1f%%（artist 声称 ≈62%%）' % (
    min(rws[-1], 1510) - max(rws[0], 876) + 1, )) if False else None
crop_h = 1510 - 876
inside = max(0, min(rws[-1], 1510) - max(rws[0], 876) + 1)
print('inside subject h = %d px / crop_h %d = %.1f%%' % (inside, crop_h, inside / crop_h * 100))

print()
print('=== 2) artist 声称映射的单调性与斜率极值 ===')
for name, f in [('organizer lift f=246/224.7', lambda v: np.minimum(255, (v * (246.0 / 224.7)).astype(int))),
                ('pens lift f=242/226.3', lambda v: np.minimum(255, (v * (242.0 / 226.3)).astype(int))),
                ('keyboard_d lift f=244/215', lambda v: np.minimum(255, (v * (244.0 / 215.0)).astype(int)))]:
    v = np.arange(256); g = f(v)
    print('%-28s monotonic=%s  slope_range=%.3f..%.3f  clip_from_input=%d' % (
        name, bool((np.diff(g) >= 0).all()), float(np.diff(g).min()), float(np.diff(g).max()),
        int(np.argmax(g >= 255))))
pts = [(0, 0), (180, 180), (200, 240), (232, 246), (255, 255)]
lut = []
for v in range(256):
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        if x0 <= v <= x1:
            lut.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0)))); break
    else:
        lut.append(v)
lut = np.array(lut)
print('earphone_d LUT monotonic=%s' % bool((np.diff(lut) >= 0).all()))
print('  segment slopes:', [(a[0], b[0], round((b[1] - a[1]) / (b[0] - a[0]), 3)) for a, b in zip(pts, pts[1:])])
print('  input->output probes: 170->%d 180->%d 190->%d 200->%d 210->%d 220->%d 232->%d 240->%d 250->%d 255->%d' % tuple(
    lut[i] for i in (170, 180, 190, 200, 210, 220, 232, 240, 250, 255)))
print('  背景渐变带 200..232 -> %d..%d（压缩 %d 级）; 主体白 235..255 -> %d..%d（压缩到 %d 级）' % (
    lut[200], lut[232], lut[232] - lut[200], lut[235], lut[255], lut[255] - lut[235]))
