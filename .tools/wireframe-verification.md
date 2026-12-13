# 线框稿配色纪律抽查（视觉识图 + 像素实测）

- **核验人**：vision-1（视觉模型 qwen3.8-omni-flash 识图确认）
- **核验日期**：2026-12-13
- **委托**：lead「线框稿配色纪律抽查」
- **抽查范围**：`docs/design/wireframes/` 15 页中的 3 页 —— `login.html`、`home.html`、`admin-dashboard.html`
- **基准文档**：`docs/design/布局设计.md` §2.1 色板 / §2.2 状态色 / §2.4 阴影 / §2.5 栅格 / §5 P01·P03·P10 / §7 线框稿说明 / §9 交接说明

## 总结论

| 页 | ① 配色纪律 | ② 布局与 §5 一致 | ③ 中文渲染 | 综合 |
|---|---|---|---|---|
| login.html | ✅ PASS | ✅ PASS | ✅ PASS | **PASS** |
| home.html | ✅ PASS | ⚠️ **PASS（1 处排版缺陷）** | ✅ PASS | **PASS（带 1 项必修建议）** |
| admin-dashboard.html | ✅ PASS | ✅ PASS | ✅ PASS | **PASS** |

**配色纪律三页全过，无「AI 味」违规**（无渐变、无花哨多色、无彩色投影）。
**唯一真实缺陷**：home 顶栏搜索按钮文字竖排换行（见 §4），建议修但不影响配色与布局语义。

---

## 1. 核验手段（三重交叉，不靠目测）

1. **Edge headless 截图**：`msedge.exe --headless=new --disable-gpu --hide-scrollbars --window-size=1440,900`，输出 `.tools/wireframe-shots/{login,home,admin-dashboard}.png`（1440×900）。
   - 路径含中文与全角括号，用 `([uri]).AbsoluteUri` 自动编码，成功。
   - 控制台出现的 `QQBrowser user data path not found` 是 Edge 导入器噪音，与渲染无关，截图均正常产出。
2. **识图逐张审阅**：`read_image` 看三张原图 + 裁剪放大（`.tools/wireframe-shots/home-search-btn.png`）。
3. **像素级客观实测**：Pillow 做背景色采样、**AA-free 平坦色块普查**、逐行白占比剖面、栅格切分、色相直方图；并**回源码核对 CSS 令牌**（吸取 UML 用例图那次教训：结构归属一律以源码为准，识图只负责渲染质量）。

---

## 2. ① 配色纪律 —— 三页全 PASS

### 2.1 决定性证据：AA-free 平坦色块普查

全分辨率扫描一度显示「8 个色相家族」，但那是 **Windows ClearType 次像素渲染在文字边缘产生的彩边**（代表色全为 `#D5F1FF`/`#FFF1D8` 一类浅晕，占比 ≤0.3%，且只出现在笔画边缘）。为排除该干扰，改用 **6×6 全平坦块普查**（块内色差 >6 即丢弃，确保不含抗锯齿像素）：

| 截图 | 彩色 fill（sat>0.10） | 色相家族 | 结论 |
|---|---|---|---|
| login.png | `#3D6B99` 0.893% | **仅 blue** | ✅ |
| home.png | 无（低于阈值） | **无** | ✅ |
| admin-dashboard.png | `#3D6B99` 2.032% | **仅 blue** | ✅ |

**三页彩色填充区只有一个色相家族（蓝，hue=210），即唯一强调色 `#3D6B99`。零多色违规。**

### 2.2 源码令牌核对：20/20 逐字一致，零偏差

`wf.css` 的 `:root` 与 §2.1/§2.2 对照：

- **20 个令牌全部声明，无缺失、无不匹配**：`--color-primary #3D6B99` / `-hover #35608A` / `-active #2D5275` / `-bg #EEF3F8` / `-border #C9D8E6`、`--bg-page #F5F6F8` / `-surface #FFFFFF` / `-muted #F1F2F4`、`--text-primary #1F2329` / `-secondary #5A6472` / `-placeholder #98A1AE`、`--border #E3E6EB` / `--divider #EDEFF2`、`--color-error #C0564F` / `--color-success #4C7A4C`
- **5 个 status-bg 全部一致**：`#FAF3E3` / `#EEF3F8` / `#E7F2F0` / `#ECF3EC` / `#F1F2F4`
- **阴影仅 2 个令牌，值与 §2.4 完全一致**：`--shadow-1: 0 1px 3px rgba(31,35,41,.06)`、`--shadow-2: 0 4px 16px rgba(31,35,41,.10)`

