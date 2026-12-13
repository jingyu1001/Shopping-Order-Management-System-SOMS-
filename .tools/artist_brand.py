# -*- coding: utf-8 -*-
"""artist 自绘品牌件：logo.svg / logo.png / favicon.png / favicon-16.png
单色 #3D6B99，几何购物袋标记 + SOMS 字标。SVG 与 PNG 同一套几何参数。
"""
import math, os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BRAND = os.path.join(ROOT, "assets", "brand")
os.makedirs(BRAND, exist_ok=True)

BLUE = (61, 107, 153, 255)  # #3D6B99
S = 4  # 超采样倍数
H = 64
FONT = r"C:\Windows\Fonts\arialbd.ttf"

font_s = ImageFont.truetype(FONT, 36 * S)
text_len = font_s.getlength("SOMS") / S
W = int(math.ceil(68 + text_len + 6))

# ---- logo.svg（与 PNG 同几何）----
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} 64" width="{W}" height="64">
  <!-- SOMS 站点 Logo：单色 #3D6B99，购物袋+订单线几何标记 + SOMS 字标。自绘原创 -->
  <g fill="none" stroke="#3D6B99" stroke-width="4" stroke-linecap="round" stroke-linejoin="round">
    <path d="M22 22 v-4 a10 10 0 0 1 20 0 v4"/>
    <rect x="10" y="22" width="44" height="34" rx="6"/>
    <path d="M20 34 h24" stroke-width="3.5"/>
    <path d="M20 44 h16" stroke-width="3.5"/>
  </g>
  <text x="68" y="45" font-family="Arial, Helvetica, sans-serif" font-size="36" font-weight="700" fill="#3D6B99">SOMS</text>
</svg>
'''
with open(os.path.join(BRAND, "logo.svg"), "w", encoding="utf-8") as f:
    f.write(svg)


def draw_mark(d, s, lines=2):
    """购物袋标记（64x64 坐标系），s 为缩放倍数；lines=1 用于 16px 防糊"""
    w4, w35 = 4 * s, 3.5 * s
    d.arc([22 * s, 8 * s, 42 * s, 28 * s], 180, 360, fill=BLUE, width=int(w4))
    d.line([(22 * s, 18 * s), (22 * s, 22 * s)], fill=BLUE, width=int(w4))
    d.line([(42 * s, 18 * s), (42 * s, 22 * s)], fill=BLUE, width=int(w4))
    d.rounded_rectangle([10 * s, 22 * s, 54 * s, 56 * s], radius=6 * s,
                        outline=BLUE, width=int(w4))
    d.line([(20 * s, 34 * s), (44 * s, 34 * s)], fill=BLUE, width=int(w35))
    if lines >= 2:
        d.line([(20 * s, 44 * s), (36 * s, 44 * s)], fill=BLUE, width=int(w35))


# ---- logo.png（透明底，高 64）----
img = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
draw_mark(d, S)
d.text((68 * S, 45 * S), "SOMS", font=font_s, fill=BLUE, anchor="ls")
img = img.resize((W, H), Image.LANCZOS)
img.save(os.path.join(BRAND, "logo.png"))

# ---- favicon.png 32x32 / favicon-16.png 16x16（仅标记）----
fav = Image.new("RGBA", (64 * S, 64 * S), (0, 0, 0, 0))
draw_mark(ImageDraw.Draw(fav), S)
fav.resize((32, 32), Image.LANCZOS).save(os.path.join(BRAND, "favicon.png"))
fav16 = Image.new("RGBA", (64 * S, 64 * S), (0, 0, 0, 0))
draw_mark(ImageDraw.Draw(fav16), S, lines=1)
fav16.resize((16, 16), Image.LANCZOS).save(os.path.join(BRAND, "favicon-16.png"))

print("BRAND_OK", W, "x", H,
      {n: os.path.getsize(os.path.join(BRAND, n)) for n in
       ("logo.svg", "logo.png", "favicon.png", "favicon-16.png")})
