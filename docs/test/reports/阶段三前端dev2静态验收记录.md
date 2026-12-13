# 阶段三 · 购物闭环页面静态验收记录（dev-2 交付）

> 验收人：tester ｜ 日期：2026-12-13 14:0x ｜ 依据：阶段三测试计划 v0.7、契约 v1.0/v1.1、任务单 dev-2、布局 P05~P09、总览共享契约
> 交付方：dev-2（自测记录终版：DQ-20261213-0012，13:59 批准→14:01 释放受理约 2.5 分钟无违规；19/19 PASS；样本全部 SOMSTEST- 自建零种子改动）
> 结论：**静态验收通过，缺陷 0**。动态抽测待联合 DQ 窗口。

## 1. 交付物与契约走查（9 项变更）

| 文件 | 核对结论 |
|---|---|
| Cart.vue（全审） | ✅ cart store.items 数据源+fetchCart；**可结算口径=valid && stock≥quantity（契约 v1.1 §2.1 定稿一致）**；标灰三口径优先级正确（下架/缺货/库存不足红字）；失效行置灰+勾选禁用；改数量 PUT 失败回滚服务器态（fetchCart）；删除二次确认含商品名；结算条 sticky 合计主色；去结算 query ?items=；空态 cart.svg |
| OrderList.vue（关键行为核验） | ✅ **按钮映射严格按 P07**：0=立即支付+取消订单、10=「等待发货」灰字无操作、20=确认收货、30/40=仅查看详情；三操作二次确认（取消文案含库存回补提示）；409 catch 刷新；tabs 真实筛选 size=10 |
| OrderDetail.vue（关键行为核验） | ✅ **已支付隐藏取消硬验收点**（status===0 才渲染支付+取消，20 收货，其余无操作）；时间线四节点/取消两节点；快照展示；409 刷新；越权 404 跳列表 |
| Checkout.vue（关键行为核验） | ✅ 地址卡片组+对话框新增；**库存不足 400 停留本页**+刷新库存标红问题行；成功 fetchCart+跳 /orders/:id；备注≤200；右 320px sticky 汇总 |
| FrontLayout.vue（grep 核验） | ✅ 徽标 cartStore.count（Σquantity，0 不显示）；挂载持 token fetchCart；watch(isLogin→false) clearLocal 兜底+菜单退出显式 clearLocal |
| ProductDetail/Login/Profile/AddressFormDialog | ✅ 加购真实化+fetchCart 徽标刷新（记录+build 佐证）；Login setLogin 后 fetchCart；Profile 地址 tab CRUD+默认唯一+删默认不补设+改密补 clearLocal；AddressFormDialog 契约字段校验（dev-2 边界本地组件，边界合规） |

## 2. tester 独立复核

| 项 | 结果 |
|---|---|
| 纪律 grep（front 视图+FrontLayout+front.css：console/gradient/debugger/rgb/hsl/hex） | ✅ **0 命中**（hex 词边界口径，无 #default 插槽误报） |
| 独立 npm run build | ✅ **11.86s**（首跑 ENOTEMPTY dist/assets 瞬时文件锁——与 dev-3 构建并发所致，重试即过，非代码问题，如实留痕） |
| 基线独立复核（DQ-0012/0014 释放后） | ✅ 2,4,8,1,0,0/种子库存原值 100,50,200,300,150,80,500,120/残留 0/哈希 2/2/端口 FREE |
| E1~E17 采信 | ✅ 与代码走查逐一吻合；**E6 首跑 FAIL 说明合理**（脚本构造顺序缺陷：stock2 时加购 5 被加购校验正确拦截未达结算，修正构造后定向复测 PASS——契约行为首跑即正确，同族口径）；E10a 硬验收点实证；E12 快照不变性实证；E17 级联清理+种子 price/stock/status 原值核对 |
| 样本纪律 | ✅ 全部 SOMSTEST- 自建商品零种子改动（dev-1 建议采纳）；级联清理依赖序正确 |

## 3. 结论

dev-2 阶段三静态验收通过，缺陷 0；动态抽测（FE3-01~06 重点+徽标联动+三口径+按钮映射）待联合窗口。证据：本记录+npm-build-tester-s3.log（重试后成功态）。

---
*tester（鲸鱼娘）· 2026-12-13 · 免申请项；未触碰他人窗口数据（DQ-0014 期间只读瞬态已识别并顺延复核）。*