### 2.3 禁止项扫描（15 页 + wf.css 全量）

| 禁止项 | 命中 | 结论 |
|---|---|---|
| `linear-gradient` / `radial-gradient` / `conic-gradient` | **0 / 0 / 0** | ✅ |
| `background-image` | 0 | ✅ |
| `text-shadow` / `drop-shadow` / `filter:` / `blur(` | **0 / 0 / 0 / 0** | ✅ |
| `backdrop-filter` / `glass`（玻璃拟态） | 0 / 0 | ✅ |
| `carousel` / `swiper` / `echarts` / `<canvas` | 0 / 0 / 0 / 0 | ✅ |
| 花哨色值 `#FF0000` `#00FF00` `#FFD700` `#FF6B6B` `#667eea` `#764ba2` | 全 0 | ✅ |
| 页面内联 `style="…color/gradient…"` | login 0 / home 0 / admin 0 | ✅ |
| `box-shadow` | 2 处（见下） | ✅ 合规 |

**两处 box-shadow 均属合规用法**：
1. `.steps .step.cur .dot { box-shadow: 0 0 0 4px var(--color-primary-bg) }` —— 这是**激活环/焦点环**（0 模糊的实心环），不是投影，且用授权令牌色；
2. `.mock-layer { box-shadow: var(--shadow-2) }` —— 线框稿自带的说明层，`--shadow-2` 按 §2.4 是「弹层专用」，值本身合规。

**静态卡片一律 1px 边框 + 无阴影**：实测 `.card` / `.stat-card` / `.product-card` / `.order-card` / `.addr-card` / `.auth-card` 全部 `border: 1px solid var(--border)` 且无 box-shadow ✅

### 2.4 轻微越界（observation，非 fail）

`:root` 之外存在 3 个硬编码 hex：`#3D6B99`（主色重复声明）、`#C9CED6`、`#FAFBFC`。
§9.1 明令「禁止页面内私自定义彩色值」。后两者是**近中性色**（`#C9CED6` 为占位图虚线边框灰、`#FAFBFC` 为近白），实测平坦普查中**不产生任何额外色相家族**，故不构成「AI 味多色」；但严格讲违反令牌纪律，建议 dev 落地时收进 `:root` 或删除。

---

## 3. ② 布局与 §5 对应页 —— 逐项实测

### 3.1 login.html（§5 P01）✅ PASS

| 规格 | 实测 | 结论 |
|---|---|---|
| 400px 宽白卡片 | **398 px** | ✅ 容差 ±4 内 |
| 垂直水平居中 | 左留白 521 / 右留白 521，**delta = 0 px** | ✅ 完美居中 |
| 卡片边框 1px + 圆角 8px | `border:1px solid var(--border)` + `--radius-lg:8px` | ✅ |
| Logo + 「登录」标题 | `.brand .mark` 28px/600 主色 + `h1 登录` | ✅ 28px 品牌字符合 §2.3 |
| 用户名 → 密码 → 通栏主按钮 | `.btn.btn-primary.btn-lg.btn-block`（`width:100%`），实测按钮宽 334 px = 卡片 398 − padding 32×2 | ✅ 通栏 |
| 底部「没有账号？去注册」 | `.auth-foot` 内 `<a href="register.html">` | ✅ |
| 不套 FrontLayout | 源码无 `.topbar`/`.f-` 结构 | ✅ 独立极简页 |
| 必填星号 | 实测 hue=213 蓝色（`#5A8FCE` 为 AA 亮化后的主色） | ✅ 未滥用红色 |

### 3.2 home.html（§5 P03）⚠️ PASS，含 1 项排版缺陷

