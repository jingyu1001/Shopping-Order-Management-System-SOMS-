# vision-2 r4: seven-gate batch on artist's 4 delivered fixes
# 关键手段：逐像素复现 artist_fix.py 的变换链（同源同参数），与交付件比对 → C 关「只拉电平/无局部蒙版/不发明内容」的决定性判据
import os, json, hashlib
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw')
CAND = os.path.join(BASE, '_cand')
OUT = {}


def A(p):
    return np.asarray(Image.open(p).convert('RGB')).astype(float)


def hsv(a):
    mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
    rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
    h = np.zeros_like(mx)
    m = mx == a[..., 0]; h[m] = (bc - gc)[m]
    m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
    h = h * 60.0; h[h < 0] += 360.0
    return h, np.where(mx > 0, (mx - mn) / np.maximum(mx, 1e-9), 0.0), mx / 255.0


def hexs(c):
    return '#%02X%02X%02X' % (int(round(c[0])), int(round(c[1])), int(round(c[2])))


# ---------- artist_fix.py 的等价实现（逐字照抄语义） ----------
def ring_stats_pil(im):
    g = im.convert('L'); w, h = g.size; px = g.load()
    vals = [px[x, 0] for x in range(w)] + [px[x, h - 1] for x in range(w)] + \
           [px[0, y] for y in range(h)] + [px[w - 1, y] for y in range(h)]
    vals.sort(); med = vals[len(vals) // 2]
    hsvim = im.convert('HSV'); sp = hsvim.load()
    sats = [sp[x, 0][1] for x in range(0, w, 4)] + [sp[x, h - 1][1] for x in range(0, w, 4)] + \
           [sp[0, y][1] for y in range(0, h, 4)] + [sp[w - 1, y][1] for y in range(0, h, 4)]
    sats.sort()
    return med, round(sats[len(sats) // 2] / 255.0, 3)


def lift(im, target):
    med, _ = ring_stats_pil(im)
    f = target / max(med, 1.0)
    return im.point(lambda v: min(255, int(v * f))), f, med


def curve(im, pts):
    lut = []
    for v in range(256):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if x0 <= v <= x1:
                lut.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0)))); break
        else:
            lut.append(v)
    return im.point(lut * 3 if im.mode == 'RGB' else lut)


