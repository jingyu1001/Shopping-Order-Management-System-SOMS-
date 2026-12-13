# vision-2 r4 终局定点：5 项
import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')


def A(p): return np.asarray(Image.open(p).convert('RGB')).astype(float)
def Lf(a): return a.mean(2)


def hsvf(a):
    mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
    rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
    h = np.zeros_like(mx)
    m = mx == a[..., 0]; h[m] = (bc - gc)[m]
    m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
    return (h * 60) % 360, (mx - mn) / np.maximum(mx, 1e-9), (mx - mn), mx


def dens(m, k=9, thr=0.15):
    H, W = m.shape
    p = np.pad(m.astype(float), k); ii = p.cumsum(0).cumsum(1)
    ys, xs = np.mgrid[0:H, 0:W]
    d = (ii[ys + 2 * k, xs + 2 * k] - ii[ys, xs + 2 * k] - ii[ys + 2 * k, xs] + ii[ys, xs]) / float((2 * k) ** 2)
    return (d > thr), d


print('#### 1) _raw/keyboard_d.jpg：键盘是否本就完整（决定「修」还是「换」） ####')
a = A(os.path.join(RAW, 'keyboard_d.jpg')); H, W = a.shape[:2]
Lc = Lf(a); h, s, chroma, mx = hsvf(a)
bg = float(np.median(Lc))
print('  raw size %dx%d  bg med L=%.1f' % (W, H, bg))
sub = Lc < bg - 8
mm, _ = dens(sub, 9, 0.15)
rws = np.where(mm.sum(1) >= max(8, int(W * 0.01)))[0]; cls = np.where(mm.sum(0) >= max(8, int(H * 0.01)))[0]
print('  结构掩膜 bbox x %d..%d  y %d..%d   margins L%d R%d T%d B%d' % (
    cls[0], cls[-1], rws[0], rws[-1], cls[0], W - 1 - cls[-1], rws[0], H - 1 - rws[-1]))
print('  四边接触(main): TOP %.1f%% BOTTOM %.1f%% LEFT %.1f%% RIGHT %.1f%%' % tuple(
    x * 100 for x in [mm[:3, :].mean(), mm[-3:, :].mean(), mm[:, :3].mean(), mm[:, -3:].mean()]))
print('  缘带 L<bg-8 占比: top6 %.1f%% left6 %.1f%% right6 %.1f%% bottom6 %.1f%%' % tuple(
    x * 100 for x in [(Lc[:6, :] < bg - 8).mean(), (Lc[:, :6] < bg - 8).mean(),
                      (Lc[:, -6:] < bg - 8).mean(), (Lc[-6:, :] < bg - 8).mean()]))
print('  → 键盘在源图里 %s（若 left/top 接触高 = 源图即出画，须换图）' %
      ('完整' if (mm[:, :3].mean() < 0.02 and mm[:3, :].mean() < 0.02) else '已出画'))

print()
print('#### 2) pens：正确裁窗推导（绿筒 + 笔全在框内） ####')
a = A(os.path.join(RAW, 'pens.jpg')); H, W = a.shape[:2]
Lc = Lf(a); h, s, chroma, mx = hsvf(a)
green = (s > 0.12) & (h > 90) & (h < 200) & (chroma > 20)
darkpen = Lc < 120
ink = green | darkpen
mm, _ = dens(ink, 9, 0.10)
rws = np.where(mm.sum(1) >= 6)[0]; cls = np.where(mm.sum(0) >= 6)[0]
print('  主体(笔+筒) bbox x %d..%d  y %d..%d  (w=%d h=%d)' % (cls[0], cls[-1], rws[0], rws[-1],
                                                              cls[-1] - cls[0] + 1, rws[-1] - rws[0] + 1))