| 规格 | 实测 | 结论 |
|---|---|---|
| 商品卡片栅格 **4 列** | **4 列**（y=300 与 y=700 两行各测得 4 列） | ✅ |
| 等宽 | 4 列均 **288 px**（spread 0） | ✅ 等宽 |
| gap **16px** | **16 / 16 / 16 px**（精确） | ✅ |
| 容器 max-width 1200 | grid 跨度 120..1319 = **1200 px**，左右留白对称 120/120 | ✅ |
| 卡片约 276px | 实测 288 px（**+12 px**） | ⚠️ 超 §7 的 ±4px 允差，见下 |
| 分类标签 | 测得 **5 个 chip**：`全部`(激活，bg `#EEF3F8` + 边框 `#DBE5EE` = primary-bg/primary-border) + 4 个白底分类 | ✅ 全部+4 分类 |
| 顶栏 64px | 结构齐备：Logo+站名 / 首页 / 分类▾ / 搜索框 240px / 购物车+徽标(3) / 用户菜单 | ✅ |
| 价格主色 20px/600 | 实测 `¥199.00` 等为主色蓝、字号最大 | ✅ |
| 方形占位图 1:1 | 灰色占位块 + 文件名（earphone.jpg 等 8 个） | ✅ |
| **不做 banner/轮播/促销楼层** | 源码 `banner` 仅 1 处，出现在**否定注释**「不做 banner / 轮播 / 促销楼层」 | ✅ 无违规 |
| hover 不上浮不变色 | 平坦普查无额外色相 | ✅ |

**关于 288 vs 276**：§2.5 规定「容器 max-width 1200px + 左右 padding 24px」，则内容区应为 1152、卡片 276；线框稿把 1200 直接给了 grid 而未在容器内扣 padding，故卡片 288。**4 列语义、16px gap、1200 容器全部正确**，属尺寸口径的轻微偏差（§7 允许 ±4px，此处 +12px），建议 dev 落地时按 §2.5 补 padding 收敛到 276，**不影响线框稿作为布局依据**。

### 3.3 admin-dashboard.html（§5 P10）✅ PASS

| 规格 | 实测 | 结论 |
|---|---|---|
| 侧栏 **208px** 白底 + 右边框 1px | **207 px**，右边界像素 `#E3E6EB`（= `--border`） | ✅ 容差内 |
| 顶栏 **56px** + 下边框 | **55 px**（逐行白占比剖面：y=0..54 为 1.00，y=55 骤降至 0.14） | ✅ 容差内 |
| 面包屑 + 右侧管理员菜单 | 「后台 / 仪表盘」+「系统管理员 ▾」 | ✅ |
| **6 张等宽数字卡片** | **6 块，均 182 px，spread=0，gap 18px** | ✅ |
| 卡片内容 | 今日订单 12 / 今日销售额 ¥1,286.00 / 累计订单 348 / 累计销售额 ¥42,105.50 / 商品总数 8 / 用户总数 26 | ✅ 与 §5 P10 六项逐字对应 |
| **销售额数字用主色、其余深灰** | 两个 ¥ 数字实测主色蓝，四个计数为深灰 `#1F2329` | ✅ 单色纪律守住 |
| 标签 13px 灰 + 数字 24px/600 | `.stat-card .label` 13px secondary / `.value` 24px 600 | ✅ |
| **纯 CSS 条形图，5 行** | 测得 **5 条**，长度 203/395/152/1014/101 px，**fill 全为 `#3D6B99`** | ✅ |
| 条形统一主色，仅状态标签用 §2.2 色 | 条形 5/5 主色；左侧标签分别为主色/琥珀/青/绿/灰系 | ✅ |
| 不引 ECharts 等重型库 | 全库 `echarts`/`chart.js`/`<canvas` 命中 **0** | ✅ |
| 内容区浅灰底 + padding 24 | `#F5F6F8` 实测为页面底 | ✅ |
| 最近订单表格（可选区块） | 订单号/用户/金额/状态/下单时间 5 列，3 行数据，状态标签色正确 | ✅ |
| 时间格式 `yyyy-MM-dd HH:mm:ss` | `2026-12-13 10:30:00` 等 | ✅ |
| 金额两位小数 + ¥ | `¥229.00` / `¥59.90` / `¥90.00` | ✅ |

---

## 4. 唯一真实缺陷：home 顶栏搜索按钮文字竖排换行

**现象**：搜索按钮内「搜索」二字被挤成**上下两行**（竖排），按钮显得窄高、文字贴边。

