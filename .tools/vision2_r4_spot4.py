# vision-2 r4 收尾：organizer 字标放大取证 / pens 正确裁窗推导与验证
import os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')
TMP = os.path.join(BASE, '_v2_crops'); os.makedirs(TMP, exist_ok=True)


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


print('#### organizer_fix：下盒前沿 4× 放大取证（是否可读字标） ####')
im = Image.open(os.path.join(CAND, 'organizer_fix.jpg')).convert('RGB')
for nm, box in [('org_loweredge', (180, 600, 580, 700)), ('org_upperedge', (180, 60, 580, 160))]:
    c = im.crop(box)
    c.resize((c.width * 3, c.height * 3), Image.LANCZOS).save(os.path.join(TMP, nm + '.png'))
    a = np.asarray(c).astype(float); Lz = Lf(a)
    print('  %-14s box=%s  L %.1f..%.1f  暗(L<med-12)像素 %.2f%%  已存 %s.png' % (
        nm, box, Lz.min(), Lz.max(), (Lz < np.median(Lz) - 12).mean() * 100, nm))

print()
print('#### pens：笔杆 x 范围 + 正确裁窗推导与自检 ####')
a = A(os.path.join(RAW, 'pens.jpg')); H, W = a.shape[:2]
Lc = Lf(a); h, s, chroma, mx = hsvf(a)
green = (s > 0.12) & (h > 90) & (h < 200) & (chroma > 20)
dark = Lc < 120
penzone = dark & (np.arange(H)[:, None] < 1560)      # 筒口以上＝笔杆区
cupzone = green | (dark & (np.arange(H)[:, None] >= 1530))
xs_pen = np.where(penzone.any(0))[0]; ys_pen = np.where(penzone.any(1))[0]
ys_all = np.where((green | dark).any(1))[0]
print('  笔杆区(筒口以上) x %d..%d  y %d..%d' % (xs_pen.min(), xs_pen.max(), ys_pen.min(), ys_pen.max()))
print('  绿筒 x %d..%d  y %d..%d(筒身)  倒影至 %d' % (
    np.where(green.any(0))[0].min(), np.where(green.any(0))[0].max(),
    np.where(green.any(1))[0].min(), 1855, np.where(green.any(1))[0].max()))
# 候选窗：主体 x 并集 + 余量
x_lo = min(xs_pen.min(), np.where(green.any(0))[0].min()); x_hi = max(xs_pen.max(), np.where(green.any(0))[0].max())
y_lo = ys_pen.min(); y_hi = 2100     # 含倒影，避开 raw 底部台面暗带
print('  主体并集 x %d..%d  y %d..%d' % (x_lo, x_hi, y_lo, y_hi))
for pad_pct, side in [('25%', int(max(x_hi - x_lo, y_hi - y_lo) * 1.25)),
                      ('35%', int(max(x_hi - x_lo, y_hi - y_lo) * 1.35))]:
    cx = (x_lo + x_hi) // 2; cy = (y_lo + y_hi) // 2
    x0 = max(0, min(W - side, cx - side // 2)); y0 = max(0, min(H - side, cy - side // 2))
    ok = (x0 >= 0 and x0 + side <= W and y0 >= 0 and y0 + side <= H)
    inside_g = green[y0:y0 + side, x0:x0 + side].sum()
    inside_d = dark[y0:y0 + side, x0:x0 + side].sum()
    subj_h = (min(y_hi, y0 + side) - max(y_lo, y0))
    print('  窗(%d,%d,%d,%d) side=%d 边距%s 越界=%s  内含绿像素=%d 黑像素=%d  主体占高=%.1f%%' % (
        x0, y0, x0 + side, y0 + side, side, pad_pct, not ok, inside_g, inside_d, subj_h / side * 100))

print()
print('#### pens_fix 交付件：确认笔杆在照片区底缘被切断（非触边） ####')
f = A(os.path.join(CAND, 'pens_fix.jpg')); Lz = Lf(f)
dk = Lz < 120
print('  黑笔 y %d..%d ；照片区底缘 ≈707 → 切断于照片边界' % (np.where(dk.any(1))[0].min(), np.where(dk.any(1))[0].max()))
print('  照片区外(y>710) 黑像素=%d  <-- 应为 0（筒完全丢失）' % dk[712:, :].sum())
print('  交付件绿像素占比=%.2f%%（r3 件=2.90%%）→ 容器丢失' % ((( (f.max(-1)-f.min(-1))/np.maximum(f.max(-1),1e-9) > 0.12 ) & (hsvf(f)[0]>90) & (hsvf(f)[0]<200)).mean()*100))
