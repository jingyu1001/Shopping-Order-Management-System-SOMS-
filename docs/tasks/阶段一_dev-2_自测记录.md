# 阶段一自测记录 · dev-2 · 前台外壳与页面

> 任务单：`docs/tasks/阶段一_任务单_dev-2_前台页面.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：布局设计 v1.0（§2 令牌/§3.1 外壳/§5 P01~P03）、线框稿 login/register/home.html、阶段一_总览与文件边界.md
> 状态：**静态自测已完成；浏览器自测待 DQ 批准后执行**（排队中，预计 DQ-20261213-0002）

## 1. 交付文件清单（12 个，均在 dev-2 边界内）

| # | 文件 | 说明 |
|---|---|---|
| 1 | `frontend/src/layouts/FrontLayout.vue` | 前台外壳：64px 白底吸顶顶栏（Logo 占位文字 SOMS+站名 / 首页链接 / 分类下拉占位 / 240px 搜索框 / 购物车徽标静态 0 / 未登录「登录/注册」链接、已登录昵称下拉含管理员「进入后台」）+ 1200px 居中容器 router-view + 单行灰字底栏 |
| 2 | `frontend/src/views/front/Login.vue` | P01：浅灰底全屏居中 400px 白卡片（1px 边框 8px 圆角）；非空校验；调 `api/auth.js login()`，失败由拦截器 ElMessage，不 mock 成功；`?redirect=` 回跳（仅站内路径，防开放重定向）；ADMIN→/admin |
| 3 | `frontend/src/views/front/Register.vue` | P02：同构卡片；用户名 4~20 位字母数字下划线 / 密码 6~20 位 / 确认密码联动校验 / 昵称可选≤30；调 `register()` 成功跳 /login |
| 4 | `frontend/src/views/front/Home.vue` | P03：分类标签行（全部+4 分类，本地过滤+URL query 同步）；搜索回显+结果数；4 列 gap16 商品卡片栅格（方形灰占位图+名 14px 单行省略+价格主色 ¥12px/数字 20px/600）；hover 一级阴影不上浮；分页器静态 total=8；无结果 EmptyState「换个关键词试试」；无 banner/轮播 |
| 5 | `frontend/src/views/front/home-seeds.js` | 种子常量：4 分类 8 商品，名/价/分类与 schema.sql v1.0 种子一致；imageUrl 留空走占位块；TODO 阶段二接 API |
| 6 | `frontend/src/views/front/ProductDetail.vue` | P04 占位：标题「商品详情」+ EmptyState「该页面将在后续阶段实现」 |
| 7 | `frontend/src/views/front/Cart.vue` | P05 占位：标题「购物车」+ 同上 |
| 8 | `frontend/src/views/front/Checkout.vue` | P06 占位：标题「确认订单」+ 同上 |
| 9 | `frontend/src/views/front/OrderList.vue` | P07 占位：标题「我的订单」+ 同上 |
| 10 | `frontend/src/views/front/OrderDetail.vue` | P08 占位：标题「订单详情」+ 同上 |
| 11 | `frontend/src/views/front/Profile.vue` | P09 占位：标题「个人中心」+ 同上 |
| 12 | `frontend/src/assets/styles/front.css` | 登录/注册同构卡片共享样式（auth-page/auth-card/brand/title/foot/通栏主按钮/表单标签），全令牌 |

## 2. 静态自测（纯编译免申请，已完成 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | `@vue/compiler-sfc` parse + compileScript + compileTemplate（bindingMetadata 联动），10 个 .vue 逐个编译 | **10/10 PASS** |
| JS 语法 | `node --check home-seeds.js`（package.json type=module） | **OK** |
| 渐变禁令 | grep `gradient`（front 视图 + FrontLayout + front.css） | **0 命中** |
| 私自彩色值禁令 | grep `#hex / rgb(a) / hsl(a)`（同上范围） | **0 命中**（颜色全部 var(--*)，白字取 --bg-surface 令牌） |
| console 残留 | grep `console\.`（同上范围） | **0 命中** |
| 中文注释 | 人工复查 | 全部简体中文注释 |

修复记录：Home.vue 初版 `immediate: true` 的 watch 回调引用了其后声明的 `page`（setup 同步执行会触发 TDZ ReferenceError），已把 page/pageSize/total 声明移到 watch 之前，复编译通过。

