# vision-2 · r5（13:00 批次 2 样）七关闭检 + C 关逐像素复现
# 变换链逐字照抄 artist_fix.py（已改版 12:33:31）：
#   pens       : _raw/pens.jpg  crop(214,752,1363,1901) → LUT[(0,0)(180,180)(215,240)(235,246)(255,255)] → resize800 → jpeg q82
#   keyboard_f : _cand/keyboard_f.jpg                    → LUT[(0,0)(180,180)(215,240)(245,246)(255,255)] → resize800 → jpeg q82
import os, json, hashlib
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')

PTS_PENS = [(0, 0), (180, 180), (215, 240), (235, 246), (255, 255)]
PTS_KBDF = [(0, 0), (180, 180), (215, 240), (245, 246), (255, 255)]


def A(p): return np.asarray(Image.open(p).convert('RGB')).astype(float)
def Lf(a): return a.mean(2)


def curve(im, pts):
    lut = []
    for v in range(256):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if x0 <= v <= x1:
                lut.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0)))); break
        else:
            lut.append(v)
    return im.point(lut * 3 if im.mode == 'RGB' else lut)


def lut_arr(pts):
    out = []
    for v in range(256):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if x0 <= v <= x1:
                out.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0)))); break
        else:
            out.append(v)
    return np.array(out)


def dens(m, k=9, thr=0.15):
    H, W = m.shape
    p = np.pad(m.astype(float), k); ii = p.cumsum(0).cumsum(1)
    ys, xs = np.mgrid[0:H, 0:W]
    d = (ii[ys + 2 * k, xs + 2 * k] - ii[ys, xs + 2 * k] - ii[ys + 2 * k, xs] + ii[ys, xs]) / float((2 * k) ** 2)
    return (d > thr), d


def hsvf(a):
    mx = a.max(-1); mn = a.min(-1); d = np.maximum(mx - mn, 1e-9)
    rc = (mx - a[..., 0]) / d; gc = (mx - a[..., 1]) / d; bc = (mx - a[..., 2]) / d
    h = np.zeros_like(mx)
    m = mx == a[..., 0]; h[m] = (bc - gc)[m]
    m = mx == a[..., 1]; h[m] = (2.0 + rc - bc)[m]
    m = mx == a[..., 2]; h[m] = (4.0 + gc - rc)[m]
    return (h * 60) % 360, (mx - mn) / np.maximum(mx, 1e-9), (mx - mn), mx


