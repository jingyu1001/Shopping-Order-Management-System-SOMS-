# 阶段一 · 前台页面静态验收记录（dev-2 交付）

> 验收人：tester ｜ 日期：2026-12-13 ｜ 依据：测试计划 v0.2、任务单 dev-2、布局设计 v1.0（§2/§3.1/§5）、总览 §4 锚点 4 前端部分、CR-04（schema v1.1）
> 交付方：dev-2（自测记录 `docs/tasks/阶段一_dev-2_自测记录.md`，浏览器自测 DQ-20261213-0002 已释放，15/15 PASS）
> 性质：**静态验收（读代码 + 纯构建 + grep，全部免申请项）**；浏览器动态复测按总览 §5 待三人交付后统一 DQ 窗口执行。
> 结论先行：**静态验收通过（含 CR-04 同步复核），缺陷 0（P0/P1/P2=0）**。

## 1. 交付物完整性（12/12 文件已逐一读审，均在 dev-2 边界内）

FrontLayout.vue、Login.vue、Register.vue、Home.vue、home-seeds.js、ProductDetail/Cart/Checkout/OrderList/OrderDetail/Profile.vue（6 占位）、front.css。
- 外壳符合布局 §3.1：64px 吸顶顶栏（Logo img 28px+站名/首页/分类下拉/240px 搜索·按钮单行/徽标静态 0/登录注册链接+已登录头像昵称下拉含管理员「进入后台」）、1200px border-box 容器（内容 1152）、单行灰字底栏 ✓
- P01/P02：400px border-box 白卡片、1px 边框 8px 圆角、非空/格式即时校验、真实 api/auth 调用不 mock 成功、失败拦截器统一提示、loading finally 复位、redirect 回跳防开放重定向（以 / 开头且非 //）、ADMIN→/admin ✓
- P03：分类标签（全部+4）URL query 同步、搜索回显+结果数、4 列 gap16 栅格（卡片 276px 口径）、hover 一级阴影不上浮（transition 仅 box-shadow/border-color，无 transform）、分页静态 total=8、空态 search.svg「换个关键词试试」、无 banner/轮播 ✓；TDZ 修复在案（page 先于 immediate watch 声明）✓
- 6 占位视图：标题+EmptyState「该页面将在后续阶段实现」，Cart/OrderList 配 A4 插画 ✓
- 注释全简体中文；颜色全 var(--*)；图标仅 ArrowDown（架构 §2 裁定用途内）✓

## 2. tester 独立复核（免申请项）

| 项 | 方法/证据 | 结果 |
|---|---|---|
| 禁令扫描 | grep `gradient / #hex / rgb(a) / hsl(a) / console\.` 于 front 视图+FrontLayout+front.css | ✅ **0 命中**（独立复跑，与 dev-2 自测一致） |
| 令牌交叉核对 | 提取 dev-2 全部 `var(--*)` 引用共 **27 个**，逐一对照 tokens.css 定义 | ✅ **未定义 0 个** |
| 统一构建 | tester 独立 `npm run build` 两次（CR-04 同步前 7.45s / 同步后 **6.66s**）均 ✓；日志 `docs/test/reports/npm-build-tester.log`；dist 素材随构建复制（brand/logo.svg、empty/search.svg 抽查存在） | ✅ 通过（SM-F01 判定通过） |
| JS 语法 | `node --check home-seeds.js` exit=0 | ✅ |
| 素材引用存在性 | brand/logo.svg、brand/avatar-default.svg、empty/{search,cart,order}.svg 均在 frontend/public/assets/ | ✅（商品图 5/8 待 artist，lead 裁定灰占位口径不阻塞） |
| 种子对照 schema **v1.1** | 分类 4/4 一致；商品 8/8 名/价/分类一致（**含 CR-04 后 id=4「简约运动水壶 750ml」**，price 59.9/图路径不变）；imageUrl 留空走占位 | ✅ |
| CR-04 同步闭环 | home-seeds.js id=4 已改新文案+注释；grep「保温杯」于 frontend/src **0 残留**；自测记录 §4 第 5 条登记完整 | ✅ 关闭 |

## 3. 对 dev-2 浏览器自测（15/15）的采信与代码级佐证

- B1~B3/B5~B15：DQ-0002 内证据完整（尺寸/色值/行为断言+截图），与代码走查一致，采信；tester 将在联合窗口独立抽测（不重复全量）。
- **B4 首跑 FAIL→定向复测 PASS**：原因认定为测试脚本问题（无头 focus/blur 怪癖 + 期望全清口径错），非实现缺陷——tester 代码级核对规则链（用户名 `^[A-Za-z0-9_]{4,20}$`、密码 min6/max20、确认密码 validator+watch 联动重校验、昵称 max30）与 s1~s6 预期完全吻合，**采信，不计缺陷**。
- B9 临时 token：SOMSTEST- 前缀、纯前端 localStorage、测后清除、无写库——符合数据纪律 ✓。
- 截图证据存在：login.png / register.png / home.png（11:23，**摄于 CR-04 之前**，home.png id=4 显示旧文案属时间序差异，自测记录已如实注明，非缺陷）；联合窗口复测以 **schema v1.1 新文案**为断言口径。视觉核验如需识图由 lead 召 vision-1（tester 主模型纯文本）。

## 4. 观察项（非缺陷）

| 编号 | 内容 | 处置 |
|---|---|---|
| O-01 | 构建 >500kB chunk 警告（element-plus 828kB 全量引入固有体积）| dev-3 已 manualChunks 拆分并如实记录，未改限额掩盖；阶段一不阻塞，阶段五可评估按需引入（P3 建议级） |
| O-02 | home.png 为 CR-04 前截图 | 已注明时间序；联合窗口动态复测覆盖新文案，无需重拍自测截图 |

## 5. 冒烟项判定汇总（前端 dev-2 部分）

| 编号 | 项 | 判定 |
|---|---|---|
| SM-F01 | 前端可构建 | ✅ 通过（tester 独立复跑×2） |
| SM-F02 | dev server 可启动 | ⏳ 待联合 DQ 窗口 |
| SM-F03 | 布局外壳渲染 | ⏳ 待联合窗口（代码走查符合布局；dev-2 B5 已实证，tester 抽测） |
| SM-F04 | 登录页渲染 | ⏳ 待联合窗口（同上，B1~B3 采信） |
| SM-F05 | 首页占位渲染 | ⏳ 待联合窗口（B6/B7 采信；**id=4 断言用新文案**） |
| SM-F06 | 路由基础行为（守卫/404） | ⏳ 待联合窗口（B10 采信；404 兜底属 dev-3 路由，联合窗口验） |

## 6. 结论与下一步

1. **dev-2 前台页面静态验收通过**：任务单锚点免申请可验项全过；缺陷 0；CR-04 同步闭环；观察项 2 条不阻塞。
2. 浏览器动态复测待 dev-3 正式交付后统一 DQ 窗口执行（SM-F02~F06 + B 项抽测 + 前后端集成冒烟：后端启动后登录失败提示路径变化等）。
3. 基线快照已按 CR-04 更新口径（行数/结构/哈希不变；产品名以 schema v1.1 为准）。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项（读代码/纯构建/grep/只读），未启动 dev server、未写库。*
