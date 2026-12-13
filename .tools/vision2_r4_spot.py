# vision-2 r4 定点复核：C 关差异空间分布 / 各张疑点
import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')


def A(p): return np.asarray(Image.open(p).convert('RGB')).astype(float)
def Lf(a): return a.mean(2)
def satf(a): return (a.max(-1) - a.min(-1)) / np.maximum(a.max(-1), 1e-9)
def huef(a):
    mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
    rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
    h = np.zeros_like(mx)
    m = mx == a[..., 0]; h[m] = (bc - gc)[m]
    m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
    h = h * 60.0; return h % 360


print('#### 1) pens_fix：绿筒是否还在（对照 r3 件与源图） ####')
for tag, p in [('r3 pens.jpg', os.path.join(CAND, 'pens.jpg')),
               ('r4 pens_fix.jpg', os.path.join(CAND, 'pens_fix.jpg'))]:
    a = A(p); s = satf(a); h = huef(a)
    g = (s > 0.12) & (h > 90) & (h < 200)
    ys, xs = np.where(g)
    print('  %-18s green px=%6d (%.2f%%)  bbox %s' % (tag, g.sum(), g.mean() * 100,
          ('x %d..%d y %d..%d' % (xs.min(), xs.max(), ys.min(), ys.max())) if g.any() else 'NONE'))
a = A(os.path.join(RAW, 'pens.jpg')); s = satf(a); h = huef(a)
g = (s > 0.12) & (h > 90) & (h < 200)
print('  RAW green rows: y=1400..2399 step100 ->', [int(g[i].sum()) for i in range(1400, 2400, 100)])
win = g[876:1510, 560:1018]
print('  RAW 裁窗(560,876,1018,1510) 内 green px=%d (%.2f%%)  <-- 筒在该窗内?' % (win.sum(), win.mean() * 100))
print('  RAW 筒本体 y 范围(green 行宽>=100): ', end='')
wr = np.where(g.sum(1) >= 100)[0]
print('%d..%d' % (wr[0], wr[-1]) if len(wr) else 'none')
dk = Lf(a) < 120
print('  RAW dark(笔) 行宽>=20 的纵向范围: %d..%d' % (
    np.where(dk.sum(1) >= 20)[0][[0, -1]][0], np.where(dk.sum(1) >= 20)[0][-1]))
