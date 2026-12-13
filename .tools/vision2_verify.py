# vision-2 定点复核（只读）：pad 接缝 / 主体触边性质 / 裁切归属（候选 vs 原图）
import json, os
import numpy as np
from PIL import Image

BASE = os.path.dirname(os.path.abspath(__file__))


def load(rel):
    a = np.asarray(Image.open(os.path.join(BASE, rel)).convert('RGB')).astype(float)
    return a, a.shape[0], a.shape[1]


def L(a):
    return a.mean(2)


def hexs(c):
    return '#%02X%02X%02X' % (int(round(c[0])), int(round(c[1])), int(round(c[2])))


res = {}

# ---------- 1) cup_pad：pad 矩形接缝普查（逐行/逐列中位亮度跳变） ----------
a, H, W = load('_cand/cup_pad.jpg')
Lc = L(a)
rowmed = np.median(Lc, 1); colmed = np.median(Lc, 0)
dr = np.abs(np.diff(rowmed)); dc = np.abs(np.diff(colmed))
res['cup_pad_seam'] = dict(
    row_jump_max=round(float(dr.max()), 2), row_jump_at=int(dr.argmax()),
    col_jump_max=round(float(dc.max()), 2), col_jump_at=int(dc.argmax()),
    rowmed_min=round(float(rowmed.min()), 1), rowmed_max=round(float(rowmed.max()), 1),
    colmed_min=round(float(colmed.min()), 1), colmed_max=round(float(colmed.max()), 1),
    pad_color=hexs(np.median(a[:20, :20].reshape(-1, 3), 0)),
    bottle_bottom_rows=[int(x) for x in (Lc < 200).sum(1)[-30::3]],
    uniq_bg_colors=int(len(np.unique(np.round(Lc[:60, :], 0)))))

# ---------- 2) keyboard_b：左缘出画归属（cand + raw） ----------
for tag, rel in [('kb_cand', '_cand/keyboard_b.jpg'), ('kb_raw', '_raw/keyboard_b.jpg')]:
    a, H, W = load(rel)
    Lc = L(a)
    band = Lc[:, :6]
    dark = band < 150
    ys, xs = np.where(dark)
    res[tag + '_leftedge'] = dict(
        dark_frac_col0_6=round(float(dark.mean() * 100), 1),
        y_span=[int(ys.min()), int(ys.max())] if len(ys) else None,
        rows_with_dark_pct=round(float(dark.any(1).mean() * 100), 1))

# ---------- 3) powerbank：设备本体是否左缘被裁（白机身+暗影带） ----------
a, H, W = load('_cand/powerbank.jpg')
Lc = L(a)
col0 = Lc[:, 0:4]; colmed_all = np.median(Lc)
# 左侧带内：既有比背景暗的阴影、又有比纯白略低的机身灰阶 → 判断设备是否延伸出画
left_band = Lc[:, :8]
shadow = left_band < 200
ys, xs = np.where(shadow)
res['pb_leftband'] = dict(
    shadow_frac=round(float(shadow.mean() * 100), 1),
    y_span=[int(ys.min()), int(ys.max())] if len(ys) else None,
    col0_L_profile=[round(float(x), 1) for x in Lc[::80, 0]],
    col8_L_profile=[round(float(x), 1) for x in Lc[::80, 8]],
    col60_L_profile=[round(float(x), 1) for x in Lc[::80, 60]])
# 原图对照：设备左上角是否在源图内
a, H, W = load('_raw/powerbank.jpg')
Lc = L(a)
res['pb_raw_leftband'] = dict(
    shadow_frac=round(float((Lc[:, :8] < 200).mean() * 100), 1),
    topband_shadow_frac=round(float((Lc[:8, :] < 200).mean() * 100), 1))

# ---------- 4) pens：底缘接触的是什么（笔/筒 vs 台面倒影） ----------
a, H, W = load('_cand/pens.jpg')
Lc = L(a); sat = (a.max(2) - a.min(2)) / np.maximum(a.max(2), 1)
bot = Lc[-10:, :]; botsat = sat[-10:, :]
res['pens_bottom'] = dict(
    dark_frac=round(float((bot < 180).mean() * 100), 1),
    green_frac=round(float(((botsat > 0.15) & (bot < 230)).mean() * 100), 1),
    L_min=round(float(bot.min()), 1), L_med=round(float(np.median(bot)), 1),
    rowL=[round(float(np.median(Lc[i])), 1) for i in range(H - 12, H)])
a, H, W = load('_raw/pens.jpg')
Lc = L(a)
res['pens_raw_bottom'] = dict(dark_frac=round(float((Lc[-10:, :] < 180).mean() * 100), 1),
                              L_med=round(float(np.median(Lc[-10:, :])), 1))

# ---------- 5) organizer：上/下缘接触性质 ----------
a, H, W = load('_cand/organizer.jpg')
Lc = L(a)
res['org_edges'] = dict(
    top8_darkfrac=round(float((Lc[:8, :] < 200).mean() * 100), 1),
    bot8_darkfrac=round(float((Lc[-8:, :] < 200).mean() * 100), 1),
    bot8_Lmin=round(float(Lc[-8:, :].min()), 1),
    bot_rows_L=[round(float(np.median(Lc[i])), 1) for i in range(H - 8, H)])
a, H, W = load('_raw/organizer.jpg')
Lc = L(a)
res['org_raw_bottom'] = dict(darkfrac=round(float((Lc[-8:, :] < 200).mean() * 100), 1),
                             L_med=round(float(np.median(Lc[-8:, :])), 1))

# ---------- 6) earphone_d：左右触边像素 + 背景纵向渐变 ----------
a, H, W = load('_cand/earphone_d.jpg')
Lc = L(a)
res['epd_edges'] = dict(
    left6_darkfrac=round(float((Lc[:, :6] < 180).mean() * 100), 1),
    right6_darkfrac=round(float((Lc[:, -6:] < 180).mean() * 100), 1),
    top6_frac=round(float((Lc[:6, :] < 220).mean() * 100), 1),
    bot6_frac=round(float((Lc[-6:, :] < 220).mean() * 100), 1),
    rowL_gradient=[round(float(np.median(Lc[i])), 1) for i in range(0, H, 100)])

# ---------- 7) coffee_b：底缘 + 暖棕占比 ----------
a, H, W = load('_cand/coffee_b.jpg')
Lc = L(a)
sat = (a.max(2) - a.min(2)) / np.maximum(a.max(2), 1)
warm = (sat > 0.15) & (Lc < 200)
res['coffb_bottom'] = dict(
    bot6_frac=round(float((Lc[-6:, :] < 220).mean() * 100), 1),
    warm_pct=round(float(warm.mean() * 100), 2),
    rowL_gradient=[round(float(np.median(Lc[i])), 1) for i in range(0, H, 100)])

with open(os.path.join(BASE, '_v2_verify.json'), 'w', encoding='utf-8') as f:
    json.dump(res, f, ensure_ascii=False, indent=1)
print(json.dumps(res, ensure_ascii=False, indent=1)[:3500])