## 3. 浏览器自测（需 DQ 批准，待执行 ⏳）

申请已入队（11:12，队首；预计 DQ-20261213-0002）。前置：dev-3 统一 `npm run build` 通过。批准后按下表执行并回填结果：

| # | 检查项 | 预期 | 结果 |
|---|---|---|---|
| B1 | /login 渲染 | 浅灰底居中 400px 白卡片、1px 边框 8px 圆角、品牌字主色、通栏主按钮「登 录」 | 待执行 |
| B2 | /login 空提交 | 用户名/密码内联红字「请输入…」（功能色 --color-error），不发请求 | 待执行 |
| B3 | /login 填 demo/demo123 提交 | 后端未启动 → 拦截器网络错误友好提示，不 mock 成功、按钮 loading 复位 | 待执行 |
| B4 | /register 渲染与校验 | 同构卡片；用户名格式/密码长度/两次不一致即时红字；昵称可选 | 待执行 |
| B5 | / 首页外壳 | 64px 吸顶顶栏、1200px 容器、单行灰字底栏；未登录显示「登录/注册」 | 待执行 |
| B6 | / 分类标签+栅格 | 全部+4 分类；8 张卡片 4 列 gap16；灰占位图+名省略+价格主色；分页器 total=8 | 待执行 |
| B7 | 分类过滤/搜索 | 点「数码电子」→3 件；顶栏搜「耳机」→1 件+回显行；叠加可用；无结果空态文案 | 待执行 |
| B8 | 卡片 hover | 一级阴影+边框微深，不上浮不变色 | 待执行 |
| B9 | 占位视图跳转 | /product/1、/cart 等 6 页标题+EmptyState 文案正确、外壳正常 | 待执行 |
| B10 | 路由守卫 | 未登录访问 /cart、/orders、/profile、/admin → 跳 /login?redirect=原路径 | 待执行 |
| B11 | 令牌色值抽查 | getComputedStyle 抽查主色 #3D6B99、页面底 #F5F6F8；全页无 gradient | 待执行 |
| B12 | 登录/注册互链 | 「去注册」「去登录」跳转正确 | 待执行 |

## 4. 契约对齐记录（与 dev-3，send_message 已确认）

- tokens.css：§2.1 基础令牌名与 wf.css 一致 + §2.6 --el-* 映射 + 间距/字号/外壳尺寸令牌；全局助手类 .page-title / .content-card / .img-placeholder 已复用。
- http.js：code=200 resolve 整个 Result{code,msg,data}；非 200 拦截器 ElMessage+reject，组件 catch 不重复弹错；401 自动清 token 跳登录。
- user store：`setLogin({token,userInfo})`、getter isLoggedIn/isAdmin/nickname；isAdmin 兼容 role===1 与 'ADMIN'（阶段二前由 architect 定稿口径）。
- EmptyState：prop `description`（默认「该页面将在后续阶段实现」）+ 可选 image + 默认插槽。
- 路由：14 条固定懒加载路径；requiresAuth=cart/checkout/orders/orders/:id/profile；/admin/** 需 ADMIN。
- 遗留小项（已解决 ✅）：api/auth.js 注释 data 字段原写作 `user`，dev-3 已统一为 `userInfo`，与 setLogin 契约一致；Login.vue 保留 `data.userInfo || data.user` 双兼容作阶段二防御。

## 4.1 统一构建（dev-3 执行，免申请）

- `npm run build` ✅ 首跑即过（vite 6.4.6，1533 模块，6.23s），dev-2 边界 12 文件零集成问题。
- 主包 >500kB 警告：dev-3 已加 manualChunks 拆分（index 9.9kB / vue-vendor 116kB / element-plus 828kB，组件库全量固有体积，不阻塞）。

## 5. 阶段一已知限制（按任务单属预期，非缺陷）

- 登录/注册/加购/下单无真实业务流（后端阶段二实现）；提交必然失败并友好提示，不 mock 成功。
- 首页分类/商品为本地种子静态过滤；分页器静态 total=8；购物车徽标静态 0。
- Logo/商品图/空态插画素材未到位，一律灰色占位块与占位文字（artist→designer→dev-3 入位后替换）。
- 图标仅用 ArrowDown（下拉箭头），符合架构 §2 对 icons 包「限后台菜单图标与下拉箭头」的裁定。