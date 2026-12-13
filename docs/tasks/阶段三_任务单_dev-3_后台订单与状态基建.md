# 阶段三任务单 · dev-3 · api/cart store/后台订单管理

> 发布：lead ｜ 2026-12-13 ｜ 依据：阶段三接口契约 v1.0 + 布局 §3.2/P13
> 边界：总览 §1 dev-3 独占路径；不 git commit；令牌纪律不变。

## 1. 交付清单
1. **api 模块**：address.js（5 接口）、cart.js（4 接口）、order.js（6 接口）、admin/order.js（3 接口）——字段严格按契约。
2. **cart store**（Pinia）：购物车数量徽标（登录态拉 GET /api/cart/items 计数，加购/删除/下单后刷新）；勾选态与合计可放 store 或页面本地（与 dev-2 约定接口）。
3. **OrderManage.vue**（P13）：筛选条（订单号精确/用户名模糊/状态下拉+查询重置）；表格（订单号/用户名/金额/OrderStatusTag/下单时间/操作：查看详情+发货仅已支付行）；分页 size=10；**详情抽屉右 480px**（状态+纵向时间线+用户与地址快照+商品快照清单+金额，底部按状态发货按钮）；发货二次确认→POST ship；409→ElMessage+刷新列表。
4. **OrderStatusTag 复用核验**：五色前后台一致（阶段一组件，本阶段真实数据驱动）。
5. **AdminLayout**：订单管理菜单激活态；Dashboard/UserManage 占位保留（阶段四）。
6. **素材补图入位**：阶段三网络恢复 artist 补图经 designer 指令后入位（keyboard/powerbank/se-book/coffee 若有合格图）。

## 2. 协作与自测
- 与 dev-2 联调（cart store 徽标/勾选接口约定先行）；统一 build 修集成（越界报 lead）。
- DQ 浏览器自测（与 dev-2 串行）：admin 登录→订单列表筛选→详情抽屉→发货（已支付单）→非法发货 409 文案→顾客 403；颜色纪律。
- 自测记录 docs/tasks/阶段三_dev-3_自测记录.md；交 tester 抄送 lead。

## 3. 禁止
不做用户管理/统计真实页；不引重型图表库；不私自定义颜色；不动 dev-1/dev-2 边界。