print('  绿筒逐行宽度 y1500..2150 step50:', [(y, int(green[y].sum())) for y in range(1500, 2151, 50)])
print('  绿筒 x 范围（筒身最宽行 y=1800）: %d..%d' % (np.where(green[1800])[0].min(), np.where(green[1800])[0].max()))
print('  筒底 + 倒影：green 最后一行 = %d；dark 最后一行 = %d' % (np.where(green.any(1))[0][-1], np.where(darkpen.any(1))[0][-1]))
sh = cls[-1] - cls[0] + 1; sv = rws[-1] - rws[0] + 1
side = int(max(sh, sv) * 1.25)
cx = (cls[0] + cls[-1]) // 2; cy = (rws[0] + rws[-1]) // 2
x0 = max(0, min(W - side, cx - side // 2)); y0 = max(0, min(H - side, cy - side // 2))
print('  建议裁窗（主体 + 25%% 余量，正方形）: (%d,%d,%d,%d) 边长 %d；主体占高 %.1f%%' % (
    x0, y0, x0 + side, y0 + side, side, sv / side * 100))
print('  该窗是否越界: x %s  y %s' % (0 <= x0 and x0 + side <= W, 0 <= y0 and y0 + side <= H))

print()
print('#### 3) organizer_fix：下盒前沿是否有可读字标（放大普查） ####')
a = A(os.path.join(CAND, 'organizer_fix.jpg')); Lc = Lf(a)
crop = a[600:700, 190:560]
h, s, chroma, mx = hsvf(crop); Lz = Lf(crop)
print('  该区 L 范围 %.1f..%.1f  sat_med %.3f  chroma_med %.1f' % (Lz.min(), Lz.max(), np.median(s), np.median(chroma)))
dark = Lz < np.median(Lz) - 12
print('  暗于局部背景 12 级的像素: %d (%.3f%%)  bbox %s' % (dark.sum(), dark.mean() * 100,
      (lambda Y, X: 'x %d..%d y %d..%d' % (X.min(), X.max(), Y.min(), Y.max()))(*np.where(dark)) if dark.any() else 'NONE'))
# 全图 glyph 复检（含极淡印刷：亮度差 6~12 级的细笔画）
band = (Lc > 235) & (Lc < 252)
print('  全图 235<L<252 像素占比 %.1f%%（浅灰区，若有淡字标会在此）' % band.mean() * 100)
lo = a[620:680, 200:420]
print('  下盒前沿 (y620..680,x200..420) 唯一亮度级=%d  L min %.1f max %.1f  行内梯度 max %.2f' % (
    len(np.unique(np.round(Lf(lo), 0))), Lf(lo).min(), Lf(lo).max(),
    float(np.abs(np.diff(Lf(lo), axis=1)).max())))

print()
print('#### 4) earphone_d_fix：288px 卡片下的主体可辨度（白本体 vs 白背景） ####')
a = A(os.path.join(CAND, 'earphone_d_fix.jpg'))
sm = Image.fromarray(a.astype(np.uint8)).resize((288, 288), Image.LANCZOS)
sa = np.asarray(sm).astype(float); sL = sa.mean(2)
gy, gx = np.gradient(sL); eg = np.abs(gy) + np.abs(gx)
regs = {'case(x155..222,y8..52)': (slice(8, 52), slice(155, 222)),
        'earbuds(x55..110,y32..68)': (slice(32, 68), slice(55, 110)),
        'wired_bundle(x100..250,y150..260)': (slice(150, 260), slice(100, 250)),
        'bg_pure(x0..40,y100..200)': (slice(100, 200), slice(0, 40))}
for k, (ys, xs) in regs.items():
    print('  %-30s L med=%6.1f  边缘梯度 med=%.2f  p95=%.2f' % (k, np.median(sL[ys, xs]),
          np.median(eg[ys, xs]), float(np.percentile(eg[ys, xs], 95))))
print('  全图梯度 p50=%.2f p95=%.2f max=%.2f' % (np.median(eg), float(np.percentile(eg, 95)), eg.max()))
# 全分辨率对照
gy2, gx2 = np.gradient(Lf(a)); eg2 = np.abs(gy2) + np.abs(gx2)
print('  800px 全图梯度 p50=%.2f p95=%.2f' % (np.median(eg2), float(np.percentile(eg2, 95))))

print()
print('#### 5) keyboard_d_fix：sat_max=1.0 是否为黑像素假信号 + 干净背景剖面 ####')
a = A(os.path.join(CAND, 'keyboard_d_fix.jpg')); Lc = Lf(a)
h, s, chroma, mx = hsvf(a)
print('  sat>0.6 像素 %d；其中 max 通道 <60 的（黑像素，sat 无意义）= %d (%.1f%%)' % (
    (s > 0.6).sum(), ((s > 0.6) & (mx < 60)).sum(),
    ((s > 0.6) & (mx < 60)).sum() / max((s > 0.6).sum(), 1) * 100))
real = (s > 0.30) & (chroma > 20) & (mx > 60)
print('  真实高饱和（sat>0.30 且 chroma>20 且 max>60）: %d 像素 (%.3f%%)' % (real.sum(), real.mean() * 100))
if real.any():
    ys, xs = np.where(real)
    print('    bbox x %d..%d y %d..%d  平均色 %s  hue 中位 %d' % (xs.min(), xs.max(), ys.min(), ys.max(),
          '#%02X%02X%02X' % tuple(a[real].mean(0).astype(int)), int(np.median(h[real]))))
    print('    hue 分布(30°bin):', dict(zip(*np.unique((h[real] // 30 * 30).astype(int), return_counts=True))))
# 干净背景剖面：只用右侧纯背景列（right6 接触 0.1% 证明右侧是背景）
right = Lc[:, 640:]; rm = np.median(right, 1)
print('  右侧背景列剖面(x640..800): range=%.2f  逐100行=%s' % (rm.max() - rm.min(),
      [round(float(np.median(rm[i * 100:(i + 1) * 100])), 1) for i in range(8)]))
bot = Lc[640:, :]; cm = np.median(bot, 0)
print('  底部背景行剖面(y640..800): range=%.2f' % (cm.max() - cm.min()))
quad = {'TL': Lc[:60, :60], 'TR': Lc[:60, 740:], 'BL': Lc[740:, :60], 'BR': Lc[740:, 740:]}
print('  四角 60x60:', {k: (round(float(np.median(v)), 1), round(float(np.median(satf(v)) if False else np.median(hsvf(v)[1])), 3)) for k, v in quad.items()})
