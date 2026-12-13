import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')


def A(p): return np.asarray(Image.open(p).convert('RGB')).astype(float)
def Lf(a): return a.mean(2)


def dens(m, k, thr):
    H, W = m.shape
    p = np.pad(m.astype(float), k); ii = p.cumsum(0).cumsum(1)
    ys, xs = np.mgrid[0:H, 0:W]
    d = (ii[ys + 2 * k, xs + 2 * k] - ii[ys, xs + 2 * k] - ii[ys + 2 * k, xs] + ii[ys, xs]) / float((2 * k) ** 2)
    return (d > thr), d


def bb(m, W, H, minw=3):
    rws = np.where(m.sum(1) >= minw)[0]; cls = np.where(m.sum(0) >= minw)[0]
    if not len(rws) or not len(cls): return None
    return (int(cls[0]), int(cls[-1]), int(rws[0]), int(rws[-1]))


print('===== keyboard_f 三阶段键缝掩膜（白上白的唯一稳定签名 L<180） =====')
for tag, p in [('RAW 1600x1067', os.path.join(RAW, 'keyboard_f.jpg')),
               ('CAND 800 (未修)', os.path.join(CAND, 'keyboard_f.jpg')),
               ('CAND_FIX 800', os.path.join(CAND, 'keyboard_f_fix.jpg'))]:
    a = A(p); H, W = a.shape[:2]; L = Lf(a)
    seam = L < 180
    mm, _ = dens(seam, 9, 0.10)
    b = bb(mm, W, H)
    bgm = float(np.median(L[:, :int(W * 0.15)]))
    ct = [float(x * 100) for x in [mm[:3, :].mean(), mm[-3:, :].mean(), mm[:, :3].mean(), mm[:, -3:].mean()]]
    print('%-18s %4dx%-4d seam=%.2f%%  bbox(x%d..%d y%d..%d)  margins L%d R%d T%d B%d  contact T%.1f B%.1f L%.1f R%.1f  bgL=%.1f' % (
        tag, W, H, seam.mean() * 100, b[0], b[1], b[2], b[3], b[0], W - 1 - b[1], b[2], H - 1 - b[3], *ct, bgm))
    print('    缘带 L<bg-8: top6=%.1f%% bottom6=%.1f%% left6=%.1f%% right6=%.1f%%' % tuple(
        float((q < bgm - 8).mean() * 100) for q in [L[:6, :], L[-6:, :], L[:, :6], L[:, -6:]]))

print()
print('===== RAW 中心方裁 x266..1333 是否切掉键盘？ =====')
a = A(os.path.join(RAW, 'keyboard_f.jpg')); H, W = a.shape[:2]; L = Lf(a)
seam = L < 180
mm, _ = dens(seam, 9, 0.10)
b = bb(mm, W, H)
print('  RAW 键缝 bbox x %d..%d  y %d..%d   方裁范围 x266..1333 (side=1067)' % b)
print('  左侧在方裁外: x266 之前键缝像素 = %d  (占键缝总数 %.1f%%)' % (
    seam[:, :266].sum(), seam[:, :266].sum() / seam.sum() * 100))
print('  右侧在方裁外: x1333 之后键缝像素 = %d  (占 %.1f%%)' % (
    seam[:, 1333:].sum(), seam[:, 1333:].sum() / seam.sum() * 100))
print('  方裁内键缝 bbox（只看 x266..1333）:', bb(mm[:, 266:1333], 1067, H))
print('  RAW 四缘键缝: 左0..30=%d 右1570..1599=%d 上0..30=%d 下1037..1066=%d' % (
    seam[:, :30].sum(), seam[:, 1570:].sum(), seam[:30, :].sum(), seam[1037:, :].sum()))

print()
print('===== keyboard_f_fix 画面构成：鼠标 / 平板 道具是否入镜 =====')
a = A(os.path.join(CAND, 'keyboard_f_fix.jpg')); H, W = a.shape[:2]; L = Lf(a)
seam = L < 180
# 分区块统计键缝密度 → 定位各物体
zones = {'左上(键盘?)': (slice(60, 480), slice(0, 340)),
         '右上(鼠标?)': (slice(40, 420), slice(560, 800)),
         '右下(平板?)': (slice(580, 800), slice(600, 800)),
         '中下(空桌面)': (slice(500, 780), slice(60, 560))}
for k, (ys, xs) in zones.items():
    z = seam[ys, xs]
    print('  %-14s 键缝密度=%.2f%%  L med=%.1f  min=%.1f' % (k, z.mean() * 100, L[ys, xs].mean(), L[ys, xs].min()))

print()
print('===== pens_fix 最终确认：主体四边留白 + 倒影完整性 =====')
a = A(os.path.join(CAND, 'pens_fix.jpg')); H, W = a.shape[:2]; L = Lf(a)
h = np.zeros_like(L); mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
m = mx == a[..., 0]; h[m] = (bc - gc)[m]
m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
h = (h * 60) % 360; s = (mx - mn) / np.maximum(mx, 1e-9)
prod = ((s > 0.12) & (h > 90) & (h < 200) & ((mx - mn) > 20)) | (L < 120)
mm, _ = dens(prod, 5, 0.10)
b = bb(mm, W, H, 2)
print('  严格产品(平滑) bbox x %d..%d y %d..%d  margins L%d R%d T%d B%d' % (
    b[0], b[1], b[2], b[3], b[0], W - 1 - b[1], b[2], H - 1 - b[3]))
print('  接触: TOP=%.1f%% BOTTOM=%.1f%% LEFT=%.1f%% RIGHT=%.1f%%' % tuple(
    float(x * 100) for x in [mm[:3, :].mean(), mm[-3:, :].mean(), mm[:, :3].mean(), mm[:, -3:].mean()]))
print('  筒底最后 green 行 y=%d ；末 25 行 green 像素=%d' % (
    np.where(((s > 0.12) & (h > 90) & (h < 200) & ((mx - mn) > 20)).any(1))[0][-1],
    ((s > 0.12) & (h > 90) & (h < 200) & ((mx - mn) > 20))[-25:, :].sum()))
print('  倒影区(y780..800) L med=%.1f sat med=%.3f green=%d' % (
    L[780:800].mean(), np.median(s[780:800]), ((s > 0.12) & (h > 90) & (h < 200))[780:800].sum()))
print('  主体占高 = %.1f%%  占宽 = %.1f%%' % ((b[3] - b[2] + 1) / H * 100, (b[1] - b[0] + 1) / W * 100))
