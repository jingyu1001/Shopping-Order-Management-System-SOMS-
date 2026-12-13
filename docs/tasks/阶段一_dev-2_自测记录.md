# 阶段一自测记录 · dev-2 · 前台外壳与页面

> 任务单：`docs/tasks/阶段一_任务单_dev-2_前台页面.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：布局设计 v1.0（§2 令牌/§3.1 外壳/§5 P01~P03）、线框稿 login/register/home.html（含 designer 2026-12-13 修正）、阶段一_总览与文件边界.md
> 状态：**全部完成 ✅**（静态自测 + 统一构建 + 浏览器自测 15/15 通过）
> 调试审批：DQ-20261213-0002（11:16 批准，11:25 释放受理，实际占用约 9 分钟，未超期限、无违规——以 resource-mgr 调度时钟实测为准；我此前自报 11:32 系时间估计偏差，已按实测更正）

## 1. 交付文件清单（12 个，均在 dev-2 边界内）

| # | 文件 | 说明 |
|---|---|---|
| 1 | `frontend/src/layouts/FrontLayout.vue` | 前台外壳：64px 白底吸顶顶栏（A1 Logo img 高 28px+站名 / 首页链接 / 分类下拉占位 / 240px 搜索框·按钮单行 / 购物车徽标静态 0 / 未登录「登录/注册」链接、已登录 A5 头像+昵称下拉含管理员「进入后台」）+ 1200px 居中容器（border-box，内容 1152px）router-view + 单行灰字底栏 |
| 2 | `frontend/src/views/front/Login.vue` | P01：浅灰底全屏居中 400px 白卡片（border-box 外宽恰 400、1px 边框 8px 圆角）；A1 Logo；非空校验；调 `api/auth.js login()`，失败由拦截器 ElMessage，不 mock 成功；`?redirect=` 回跳（仅站内路径，防开放重定向）；ADMIN→/admin |
| 3 | `frontend/src/views/front/Register.vue` | P02：同构卡片；用户名 4~20 位字母数字下划线 / 密码 6~20 位 / 确认密码联动校验 / 昵称可选≤30；调 `register()` 成功跳 /login |
| 4 | `frontend/src/views/front/Home.vue` | P03：分类标签行（全部+4 分类，本地过滤+URL query 同步）；搜索回显+结果数；4 列 gap16 商品卡片栅格（**卡片 276px**，方形灰占位图+名 14px 单行省略+价格主色 ¥12px/数字 20px/600）；hover 一级阴影不上浮；分页器静态 total=8；无结果 EmptyState+search.svg「换个关键词试试」；无 banner/轮播 |
| 5 | `frontend/src/views/front/home-seeds.js` | 种子常量：4 分类 8 商品，名/价/分类与 schema.sql v1.1 种子一致（CR-04 已同步）；imageUrl 留空走占位块；TODO 阶段二接 API |
| 6 | `frontend/src/views/front/ProductDetail.vue` | P04 占位：标题「商品详情」+ EmptyState「该页面将在后续阶段实现」 |
| 7 | `frontend/src/views/front/Cart.vue` | P05 占位：标题「购物车」+ EmptyState + cart.svg 插画 |
| 8 | `frontend/src/views/front/Checkout.vue` | P06 占位：标题「确认订单」+ EmptyState |
| 9 | `frontend/src/views/front/OrderList.vue` | P07 占位：标题「我的订单」+ EmptyState + order.svg 插画 |
| 10 | `frontend/src/views/front/OrderDetail.vue` | P08 占位：标题「订单详情」+ EmptyState |
| 11 | `frontend/src/views/front/Profile.vue` | P09 占位：标题「个人中心」+ EmptyState |
| 12 | `frontend/src/assets/styles/front.css` | 登录/注册同构卡片共享样式（border-box、A1 logo-img、通栏主按钮、表单标签），全令牌 |

## 2. 静态自测（纯编译免申请 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | `@vue/compiler-sfc` parse + compileScript + compileTemplate，10 个 .vue（修正后复跑 2 次） | **10/10 PASS** |
| JS 语法 | `node --check home-seeds.js` | **OK** |
| 渐变/私自彩色/console | grep `gradient / #hex / rgb(a) / hsl(a) / console\.`（front 视图+FrontLayout+front.css） | **0 命中**（颜色全 var(--*)，白字取 --bg-surface 令牌） |
| 统一构建 | dev-3 执行 `npm run build`（vite 6.4.6，1533 模块） | **首跑即过，零集成问题**；含我 5 项最新修正的复跑亦 ✅（6.71s，dev-3 回报） |