print('  裁窗(560,876,1018,1510) 换算到 r3 候选坐标 = 行 %d..%d（r3 绿筒占行 481..729）' % ((876 - 400) // 2, (1510 - 400) // 2))

print()
print('#### 2) earphone_d_fix：白色本体在拉平后的可见度（与 r3 同坐标） ####')
r3 = A(os.path.join(CAND, 'earphone_d.jpg')); r4 = A(os.path.join(CAND, 'earphone_d_fix.jpg'))
regions = {'charging_case(x400..620,y20..160)': (slice(20, 160), slice(400, 620)),
           'earbud_L(x150..300,y90..200)': (slice(90, 200), slice(150, 300)),
           'bg_above_case(x400..620,y0..18)': (slice(0, 18), slice(400, 620)),
           'bg_left(x0..90,y300..500)': (slice(300, 500), slice(0, 90)),
           'wired_earbud(x300..420,y430..560)': (slice(430, 560), slice(300, 420)),
           'plug(x60..180,y660..760)': (slice(660, 760), slice(60, 180))}
for k, (ys, xs) in regions.items():
    l3 = Lf(r3)[ys, xs]; l4 = Lf(r4)[ys, xs]
    print('  %-34s r3 L=%6.1f..%6.1f (med %5.1f) | r4 L=%6.1f..%6.1f (med %5.1f)' % (
        k, l3.min(), l3.max(), np.median(l3), l4.min(), l4.max(), np.median(l4)))
bg4 = np.median(Lf(r4)[0:18, 400:620]); case4 = np.median(Lf(r4)[20:160, 400:620])
print('  --> 充电盒 vs 紧邻背景 ΔL(r4) = %.1f   （r3 同点 = %.1f）' % (
    abs(case4 - bg4), abs(np.median(Lf(r3)[20:160, 400:620]) - np.median(Lf(r3)[0:18, 400:620]))))
# 288px 卡片模拟下的本体轮廓
sm = Image.fromarray(r4.astype(np.uint8)).resize((288, 288), Image.LANCZOS)
sa = np.asarray(sm).astype(float); sL = sa.mean(2)
print('  card288: case区 med L=%.1f  紧邻背景 L=%.1f  ΔL=%.1f' % (
    np.median(sL[7:58, 144:223]), np.median(sL[0:6, 144:223]),
    abs(np.median(sL[7:58, 144:223]) - np.median(sL[0:6, 144:223]))))
# 底缘接触定点
bot = Lf(r4)[-6:, :]; print('  bottom6: frac L<bg-10 = %.1f%%  min L=%.1f  (bg med %.1f)' % (
    (bot < np.median(Lf(r4)) - 10).mean() * 100, bot.min(), np.median(Lf(r4))))
top = Lf(r4)[:6, :]; print('  top6   : frac L<bg-10 = %.1f%%  min L=%.1f' % (
    (top < np.median(Lf(r4)) - 10).mean() * 100, top.min()))

print()
print('#### 3) organizer_fix：pad 之外（照片区）的真实背景均匀度与盒子对比 ####')
a = A(os.path.join(CAND, 'organizer_fix.jpg')); Lc = Lf(a)
# 照片区在 800 尺度约 x 175..625 / y 77..724（paste 625,275 on 2850）
ph = Lc[80:720, 180:620]
rm = np.median(ph, 1); cm = np.median(ph, 0)
print('  照片区 row-median 剖面: min=%.1f max=%.1f range=%.2f' % (rm.min(), rm.max(), rm.max() - rm.min()))
print('  照片区 col-median 剖面: min=%.1f max=%.1f range=%.2f' % (cm.min(), cm.max(), cm.max() - cm.min()))
print('  照片区唯一亮度级数=%d  clip255 像素占比=%.2f%%' % (
    len(np.unique(np.round(ph, 0))), (ph >= 254.5).mean() * 100))
print('  pad 色 L=%.1f  vs 照片区背景 L=%.1f  差=%.1f' % (
    np.median(Lc[:40, :]), np.median(ph[ph > 235]), abs(np.median(Lc[:40, :]) - np.median(ph[ph > 235]))))
print('  盒面(上盒 x250..520,y120..300) med L=%.1f ; 台面(x200..250,y400..600) med L=%.1f ; ΔL=%.1f' % (
    np.median(Lc[120:300, 250:520]), np.median(Lc[400:600, 200:250]),
    abs(np.median(Lc[120:300, 250:520]) - np.median(Lc[400:600, 200:250]))))

print()
print('#### 4) keyboard_d_fix：sat_max=1.0 定位 / 剖面极差 8.0 / 触边定点 ####')
a = A(os.path.join(CAND, 'keyboard_d_fix.jpg')); Lc = Lf(a); s = satf(a); h = huef(a)
ys, xs = np.where(s > 0.6)
print('  sat>0.6 像素 %d 个 (%.3f%%)' % (len(ys), len(ys) / s.size * 100),
      'bbox x %s..%s y %s..%s' % (xs.min(), xs.max(), ys.min(), ys.max()) if len(ys) else '')
if len(ys):
    idx = np.argsort(-s[ys, xs])[:8]
    print('  top8 饱和点:', [(int(xs[i]), int(ys[i]), round(float(s[ys[i], xs[i]]), 2),
                            int(h[ys[i], xs[i]]), a[ys[i], xs[i]].astype(int).tolist()) for i in idx])
bgcols = np.concatenate([Lc[:, :160], Lc[:, 640:]], 1); rm = np.median(bgcols, 1)
print('  背景-only 剖面 range=%.2f (min %.1f max %.1f)' % (rm.max() - rm.min(), rm.min(), rm.max()))
print('  逐 100 行:', [round(float(np.median(bgcols[i * 100:(i + 1) * 100])), 1) for i in range(8)])
bgl = Lc[:, :160]; print('  左 20%% 区剖面:', [round(float(np.median(bgl[i * 100:(i + 1) * 100])), 1) for i in range(8)])
print('  触边定点: top6 L<bg-10 frac=%.1f%%  left6=%.1f%%  (bg med=%.1f)' % (
    (Lc[:6, :] < np.median(Lc[:, :160]) - 10).mean() * 100,
    (Lc[:, :6] < np.median(Lc[:, :160]) - 10).mean() * 100, np.median(Lc[:, :160])))
print('  左上角 100x100 med L=%.1f ; 右下角 med L=%.1f' % (np.median(Lc[:100, :100]), np.median(Lc[-100:, -100:])))

print()
print('#### 5) C 关差异的空间分布（是否集中在某块 = 局部涂抹特征） ####')
import subprocess  # noqa
def rep_diff(nm, src, chain):
    pass
# 复用 vision2_r4 的复现：这里只做分块统计，重新跑一遍链路
exec(open(os.path.join(BASE, 'vision2_r4.py'), encoding='utf-8').read().split('NAMES = ')[0])
for nm in ['organizer', 'pens', 'earphone_d', 'keyboard_d']:
    rep, _ = reproduce(nm)
    da = A(os.path.join(CAND, nm + '_fix.jpg')); ra = np.asarray(rep).astype(float)
    d = np.abs(da - ra).mean(2)
    t = d.reshape(20, 40, 20, 40).mean((1, 3))
    flat = [(round(float(t[i, j]), 2), i, j) for i in range(20) for j in range(20)]
    flat.sort(reverse=True)
    print('  %-12s tile40 mean diff: overall=%.3f  top5=%s  (top 占比 %.1f%%)' % (
        nm, float(d.mean()), flat[:5], sum(x[0] for x in flat[:5]) / (d.mean() * 400) * 100))
