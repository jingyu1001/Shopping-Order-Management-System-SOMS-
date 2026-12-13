# vision-2 r4 补充定点：earphone 噪声放大 / pens pad-照片色差 / keyboard 尺寸与出画归属
import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')


def A(p): return np.asarray(Image.open(p).convert('RGB')).astype(float)
def Lf(a): return a.mean(2)


print('#### A) earphone_d：LUT 斜率带造成的噪声放大与层次压扁（r3 vs r4 同坐标纯背景） ####')
r3 = A(os.path.join(CAND, 'earphone_d.jpg')); r4 = A(os.path.join(CAND, 'earphone_d_fix.jpg'))
patches = {'bg_topright(x640..780,y20..120)': (slice(20, 120), slice(640, 780)),
           'bg_midleft(x20..150,y300..450)': (slice(300, 450), slice(20, 150)),
           'bg_below_case(x420..600,y180..260)': (slice(180, 260), slice(420, 600)),
           'case_body(x430..600,y30..140)': (slice(30, 140), slice(430, 600)),
           'earbud_body(x170..280,y100..180)': (slice(100, 180), slice(170, 280))}
for k, (ys, xs) in patches.items():
    l3 = Lf(r3)[ys, xs]; l4 = Lf(r4)[ys, xs]
    print('  %-32s r3: L=%6.1f sd=%5.2f rng=%6.1f | r4: L=%6.1f sd=%5.2f rng=%6.1f  (sd x%.2f, 层次 %d→%d 级)' % (
        k, l3.mean(), l3.std(), l3.max() - l3.min(), l4.mean(), l4.std(), l4.max() - l4.min(),
        l4.std() / max(l3.std(), 1e-6),
        int(round(l3.max() - l3.min())), int(round(l4.max() - l4.min()))))
# 全局：纯背景区（远离主体）的 stdev 前后
bgmask3 = (Lf(r3) > 195) & (Lf(r3) < 250)
print('  背景带(195<L<250) 像素占比 %.1f%% → r4 同区 L 中位 %.1f' % (
    bgmask3.mean() * 100, np.median(Lf(r4)[bgmask3])))

print()
print('#### B) pens_fix：pad 色 vs 照片区背景色（可见矩形接缝？） ####')
a = A(os.path.join(CAND, 'pens_fix.jpg')); Lc = Lf(a)
pad = np.concatenate([Lc[:, :170], Lc[:, 630:]], 1)
photo = Lc[95:705, 180:620]
# 照片区内的“背景”= 亮部（排除笔的黑）
pbg = photo[photo > 200]
print('  pad 区      : L med=%.2f  uniq=%s' % (np.median(pad), np.unique(np.round(pad, 0))[:6]))
print('  照片区背景  : L med=%.2f  sd=%.2f  uniq=%d' % (np.median(pbg), pbg.std(), len(np.unique(np.round(pbg, 0)))))
print('  --> 色差 ΔL = %.2f 级' % abs(np.median(pad) - np.median(pbg)))
# 列/行中位在照片区边界处的实际跳变
cm = np.median(Lc[100:700, :], 0)
for x in [175, 178, 180, 182, 185, 615, 618, 620, 622, 625]:
    pass
print('  边界列中位: x170..190 ->', [round(float(cm[i]), 1) for i in range(170, 191)])
print('  边界列中位: x612..632 ->', [round(float(cm[i]), 1) for i in range(612, 633)])
rm = np.median(Lc[:, 185:615], 1)
print('  边界行中位: y88..100 ->', [round(float(rm[i]), 1) for i in range(88, 101)])
print('  边界行中位: y700..712 ->', [round(float(rm[i]), 1) for i in range(700, 713)])
# 主体：笔是否被底边切断
s = (a.max(-1) - a.min(-1)) / np.maximum(a.max(-1), 1e-9)
h = np.zeros_like(Lc)
mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
m = mx == a[..., 0]; h[m] = (bc - gc)[m]
m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
h = (h * 60) % 360
green = (s > 0.12) & (h > 90) & (h < 200)
dark = Lc < 120
print('  pens_fix 绿筒像素=%d(%.2f%%)  黑笔像素=%d(%.2f%%)' % (green.sum(), green.mean() * 100, dark.sum(), dark.mean() * 100))
print('  黑笔纵向: y %d..%d ；末 6 行黑笔像素=%d  <-- 笔杆是否被底边切断' % (
    np.where(dark.any(1))[0][0], np.where(dark.any(1))[0][-1], dark[-6:].sum()))
print('  最后 8 行逐行黑像素:', [int(dark[i].sum()) for i in range(792, 800)])

print()
print('#### C) keyboard_d / keyboard_d_fix：源尺寸、出画归属、字标 ####')
for f in ['keyboard_d.jpg', 'keyboard_d_fix.jpg']:
    im = Image.open(os.path.join(CAND, f))
    print('  %-22s size=%s mode=%s bytes=%d' % (f, im.size, im.mode, os.path.getsize(os.path.join(CAND, f))))
print('  _raw/ 是否有 keyboard_d:', [x for x in os.listdir(RAW) if 'keyboard' in x])
a = A(os.path.join(CAND, 'keyboard_d_fix.jpg')); Lc = Lf(a)
print('  缘带实测（bg med=%.1f）:' % np.median(Lc[:, :160]))
for nm, band in [('top6', Lc[:6, :]), ('top20', Lc[:20, :]), ('left6', Lc[:, :6]), ('left20', Lc[:, :20]),
                 ('right6', Lc[:, -6:]), ('bottom6', Lc[-6:, :])]:
    print('    %-8s L<bg-10 frac=%5.1f%%  L<bg-25 frac=%5.1f%%  min L=%6.1f' % (
        nm, (band < np.median(Lc[:, :160]) - 10).mean() * 100,
        (band < np.median(Lc[:, :160]) - 25).mean() * 100, band.min()))
# 键盘键帽是白的：用「比背景暗 8 级」找结构，看左上角是否有连续键阵被切
sub = Lc < np.median(Lc[:, :160]) - 8
p = np.pad(sub.astype(float), 9); ii = p.cumsum(0).cumsum(1)
ys, xs = np.mgrid[0:800, 0:800]
dens = (ii[ys + 18, xs + 18] - ii[ys, xs + 18] - ii[ys + 18, xs] + ii[ys, xs]) / 324.0
mm = dens > 0.15
rws = np.where(mm.sum(1) >= 8)[0]; cls = np.where(mm.sum(0) >= 8)[0]
print('  结构掩膜 bbox x %d..%d y %d..%d  左边距=%d 上边距=%d' % (cls[0], cls[-1], rws[0], rws[-1], cls[0], rws[0]))
print('  逐行结构宽度前 20 行:', [int(mm[i].sum()) for i in range(0, 20)])
print('  逐列结构宽度前 20 列:', [int(mm[: , i].sum()) for i in range(0, 20)])
# 字标探测：白键盘上用「比局部亮」或「深色字」
dk = Lc < 120
print('  暗像素(L<120) 占比=%.2f%%  bbox=%s' % (dk.mean() * 100,
      (lambda Y, X: ('x %d..%d y %d..%d' % (X.min(), X.max(), Y.min(), Y.max())) if dk.any() else 'NONE')(*np.where(dk))))
print('  sat>0.30 像素占比=%.3f%%（色相分布）' % ((s > 0.30).mean() * 100),
      dict(zip(*np.unique(np.round(h[s > 0.30] / 30).astype(int) * 30, return_counts=True))))
