# 阶段三自测记录 · dev-2 · 购物闭环页面

> 任务单：`docs/tasks/阶段三_任务单_dev-2_购物闭环页面.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：阶段三接口契约 v1.0（18 接口字段级）、布局设计 v1.0 §5 P05~P09、总览共享契约（状态按钮映射/409 统一文案/快照）
> 状态：**全部完成 ✅**（静态自测 + 统一构建 + 全链路浏览器自测 19/19 通过）
> 调试审批：DQ-20261213-0012（13:59 批准，14:01 释放受理，实测占用约 2.5 分钟，无违规——resource-mgr 调度时钟实测口径）

## 1. 交付清单（边界：FrontLayout.vue / views/front/** / front.css）

| # | 文件 | 阶段三变更 |
|---|---|---|
| 1 | `Cart.vue` | 真实 GET /api/cart/items（cart store.items 数据源+fetchCart）；表格勾选/商品图名/单价/步进器/小计/删除；**标灰三口径**（productStatus=0「已下架」/stock=0「缺货」灰字，stock<quantity「库存不足，请调整数量」功能红字）+勾选禁用+失效行 --bg-subtle 置灰；改数量 PUT 失败回滚服务器态；删除二次确认；结算条 sticky（已选 n 件+合计主色 20px+去结算未勾选禁用）；去结算 query ?items=；空态 cart.svg+去逛逛 |
| 2 | `Checkout.vue` | 地址卡片组（默认标签/选中主色描边+浅主色底/虚线新增卡→对话框）；商品清单数量只读+回购物车链接；备注≤200；右 320px sticky 汇总（总额/免运费/应付主色 24px）+提交订单+灰字提示；**库存不足 400 停留本页**（拦截器提示商品名+刷新库存标红问题行）；成功 fetchCart+跳 /orders/:id |
| 3 | `OrderList.vue` | 状态 tabs（全部/0/10/20/30/40）真实筛选分页 size=10；订单卡片（订单号/时间/OrderStatusTag/首件快照+等n件/共n件合计主色 16px）；**按钮映射严格按 P07**（0=立即支付+取消订单；10=等待发货灰字无操作；20=确认收货；30/40=仅查看详情）；三操作二次确认（支付=模拟收银台含应付金额）；409 catch 后刷新；空态 order.svg+去下单 |
| 4 | `OrderDetail.vue` | 状态头卡（大号 Tag+说明+按状态按钮，**已支付后隐藏取消硬验收点**）；横向 steps 时间线（四节点/已取消两节点，未发生灰字「—」）；地址快照卡+买家备注；商品快照清单（不受改价影响）；金额汇总实付主色 20px+元信息；三操作二次确认；409 刷新详情；越权 404「订单不存在」→跳列表 |
| 5 | `Profile.vue` | 地址 tab 真实化：卡片列表+新增/编辑（对话框复用）/删除（二次确认「不影响历史订单」）/设为默认（已是默认隐藏）；资料/改密 tab 维持阶段二；改密成功补 cartStore.clearLocal() |
| 6 | `FrontLayout.vue` | 徽标 cartStore.count（Σquantity，**0 不显示**）；挂载持 token fetchCart；watch(isLogin→false) clearLocal 兜底所有退出路径；菜单退出显式 clearLocal；搜索/用户菜单维持 |
| 7 | `ProductDetail.vue` | 加购真实化：addCartItem({productId,quantity})→成功 ElMessage+fetchCart 徽标刷新（替换阶段二提示）；游客 redirect 维持；缺货禁用维持 |
| 8 | `Login.vue` | setLogin 后 cartStore.fetchCart()（dev-3 契约调用点） |
| 9 | `AddressFormDialog.vue` | 新增：dev-2 边界内本地共享组件（Checkout 新增/Profile 新增编辑复用）；契约 §1.2/1.3 字段校验；API 由父组件调用 |

契约对齐（dev-3 落盘签名逐一核对）：api/address.js 5 函数、api/cart.js 4 函数（updateCartItem(id,quantity) 位置参数）、api/order.js 6 函数；cart store items/count/kinds/fetchCart()/clearLocal()；勾选态页面本地；Cart→Checkout query ?items=；OrderStatusTag(status,large) 复用；409 拦截器展示+catch 刷新。

文案口径备注（dev-1 交付确认）：**下单时**地址无效为 400「收货地址不存在」（契约 §3.1），地址 CRUD 归属才是 404；409 统一「订单状态已变化，请刷新后重试」；库存不足「库存不足：{productName}（当前库存{stock}）」stock 为实时回查值。

## 2. 静态自测（纯编译免申请 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | @vue/compiler-sfc parse+compileScript+compileTemplate，11 个 .vue（含 AddressFormDialog） | **11/11 PASS** |
| 纪律 grep | gradient / #hex（词边界修正，排除 #default 插槽误报）/ rgb(a) / hsl(a) / console. | **0 命中** |
| 统一构建 | dev-3 npm run build（含我全部 9 项视图） | **✅ 10.25s 零集成问题** |

## 3. 全链路浏览器自测（DQ-20261213-0012 ✅ 19/19）

环境：8080（我按 JDK21 全路径启动 dev-1 最终 jar 13:57:25 版，health/categories 先验通过）+ 5173 + Edge 无头 CDP 1440×900。

**样本纪律（dev-1 建议采纳）**：样本全部 admin API 自建 SOMSTEST- 前缀商品（pA 主商品 100 元/pB 删除演示/pC1 下架/pC2 缺货/pC3 紧张/pD 不足），**零种子商品改动**；用户 SOMSTEST_d3u（主测）/SOMSTEST_d3v（越权对照）。

| # | 检查项 | 结果 | 关键证据 |
|---|---|---|---|
| E0 | 准备 | ✅ | 两用户注册 200；admin token；6 样本商品创建（pA id=263） |
| E1 | 加购+累加+徽标 | ✅ | 「已加入购物车」；数量 2→徽标 2；再加 1→累加徽标 3 |
| E2 | 改数量/超限/删除 | ✅ | 改 3→2 徽标 3；API 超限「超出库存上限（当前库存50）」；删除确认文案含商品名；行 2→1 |
| E3 | 失效三口径 | ✅ | 下架行「已下架」置灰+勾选禁用；缺货行「缺货」置灰+禁用；紧张行「库存不足，请调整数量」红字+禁用（valid 仍 true 不置灰，契约口径）；正常行可勾选 |
| E4 | 结算地址对话框+汇总 | ✅ | 新增对话框 7 字段校验通过；选中卡含「默认」标签；汇总「商品总额¥200.00/免运费/应付总额¥200.00/提交后生成待支付订单」 |
| E5 | 下单成功 | ✅ | 跳 /orders/68 待支付+「立即支付/取消订单」；地址快照+「SOMSTEST 备注测试」；购物车清空徽标 0 |
| E6 | 库存不足下单 | ✅（定向复测） | 「库存不足：SOMSTEST-样本不足2（当前库存2）」；停留 /checkout；行标红「库存不足」；见下方 E6 说明 |
| E7 | 支付+重复支付 | ✅ | 收银台「应付金额 ¥200.00，确认支付？」→已支付；重复支付 409「订单状态已变化，请刷新后重试」逐字 |
| E8 | 取消+库存回补 | ✅ | 确认文案「取消后库存回补，不可恢复」→已取消；stock 48→45→48 动态读实证回补 |
| E9 | 发货→收货 | ✅ | admin ship 200→已发货；「请确认已收到商品」→已完成；ops 空 |
| E10a | **已支付隐藏取消（硬验收点）** | ✅ | 已支付态 ops=[]、说明「已支付，等待商家发货」 |
| E10b | 列表按钮映射+tabs | ✅ | 已完成/已取消均仅「查看详情」；已取消 tab 筛选纯净 |
| E11 | 时间线 | ✅ | 完成单四节点全时间（14:00:12/13/17/17）；取消单两节点（提交/已取消） |
| E12 | 快照不变性 | ✅ | 改价 999/改名/下架+删地址后订单详情仍「SOMSTEST-闭环商品A ¥100.00 ×2 ¥200.00」+原地址快照+总额 200.00 |
| E13 | 归属越权 | ✅ | d3v 访问 d3u 订单 404「订单不存在」；地址/购物车仅本人（空） |
| E14 | 地址 CRUD+默认唯一 | ✅ | 新增×2 默认唯一；设默认转移（defId 切换）；编辑回显「SOMSTEST甲改」；删默认不补设（defaults=0） |
| E14b | Profile 地址 tab | ✅ | 卡片渲染+操作「编辑 设为默认 删除」（非默认卡） |
| E15 | 空态 | ✅ | cart.svg+去逛逛；order.svg+去下单（d3v 无订单） |
| E16 | 颜色纪律 | ✅ | /cart /orders /orders/68 /profile 全色板审计（含状态五色）违规 0、渐变 0 |
| E17 | 清理基线（SQL） | ✅ | 级联清理后实测 2/4/8/1/0/0/0、残留 0；种子 8 商品 price/stock/status 与 schema v1.1 原值逐一核对一致（id=4 CR-04 文案在位） |

**E6 说明（首跑 FAIL → 定向复测 PASS，实现零缺陷）**：首跑脚本构造顺序缺陷——样本 pD 创建时 stock=2，加购 quantity=5 被**加购校验**拦截（「超出库存上限」，购物车项未创建），脚本取 id 抛 undefined，未达结算步骤。修正构造顺序（stock50 创建→加购 5→admin 降 stock2→结算）定向复测 PASS：400 文案逐字、停留本页、行标红、样本自清理（del 200）。契约行为本身首跑即正确（加购超限拦截正是 §2.2 口径）。

证据：
- 原始结果 JSON：`docs/tasks/阶段三_dev-2_浏览器自测结果.json`（19 项明细）+ `阶段三_dev-2_E6复测结果.json`
- 截图：`docs/tasks/阶段三_dev-2_自测截图/cart-invalid.png`（失效三口径）、`checkout.png`（结算页）、`order-detail-done.png`（已完成详情+时间线）、`order-list.png`（订单列表）
- 清理 SQL：级联顺序与种子核对语句已执行，输出见 E17

## 4. 阶段三已知限制（预期，非缺陷）

- 后台订单管理/发货页面属 dev-3（P13）；我 DQ 内发货经 admin API 构造状态。
- 并发防超卖压测属 tester/dev-1 锚点 3（dev-1 已实证 88/88 含并发），我侧只做单次库存不足路径。
- 商品图素材缺项走 @error 灰占位（沿用阶段二行为）；样本商品 imageUrl 空串走占位。
- dev-3 窗口自造订单自清（各窗口结束即清基线，互不复用——lead 协调结论）。