def border_color(im):
    w, h = im.size
    left = im.crop((0, 0, 8, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
    right = im.crop((w - 8, 0, w, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
    return tuple((a + b) // 2 for a, b in zip(left, right))


def reproduce(name):
    """按 artist_fix.py 的参数从源头复现交付件"""
    if name == 'organizer':
        im = Image.open(os.path.join(RAW, 'organizer.jpg')).convert('RGB')
        im, f, med = lift(im, 246.0)
        crop = im.crop((0, 0, 1600, 2300)); S = 2850
        cv = Image.new('RGB', (S, S), border_color(crop))
        cv.paste(crop, ((S - 1600) // 2, (S - 2300) // 2))
        info = dict(f=round(f, 5), raw_ring_med=med, crop=(0, 0, 1600, 2300), canvas=S,
                    paste=((S - 1600) // 2, (S - 2300) // 2), bcolor=border_color(crop))
        return cv.resize((800, 800), Image.LANCZOS), info
    if name == 'pens':
        im = Image.open(os.path.join(RAW, 'pens.jpg')).convert('RGB')
        crop = im.crop((560, 876, 1018, 1510))
        crop, f, med = lift(crop, 242.0)
        S = int(max(crop.size) * 1.3)
        cv = Image.new('RGB', (S, S), border_color(crop))
        cv.paste(crop, ((S - crop.width) // 2, (S - crop.height) // 2))
        info = dict(f=round(f, 5), raw_ring_med=med, crop=(560, 876, 1018, 1510), canvas=S,
                    paste=((S - crop.width) // 2, (S - crop.height) // 2), bcolor=border_color(crop))
        return cv.resize((800, 800), Image.LANCZOS), info
    if name == 'earphone_d':
        im = Image.open(os.path.join(RAW, 'earphone_d.jpg')).convert('RGB')
        im = curve(im, [(0, 0), (180, 180), (200, 240), (232, 246), (255, 255)])
        w, h = im.size; side = min(w, h)
        sq = im.crop(((w - side) // 2, (h - side) // 2, (w - side) // 2 + side, (h - side) // 2 + side))
        info = dict(lut='(0,0)(180,180)(200,240)(232,246)(255,255)', crop='center %d' % side)
        return sq.resize((800, 800), Image.LANCZOS), info
    if name == 'keyboard_d':
        im = Image.open(os.path.join(CAND, 'keyboard_d.jpg')).convert('RGB')
        im, f, med = lift(im, 244.0)
        info = dict(f=round(f, 5), src_ring_med=med, src='cand/keyboard_d.jpg')
        return im.resize((800, 800), Image.LANCZOS), info
    raise ValueError(name)


# ---------- 量测原语 ----------
def density_mask(m, k=9, thr=0.20):
    H, W = m.shape
    p = np.pad(m.astype(float), k); ii = p.cumsum(0).cumsum(1)
    ys, xs = np.mgrid[0:H, 0:W]
    d = (ii[ys + 2 * k, xs + 2 * k] - ii[ys, xs + 2 * k] - ii[ys + 2 * k, xs] + ii[ys, xs]) / float((2 * k) ** 2)
    return d > thr, d


def gate_block(a, tag):
    H, W = a.shape[:2]; L = a.mean(2)
    h, s, v = hsv(a)
    o = {'size': [W, H]}
    # A ring
    rw = 8
    ring = np.concatenate([a[:rw].reshape(-1, 3), a[-rw:].reshape(-1, 3),
                           a[:, :rw][:, rw:-rw].reshape(-1, 3), a[:, -rw:][:, rw:-rw].reshape(-1, 3)]).astype(float)
    Lr = ring.mean(1); hr, sr, _ = hsv(ring)
    o['ring'] = dict(L_med=round(float(np.median(Lr)), 1), L_p10=round(float(np.percentile(Lr, 10)), 1),
                     L_p90=round(float(np.percentile(Lr, 90)), 1), sat_med=round(float(np.median(sr)), 3),
                     sat_p90=round(float(np.percentile(sr, 90)), 3), sat_max=round(float(sr.max()), 3),
                     pct_L_lt235=round(float((Lr < 235).mean() * 100), 1), bg_hex=hexs(np.median(ring, 0)))
    # 8 blocks
    n = 40; ins = 6
    pos = {'TL': (ins, ins), 'TR': (W - ins - n, ins), 'BL': (ins, H - ins - n), 'BR': (W - ins - n, H - ins - n),
           'TopMid': (W // 2 - n // 2, ins), 'BotMid': (W // 2 - n // 2, H - ins - n),
           'LeftMid': (ins, H // 2 - n // 2), 'RightMid': (W - ins - n, H // 2 - n // 2)}
    bl = {}
    for k, (x, y) in pos.items():
        b = a[y:y + n, x:x + n].reshape(-1, 3); c = b.mean(0); hh, ss, _ = hsv(np.array([c]))
        bl[k] = dict(hex=hexs(c), L=round(float(b.mean(1).mean()), 1), sat=round(float(ss[0]), 3),
                     hue=int(round(float(hh[0]))), stdev=round(float(b.mean(1).std()), 1))
    o['blocks'] = bl
    # B 背景-only 剖面（左右外 20% 列）+ 普查
    bgcols = np.concatenate([L[:, :int(W * 0.2)], L[:, int(W * 0.8):]], 1)
    rm = np.median(bgcols, 1)
    o['bgprofile'] = dict(min=round(float(rm.min()), 1), max=round(float(rm.max()), 1),
                           range=round(float(rm.max() - rm.min()), 2),
                           full_row_range=round(float(np.median(L, 1).max() - np.median(L, 1).min()), 2))
    bs = 6; ny, nx = H // bs, W // bs
    blk = a[:ny * bs, :nx * bs].reshape(ny, bs, nx, bs, 3).transpose(0, 2, 1, 3, 4).reshape(ny, nx, bs * bs, 3)
    isflat = ((blk.max(2).astype(int) - blk.min(2).astype(int)).max(2) <= 6)
    col = blk.mean(2); hh, ss, _ = hsv(col.reshape(-1, 3)); ss = ss.reshape(ny, nx)
    # 只数背景区的彩块：排除主体密度区
    subj_d, _ = density_mask(np.ones((H, W), bool))  # placeholder
    o['flatcensus'] = dict(flat_pct=round(float(isflat.mean() * 100), 1),
                           chromatic_blocks=int((isflat & (ss > 0.10)).sum()),
                           chromatic_pct=round(float((isflat & (ss > 0.10)).mean() * 100), 2))
    # 主体掩膜
    bgmed = np.median(ring, 0); dist = np.sqrt(((a - bgmed) ** 2).sum(2))
    Lmed = float(np.median(Lr))
    raw_mask = (L < Lmed - 12) | (s > 0.15) | (dist > 30)
    main, dens = density_mask(raw_mask)
    o['contact'] = {k: round(float(x * 100), 1) for k, x in
                    [('TOP', main[:3, :].mean()), ('BOTTOM', main[-3:, :].mean()),
                     ('LEFT', main[:, :3].mean()), ('RIGHT', main[:, -3:].mean())]}
    rws = np.where(main.sum(1) >= max(4, int(W * 0.01)))[0]; cls = np.where(main.sum(0) >= max(4, int(H * 0.01)))[0]
    if len(rws) and len(cls):
        y0, y1 = int(rws[0]), int(rws[-1]); x0, x1 = int(cls[0]), int(cls[-1])
        o['bbox'] = dict(x=[x0, x1], y=[y0, y1], w=x1 - x0 + 1, h=y1 - y0 + 1,
                         margins=dict(left=x0, right=W - 1 - x1, top=y0, bottom=H - 1 - y1),
                         fill_w=round((x1 - x0 + 1) / W * 100, 1), fill_h=round((y1 - y0 + 1) / H * 100, 1),
                         dx=int(round((x0 + x1) / 2 - W / 2)), dy=int(round((y0 + y1) / 2 - H / 2)),
                         area_pct=round(float(main.mean() * 100), 2))
        # H 可读性：主体 vs 背景 ΔL（含 288px 卡片模拟）
        sm = main.copy()
        Ls = float(np.median(L[sm])); Lb = float(np.median(L[~sm]))
        o['contrast'] = dict(subject_L=round(Ls, 1), bg_L=round(Lb, 1), dL=round(abs(Ls - Lb), 1))
        small = Image.fromarray(a.astype(np.uint8)).resize((288, 288), Image.LANCZOS)
        sa = np.asarray(small).astype(float); sL = sa.mean(2)
        sm2 = np.asarray(Image.fromarray(main.astype(np.uint8)).resize((288, 288), Image.NEAREST)).astype(bool)
        o['contrast']['card288'] = dict(subject_L=round(float(np.median(sL[sm2])), 1),
                                        bg_L=round(float(np.median(sL[~sm2])), 1),
                                        dL=round(abs(float(np.median(sL[sm2])) - float(np.median(sL[~sm2]))), 1))
        # 主体边界梯度（轮廓清晰度）
        gy, gx = np.gradient(L)
        edge = np.abs(gy) + np.abs(gx)
        band = np.zeros_like(main)
        dil, _ = density_mask(main, 3, 0.01)
        ero, _ = density_mask(~main, 3, 0.01)
        bandm = dil & ero
        o['contrast']['boundary_grad'] = round(float(edge[bandm].mean()), 2) if bandm.any() else None
    # F 字标
    dark = L < 100; bright = L > 140
    if dark.mean() > 0.02:
        dd, _ = density_mask(dark, 8, 0.01)
        glyph = bright & (dd > 0.25)
        o['glyph'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=int(glyph.sum()))
    else:
        o['glyph'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=0)
    # D 接缝：pad 边界处的列/行中位跳变
    jumps = {}
    cm = np.median(L, 0); rmf = np.median(L, 1)
    jumps['max_col_jump'] = round(float(np.abs(np.diff(cm)).max()), 2)
    jumps['max_row_jump'] = round(float(np.abs(np.diff(rmf)).max()), 2)
    # 背景带内的跳变（排除主体列）
    if 'bbox' in o:
        x0, x1 = o['bbox']['x']; y0, y1 = o['bbox']['y']
        bgband = np.median(L[:max(1, y0 - 2), :], 0) if y0 > 4 else None
        if bgband is not None:
            jumps['topband_coljump'] = round(float(np.abs(np.diff(bgband)).max()), 2)
        lband = np.median(L[:, :max(1, x0 - 2)], 1) if x0 > 4 else None
        if lband is not None:
            jumps['leftband_rowjump'] = round(float(np.abs(np.diff(lband)).max()), 2)
    o['seam'] = jumps
    # 背景 posterization：纯背景列的唯一亮度级数 & 最长平台
    ubg = np.unique(np.round(bgcols, 0))
    o['bg_levels'] = dict(uniq=int(len(ubg)), min=float(ubg.min()), max=float(ubg.max()))
    return o


NAMES = ['organizer', 'pens', 'earphone_d', 'keyboard_d']
for nm in NAMES:
    deliv = os.path.join(CAND, nm + '_fix.jpg')
    rep, info = reproduce(nm)
    da = A(deliv); ra = np.asarray(rep).astype(float)
    dif = np.abs(da - ra).mean(2)
    OUT[nm + '_fix.jpg'] = dict(
        delivered=gate_block(da, nm),
        reproduce_params=info,
        cgate_diff=dict(mean=round(float(dif.mean()), 3), p50=round(float(np.percentile(dif, 50)), 2),
                        p99=round(float(np.percentile(dif, 99)), 2), max=round(float(dif.max()), 2),
                        pct_gt3=round(float((dif > 3).mean() * 100), 3),
                        pct_gt8=round(float((dif > 8).mean() * 100), 4)),
        sha256_delivered=hashlib.sha256(open(deliv, 'rb').read()).hexdigest()[:8])

with open(os.path.join(BASE, '_v2_r4.json'), 'w', encoding='utf-8') as f:
    json.dump(OUT, f, ensure_ascii=False, indent=1, default=lambda o: None if o != o else (int(o) if hasattr(o, 'item') else o))
print('OK')
for nm in NAMES:
    v = OUT[nm + '_fix.jpg']; g = v['delivered']
    print('==', nm, 'sha', v['sha256_delivered'], 'params', v['reproduce_params'])
    print('   ring', g['ring'], '\n   bgprofile', g['bgprofile'], '\n   seam', g['seam'], '\n   contact', g['contact'])
    print('   bbox', g.get('bbox'), '\n   contrast', g.get('contrast'), '\n   glyph', g['glyph'], 'bg_levels', g['bg_levels'])
    print('   CGATE diff', v['cgate_diff'])
