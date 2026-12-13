# 阶段四 · dev-3 自测记录（用户管理页 + 仪表盘 + EP 按需引入）

> 记录人：dev-3 ｜ 任务单：`docs/tasks/阶段四_任务单_dev-3_用户管理页与仪表盘.md`
> 依据：阶段四接口契约 v1.0 §1/§2/§3.3、布局 P10/P14、总览（O-01 方案 A 已批）
> 状态：**进行中**（代码落地 + A/B 产物对比完成，待 DQ 全页面冒烟回归与功能断言）
> 最后更新：2026-12-13

## 1. 交付清单进度（任务单 §1）

| # | 项 | 状态 | 说明 |
|---|---|---|---|
| 1 | api 两模块 | ✅ | admin/user.js（listUsers：keyword/role 字符串/status 筛选；updateUserStatus：守卫顺序注释在案，**无 DELETE**）；admin/stats.js（getOverview：7 字段口径注释） |
| 2 | UserManage（P14） | ✅ | 筛选（keyword≤20 用户名/昵称 OR、角色 CUSTOMER/ADMIN、状态 0/1）+查询/重置；表格 ID/用户名/昵称/手机（null→—）/角色标签（顾客灰底/管理员主色浅底）/状态标签（正常/禁用中性灰）/注册时间/操作；**管理员行无操作按钮**（自身与他人皆禁）；禁用/启用二次确认（禁用提示「禁用后该用户下次登录将被拒绝」）；400/404 文案拦截器原样；分页 size=10；标签色全取令牌 |
| 3 | Dashboard（P10） | ✅ | 6 等宽数字卡（今日订单/今日销售额/累计订单/累计销售额/商品总数/用户总数；销售额主色+¥12px，其余深灰 24px/600，标签 13px 灰）；订单状态分布**纯 CSS 横向条形图**（5 行左 OrderStatusTag/条形统一主色/数量右对齐，宽度按最大值归一）；空库全 0 正常渲染（maxCount=0→宽 0%）；零图表库 |
| 4 | O-01 方案 A | ✅ 代码落地 | unplugin-vue-components@32.1.0 + unplugin-auto-import@21.1.0（devDeps，lead 已批）；vite.config ElementPlusResolver（AutoImport+Components，dts:false）+ manualChunks 改函数式；main.js 移除全量引入，手动补 message/message-box/loading 三类 API 式样式；App.vue el-config-provider 提供 zh-cn locale；tokens.css :root:root 提升优先级保证覆盖与分包加载顺序无关。**产物对比见 §2；全页面冒烟回归待 DQ** |
| 5 | AdminLayout | ✅ | 用户管理/仪表盘菜单激活态随路由（既有 isActive）；空态/loading 口径与 dev-2 一致（v-loading+EmptyState） |
| 6 | EmptyState 图片兜底 | ✅ | dev-2 建议采纳：img @error→imgFailed 切回内置线稿，image 变化重置（阶段四打磨 §3.2 口径） |

## 2. O-01 构建产物前后对比（任务单 §1.4 留痕，免申请项）

| 指标 | B 基线（全量引入） | A（按需引入） | 变化 |
|---|---|---|---|
| element-plus JS chunk | 828.04 kB（gzip 265.66） | 351.08 kB（gzip 115.48） | **-57.6%（gzip -56.5%）** |
| EP 相关 CSS | index.css 331.52 kB（gzip 46.15） | element-plus.css 126.61 kB + index.css 4.13 kB = 130.74 kB（gzip ≈19.2） | **-60.6%** |
| index 主 JS | 72.02 kB | 69.05 kB | -4.1% |
| vue-vendor | 116.06 kB | 115.68 kB | ≈持平 |
| dist 总体积 | 1,558,706 B | 877,830 B | **-43.7%** |
| 构建耗时 | 10.42s | 8.56s | 更快 |

- B 基线产物已存档 `%TEMP%\soms-dist-B`（含 dev-2 阶段四打磨前的视图；A 构建含 dev-2 打磨后视图+我新页，对比口径注明）。
- 静态校验：App/EmptyState/UserManage/Dashboard compiler-sfc ✓；main.js/vite.config node --check ✓。
- **风险预案（任务单：异常即回退 B 并报 lead）**：冒烟重点核对 message/message-box 样式、v-loading 指令、el-config-provider 中文 locale、令牌覆盖（:root:root）、全部 14 页面渲染；任一异常→回退全量引入（git 未提交，文件级还原 main.js/App.vue/vite.config/tokens 优先级即可）并报 lead。

## 3. 待执行

- [ ] dev-1 阶段四后端就绪确认 → DQ 申请（与 dev-2 串行，其打磨验证排我 O-01 回归后）
- [ ] DQ：admin 登录→仪表盘 7 字段与独立 SQL 对账→用户管理禁用/启用 SOMSTEST 用户→管理员行无按钮→禁用后登录 403 文案→**全页面冒烟回归（14 页）**→颜色纪律
- [ ] 交 tester 抄送 lead

## 4. 备注

- **基线更新（lead 通告，主人体验注册）**：id=284「大鲸鱼」（CUSTOMER）为主人真实账号，**勿删勿禁用**；基线改为 **3/4/8/1/0/0/0**（3 用户）；仪表盘 userCount（仅 CUSTOMER）基线=2（demo+大鲸鱼）。我自测清理 SQL 只按 SOMSTEST 前缀级联删除，基线断言用新值；数字对账动态取基线（对账 SQL 与 API 同刻取值）。
- 统计对账口径（总览 §2）：todayOrderCount 今日全部状态；todaySales 下单日且 status∈{10,20,30}；userCount 仅 CUSTOMER；statusDistribution 5 项零值补齐——DQ 内用独立 SQL 对账。
- 用户管理测试数据：SOMSTEST_ 用户（注册→禁用→登录 403「账号已被禁用，请联系管理员」→启用→登录恢复），结束级联清理；管理员行断言用种子 admin（不动其状态）；**id=284 全程不触碰**。
- 不 git commit；注释简体中文；契约零改动；dev-2 边界零触碰（其打磨项由其自测+DQ 验证）。