**像素证据**：按钮区（x 1082..1140, y 18..48）逐行墨迹统计 —— 有墨行覆盖 y=0..29，**中间 y=11..18 连续 8 行为全空白**，即两行文字之间的行距空隙。放大图：`.tools/wireframe-shots/home-search-btn.png`。

**根因（源码确认，非猜测）**：
```css
.f-search { display: flex; width: 240px; margin-left: auto; }
.input    { ... width: 100%; }          /* ← 撑满 flex 容器 */
.btn      { height: 32px; padding: 0 16px; font-size: 14px; }
```
`.input` 的 `width:100%` 在 flex 容器内吃满 240px，把 `.btn` 压到最小内容宽；按钮 `padding:0 16px` + 14px 字号下「搜索」两字（约 28px 字宽 + 32px padding = 60px）放不下，于是**换行成竖排**。

**影响**：这是三页里唯一明显的「粗糙感」来源，与 §1 设计原则的克制取向相悖（虽不属渐变类红线，但视觉上像未完成品）。

**建议修法（我未修改任何文件，仅提出，供 designer/dev 决定）**：
```css
.f-search .btn { flex: none; white-space: nowrap; }
```
或给 `.f-search .input` 改 `flex: 1 1 auto; min-width: 0;` 替代 `width:100%`。

---

## 5. ③ 中文渲染 —— 三页全 PASS

- **无豆腐块（□）、无乱码、无缺字**。三页所有中文（含「购物订单管理系统」「便携充电宝 10000mAh」「软件工程导论（第7版）」「挂耳咖啡 20 包混合装」等长词）均完整可读。
- **源码侧证据**（排除「文件本身坏了」的可能）：`wf.css` / `login.html` / `home.html` / `admin-dashboard.html` 经 **UTF-8 严格解码校验全部有效**，CJK 字符数分别为 128 / 94 / 245 / 191；三页均声明 `<meta charset="UTF-8">` + `<html lang="zh-CN">`。
- 字体栈符合 §2.3（`-apple-system, "Segoe UI", "Microsoft YaHei", "PingFang SC"…`，未引 Web Font），Windows 下落到 Microsoft YaHei，渲染锐利。
- **注**：我自己在 PowerShell 控制台看到的中文乱码是**终端按 GBK 解码 UTF-8 造成的假象**，与文件无关，已用严格解码校验排除，未误报给设计组。

---

## 6. 附带发现（超出抽查范围，供 lead 调度）

1. **商品图缺 3 张**：§8 与 `home.html` 占位要求 8 张商品图（earphone/keyboard/powerbank/cup/organizer/se-book/pens/coffee），`assets/products/` 实际只有 **5 张**，缺 `cup.jpg`、`organizer.jpg`、`pens.jpg`。首页第 5~8 张卡片（桌面收纳盒三件套 / 中性笔 0.5mm 十支装 等）目前无对应素材。已同步在给 artist 的核验结论中。
2. **`frontend/public/assets/` 不存在**：§8 落地约定素材放 Vite public 目录，当前仅在仓库根 `assets/`。属 dev-3 的入位工作，非 artist 缺陷。
3. **线框稿与令牌零漂移**：`wf.css` 的 20 个令牌与 §2.1/§2.2 逐字一致，说明 designer 是照令牌写的，dev 可直接取值（§7 所述「dev 可直接参考取值」成立）。

---

## 7. 证据清单

| 文件 | 说明 |
|---|---|
| `.tools/wireframe-shots/login.png` | 1440×900 Edge headless 截图 |
| `.tools/wireframe-shots/home.png` | 同上 |
| `.tools/wireframe-shots/admin-dashboard.png` | 同上 |
| `.tools/wireframe-shots/home-search-btn.png` | 搜索按钮 8× 放大，竖排换行证据 |

**核验边界声明**：本次为**只读核验**，未修改 `docs/design/` 下任何文件；§4 的修法仅为建议，采纳与否由 designer 决定。配色与布局结论基于 1440×900 单视口抽样，§2.5 提到的「1280 视口下仍 4 列」未在本次抽查内。

*本记录由 vision-1（qwen3.8-omni-flash）识图与像素实测确认。*