修复记录：Home.vue 初版 `immediate: true` watch 引用其后声明的 `page`（TDZ），已调整声明顺序。

## 3. 浏览器自测（DQ-20261213-0002，Edge 无头 + CDP，零新依赖 ✅ 15/15）

环境：1440×900 视口；5173 dev server（我启动）；后端 8080 未启动（按申请不启动、不写库）。

| # | 检查项 | 结果 | 关键证据 |
|---|---|---|---|
| B1 | /login 渲染 | ✅ | 卡片外宽 400px、圆角 8px、1px solid 边框、白底、页底 rgb(245,246,248)、Logo img 加载成功高 40px、标题「登录 SOMS」、主按钮「登 录」rgb(61,107,153) 高 40px、静态无阴影 |
| B2 | 空提交校验 | ✅ | 内联红字「请输入用户名/请输入密码」rgb(192,86,79)；未发出 /api/auth/login 请求（performance 计数 0） |
| B3 | 登录失败提示 | ✅ | ElMessage error「网络异常，请确认后端服务已启动（8080）」；loading 复位；停留 /login；不 mock 成功 |
| B4 | 注册即时校验 | ✅（定向复测） | 见下方 B4 说明；s1~s6 全对 |
| B5 | 首页外壳 | ✅ | 顶栏 64px sticky 白底 1px 下边框；容器 max 1200；Logo img 高 28px；底栏单行灰字；未登录「登录/注册」链接；徽标 0 主色底；搜索框 240px；首页导航激活 |
| B6 | 分类标签+栅格 | ✅ | 5 标签（全部+4 分类）激活主色+浅主色底；8 卡 4 列 gap16；白底 1px 边框 6px 圆角静态无阴影；名「无线蓝牙耳机」单行省略；价 ¥12px+199.00 20px/600 主色；占位图 1:1 灰底；分页器在；首卡链接 /product/1 |
| B7 | 过滤/搜索/叠加/空态 | ✅ | 点「数码电子」→3 件 URL categoryId=1；搜「耳机」→1 件+回显「关键词「耳机」 · 共 1 件结果」；categoryId=2&keyword=耳机→0 件空态 search.svg+「换个关键词试试」；顶栏回车搜「键盘」→1 件「机械键盘 87 键」 |
| B8 | 卡片 hover | ✅ | hover 阴影 rgba(31,35,41,.06) 0 1px 3px、边框微深 rgb(201,216,230)、transform none 不上浮、底色不变；移开后阴影复原 none |
| B9 | 6 占位视图+已登录外壳 | ✅ | 6 页标题正确+EmptyState 文案+外壳齐全；临时本地 token（SOMSTEST- 前缀，仅前端渲染检查，测后已清除）下昵称「演示顾客」+A5 头像显示 |
| B10 | 未登录守卫 | ✅ | /cart /checkout /orders /orders/1 /profile /admin 全部跳 /login?redirect=原路径 |
| B11 | 令牌底色/无渐变 | ✅ | / 与 /login 全元素 backgroundImage 渐变扫描 0 命中；body 底 rgb(245,246,248) |
| B12 | 登录注册互链 | ✅ | /login→/register→/login |
| B13 | 搜索按钮单行（lead 修正项 1） | ✅ | white-space nowrap、高 32px、无溢出、输入框 flex:1 min-width:0 |
| B14 | 卡片 276px 口径（lead 修正项 2） | ✅ | 卡片宽 276px、栅格内容 1152px、容器 border-box max 1200 左右 padding 24 |
| B15 | 运行时颜色纪律（lead 修正项 3） | ✅ | / /login /register 全元素 color/bg/border 色值审计：全部 ∈ 令牌/EP 主题色板或近中性（通道差≤12），违规色 0 |

**B4 说明（首跑 FAIL → 定向复测 PASS，实现无缺陷）**：
- 首跑失败原因有二，均为测试脚本问题：① 无头模式下 `el.focus(); el.blur()` 不保证触发 blur，改为直接派发 `FocusEvent('blur')`（与真实用户交互同一 Vue 监听路径）；② 断言 `e4count===0` 口径错误——当时用户名 'ab' 与未重新 blur 的密码错误**合理保留**，不应期望全清。
- 定向复测证据（s1~s6）：s1 用户名格式错「4~20 位字母、数字、下划线」；s2 密码长度错「密码长度 6~20 位」；s3 两次不一致「两次输入的密码不一致」；s4 确认密码修好后**该项错误清除**（其余未修项合理保留）；s5 全部修好后错误全清（[]）；s6 改密码后确认密码**不 blur 自动联动重校验**出现不一致。结论：注册校验实现完全正确。

