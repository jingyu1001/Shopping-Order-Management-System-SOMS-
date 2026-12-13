# 阶段一任务单 · dev-2 · 前台外壳与页面

> 发布：lead ｜ 2026-12-13 ｜ 上游：布局设计 v1.0（§2 令牌/§3 外壳/§5 页面）、线框稿 docs/design/wireframes/（制作中，以布局文档为准）、阶段一_总览与文件边界.md
> 边界：只动 `src/layouts/FrontLayout.vue`、`src/views/front/**`、`src/assets/styles/front.css`（如需）；不 git commit；注释简体中文。

## 1. 目标
按设计师布局实现前台外壳与页面**静态结构+设计令牌**（阶段一不做真实业务数据流）。风格硬约束：白/浅灰底+单一主色 #3D6B99，**禁止渐变/彩色投影/花哨多色**，令牌一律取 var(--*)，禁止私自定义彩色值。

## 2. 交付文件（9 个 front 视图必须全部建出，路由懒加载路径见总览 §2）
1. `FrontLayout.vue`（布局 §3.1）：64px 白底吸顶顶栏（Logo 占位文字 SOMS+站名、首页链接、分类下拉占位、240px 搜索框 UI、购物车图标+徽标 0、用户菜单：未登录显示「登录/注册」链接）；1200px 居中容器 router-view；单行灰字底栏。素材到位后替换 Logo（artist→designer→dev-3 放 public/assets/brand/）。
2. `Login.vue`（P01）：浅灰底全屏居中 400px 白卡片（1px 边框、8px 圆角）；Logo+「登录 SOMS」20px/600；用户名/密码输入+前端非空校验；通栏主按钮「登 录」；底部「没有账号？去注册」链接。**提交逻辑**：调 dev-3 的 api/auth.js login()（若未就绪则 import 占位函数），后端阶段二才有——失败时 ElMessage 显示错误即可，不做 mock 成功。支持 ?redirect= 回跳参数读取。
3. `Register.vue`（P02）：同构卡片；用户名（4~20 位字母数字下划线）/密码（6~20 位）/确认密码/昵称（可选）+即时校验（两次一致等）；提交同上预留接口调用；底部「已有账号？去登录」。
4. `Home.vue`（P03）：分类标签行（「全部」+4 分类，静态取自种子常量，标注 TODO 阶段二接 GET /api/categories）；4 列商品卡片栅格 gap16（8 个种子商品本地常量占位：方形灰色占位图+名 14px 单行省略+价格主色 20px/600，整卡 hover 一级阴影不上浮）；底部分页器 UI（静态 total=8）；**不做 banner/轮播**。
5. `ProductDetail.vue`/`Cart.vue`/`Checkout.vue`/`OrderList.vue`/`OrderDetail.vue`/`Profile.vue`：阶段一占位视图——页面标题+EmptyState（dev-3 组件，未就绪时用同文案简单占位 div）「该页面将在后续阶段实现」。路由可跳转、外壳正常即合格。

## 3. 协作时序
- dev-3 工程骨架先行（package.json/router/tokens.css/http.js）。骨架未就绪时你可先写视图文件，**最终构建由 dev-3 统一跑**；你自测以骨架就绪为前提。
- 种子商品常量放 `src/views/front/home-seeds.js`（你的边界内），字段与 schema.sql 种子一致（名/价/分类），图片字段留空走占位块。
- 线框稿与布局文档冲突时以布局文档令牌为准，差异报 designer 与 lead。

## 4. 自测与审批
- 纯写文件免申请。需浏览器看效果时：向 resource-mgr 申请 DQ（资源：5173 dev server+浏览器；与 dev-3 协调谁启动，同一时刻仅一名），批准后验证 /login、/register、/ 渲染与令牌色值，结束发【释放】。
- 自测记录 `docs/tasks/阶段一_dev-2_自测记录.md`；完成交 tester 抄送 lead。

## 5. 禁止
不做真实登录/加购/下单逻辑；不私自定义颜色/渐变；不动 dev-3/dev-1 边界文件；不 git commit。