def gates(a, label):
    H, W = a.shape[:2]; L = Lf(a); h, s, chroma, mx = hsvf(a)
    o = {'label': label, 'size': [W, H]}
    rw = 8
    ring = np.concatenate([a[:rw].reshape(-1, 3), a[-rw:].reshape(-1, 3),
                           a[:, :rw][:, rw:-rw].reshape(-1, 3), a[:, -rw:][:, rw:-rw].reshape(-1, 3)])
    Lr = ring.mean(1); _, sr, _, _ = hsvf(ring)
    o['A_ring'] = dict(L_med=round(float(np.median(Lr)), 1), L_p10=round(float(np.percentile(Lr, 10)), 1),
                       L_p90=round(float(np.percentile(Lr, 90)), 1), sat_med=round(float(np.median(sr)), 3),
                       sat_p90=round(float(np.percentile(sr, 90)), 3), sat_max=round(float(sr.max()), 3),
                       real_sat_max=round(float(np.max(s[(chroma > 20) & (mx > 60)])) if ((chroma > 20) & (mx > 60)).any() else 0.0, 3),
                       pct_L_lt235=round(float((Lr < 235).mean() * 100), 1),
                       bg_hex='#%02X%02X%02X' % tuple(np.median(ring, 0).astype(int)))
    n = 40; ins = 6
    pos = {'TL': (ins, ins), 'TR': (W - ins - n, ins), 'BL': (ins, H - ins - n), 'BR': (W - ins - n, H - ins - n),
           'TopMid': (W // 2 - n // 2, ins), 'BotMid': (W // 2 - n // 2, H - ins - n),
           'LeftMid': (ins, H // 2 - n // 2), 'RightMid': (W - ins - n, H // 2 - n // 2)}
    o['blocks'] = {}
    for k, (x, y) in pos.items():
        b = a[y:y + n, x:x + n].reshape(-1, 3); c = b.mean(0); hh, ss, _, _ = hsvf(np.array([c]))
        o['blocks'][k] = dict(hex='#%02X%02X%02X' % tuple(c.astype(int)), L=round(float(b.mean(1).mean()), 1),
                              sat=round(float(ss[0]), 3), hue=int(round(float(hh[0]))),
                              stdev=round(float(b.mean(1).std()), 1))
    # B 背景列剖面（左右外 20%）+ 整图行剖面
    bgcols = np.concatenate([L[:, :int(W * 0.2)], L[:, int(W * 0.8):]], 1)
    rm = np.median(bgcols, 1)
    o['B_profile'] = dict(bg_range=round(float(rm.max() - rm.min()), 2), bg_min=round(float(rm.min()), 1),
                          bg_max=round(float(rm.max()), 1), full_row_range=round(float(np.median(L, 1).max() - np.median(L, 1).min()), 2),
                          bg_row_step100=[round(float(np.median(rm[i * 100:(i + 1) * 100])), 1) for i in range(H // 100 or 1)],
                          bg_uniq_levels=int(len(np.unique(np.round(bgcols, 0)))))
    # 普查
    bs = 6; ny, nx = H // bs, W // bs
    blk = a[:ny * bs, :nx * bs].reshape(ny, bs, nx, bs, 3).transpose(0, 2, 1, 3, 4).reshape(ny, nx, bs * bs, 3)
    isflat = ((blk.max(2).astype(int) - blk.min(2).astype(int)).max(2) <= 6)
    col = blk.mean(2); _, ss2, _, _ = hsvf(col)
    o['census'] = dict(flat_pct=round(float(isflat.mean() * 100), 1),
                       chromatic_blocks=int((isflat & (ss2 > 0.10)).sum()),
                       chromatic_pct=round(float((isflat & (ss2 > 0.10)).mean() * 100), 2))
    # E 主体
    bgmed = np.median(ring, 0); dist = np.sqrt(((a - bgmed) ** 2).sum(2)); Lmed = float(np.median(Lr))
    raw_m = (L < Lmed - 12) | (s > 0.15) | (dist > 30)
    main, _ = dens(raw_m, 9, 0.20)
    o['E_contact'] = {k: round(float(x * 100), 1) for k, x in
                      [('TOP', main[:3, :].mean()), ('BOTTOM', main[-3:, :].mean()),
                       ('LEFT', main[:, :3].mean()), ('RIGHT', main[:, -3:].mean())]}
    rws = np.where(main.sum(1) >= max(4, int(W * 0.01)))[0]; cls = np.where(main.sum(0) >= max(4, int(H * 0.01)))[0]
    if len(rws) and len(cls):
        y0, y1 = int(rws[0]), int(rws[-1]); x0, x1 = int(cls[0]), int(cls[-1])
        o['E_bbox'] = dict(x=[x0, x1], y=[y0, y1], w=x1 - x0 + 1, h=y1 - y0 + 1,
                           margins=dict(left=x0, right=W - 1 - x1, top=y0, bottom=H - 1 - y1),
                           fill_w=round((x1 - x0 + 1) / W * 100, 1), fill_h=round((y1 - y0 + 1) / H * 100, 1),
                           dx=int(round((x0 + x1) / 2 - W / 2)), dy=int(round((y0 + y1) / 2 - H / 2)),
                           area_pct=round(float(main.mean() * 100), 2))
    # F 字标
    dark = L < 100; bright = L > 140
    if dark.mean() > 0.02:
        dd, _ = dens(dark, 8, 0.01)
        o['F_glyph'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=int((bright & (dd > 0.25)).sum()))
    else:
        o['F_glyph'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=0)
    # H 可读性
    if 'E_bbox' in o:
        sm = main
        Ls = float(np.median(L[sm])); Lb = float(np.median(L[~sm]))
        gy, gx = np.gradient(L); eg = np.abs(gy) + np.abs(gx)
        dil, _ = dens(sm, 3, 0.01); ero, _ = dens(~sm, 3, 0.01)
        band = dil & ero
        small = Image.fromarray(a.astype(np.uint8)).resize((288, 288), Image.LANCZOS)
        sa = np.asarray(small).astype(float); sL = sa.mean(2)
        sm2 = np.asarray(Image.fromarray(main.astype(np.uint8)).resize((288, 288), Image.NEAREST)).astype(bool)
        o['H_read'] = dict(dL=round(abs(Ls - Lb), 1), subject_L=round(Ls, 1), bg_L=round(Lb, 1),
                           boundary_grad=round(float(eg[band].mean()), 2) if band.any() else None,
                           card288_dL=round(abs(float(np.median(sL[sm2])) - float(np.median(sL[~sm2]))), 1),
                           grad_p95=round(float(np.percentile(eg, 95)), 2))
    return o


def cgate(nm, rep_im, deliv_path):
    da = A(deliv_path); ra = np.asarray(rep_im).astype(float)
    d = np.abs(da - ra).mean(2)
    t = d.reshape(20, 40, 20, 40).mean((1, 3))
    fl = sorted([(round(float(t[i, j]), 2), i, j) for i in range(20) for j in range(20)], reverse=True)
    return dict(mean=round(float(d.mean()), 3), p50=round(float(np.percentile(d, 50)), 2),
                p99=round(float(np.percentile(d, 99)), 2), max=round(float(d.max()), 2),
                pct_gt3=round(float((d > 3).mean() * 100), 3), pct_gt8=round(float((d > 8).mean() * 100), 4),
                top5=fl[:5], top5_conc_pct=round(sum(x[0] for x in fl[:5]) / (d.mean() * 400) * 100, 1))


OUT = {}
# ---------- pens ----------
im = Image.open(os.path.join(RAW, 'pens.jpg')).convert('RGB')
cr = im.crop((214, 752, 1363, 1901))
cr = curve(cr, PTS_PENS)
rep = cr.resize((800, 800), Image.LANCZOS)
dp = os.path.join(CAND, 'pens_fix.jpg')
OUT['pens_fix'] = dict(sha=hashlib.sha256(open(dp, 'rb').read()).hexdigest()[:8],
                       chain='_raw/pens.jpg crop(214,752,1363,1901) + LUT(0,0)(180,180)(215,240)(235,246)(255,255) + resize800 + jpeg82, no pad',
                       gates=gates(A(dp), 'pens_fix'), cgate=cgate('pens', rep, dp))
# ---------- keyboard_f ----------
im = Image.open(os.path.join(CAND, 'keyboard_f.jpg')).convert('RGB')
im = curve(im, PTS_KBDF)
rep2 = im.resize((800, 800), Image.LANCZOS)
dp2 = os.path.join(CAND, 'keyboard_f_fix.jpg')
OUT['keyboard_f_fix'] = dict(sha=hashlib.sha256(open(dp2, 'rb').read()).hexdigest()[:8],
                             chain='_cand/keyboard_f.jpg + LUT(0,0)(180,180)(215,240)(245,246)(255,255) + jpeg82',
                             gates=gates(A(dp2), 'keyboard_f_fix'), cgate=cgate('kb', rep2, dp2))
# ---------- keyboard_f 链路核查：cand 是否 = raw 的中心方裁 ----------
rawf = Image.open(os.path.join(RAW, 'keyboard_f.jpg')).convert('RGB')
w, h = rawf.size; side = min(w, h)
cc = rawf.crop(((w - side) // 2, (h - side) // 2, (w - side) // 2 + side, (h - side) // 2 + side)).resize((800, 800), Image.LANCZOS)
candf = Image.open(os.path.join(CAND, 'keyboard_f.jpg')).convert('RGB')
dd = np.abs(A(os.path.join(CAND, 'keyboard_f.jpg')) - np.asarray(cc).astype(float)).mean(2)
OUT['kb_chain_check'] = dict(raw_size=[w, h], center_crop_side=side, crop_x0=(w - side) // 2,
                             cand_vs_rawcrop_meandiff=round(float(dd.mean()), 3),
                             cand_vs_rawcrop_p99=round(float(np.percentile(dd, 99)), 2),
                             note='meandiff 小 → cand 确为 raw 中心方裁；大 → cand 另有构图')
# 源图（1600×1067）主体是否越框
ra = A(os.path.join(RAW, 'keyboard_f.jpg')); H, W = ra.shape[:2]; L = Lf(ra)
_, s, chroma, mx = hsvf(ra)
bgmed = np.median(np.concatenate([L[:8].reshape(-1), L[-8:].reshape(-1), L[:, :8].reshape(-1), L[:, -8:].reshape(-1)]))
rm_ = (L < bgmed - 12) | (s > 0.15)
mm, _ = dens(rm_, 9, 0.20)
rws = np.where(mm.sum(1) >= 8)[0]; cls = np.where(mm.sum(0) >= 8)[0]
OUT['kb_raw_subject'] = dict(size=[W, H], bg_L=round(float(bgmed), 1),
                             bbox=[int(cls[0]), int(cls[-1]), int(rws[0]), int(rws[-1])],
                             margins=dict(left=int(cls[0]), right=W - 1 - int(cls[-1]), top=int(rws[0]), bottom=H - 1 - int(rws[-1])),
                             contact={k: round(float(x * 100), 1) for k, x in
                                      [('TOP', mm[:3, :].mean()), ('BOTTOM', mm[-3:, :].mean()),
                                       ('LEFT', mm[:, :3].mean()), ('RIGHT', mm[:, -3:].mean())]},
                             center_crop_x_range=[(W - side) // 2, (W - side) // 2 + side],
                             subject_outside_crop=bool(cls[0] < (W - side) // 2 or cls[-1] > (W - side) // 2 + side))
# ---------- pens 两窗背景剖面对照（复核 artist 的「lead 窗不可修」主张） ----------
def win_profile(pts, box, tag):
    c = Image.open(os.path.join(RAW, 'pens.jpg')).convert('RGB').crop(box)
    ca = np.asarray(c).astype(float); La = Lf(ca)
    Wc = ca.shape[1]
    bgcols = np.concatenate([La[:, :int(Wc * 0.2)], La[:, int(Wc * 0.8):]], 1)
    pre = np.median(bgcols, 1)
    cb = np.asarray(curve(c, pts).resize((800, 800), Image.LANCZOS)).astype(float)
    Lb = Lf(cb); bg2 = np.concatenate([Lb[:, :160], Lb[:, 640:]], 1)
    post = np.median(bg2, 1)
    return dict(tag=tag, box=box, pre_range=round(float(pre.max() - pre.min()), 2),
                pre_min=round(float(pre.min()), 1), pre_max=round(float(pre.max()), 1),
                post_range=round(float(post.max() - post.min()), 2),
                post_min=round(float(post.min()), 1), post_max=round(float(post.max()), 1),
                pre_step=[round(float(np.median(pre[i * 100:(i + 1) * 100])), 1) for i in range(len(pre) // 100)],
                dark_band_rows=int((pre < 210).sum()))
OUT['pens_window_compare'] = [
    win_profile(PTS_PENS, (214, 752, 1363, 1901), 'v3 窗（artist 采用，占高 65%）'),
    win_profile(PTS_PENS, (284, 1222, 1292, 2230), 'lead 窗（我 r4 推荐，占高 74.1%）'),
    win_profile(PTS_PENS, (560, 876, 1018, 1510), 'r4 错映窗（对照）')]
# ---------- LUT 性质 ----------
for nm, pts in [('pens', PTS_PENS), ('keyboard_f', PTS_KBDF)]:
    la = lut_arr(pts)
    seg = []
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        seg.append(dict(in_=f'{x0}..{x1}', out=f'{y0}..{y1}', slope=round((y1 - y0) / (x1 - x0), 3)))
    OUT.setdefault('lut_props', {})[nm] = dict(monotonic=bool((np.diff(la) >= 0).all()), segments=seg,
                                               probes={v: int(la[v]) for v in (100, 180, 200, 215, 230, 240, 245, 250, 255)})
# ---------- 未送核的 keyboard_e：仅背景普查 ----------
ke = os.path.join(CAND, 'keyboard_e.jpg')
if os.path.exists(ke):
    g = gates(A(ke), 'keyboard_e（未送核）')
    OUT['keyboard_e_census'] = dict(sha=hashlib.sha256(open(ke, 'rb').read()).hexdigest()[:8],
                                    A_ring=g['A_ring'], B=g['B_profile'], E=g['E_contact'], F=g['F_glyph'])

with open(os.path.join(BASE, '_v2_r5.json'), 'w', encoding='utf-8') as f:
    json.dump(OUT, f, ensure_ascii=False, indent=1, default=str)
print(json.dumps(OUT, ensure_ascii=False, indent=1, default=str))
