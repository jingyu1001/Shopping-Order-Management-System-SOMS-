# 阶段三自测记录 · dev-2 · 购物闭环页面

> 任务单：`docs/tasks/阶段三_任务单_dev-2_购物闭环页面.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：阶段三接口契约 v1.0（18 接口字段级）、布局设计 v1.0 §5 P05~P09、总览共享契约（状态按钮映射/409 统一文案/快照）
> 状态：**视图交付完成，静态自测+统一构建通过；全链路浏览器自测待 dev-1 交付信号 + DQ 批准执行**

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
| 统一构建 | dev-3 npm run build（含我全部 9 项视图） | **✅ 10.25s 零集成问题**（--bg-subtle/OrderStatusTag/契约调用点正常编译） |

## 3. 全链路浏览器自测（需 DQ + dev-1 阶段三交付信号，待执行 ⏳）

资源：8080（我启动 dev-1 最终 jar）+5173+无头浏览器+MySQL 写（SOMSTEST_ 用户/订单/购物车/地址 + **SOMSTEST- 自建样本商品**）。与 dev-3 串行（我先他后，释放互知会）。

**样本纪律（dev-1 建议采纳）**：失效/紧张/快照样本全部用 admin API 自建 SOMSTEST- 前缀商品（pA 主商品 100 元/pB 删除演示/pC1 下架/pC2 缺货/pC3 紧张/pD 不足），**零种子商品改动**；无订单引用的样本 API 删除，有引用的（pA/pB）随 SQL 级联清理。用户 SOMSTEST_d3u（主测）/SOMSTEST_d3v（越权对照）。

| # | 检查项 | 预期 | 结果 |
|---|---|---|---|
| E0 | 准备 | 注册两用户+admin token+6 样本商品创建 | 待执行 |
| E1 | 加购+累加+徽标 | 详情页数量 2 加购→徽标 2；再加 1→累加徽标 3 | 待执行 |
| E2 | 购物车改数量/超限/删除 | 改 3→2 徽标 3；API 超限「超出库存上限（当前库存n）」；删除二次确认 | 待执行 |
| E3 | 失效三口径 | 下架/缺货/库存不足三文案+勾选禁用+失效行置灰；样本清理 | 待执行 |
| E4 | 结算地址对话框+汇总 | 新增对话框校验/默认标签/选中描边；汇总 200.00/免运费/提示文案 | 待执行 |
| E5 | 下单成功 | 跳 /orders/:id 待支付+支付/取消按钮；地址快照+备注；购物车清空徽标 0 | 待执行 |
| E6 | 库存不足下单 | 400 停留本页+「库存不足：SOMSTEST-样本不足（当前库存2）」+行标红 | 待执行 |
| E7 | 支付+重复支付 | 收银台确认（含应付 200.00）→已支付；重复支付 409 统一文案 | 待执行 |
| E8 | 取消+库存回补 | 确认文案含回补/不可恢复→已取消；stock 动态读实证回补 | 待执行 |
| E9 | 发货→收货 | admin API ship→已发货；确认收货→已完成无操作按钮 | 待执行 |
| E10a | **已支付隐藏取消（硬验收点）** | 已支付态 ops 空+「等待商家发货」 | 待执行 |
| E10b | 列表按钮映射+tabs | 已完成/已取消仅查看详情；已取消 tab 筛选纯净 | 待执行 |
| E11 | 时间线 | 完成单四节点全时间；取消单两节点 | 待执行 |
| E12 | 快照不变性 | 改价 999/改名/下架+删地址→订单详情仍 100.00/原名/地址快照/200.00 | 待执行 |
| E13 | 归属越权 | d3v 访问 d3u 订单 404「订单不存在」；地址/购物车只见本人（空） | 待执行 |
| E14 | 地址 CRUD+默认唯一 | 新增×2 默认唯一；设默认转移；编辑回显；删默认不补设；Profile tab 渲染 | 待执行 |
| E15 | 空态 | cart.svg+去逛逛；order.svg+去下单（d3v 无订单） | 待执行 |
| E16 | 颜色纪律 | /cart /orders /orders/:id /profile 全色板审计（含状态五色）0 违规无渐变 | 待执行 |
| E17 | 清理基线（SQL） | 级联清 order_item→orders→cart_item→address→SOMSTEST 商品→用户；种子 8 商品一致性核对；2/4/8/1/0/0/0 | 待执行 |

## 4. 阶段三已知限制（预期，非缺陷）

- 后台订单管理/发货页面属 dev-3（P13）；我 DQ 内发货经 admin API 构造状态。
- 并发防超卖压测属 tester/dev-1 锚点 3，我侧只做单次库存不足路径。
- 商品图素材缺项走 @error 灰占位（沿用阶段二行为）；样本商品 imageUrl 空串走占位。
- dev-3 窗口自造订单自清（各窗口结束即清基线，不复用我订单——lead 协调结论）。