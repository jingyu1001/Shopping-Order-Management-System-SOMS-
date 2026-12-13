# frontend/public/assets 素材目录约定

> 依据：布局设计 §8、阶段一任务单（dev-3）§2.13。素材由 artist 提供（免费可商用），
> 经 designer 确认后由 dev-3 复制入位；来源与许可记录在工作区 `assets/来源与许可.md`。
> 未到位前全站用灰色占位块（`.img-placeholder`），不阻塞开发。

## 目录与文件名（与 schema.sql / URL 约定完全一致）

| 目录 | 内容 | 访问 URL（5173 / 构建后均可直接访问） |
|---|---|---|
| `brand/` | A1 Logo：`logo.svg` / `logo.png`；A2 favicon：`favicon.png`（32×32）；A5 默认头像：`avatar-default.svg` | `/assets/brand/logo.svg` 等 |
| `products/` | A3 商品图 ×8（1:1 白底 jpg）：`earphone.jpg`、`keyboard.jpg`、`powerbank.jpg`、`cup.jpg`、`organizer.jpg`、`se-book.jpg`、`pens.jpg`、`coffee.jpg` | `/assets/products/earphone.jpg` 等（与 product.image_url 种子一致） |
| `empty/` | A4 空态插画 ×3（单色线稿 SVG）：`cart.svg`（空购物车）、`order.svg`（无订单）、`search.svg`（无搜索结果） | `/assets/empty/cart.svg` 等 |

## 入位状态（2026-12-13，dev-3 记录）

| 素材 | 状态 |
|---|---|
| A1 Logo（`brand/logo.svg` / `logo.png`） | ✅ 已入位（artist 自绘原创，designer 核验通过，lead 批准）；AdminLayout 侧栏已引用，`index.html` 无关 |
| A2 favicon（`brand/favicon.png` 32×32 / `favicon-16.png` 16×16） | ✅ 已入位；`index.html` 已指向，开发占位 favicon.svg 已删除 |
| A5 默认头像（`brand/avatar-default.svg`） | ✅ 已入位（designer 核验 PASS，lead 批准，2026-12-13）；个人中心/顶栏引用属 dev-2 边界，已知会 |
| A3 商品图 ×8（`products/`） | ⏳ artist 换图源重找中（仓库根 assets/products/ 现有 5/8，缺 cup/organizer/pens）；到位经 designer 核对后入位，文件名不得改 |
| A4 空态插画 ×3（`empty/cart.svg`、`order.svg`、`search.svg`） | ✅ 已入位（designer 核验 PASS，lead 批准，2026-12-13）；EmptyState 经 image prop 引用：空购物车=/assets/empty/cart.svg、无订单=/assets/empty/order.svg、无搜索结果=/assets/empty/search.svg |
| 来源与许可留痕 | ✅ artist 台账已落盘（2026-12-13），本 README 下方已复制留痕；权威台账以仓库根 `assets/来源与许可.md` 为准 |

## 规则

1. 商品图文件名**不得改名**（schema.sql 种子 image_url 指向这些路径）。
2. 放 `public/` 的素材不参与构建哈希，URL 稳定；`image_url` 一律写 `/assets/...` 绝对路径。
3. 空态插画到位后，`EmptyState` 组件通过 `image` prop 传入对应 URL 替换内置线稿。
4. 只入 designer 确认过的素材；禁止放入未经许可的素材；每个文件的来源/许可必须在工作区 `assets/来源与许可.md` 有记录。
5. `assets/_rejected/` 为拒收留档，**不得**入位本目录。

## 来源与许可留痕（复制自 artist 权威台账 `assets/来源与许可.md`，2026-12-13）

已入位 8 件均为 **artist 自绘原创，无外部素材**；作者=artist（SOMS 美术）；许可=本项目原创，可商用；获取日期=2026-12-13。
核验：vision-1 识图+像素实测通过（明细 `.tools/asset-verification.md`）；designer 规格核对通过。

| 入位文件 | 来源 | 许可 | 用途位置 |
|---|---|---|---|
| brand/logo.svg | 自绘原创（无 URL） | 本项目原创，可商用 | 前台顶栏 / 后台侧栏顶部 / 登录注册卡片品牌区 |
| brand/logo.png | 自绘原创（logo.svg 同几何栅格化，180×64 透明底） | 同上 | 同上（2x 备用） |
| brand/favicon.png | 自绘原创（logo 标记派生，32×32 透明底） | 同上 | 浏览器标签图标 |
| brand/favicon-16.png | 自绘原创（16×16 透明底） | 同上 | 浏览器标签小图标 |
| brand/avatar-default.svg | 自绘原创（64×64 单色人形） | 同上 | 个人中心 / 顶栏用户菜单默认头像 |
| empty/cart.svg | 自绘原创（160×120 单色线稿） | 同上 | P05 空购物车空态 |
| empty/order.svg | 自绘原创（160×120 单色线稿） | 同上 | P07 无订单空态 |
| empty/search.svg | 自绘原创（160×120 单色线稿） | 同上 | P03 搜索无结果空态 |

商品图 ×8：重找中（总监裁定白底棚拍无商标），合格后逐张登记台账、经 designer 核对再入位，届时本表追加。