截图证据：`docs/tasks/阶段一_dev-2_自测截图/login.png`、`register.png`、`home.png`（1440 视口整页；home.png 摄于 CR-04 前，id=4 显示旧文案属时间序差异）。
原始结果 JSON：`docs/tasks/阶段一_dev-2_浏览器自测结果.json`（15 项明细，已从临时目录持久存档）。

## 4. 修正同步日志（2026-12-13，lead/designer/dev-3 通知）

1. **搜索按钮单行**（vision-1 抽查→designer 修线框→lead 同步）：`.front-search` 输入框 flex:1 min-width:0，按钮 flex:none + white-space:nowrap。B13 验证通过。
2. **卡片 276px 口径**：根因＝index.html 无全局 box-sizing reset，容器 content-box 会算成 288px；我边界内显式 border-box（容器/外壳/卡片/占位图/分类标签/auth 卡片），容器内容 1152 → (1152-48)/4=276。B14 验证通过。
3. **颜色纪律**：静态 grep + 运行时全色板审计双保险，0 违规。B15 验证通过。designer 新增 --border-strong/--bg-subtle 令牌本阶段未用到，不依赖。
4. **素材入位引用**（dev-3 通知）：A1 Logo（顶栏 28px/登录注册卡片 40px）、A4 空态（Home search.svg、Cart cart.svg、OrderList order.svg）、A5 默认头像（顶栏用户菜单 24px）。商品图 8 张未齐（缺 cup/organizer/pens），首页卡片按任务单继续灰占位不阻塞。
5. **CR-04 种子文案同步**（architect 知会 schema v1.1，lead 裁定只改 name）：home-seeds.js id=4「简约保温杯 500ml」→「简约运动水壶 750ml」，price 59.9/图路径不变，不补 description（占位常量保持最小）。node --check 复验 OK，src 内旧文案零残留。注：home.png 截图摄于 CR-04 之前，id=4 卡片显示旧文案，属时间序差异非缺陷；未动库（重跑建库由 dev-1 在联合 DQ 窗口执行）。

## 5. 契约对齐记录（与 dev-3，send_message 确认 + 代码核对）

- tokens.css：§2.1 基础令牌名与 wf.css 一致 + §2.6 --el-* 映射 + 间距/字号/外壳尺寸令牌；全局助手类 .page-title / .content-card / .img-placeholder 已复用。
- http.js：code=200 resolve 整个 Result{code,msg,data}；非 200 拦截器 ElMessage+reject，组件 catch 不重复弹错；401 自动清 token 跳登录；网络错误友好提示（B3 实证）。
- user store：`setLogin({token,userInfo})`、getter isLoggedIn/isAdmin/nickname。**role 口径已定稿**（architect 经 lead 授权，架构 v1.2 §7.1）：DB 维持 TINYINT 0/1，JWT/VO/前端一律字符串 'CUSTOMER'/'ADMIN'，store 为唯一归一化点，isAdmin=role==='ADMIN'；组件/守卫只消费 store。我的 Login.vue/FrontLayout.vue 本就只读 store.isAdmin（无自行数值判断）；`data.userInfo || data.user` 字段名兜底按 dev-3 知会保留至阶段二任务单内收敛。
- EmptyState：prop description + 可选 image + 默认插槽（已用）。
- 路由：14 条固定懒加载路径；requiresAuth=cart/checkout/orders/orders/:id/profile；/admin/** 需 ADMIN（B10 实证）。
- api/auth.js 注释字段名已由 dev-3 统一为 userInfo；Login.vue 保留 `data.userInfo || data.user` 双兼容作阶段二防御。

## 6. 阶段一已知限制（按任务单属预期，非缺陷）

- 登录/注册/加购/下单无真实业务流（后端阶段二实现）；提交必然失败并友好提示，不 mock 成功。
- 首页分类/商品为本地种子静态过滤；分页器静态 total=8；购物车徽标静态 0。
- 商品图素材未齐（5/8），首页卡片灰占位；Logo/空态/头像已入位并引用。
- 图标仅用 ArrowDown（下拉箭头），符合架构 §2 对 icons 包「限后台菜单图标与下拉箭头」的裁定。
- B9 用临时本地 token 仅为占位视图渲染检查（SOMSTEST- 前缀纪律，纯前端 localStorage，测后清除，无写库）。