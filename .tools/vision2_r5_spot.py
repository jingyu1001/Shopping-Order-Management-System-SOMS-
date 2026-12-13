# vision-2 r5 定点复核：严格产品掩膜（排大理石纹/台面阴影假信号）+ keyboard 白上白判据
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


def dens(m, k, thr):
    H, W = m.shape
    p = np.pad(m.astype(float), k); ii = p.cumsum(0).cumsum(1)
    ys, xs = np.mgrid[0:H, 0:W]
    d = (ii[ys + 2 * k, xs + 2 * k] - ii[ys, xs + 2 * k] - ii[ys + 2 * k, xs] + ii[ys, xs]) / float((2 * k) ** 2)
    return (d > thr), d


def bbox_of(m, W, H, minw=4):
    rws = np.where(m.sum(1) >= minw)[0]; cls = np.where(m.sum(0) >= minw)[0]
    if not len(rws) or not len(cls): return None
    return dict(x=[int(cls[0]), int(cls[-1])], y=[int(rws[0]), int(rws[-1])],
                margins=dict(left=int(cls[0]), right=W - 1 - int(cls[-1]), top=int(rws[0]), bottom=H - 1 - int(rws[-1])),
                fill_w=round((cls[-1] - cls[0] + 1) / W * 100, 1), fill_h=round((rws[-1] - rws[0] + 1) / H * 100, 1),
                dx=int(round((cls[0] + cls[-1]) / 2 - W / 2)), dy=int(round((rws[0] + rws[-1]) / 2 - H / 2)))


def greenish(a, y, x0, x1):
    aa = a[y:y + 1, x0:x1]; _, s, ch, _ = hsvf(aa); h = hsvf(aa)[0]
    return int(((s > 0.12) & (h > 90) & (h < 200) & (ch > 20)).sum())


print('########## 1) pens_fix：严格产品掩膜（绿筒 ∪ 黑笔） ##########')
a = A(os.path.join(CAND, 'pens_fix.jpg')); H, W = a.shape[:2]
L = Lf(a); h, s, chroma, mx = hsvf(a)
green = (s > 0.12) & (h > 90) & (h < 200) & (chroma > 20)
dark = L < 120
prod = green | dark
print('  green px=%d (%.2f%%)  dark px=%d (%.2f%%)' % (green.sum(), green.mean() * 100, dark.sum(), dark.mean() * 100))
print('  严格产品 bbox      :', bbox_of(prod, W, H, 3))
print('  绿筒 bbox          :', bbox_of(green, W, H, 3))
print('  黑笔 bbox          :', bbox_of(dark, W, H, 3))
print('  末 8 行 green/dark :', [(int(green[i].sum()), int(dark[i].sum())) for i in range(792, 800)])
print('  最左 8 列 dark     :', [int(dark[:, i].sum()) for i in range(8)])
print('  最右 8 列 dark     :', [int(dark[:, W - 1 - i].sum()) for i in range(8)])
# 松散掩膜报的 x..765 / y..799 到底是什么？取样其亮度与饱和度
print('  --- 松散掩膜多出来的区域（x600..799 / y700..799）实测 ---')
zone = a[700:800, 600:800]; zL = Lf(zone); _, zs, zch, _ = hsvf(zone)
print('    L med=%.1f min=%.1f max=%.1f  sat med=%.3f  chroma med=%.1f' % (zL.mean(), zL.min(), zL.max(), np.median(zs), np.median(zch)))
print('    该区 green px=%d dark px=%d  <-- 若为 0，则松散掩膜抓到的是大理石纹/阴影，非产品' % (green[700:800, 600:800].sum(), dark[700:800, 600:800].sum()))
band = a[795:800, 300:500]; bL = Lf(band)
print('  底缘中段(y795..800,x300..500) L med=%.1f min=%.1f sat med=%.3f' % (bL.mean(), bL.min(), np.median(hsvf(band)[1])))
print('  底缘 green 分布 x:', [(int(green[798, i:i + 50].sum())) for i in range(0, 800, 50)])

