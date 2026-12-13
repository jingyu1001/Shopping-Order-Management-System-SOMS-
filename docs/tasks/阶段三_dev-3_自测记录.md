# 阶段三 · dev-3 自测记录（api/cart store/后台订单管理）

> 记录人：dev-3 ｜ 任务单：`docs/tasks/阶段三_任务单_dev-3_后台订单与状态基建.md`
> 依据：阶段三接口契约 v1.0（18 接口）、布局 §3.2/P13、架构 v1.2（状态机 §6.3/role §7.1）
> 状态：**tester 静态验收通过（缺陷 0）**，待联合 DQ 动态抽测（FE3-08 含令牌派生色运行时复核）；DQ-0013 已办结释放
> 最后更新：2026-12-13（tester 静态验收结论落痕）

## 1. 交付清单进度（任务单 §1）

| # | 项 | 状态 | 说明 |
|---|---|---|---|
| 1 | api 四模块 | ✅ | address.js（getAddresses/createAddress/updateAddress/deleteAddress/setDefaultAddress）、cart.js（getCartItems/addCartItem/updateCartItem/deleteCartItem）、order.js（createOrder/getOrders/getOrderDetail/payOrder/cancelOrder/confirmOrder）、admin/order.js（listOrders/getOrder/shipOrder）——路径/字段/错误语义严格按契约 v1.0，注释含关键文案与守卫 |
| 2 | cart store 徽标 | ✅ | stores/cart.js：items 全量缓存（实时字段）、count=Σquantity 徽标、kinds、fetchCart()（登录态拉取/未登录清空）、clearLocal()；勾选态与合计约定放 dev-2 Cart.vue 页面本地，Cart→Checkout 路由 query 传 id；接口已 send_message 与 dev-2 先行约定 |
| 3 | OrderManage（P13） | ✅ | 筛选（订单号精确≤32/用户名模糊≤20/状态下拉）+查询/重置；表格（订单号/用户名/金额右对齐两位小数/OrderStatusTag/下单时间/操作）；发货按钮仅 status===10 行；分页 size=10；详情抽屉右 480px（状态头+纵向时间线[已取消两节点]+用户与地址快照+商品快照清单[图失败灰占位]+金额主色 20px）；抽屉底部按状态发货；发货二次确认→POST ship；409→拦截器统一文案+刷新列表与抽屉 |
| 4 | OrderStatusTag 复用核验 | ✅ | 阶段一组件 prop=status(0/10/20/30/40)→五色 class（tokens.css），本阶段 OrderManage 列表+抽屉真实数据驱动；前后台同一组件 |
| 5 | AdminLayout | ✅ | 订单管理菜单激活态随路由（isActive 前缀匹配既有）；Dashboard/UserManage 占位保留（阶段四） |
| 6 | 素材补图入位 | ✅ 收轮 | **4/8 摄影定稿 + 4 类灰占位为最终态**（lead 15:55 收轮裁定，阶段四/五不阻塞，网络全面恢复后再议重试）；重试轮无新定稿、留痕表无需新增；README 状态已按 artist 口径更新，探针证据见台账 §3.1 |

## 2. 已执行自测（免申请项）

