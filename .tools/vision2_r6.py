# vision-2 · r6 通用核验引擎（数据驱动，七关 A–H + C 关逐像素复现）
# 用法：artist 送核后，把每件写进 _v2_r6_spec.json：
#   [{"name","deliver","src","chain":{...},"category","expect":{...}}, ...]
#   chain 支持 op: crop / lift(target 或 f) / lut(pts) / pad(color,canvas,paste) / resize / save_jpeg(q)
# 引擎从 src 复现 → 与 deliver 逐像素比对（C 关）→ 跑七关 → 品类专属判据。
import os, json, hashlib, sys
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(BASE, '_raw'); CAND = os.path.join(BASE, '_cand')

FINALIZED = {  # 已定稿 4 张，r6 不得误伤（sha 基线核对）
    'cup_pad.jpg': '1593e25e', 'organizer_fix.jpg': '1eb7894a',
    'earphone_d_fix.jpg': '566d167f', 'pens_fix.jpg': 'e6debcde'}


# ---------------- 原语 ----------------
def A(p):
    return np.asarray(Image.open(p).convert('RGB')).astype(float)


def Lf(a):
    return a.mean(2)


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


def ring_stats(im):  # 复现 artist_fix.py 的 1px 边框口径（对照用）
    g = im.convert('L'); w, h = g.size; px = g.load()
    vals = [px[x, 0] for x in range(w)] + [px[x, h - 1] for x in range(w)] + \
           [px[0, y] for y in range(h)] + [px[w - 1, y] for y in range(h)]
    vals.sort(); med = vals[len(vals) // 2]
    hv = im.convert('HSV'); sp = hv.load()
    sats = [sp[x, 0][1] for x in range(0, w, 4)] + [sp[x, h - 1][1] for x in range(0, w, 4)] + \
           [sp[0, y][1] for y in range(0, h, 4)] + [sp[w - 1, y][1] for y in range(0, h, 4)]
    sats.sort()
    return med, round(sats[len(sats) // 2] / 255.0, 3)


def make_lut(pts):
    out = []
    for v in range(256):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if x0 <= v <= x1:
                out.append(int(round(y0 + (v - x0) * (y1 - y0) / (x1 - x0)))); break
        else:
            out.append(v)
    return out


# ---------------- 复现变换链 ----------------
def resolve(path_key):
    # 显式前缀 raw: / cand: 优先；裸名默认先 _raw（复现链源通常是原图），再退 _cand
    if path_key.startswith('raw:'):
        return os.path.join(RAW, path_key[4:])
    if path_key.startswith('cand:'):
        return os.path.join(CAND, path_key[5:])
    for root in (RAW, CAND):
        p = os.path.join(root, path_key)
        if os.path.exists(p):
            return p
    raise FileNotFoundError(path_key)


def reproduce(chain):
    im = Image.open(resolve(chain['src'])).convert('RGB')
    trace = ['src=' + chain['src'] + ' ' + str(im.size)]
    for op in chain.get('ops', []):
        kind = op['op']
        if kind == 'crop':
            im = im.crop(tuple(op['box'])); trace.append('crop %s -> %s' % (op['box'], im.size))
        elif kind == 'lift':
            if 'f' in op:
                f = op['f']
            else:
                med, _ = ring_stats(im); f = op['target'] / max(med, 1.0)
            im = im.point(lambda v: min(255, int(v * f))); trace.append('lift f=%.5f' % f)
        elif kind == 'lut':
            lut = make_lut([tuple(pt) for pt in op['pts']])
            im = im.point(lut * 3); trace.append('lut %s' % op['pts'])
        elif kind == 'pad':
            w, h = im.size; S = op['canvas']
            col = op.get('color')
            if col is None:
                lc = im.crop((0, 0, 8, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
                rc = im.crop((w - 8, 0, w, h)).resize((1, 1), Image.LANCZOS).getpixel((0, 0))
                col = tuple((a + b) // 2 for a, b in zip(lc, rc))
            cv = Image.new('RGB', (S, S), tuple(col))
            pst = op.get('paste')
            if pst is None:
                px, py = (S - w) // 2, (S - h) // 2
            else:
                px, py = int(pst[0]), int(pst[1])
            cv.paste(im, (px, py)); im = cv; trace.append('pad S=%d color=%s paste=%s' % (S, col, (px, py)))
        elif kind == 'resize':
            im = im.resize((op['size'], op['size']), Image.LANCZOS); trace.append('resize %d' % op['size'])
    return im, trace


def cgate(deliver_path, chain):
    rep, trace = reproduce(chain)
    rep8 = rep.resize((800, 800), Image.LANCZOS) if rep.size != (800, 800) else rep
    da = A(deliver_path); ra = np.asarray(rep8).astype(float)
    d = np.abs(da - ra).mean(2)
    t = d.reshape(20, 40, 20, 40).mean((1, 3))
    fl = sorted([(round(float(t[i, j]), 2), i, j) for i in range(20) for j in range(20)], reverse=True)
    return dict(trace=trace, mean=round(float(d.mean()), 3), p50=round(float(np.percentile(d, 50)), 2),
                p99=round(float(np.percentile(d, 99)), 2), max=round(float(d.max()), 2),
                pct_gt3=round(float((d > 3).mean() * 100), 3), pct_gt8=round(float((d > 8).mean() * 100), 4),
                top5=fl[:5], top5_conc_pct=round(sum(x[0] for x in fl[:5]) / (d.mean() * 400) * 100, 1),
                verdict='MONO-MAP OK' if (d.mean() < 1.5 and fl[0][0] < 12) else 'CHECK: 差异偏大/聚集，疑局部处理')


# ---------------- 七关 ----------------
def gates(a):
    H, W = a.shape[:2]; L = Lf(a); h, s, ch, mx = hsvf(a)
    o = {'size': [W, H]}
    rw = 8
    ring = np.concatenate([a[:rw].reshape(-1, 3), a[-rw:].reshape(-1, 3),
                           a[:, :rw][:, rw:-rw].reshape(-1, 3), a[:, -rw:][:, rw:-rw].reshape(-1, 3)])
    Lr = ring.mean(1); _, sr, _, _ = hsvf(ring)
    real = (ch > 20) & (mx > 60)
    o['A'] = dict(L_med=round(float(np.median(Lr)), 1), L_p10=round(float(np.percentile(Lr, 10)), 1),
                  L_p90=round(float(np.percentile(Lr, 90)), 1), sat_med=round(float(np.median(sr)), 3),
                  sat_max=round(float(sr.max()), 3), real_sat_max=round(float(np.max(s[real])) if real.any() else 0, 3),
                  pct_L_lt235=round(float((Lr < 235).mean() * 100), 1),
                  PASS=bool(np.median(Lr) >= 235 and np.median(sr) <= 0.08))
    bgc = np.concatenate([L[:, :int(W * 0.2)], L[:, int(W * 0.8):]], 1); rm = np.median(bgc, 1)
    bs = 6; ny, nx = H // bs, W // bs
    blk = a[:ny * bs, :nx * bs].reshape(ny, bs, nx, bs, 3).transpose(0, 2, 1, 3, 4).reshape(ny, nx, bs * bs, 3)
    isflat = ((blk.max(2).astype(int) - blk.min(2).astype(int)).max(2) <= 6)
    _, ss2, _, _ = hsvf(blk.mean(2))
    o['B'] = dict(bg_range=round(float(rm.max() - rm.min()), 2), bg_min=round(float(rm.min()), 1),
                  bg_max=round(float(rm.max()), 1), full_row_range=round(float(np.median(L, 1).max() - np.median(L, 1).min()), 2),
                  chromatic_flat=int((isflat & (ss2 > 0.10)).sum()), PASS=bool(rm.max() - rm.min() <= 6))
    bgmed = np.median(ring, 0); dist = np.sqrt(((a - bgmed) ** 2).sum(2)); Lmed = float(np.median(Lr))
    raw_m = (L < Lmed - 12) | (s > 0.15) | (dist > 30)
    main, _ = dens(raw_m, 9, 0.20)
    o['E_contact'] = {k: round(float(x * 100), 1) for k, x in
                      [('TOP', main[:3, :].mean()), ('BOTTOM', main[-3:, :].mean()),
                       ('LEFT', main[:, :3].mean()), ('RIGHT', main[:, -3:].mean())]}
    rws = np.where(main.sum(1) >= max(4, int(W * 0.01)))[0]; cls = np.where(main.sum(0) >= max(4, int(H * 0.01)))[0]
    if len(rws) and len(cls):
        y0, y1 = int(rws[0]), int(rws[-1]); x0, x1 = int(cls[0]), int(cls[-1])
        o['E_bbox'] = dict(x=[x0, x1], y=[y0, y1], margins=dict(left=x0, right=W - 1 - x1, top=y0, bottom=H - 1 - y1),
                           fill_w=round((x1 - x0 + 1) / W * 100, 1), fill_h=round((y1 - y0 + 1) / H * 100, 1),
                           dx=int(round((x0 + x1) / 2 - W / 2)), dy=int(round((y0 + y1) / 2 - H / 2)),
                           area_pct=round(float(main.mean() * 100), 2))
    dark = L < 100; bright = L > 140
    if dark.mean() > 0.02:
        dd, _ = dens(dark, 8, 0.01)
        o['F'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=int((bright & (dd > 0.25)).sum()))
    else:
        o['F'] = dict(dark_pct=round(float(dark.mean() * 100), 1), bright_px=0)
    if 'E_bbox' in o:
        Ls = float(np.median(L[main])); Lb = float(np.median(L[~main]))
        gy, gx = np.gradient(L); eg = np.abs(gy) + np.abs(gx)
        dil, _ = dens(main, 3, 0.01); ero, _ = dens(~main, 3, 0.01); band = dil & ero
        o['H'] = dict(dL=round(abs(Ls - Lb), 1), subject_L=round(Ls, 1), bg_L=round(Lb, 1),
                      boundary_grad=round(float(eg[band].mean()), 2) if band.any() else None)
    return o


# ---------------- 品类专属判据 ----------------
def category_checks(a, raw_path, category):
    H, W = a.shape[:2]; L = Lf(a); out = {}
    if category == 'keyboard':  # 键缝暗缝签名 + margin≥5%（白上白专用）
        for tag, arr in [('cand', a), ('raw', A(raw_path) if raw_path and os.path.exists(raw_path) else None)]:
            if arr is None: continue
            Hh, Ww = arr.shape[:2]; seam = Lf(arr) < 180
            mm, _ = dens(seam, 9, 0.10)
            rws = np.where(mm.sum(1) >= 3)[0]; cls = np.where(mm.sum(0) >= 3)[0]
            if len(rws) and len(cls):
                out['seam_' + tag] = dict(margins_pct=dict(
                    left=round(cls[0] / Ww * 100, 1), right=round((Ww - 1 - cls[-1]) / Ww * 100, 1),
                    top=round(rws[0] / Hh * 100, 1), bottom=round((Hh - 1 - rws[-1]) / Hh * 100, 1)),
                    contact={k: round(float(x * 100), 1) for k, x in
                             [('T', mm[:3, :].mean()), ('B', mm[-3:, :].mean()), ('L', mm[:, :3].mean()), ('R', mm[:, -3:].mean())]})
    elif category == 'powerbank':  # 蓝线饱和 + 设备出画
        h, s, ch, mx = hsvf(a)
        blue = (s > 0.30) & (h >= 200) & (h <= 250) & (ch > 20) & (mx > 60)
        out['blue_cable'] = dict(pct=round(float(blue.mean() * 100), 2),
                                 sat_med=round(float(np.median(s[blue])), 3) if blue.any() else 0,
                                 PASS=bool(blue.mean() < 0.02))
    elif category in ('se-book', 'coffee'):  # 封面/盖面文字贴片
        dark = L < 100; bright = L > 140
        dd, _ = dens(dark, 8, 0.01)
        out['text_patch'] = dict(bright_px=int((bright & (dd > 0.25)).sum()))
    return out


def sha(p):
    return hashlib.sha256(open(p, 'rb').read()).hexdigest()[:8]


def main(spec_path):
    spec = json.load(open(spec_path, encoding='utf-8'))
    res = {'sha_baseline': {k: ('OK' if sha(os.path.join(CAND, k)) == v else 'MISMATCH!') for k, v in FINALIZED.items()},
           'items': []}
    print('SHA 基线核对（已定稿 4 张不得误伤）:', res['sha_baseline'])
    for it in spec['items']:
        dp = os.path.join(CAND, it['deliver'])
        if not os.path.exists(dp):
            res['items'].append({'name': it['name'], 'MISSING': True}); print('缺文件', it['deliver']); continue
        entry = {'name': it['name'], 'deliver': it['deliver'], 'sha': sha(dp), 'category': it.get('category')}
        if it.get('chain'):
            entry['C_gate'] = cgate(dp, it['chain'])
        entry['gates'] = gates(A(dp))
        rp = None
        if it.get('raw'):
            rp = os.path.join(RAW, it['raw']) if not os.path.isabs(it['raw']) else it['raw']
        entry['cat_checks'] = category_checks(A(dp), rp, it.get('category', ''))
        g = entry['gates']
        entry['quick'] = dict(A_PASS=g['A']['PASS'], A_L=g['A']['L_med'], A_sat=g['A']['sat_med'],
                              B_PASS=g['B']['PASS'], B_range=g['B']['bg_range'],
                              contact=g['E_contact'], glyph=g['F']['bright_px'])
        res['items'].append(entry)
        print('==', it['name'], entry.get('sha'), '=>', entry['quick'])
        if 'C_gate' in entry: print('   C:', entry['C_gate']['verdict'], 'mean', entry['C_gate']['mean'], 'conc', entry['C_gate']['top5_conc_pct'])
        if entry['cat_checks']: print('   CAT:', entry['cat_checks'])
    outp = os.path.join(BASE, '_v2_r6.json')
    json.dump(res, open(outp, 'w', encoding='utf-8'), ensure_ascii=False, indent=1, default=str)
    print('->', outp)


if __name__ == '__main__':
    # 自测：用已定稿 pens 链验证引擎复现正确（应 mean≈0.606、MONO-MAP OK）
    if len(sys.argv) > 1 and sys.argv[1] == 'selftest':
        chain = {'src': 'raw:pens.jpg', 'ops': [{'op': 'crop', 'box': [214, 752, 1363, 1901]},
                                            {'op': 'lut', 'pts': [[0, 0], [180, 180], [215, 240], [235, 246], [255, 255]]},
                                            {'op': 'resize', 'size': 800}]}
        cg = cgate(os.path.join(CAND, 'pens_fix.jpg'), chain)
        print('SELFTEST pens C_gate:', cg['verdict'], 'mean=%.3f' % cg['mean'], 'p99=%.2f' % cg['p99'], 'conc=%.1f%%' % cg['top5_conc_pct'])
        print('  (期望 mean≈0.606 p99≈5.00 —— 与 r5 记录一致即引擎正确)')
        # 第二条回归：organizer 链（lift+crop+pad+resize，最复杂），期望 r4 mean≈0.284
        chain2 = {'src': 'raw:organizer.jpg', 'ops': [
            {'op': 'lift', 'target': 246.0}, {'op': 'crop', 'box': [0, 0, 1600, 2300]},
            {'op': 'pad', 'canvas': 2850}, {'op': 'resize', 'size': 800}]}
        cg2 = cgate(os.path.join(CAND, 'organizer_fix.jpg'), chain2)
        print('SELFTEST organizer C_gate:', cg2['verdict'], 'mean=%.3f' % cg2['mean'], 'trace=', cg2['trace'])
        print('  (期望 mean≈0.284 —— lift/pad 正确即引擎全通)')
    else:
        main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(BASE, '_v2_r6_spec.json'))