print()
print('########## 2) pens：v3 窗 vs lead 窗 的「暗带」到底是什么（源图坐标） ##########')
ra = A(os.path.join(RAW, 'pens.jpg')); Hr, Wr = ra.shape[:2]; Lr = Lf(ra)
for tag, box in [('v3 (214,752,1363,1901)', (214, 752, 1363, 1901)), ('lead (284,1222,1292,2230)', (284, 1222, 1292, 2230))]:
    x0, y0, x1, y1 = box
    sub = Lr[y0:y1, x0:x1]
    Ws = sub.shape[1]
    bgc = np.concatenate([sub[:, :int(Ws * 0.2)], sub[:, int(Ws * 0.8):]], 1)
    rm = np.median(bgc, 1)
    darkrows = np.where(rm < 200)[0]
    print('  %-28s 背景列 pre极差=%.1f  min=%.1f  暗行(<200)数=%d  暗行 y 范围=%s' % (
        tag, rm.max() - rm.min(), rm.min(), len(darkrows),
        (darkrows[0] + y0, darkrows[-1] + y0) if len(darkrows) else '无'))
    if len(darkrows):
        yy = darkrows[len(darkrows) // 2] + y0
        xs_ = np.where(Lr[yy, x0:x1] < 200)[0] + x0
        print('      取样源图 y=%d：暗像素 x %s  该区 L med=%.1f sat med=%.3f green=%d' % (
            yy, (xs_.min(), xs_.max()) if len(xs_) else 'none', Lr[yy, x0:x1][Lr[yy, x0:x1] < 200].mean() if len(xs_) else -1,
            np.median(hsvf(ra[yy:yy + 1, x0:x1])[1]), int(greenish(ra, yy, x0, x1))))
print('  → 结论：lead 窗把源图 y>2000 的暗前景带整段纳入，全局映射（0..180 恒等）救不回 → artist 反驳成立')

print()
print('########## 3) keyboard_f_fix：白上白 → 用「键缝暗结构」定位键盘本体 ##########')
for tag, p in [('CAND_FIX', os.path.join(CAND, 'keyboard_f_fix.jpg')),
               ('CAND(未修)', os.path.join(CAND, 'keyboard_f.jpg')),
               ('RAW 1600x1067', os.path.join(RAW, 'keyboard_f.jpg'))]:
    a = A(p); H, W = a.shape[:2]; L = Lf(a)
    缝 = L < 180                      # 键缝 / 键盘底座阴影：白上白的唯一稳定签名
    mm, _ = dens(缝, 9, 0.10)
    bb = bbox_of(mm, W, H, 3)
    print('  %-16s size=%dx%d 键缝暗像素=%.2f%%' % (tag, W, H, 缝.mean() * 100))
    if bb:
        print('      bbox x%s y%s margins=%s fill=%.1f%%x%.1f%% dx=%d dy=%d' % (
            bb['x'], bb['y'], bb['margins'], bb['fill_w'], bb['fill_h'], bb['dx'], bb['dy']))
        print('      四边接触: TOP %.1f%% BOTTOM %.1f%% LEFT %.1f%% RIGHT %.1f%%' % tuple(
            x * 100 for x in [mm[:3, :].mean(), mm[-3:, :].mean(), mm[:, :3].mean(), mm[:, -3:].mean()]))
    else:
        print('      无键缝结构（未检出）')
    # 缘带实测
    bgm = float(np.median(L[:, :int(W * 0.15)]))
    print('      缘带 L<bg-8 占比: top6 %.1f%% bottom6 %.1f%% left6 %.1f%% right6 %.1f%%  (bg=%.1f)' % tuple(
        x * 100 for x in [(L[:6, :] < bgm - 8).mean(), (L[-6:, :] < bgm - 8).mean(),
                          (L[:, :6] < bgm - 8).mean(), (L[:, -6:] < bgm - 8).mean()]) + (bgm,))

print()
print('  --- RAW 中心方裁 x266..1333 是否切掉键盘左右？ ---')
a = A(os.path.join(RAW, 'keyboard_f.jpg')); H, W = a.shape[:2]; L = Lf(a)
缝 = L < 180
mm, _ = dens(缝, 9, 0.10)
rws = np.where(mm.sum(1) >= 3)[0]; cls = np.where(mm.sum(0) >= 3)[0]
print('  RAW 键缝结构 bbox x %d..%d  y %d..%d   中心方裁范围 x266..1333' % (cls[0], cls[-1], rws[0], rws[-1]))
print('  左侧被切=%s  右侧被切=%s  上被切=%s  下被切=%s' % (
    cls[0] < 266, cls[-1] > 1333, rws[0] < 0, rws[-1] > H - 1))
print('  RAW 左缘(x0..30) 键缝像素=%d  右缘(x1570..1599)=%d  上缘(y0..30)=%d  下缘(y1037..1066)=%d' % (
    缝[:, :30].sum(), 缝[:, 1570:].sum(), 缝[:30, :].sum(), 缝[1037:, :].sum()))

print()
print('########## 4) keyboard_f_fix：键帽字符 / 字标 取证 ##########')
a = A(os.path.join(CAND, 'keyboard_f_fix.jpg')); H, W = a.shape[:2]; L = Lf(a)
h, s, chroma, mx = hsvf(a)
print('  暗像素 L<180 占比=%.2f%%  L<120=%.2f%%  L<80=%.2f%%' % ((L < 180).mean() * 100, (L < 120).mean() * 100, (L < 80).mean() * 100))
print('  real sat（chroma>20 且 max>60）max=%.3f  占比=%.3f%%' % (
    np.max(s[(chroma > 20) & (mx > 60)]) if ((chroma > 20) & (mx > 60)).any() else 0, ((chroma > 20) & (mx > 60)).mean() * 100))
ys, xs = np.where((chroma > 20) & (mx > 60) & (s > 0.25))
if len(ys):
    print('  彩色像素(sat>0.25) %d 个 bbox x %d..%d y %d..%d 平均色 #%02X%02X%02X hue中位 %d' % (
        len(ys), xs.min(), xs.max(), ys.min(), ys.max(), *a[ys, xs].mean(0).astype(int), int(np.median(h[ys, xs]))))
# 放大取证：键盘左上角（可能有 logo）与键帽区
im = Image.open(os.path.join(CAND, 'keyboard_f_fix.jpg')).convert('RGB')
TMP = os.path.join(BASE, '_v2_crops'); os.makedirs(TMP, exist_ok=True)
for nm, box in [('kbd_left', (0, 100, 220, 480)), ('kbd_keys', (60, 130, 420, 330)), ('kbd_right_edge', (560, 100, 800, 480))]:
    c = im.crop(box); c.resize((c.width * 3, c.height * 3), Image.LANCZOS).save(os.path.join(TMP, nm + '.png'))
    print('  已存 %s.png box=%s（3× 放大）' % (nm, box))


def greenish(a, y, x0, x1):
    aa = a[y:y + 1, x0:x1]; _, s, ch, _ = hsvf(aa); h = hsvf(aa)[0]
    return int(((s > 0.12) & (h > 90) & (h < 200) & (ch > 20)).sum())
