# 阶段四任务单 · dev-3 · 后台用户管理页 + 统计仪表盘 + EP 按需引入

> 发布：lead ｜ 2026-12-13 ｜ 依据：阶段四契约 §1/§2/§3.3 + 布局设计 P10/P14
> 边界：dev-3 独占路径（含 O-01 构建配置）；不 git commit；令牌纪律不变。

## 1. 交付清单
1. **api 模块**：admin/user.js（list/status）、admin/stats.js（overview），字段按契约。
2. **UserManage.vue（P14）**：筛选条（keyword/角色下拉 CUSTOMER/ADMIN/状态下拉）→ 表格（ID/用户名/昵称/手机/角色标签/状态标签/注册时间/操作：禁用或启用）；管理员行**不显示操作按钮**（自身与他人皆禁）；禁用/启用二次确认（提示「禁用后该用户下次登录将被拒绝」）；409/400 文案原样展示；分页 size=10。
3. **Dashboard.vue（P10）**：6 数字卡（今日订单/今日销售额/累计订单/累计销售额/商品总数/用户总数，销售额主色其余深灰）+ 订单状态分布**纯 CSS 横向条形图**（5 行，左 OrderStatusTag 色、条形统一主色，数量右对齐）；空库全 0 正常渲染；不引重型图表库。
4. **O-01 方案 A（总监已批）**：安装 unplugin-vue-components + unplugin-auto-import（devDependencies）+ vite.config 配置 ElementPlusResolver/AutoImport；main.js 移除全量 `import 'element-plus/dist/index.css'` 等全量引入（保留必要样式）；**构建前后产物对比留痕**（dist 体积/主 chunk 对比写入自测记录）；全页面冒烟回归（首页/详情/购物车/结算/订单/个人中心/后台四页/登录注册）；异常即回退 B（全量引入）并报 lead。
5. **AdminLayout**：用户管理/仪表盘菜单激活态；空态/loading 与 dev-2 口径一致。
6. 自测记录 docs/tasks/阶段四_dev-3_自测记录.md；交 tester 抄送 lead。

## 2. 自测
- build 免申请；DQ 浏览器（与 dev-2 串行）：admin 登录→仪表盘数字与库对账→用户管理禁用/启用（SOMSTEST 用户）→管理员行无按钮→EP 按需后全页面回归。
- 禁止：改契约、引重型图表库、私自定义颜色、动 dev-1/dev-2 边界。