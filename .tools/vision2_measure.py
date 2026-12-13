# vision-2 批量量测（只读，不修改任何候选文件）
# 口径继承 vision-1：四角/边缘块采样 + 6x6 全平坦块普查（排 ClearType 次像素彩边）
#                  + 边缘接触% + subject bbox/margins/fill + 高饱和撞色 + 亮字标（dark-bed glyph）探测
import json, os, sys
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))


def hsv(rgb):
    mx = rgb.max(1); mn = rgb.min(1)
    s = np.where(mx > 0, (mx - mn) / np.maximum(mx, 1e-9), 0.0)
    d = np.maximum(mx - mn, 1e-9)
    rc = (mx - rgb[:, 0]) / d
    gc = (mx - rgb[:, 1]) / d
    bc = (mx - rgb[:, 2]) / d
    h = np.zeros(len(rgb))
    m = mx == rgb[:, 0]; h[m] = (bc - gc)[m]
    m = mx == rgb[:, 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == rgb[:, 2]; h[m] = (4.0 + gc - rc)[m]
    h = h * 60.0; h[h < 0] += 360.0
    return h, s, mx / 255.0


def fam(h):
    out = []
    for x in h:
        if x < 15 or x >= 345: out.append('red')
        elif x < 45: out.append('orange')
        elif x < 70: out.append('yellow')
        elif x < 170: out.append('green')
        elif x < 200: out.append('cyan')
        elif x < 260: out.append('blue')
        elif x < 330: out.append('purple')
        else: out.append('pink')
    return out


def hexs(c):
    return '#%02X%02X%02X' % (int(round(c[0])), int(round(c[1])), int(round(c[2])))


def block(a, x, y, n=40):
    b = a[y:y + n, x:x + n].reshape(-1, 3).astype(float)
    L = b.mean(1)
    c = b.mean(0)
    h, s, v = hsv(np.array([c]))
    return dict(hex=hexs(c), L=round(float(L.mean()), 1), sat=round(float(s[0]), 3),
                hue=int(round(float(h[0]))), stdev=round(float(L.std()), 1),
                spread=round(float(L.max() - L.min()), 1), flat=bool((b.max() - b.min()) <= 6))


def analyse(path, tag):
    im = Image.open(path); W, H = im.size; mode = im.mode
    a = np.asarray(im.convert('RGB'))
    out = dict(file=tag, path=os.path.relpath(path, BASE), size=[W, H], mode=mode,
               bytes=os.path.getsize(path))

    # --- 1) 角/边块采样（inset 6，40x40）
    ins = 6; n = min(40, W // 8, H // 8)
    pos = {'TL': (ins, ins), 'TR': (W - ins - n, ins), 'BL': (ins, H - ins - n),
           'BR': (W - ins - n, H - ins - n), 'TopMid': (W // 2 - n // 2, ins),
           'BotMid': (W // 2 - n // 2, H - ins - n), 'LeftMid': (ins, H // 2 - n // 2),
           'RightMid': (W - ins - n, H // 2 - n // 2)}
    out['blocks'] = {k: block(a, *p, n=n) for k, p in pos.items()}

    # --- 2) border ring 统计
    rw = max(6, min(W, H) // 100)
    ring = np.concatenate([a[:rw].reshape(-1, 3), a[-rw:].reshape(-1, 3),
                           a[:, :rw][:, rw:-rw].reshape(-1, 3), a[:, -rw:][:, rw:-rw].reshape(-1, 3)]).astype(float)
    Lr = ring.mean(1); hr, sr, vr = hsv(ring)
    out['ring'] = dict(width=rw, L_med=round(float(np.median(Lr)), 1), L_p10=round(float(np.percentile(Lr, 10)), 1),
                       L_p90=round(float(np.percentile(Lr, 90)), 1), sat_med=round(float(np.median(sr)), 3),
                       sat_p90=round(float(np.percentile(sr, 90)), 3), sat_max=round(float(sr.max()), 3),
                       pct_L_lt235=round(float((Lr < 235).mean() * 100), 1),
                       pct_L_lt245=round(float((Lr < 245).mean() * 100), 1),
                       bg_hex=hexs(np.median(ring, 0)))

    # --- 3) 6x6 全平坦块普查（块内色差>6 丢弃 → 排 ClearType / AA 彩边假信号）
    bs = 6
    ny, nx = H // bs, W // bs
    blk = a[:ny * bs, :nx * bs].reshape(ny, bs, nx, bs, 3).transpose(0, 2, 1, 3, 4).reshape(ny, nx, bs * bs, 3)
    lo = blk.min(2); hi = blk.max(2)
    isflat = ((hi.astype(int) - lo.astype(int)).max(2) <= 6)
    col = blk.mean(2)
    cl = col.mean(2)
    hh, ss, vv = hsv(col.reshape(-1, 3)); hh = hh.reshape(ny, nx); ss = ss.reshape(ny, nx)
    flat_n = int(isflat.sum())
    chrom = isflat & (ss > 0.10)
    fams = {}
    if flat_n:
        for f in fam(hh[chrom].tolist()):
            fams[f] = fams.get(f, 0) + 1
    out['flatcensus'] = dict(block=bs, blocks_total=ny * nx, blocks_flat=flat_n,
                             flat_pct=round(flat_n / (ny * nx) * 100, 1),
                             chromatic_flat_blocks=int(chrom.sum()),
                             chromatic_pct_of_flat=round(float(chrom.sum() / max(flat_n, 1) * 100), 2),
                             hue_families=fams,
                             top_chromatic=[hexs(c) for c in col[chrom][::max(1, int(chrom.sum() // 6) or 1)][:6]] if chrom.any() else [])

    # --- 4) 主体掩膜 / 边缘接触 / bbox
    bgmed = np.median(ring, 0)
    af = a.astype(float); L = af.mean(2)
    hh2, ss2, _ = hsv(af.reshape(-1, 3)); ss2 = ss2.reshape(H, W)
    dist = np.sqrt(((af - bgmed) ** 2).sum(2))
    Lmed = float(np.median(Lr))
    subj = (L < Lmed - 12) | (ss2 > 0.15) | (dist > 30)

    def boxsum(m, k):
        """k x k 窗口求和，四周补 k 圈保证 ii[y+k, x+k] 不越界"""
        p = np.pad(m.astype(np.float64), k)
        ii = p.cumsum(0).cumsum(1)
        ys, xs = np.mgrid[0:H, 0:W]
        return ii[ys + k, xs + k] - ii[ys, xs + k] - ii[ys + k, xs] + ii[ys, xs]

    KD = 9
    dens = boxsum(subj, KD) / float(KD * KD)
    main = dens > 0.20          # 平滑掉噪点/纹理碎块，只留主体连通区
    e = 3
    out['contact'] = {
        'TOP': round(float(main[:e, :].mean() * 100), 1),
        'BOTTOM': round(float(main[-e:, :].mean() * 100), 1),
        'LEFT': round(float(main[:, :e].mean() * 100), 1),
        'RIGHT': round(float(main[:, -e:].mean() * 100), 1)}
    out['contact_raw'] = {
        'TOP': round(float(subj[:e, :].mean() * 100), 1),
        'BOTTOM': round(float(subj[-e:, :].mean() * 100), 1),
        'LEFT': round(float(subj[:, :e].mean() * 100), 1),
        'RIGHT': round(float(subj[:, -e:].mean() * 100), 1)}
    rowc = main.sum(1); colc = main.sum(0)
    thr_r = max(4, int(W * 0.01)); thr_c = max(4, int(H * 0.01))
    rows = np.where(rowc >= thr_r)[0]; cols = np.where(colc >= thr_c)[0]
    if len(rows) and len(cols):
        y0, y1 = int(rows[0]), int(rows[-1]); x0, x1 = int(cols[0]), int(cols[-1])
        out['subject_bbox'] = dict(x=[x0, x1], y=[y0, y1], w=x1 - x0 + 1, h=y1 - y0 + 1,
                                   margins=dict(left=x0, right=W - 1 - x1, top=y0, bottom=H - 1 - y1),
                                   fill_w=round((x1 - x0 + 1) / W * 100, 1), fill_h=round((y1 - y0 + 1) / H * 100, 1),
                                   dx=int(round((x0 + x1) / 2 - W / 2)), dy=int(round((y0 + y1) / 2 - H / 2)),
                                   subject_px_pct=round(float(main.mean() * 100), 1),
                                   row_profile=[int(x) for x in rowc[::max(1, H // 20)]])
    else:
        out['subject_bbox'] = None

    # --- 5) 高饱和撞色（全站唯一强调色 #3D6B99 = hue210 sat0.60）
    hs = ss2 > 0.30
    if hs.any():
        pix = af.reshape(-1, 3)[hs.reshape(-1)]
        hsh, ssh, _ = hsv(pix)
        out['highsat'] = dict(pct=round(float(hs.mean() * 100), 2), mean_hex=hexs(pix.mean(0)),
                              sat_med=round(float(np.median(ssh)), 3), hue_med=int(round(float(np.median(hsh)))),
                              hue_lo=int(hsh.min()), hue_hi=int(hsh.max()),
                              families=dict(zip(*np.unique(fam(hsh.tolist()), return_counts=True))))
    else:
        out['highsat'] = dict(pct=0.0)

    # --- 6) 亮字标探测（深色主体床上的亮色字形像素，vision-1 acer 判据）
    dark = (L < 100); bright = (L > 140)
    if dark.mean() > 0.02 and bright.any():
        k = 15
        dens = boxsum(dark, k) / float(k * k)
        glyph = bright & (dens > 0.25)
        gys, gx = np.where(glyph)
        out['glyph_on_dark'] = dict(dark_pct=round(float(dark.mean() * 100), 1),
                                    bright_px=int(glyph.sum()),
                                    bbox=([int(gx.min()), int(gx.max())], [int(gys.min()), int(gys.max())]) if glyph.any() else None)
    else:
        out['glyph_on_dark'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=0, bbox=None)

    # --- 7) pad 接缝 / 边缘均匀度（主体框外区域的行/列均值偏差）
    if out['subject_bbox']:
        bb = out['subject_bbox']
        gy0, gy1 = max(0, bb['y'][0] - 8), min(H, bb['y'][1] + 9)
        gx0, gx1 = max(0, bb['x'][0] - 8), min(W, bb['x'][1] + 9)
        outer = L.copy(); outer[gy0:gy1, gx0:gx1] = np.nan
        om = np.nanmean(outer) if np.isfinite(outer).any() else float('nan')
        # 逐列/逐行均值（只在主体框外带内）→ 直线接缝指标
        band_top = L[:max(1, bb['y'][0]), :]
        band_left = L[:, :max(1, bb['x'][0])]
        out['padcheck'] = dict(outside_L_med=round(float(np.nanmedian(outer)), 1),
                               outside_L_p10=round(float(np.nanpercentile(outer, 10)), 1),
                               outside_L_p90=round(float(np.nanpercentile(outer, 90)), 1),
                               outside_sat_med=round(float(np.nanmedian(ss2[np.isnan(outer) == False])), 3) if np.isfinite(outer).any() else None,
                               outside_dev_gt8_pct=round(float((np.abs(np.nan_to_num(outer - om)) > 8)[np.isfinite(outer)].mean() * 100), 2),
                               topband_coljump=round(float(np.abs(np.diff(band_top.mean(0))).max()), 2) if band_top.shape[0] > 2 else None,
                               leftband_rowjump=round(float(np.abs(np.diff(band_left.mean(1))).max()), 2) if band_left.shape[1] > 2 else None)
    return out


if __name__ == '__main__':
    cand = ['keyboard_b.jpg', 'powerbank.jpg', 'cup_pad.jpg', 'organizer.jpg',
            'se-book.jpg', 'pens.jpg', 'coffee_b.jpg', 'earphone_d.jpg']
    raws = {'keyboard_b.jpg': 'keyboard_b.jpg', 'powerbank.jpg': 'powerbank.jpg',
            'cup_pad.jpg': 'cup.jpg', 'organizer.jpg': 'organizer.jpg',
            'se-book.jpg': 'se-book.jpg', 'pens.jpg': 'pens.jpg',
            'coffee_b.jpg': 'coffee_b.jpg', 'earphone_d.jpg': 'earphone_d.jpg'}
    res = {}
    for f in cand:
        p = os.path.join(BASE, '_cand', f)
        try:
            res['cand/' + f] = analyse(p, f)
        except Exception as ex:
            res['cand/' + f] = dict(file=f, ERROR=repr(ex))
    for f, rf in raws.items():
        p = os.path.join(BASE, '_raw', rf)
        try:
            res['raw/' + rf] = analyse(p, rf)
        except Exception as ex:
            res['raw/' + rf] = dict(file=rf, ERROR=repr(ex))
    # 附带：未列入清单的其余候选只做背景普查（供 artist 自查）
    for f in sorted(os.listdir(os.path.join(BASE, '_cand'))):
        if f not in cand:
            try:
                r = analyse(os.path.join(BASE, '_cand', f), f)
                res['extra/' + f] = {k: r[k] for k in ('size', 'ring', 'flatcensus', 'highsat', 'contact') if k in r}
            except Exception as ex:
                res['extra/' + f] = dict(ERROR=repr(ex))
    def sane(o):
        import math
        if isinstance(o, dict): return {k: sane(v) for k, v in o.items()}
        if isinstance(o, (list, tuple)): return [sane(v) for v in o]
        if hasattr(o, 'item'): o = o.item()
        if isinstance(o, float) and math.isnan(o): return None
        return o
    with open(os.path.join(BASE, '_v2_metrics.json'), 'w', encoding='utf-8') as fh:
        json.dump(sane(res), fh, ensure_ascii=False, indent=1)
    print('OK files=%d' % len(res))
