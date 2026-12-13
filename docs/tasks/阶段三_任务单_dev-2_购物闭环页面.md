# 阶段三任务单 · dev-2 · 购物车/结算/订单/地址页面

> 发布：lead ｜ 2026-12-13 ｜ 依据：阶段三接口契约 v1.0 + 布局设计 §5 P05~P09
> 边界：FrontLayout.vue、views/front/**、front.css；不 git commit；令牌纪律不变。

## 1. 交付清单
1. **Cart.vue**（P05）：真实 GET /api/cart/items；表格（勾选/商品图名/单价/数量步进器/小计/删除）；失效行标灰+文案三口径（已下架/缺货/库存不足请调整）+勾选禁用；底部结算条（已选 n 件+合计主色+去结算未勾选禁用）；改数量 PUT（超限提示）；删除二次确认；空态 cart.svg+去逛逛。
2. **Checkout.vue**（P06）：地址卡片组（GET /api/addresses，默认标签/选中主色描边/新增地址对话框表单）；商品清单只读数量；备注≤200；右 320px sticky 汇总（总额/免运费/应付主色 24px）+提交订单；**库存不足 400 停留本页提示缺货商品名+行标红字**；成功跳 /orders/:id。
3. **OrderList.vue**（P07）：状态 tabs（全部/0/10/20/30/40）真实筛选分页；订单卡片（订单号/时间/OrderStatusTag/首件快照行最多3行+等n件/共n件合计/状态按钮映射严格按 P07 表）；空态 order.svg。
4. **OrderDetail.vue**（P08）：状态头卡+大号标签+按状态操作按钮（**已支付后隐藏取消**硬验收点）；横向 steps 时间线（已取消改两节点）；地址快照卡+备注；商品快照清单；金额汇总；三操作二次确认对话框（支付模拟收银台显示应付金额/取消提示回补不可恢复/收货确认）；409→ElMessage+刷新详情；越权 404→提示跳列表。
5. **Profile.vue 地址 tab 真实化**：地址卡片列表+新增/编辑/删除（二次确认提示不影响历史订单）/设为默认（已是默认隐藏）；资料/改密 tab 维持阶段二。
6. **FrontLayout.vue**：购物车徽标真实数量（cart store，dev-3 提供）；顶栏搜索/用户菜单维持。
7. **ProductDetail.vue 加购真实化**：已登录点加购→POST /api/cart/items 成功 ElMessage+徽标+1（替换阶段二提示文案）；游客跳登录 redirect 维持；库存不足禁用。

## 2. 协作与自测
- dev-3 的 api/cart.js、order.js、address.js、cart store 就绪后联调；OrderStatusTag 复用。
- DQ 浏览器自测（与 dev-3 串行）：加购→购物车→结算→下单→支付→（admin 发货由 dev-3 侧或 tester 联合窗口）→收货→取消回补全链路；状态按钮映射逐态核对；颜色纪律。
- 自测记录 docs/tasks/阶段三_dev-2_自测记录.md；交 tester 抄送 lead。

## 3. 禁止
不做后台页面；不私自定义颜色；不动 dev-1/dev-3 边界。