| # | 项目 | 方法 | 结果 |
|---|---|---|---|
| 1 | OrderManage.vue 静态编译 | compiler-sfc parse+compileScript+compileTemplate | ✅ |
| 2 | 5 个新 .js 语法 | node --check | ✅ address/cart/order/admin/order/cart store |
| 3 | 统一 build（当前态） | npm run build | ✅ 6.56s（dev-2 阶段三视图尚在写，其交付后复跑） |
| 6 | 统一 build（dev-2 阶段三 9 项视图交付后） | npm run build | ✅ 10.25s，零集成问题（Cart/Checkout/OrderList/OrderDetail/Profile 地址 tab/FrontLayout 徽标/ProductDetail 加购/Login fetchCart/AddressFormDialog） |
| 4 | cart store 契约先行 | send_message dev-2 | ✅ dev-2 全接受无异议（count=Σquantity/勾选页本地/checkout?items= query/fetchCart 六调用点+退出 clearLocal 兜底/AddressFormDialog 其边界本地组件） |
| 5 | tokens.css 增补核对 | 对照布局 §2.1 全表（dev-2 提醒触发） | ✅ 补 --bg-subtle(#FAFBFC)/--border-strong(#C9CED6) 两枚（designer 增补行），.img-placeholder 虚线切 --border-strong（wf.css 口径）；其余无遗漏；build 复跑 ✅ 6.34s |

## 3. DQ 自测预案（待 dev-1 后端就绪 + dev-2 视图齐，串行）

- 启动：JDK21 全路径 jar（dev-1 阶段三交付版）+ vite 5173；资源申请写全 8080/5173/浏览器/MySQL 写（SOMSTEST 双前缀+临时标记纪律）
- **测试订单自造（dev-1 协调结论：复用 dev-2 订单不可行——各 DQ 结束即清基线）**：我窗口内 API 几步造数：
  注册 SOMSTEST_d3u → 登录 → 新增地址（SOMSTEST- 标记）→ 加购 2 商品 → 下单 A/B/D 三单 → A 支付（10，供 UI 发货）→ D 取消（40，供 409）→ B 留待支付（0，供 409）
- 清单（任务单 §2）：
  1. admin 登录 → 订单管理列表（自造订单可见）
  2. 筛选：订单号精确/用户名模糊（SOMSTEST_d3u）/状态下拉 + 重置
  3. 详情抽屉 480px：时间线/双快照/金额逐项与 API 一致
  4. 发货（已支付单 A）：UI 二次确认 → 状态 10→20、shipTime 记录、列表/抽屉刷新、发货按钮消失
  5. 非法发货 409：B（待支付）/A（已发货重复）/D（已取消）API 断言「订单状态已变化，请刷新后重试」；UI 侧验证 409 后列表刷新
  6. 顾客 token 调 /api/admin/orders → 403「无管理员权限」；顾客入 /admin 跳首页
  7. OrderStatusTag 五色与状态码一致（列表+抽屉）
  8. 颜色纪律复查（截图像素分析复用阶段一方法）
- 清理（SQL 按 SOMSTEST_d3u 用户级联）：order_item/orders/cart_item/address/user 全删，基线 2/4/8/1/0/0/0 复核；停进程按 PID；【释放】

## 3.1 自测脚本准备（免申请，dev-1 交付后待窗口执行）

- 脚本：`%TEMP%\soms-dev3-dq9-selftest.mjs`（Node 内置 WebSocket CDP，无新依赖；DQ 编号经 argv 传入结果文件）。
- 造数：API 注册 SOMSTEST_d3u→地址→加购→四单 A(已支付,UI发货)/B(待支付,409)/C(已支付,竞态UI 409)/D(已取消,409)。
- 断言：S1 登录+列表 / S2 三筛选+重置 / S3 抽屉 480px+时间线+双快照+金额 / S4 竞态 409 统一文案+列表抽屉刷新 / S5 UI 发货 10→20+按钮消失+shipTime / S6 409 矩阵 API / S7 顾客 UI+API 403 / S8 五色 DOM class / S9 清理。
- **清理含库存回补**（dev-1 基线含种子库存原值）：非取消订单 order_item 按商品 SUM(quantity) 回补 stock → 级联 DELETE order_item/orders/cart_item/address/user → 基线 2/4/8/1/0/0/0 + 库存 [100,50,200,300,150,80,500,120] 双重复核。
- dev-1 最终 jar 13:57:25（FOR UPDATE 修正），88/88 测试、JaCoCo 95.74%；dev-2 已先申请 DQ（购物闭环），其释放通知我接棒。

## 3.2 DQ-20261213-0013 浏览器自测结果（14:01 批准，14:04 释放办结，无违规）

方法：双服务自启（dev-1 最终 jar 13:57:25 + vite）+ Edge headless CDP + API 造数（SOMSTEST_d3u 级联四单 A/B/C/D）+ MySQL 级联清理含库存回补。
证据：`docs/tasks/阶段三_dev-3_自测截图/dq9-results.json`（首跑 12 项）、`dq13-retest-results.json`（S4 聚焦补测 3 项）、截图 dq9-{order-list,drawer-detail,after-ship,status-tags}.png、dq13r-{drawer-paid,after-409}.png。

| 项 | 断言 | 结果 |
|---|---|---|
| S0/S0b/S0c | 双服务/注册登录/四单造数（A已支付/B待支付/C已支付/D已取消） | ✅ |
| S1 | admin UI 登录 → 订单管理列表 4 单 | ✅ |
| S2 | 用户名模糊=4 行/订单号精确=1 行/重置恢复 | ✅ |
| S3 | 详情抽屉 offsetWidth=480、已支付标签、payTime 逐字、地址快照（SOMSTEST-收货/13800138000）、商品快照名、金额 857.00、用户名 | ✅ |
| S4 | 竞态发货 409：API 抢先 ship C → UI 抽屉点发货 → 「订单状态已变化，请刷新后重试」+抽屉刷新已发货+列表刷新+按钮消失 | ✅（首跑脚本时序缺陷 no ship btn；聚焦补测 S4a footer DOM 取证/S4b 全链路/S4c 清理 3/3 实证） |
| S5 | UI 发货 A：二次确认 → 10→20、行标签 status-shipped、发货按钮消失、API shipTime=2026-12-13 14:02:39 | ✅ |
| S6 | 409 矩阵：B(0)/A 重复(20)/D(40) 均 409 统一文案逐字 | ✅ |
| S7 | 顾客 demo：API /admin/orders 403「无管理员权限」+ UI 入 /admin 403 提示跳 / | ✅ |
| S8 | OrderStatusTag 真实数据 DOM：pending/shipped/cancelled class 与状态码一致 | ✅ |
| S9 | 级联清理+库存回补（p1+3/p2+6）+基线 2/4/8/1/0/0/0+库存 [100,50,200,300,150,80,500,120] | ✅ |

resource-mgr 实测占用约 3 分钟（14:01→14:04），批准附加条件（库存回补仅限恢复原值、不动种子其他字段）兑现，双复核记入调度日志。

## 3.3 离线像素复查发现与修复（DQ 后，纯文件修改免申请）

- 发现：对 DQ 截图做色板复查，两处 Element Plus 默认主题派生变量残留——① success ElMessage 底 #F0F9EB（默认 --el-color-success-light-9，由默认绿派生）；② 表格内边框 #EBEEF5（默认 --el-border-color-lighter）。根因：阶段一 tokens.css 按布局 §2.6 只覆盖了 primary 派生色与功能色基色，功能色 light-N/dark-2 与 lighter 边框未覆盖。
- 修复：tokens.css 按 EP 同一混色规则（light-N=混白 N×10%、dark-2=混黑 20%）从 designer 令牌基色派生补齐 success/warning/danger/error/info 全套 light-3/5/7/8/9+dark-2；--el-border-color-lighter/extra-light → #EDEFF2（--divider）、--el-fill-color-lighter → #FAFBFC（--bg-subtle）。不引入新色相，注释注明推导规则与发现来源。
- 验证：修复后统一 build ✅ 20.01s；运行时效果待 tester 联合窗口复核（或我短 DQ 复拍，如需）。抽屉截图大面积灰色为 el-drawer 遮罩（rgba 黑 50% 叠底），属组件默认行为非私彩；其余小量偏移色为文字/边框抗锯齿混合（阶段一同族判定）。

## 3.4 tester 静态验收（已通过，缺陷 0）

- 证据：`docs/test/reports/阶段三前端dev3静态验收记录.md`。
- 范围：api 18 函数清点/cart store 全审与 dev-2 契约一致/OrderManage 关键行为核验/令牌派生色修复静态核验（混色抽查计算正确、零新色相、推导注释在案）/独立 build ✓11.86s/基线独立复核（含 S9 库存回补证实）/DQ-0013 12 项+S4 补测采信。
- 运行时复核：列入联合窗口 **FE3-08 扩展断言**（success 消息底非 #F0F9EB、表格内边框非 #EBEEF5、全色板含派生变量）；抽屉遮罩 rgba 黑 50% 属 EP 默认非私彩获认可。
- 后续：tester 联合窗口脚本编写中（后端 API v1.1 断言就绪+前端 CDP 编排），就绪申请 DQ，dev-3 待命配合。

## 4. 备注

- **主人保留实例纪律（14:35 通告 → 15:17 解除）**：8080（java pid=30952）/5173（node pid=12512）曾为主人体验保留实例；主人下令关闭后 lead 已按 PID 停止，resource-mgr 实测端口 FREE、MySQL 基线未动，保护解除（停进程脚本的 PID 避开核对随之撤销）。阶段四 DQ 照旧 FIFO，写库纪律按章程 §5 与 lead 前缀裁定执行。

- 测试订单来源（dev-1 协调定论）：各 DQ 窗口结束即清基线，无遗留订单可复用——我窗口内 API 自造（SOMSTEST_d3u 用户级联，结束 SQL 全清），发货/409 断言更可控。
- dev-1 口径预告已核对我实现：409 统一文案/归属 404/下单失败带商品名/timeline 未发生 null（抽屉灰字「—」）——前端均原样展示或按 null 渲染，零冲突。
- 不 git commit；注释简体中文；未引入清单外依赖；store 外零数值 role 判断沿用。