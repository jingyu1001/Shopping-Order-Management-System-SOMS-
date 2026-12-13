# 阶段三 · dev-1 · 订单核心自测记录

> 记录人：dev-1 ｜ 日期：2026-12-13 ｜ 任务单：`docs/tasks/阶段三_任务单_dev-1_订单核心.md`
> 唯一实现依据：`docs/architecture/阶段三接口契约.md` v1.0（18 接口，字段/错误码/msg 逐字落地）
> DQ 窗口：**DQ-20261213-0011**（13:53 批准，13:57:37 释放，用时约 4.5 分钟，远早于 14:08 期限）
> 范围纪律：只动 `backend/**`；未改 schema.sql；未 git commit；写库仅 SOMSTEST 双前缀测试数据并全清；硬边界（用户管理/统计/退款/自动取消）未越。

## 1. 交付概览

backend/ 共 **122 文件**（Java 116：主 101 + 测试 15；阶段三新增 42：主 36 + 测试 6；修改 ProductMapper/AbstractApiTest）。18 接口全量交付：

| 模块 | 接口 | 关键实现 |
|---|---|---|
| 地址 5 | GET/POST/PUT/DELETE /api/addresses、PUT {id}/default | 上限 20；默认唯一事务（清他设己）；删默认不补设；归属统一 404「收货地址不存在」；设默认幂等 |
| 购物车 4 | GET/POST/PUT/DELETE /api/cart/items | 列表联查现价/库存/上架+valid；同品累加（累加后≤库存）；种类≤50；下架改量拒绝「商品已下架，请删除该条目」；归属 404「购物车条目不存在」 |
| 订单 6 | POST/GET /api/orders、GET {id}、POST {id}/pay/cancel/confirm | **七步事务**（地址归属→上架→库存→当前价总额/订单号→双快照→条件扣库存→删购物车项）；订单号 yyyyMMddHHmmss+6位随机（唯一索引兜底重试1次）；列表 itemCount/itemKinds/首件快照；详情 addressSnapshot/items/timeline 五时间；守卫 UPDATE WHERE status=旧值（顾客动作带 user_id），0 行回查区分 404/409 统一文案；取消事务逐项回补库存 |
| 后台订单 3 | GET /api/admin/orders、GET {id}、POST {id}/ship | status/orderNo 精确/username 模糊筛选分页联查用户名；详情=顾客全字段+userId/username；ship 仅 10→20 记 ship_time（无 user_id 条件） |

核心横切（契约 §0）：
- **防超卖**：`UPDATE product SET stock=stock-? WHERE id=? AND stock>=?`（ProductMapper.deductStock），0 行 → **FOR UPDATE 当前读实时库存** → 400「库存不足：{name}（当前库存{stock}）」整体回滚。
- **状态守卫**：OrderMapper 四条显式 UPDATE（markPaid/markCancelled/markShipped/markFinished），时间 NOW() 由 DB 记录；迁移仅 0→10/0→40/10→20/20→30，终态无出边。
- **双快照**：orders.address_snapshot 存 AddressSnapshotVO JSON（Jackson 序列化）；order_item 名/图/价快照，subtotal=单价×数量。
- **归属防探测**：他人地址/购物车/订单统一 404 同文案；下单时地址无效为 **400**「收货地址不存在」（契约 §3.1 错误表，区别于 CRUD 的 404）。
- OrderStatus 枚举（0/10/20/30/40）；OrderAssembler 共用装配（快照解析/明细批量联查防 N+1）。

## 2. 执行步骤与结果

### 2.1 纯编译（免申请，DQ 前）
```
mvn -B -DskipTests package → BUILD SUCCESS（主代码+测试全部编译通过）
```

### 2.2 全闭环冒烟（DQ 内，脚本 backend/target/smoke-phase3.ps1，修正版 37/37 全 PASS）

覆盖：health/db-check 回归 → 注册/登录 → admin 自建 SOMSTEST 商品 A/B（**零种子改动**）→ 默认地址事务/幂等切换 → 加购累加 2+1=3/联查 valid/超库存文案 → 下单（总额 59.70=19.90×3、订单号 20 位、扣库存 10→7、购物车清空、双快照、列表装配）→ 支付/重复支付 409/已支付禁取消 409 → 发货/重复发货 409 → 收货/时间线四节点/终态 409 → 取消分支回补实证（3→1→3）/重复取消 409 → 后台 username 模糊筛选/详情 userId+username → 他人订单 404/顾客 403/他人地址下单 400/无效购物车项 400。

### 2.3 mvn test + JaCoCo（DQ 内，13:56:08–13:57:12）

```
Tests run: 88, Failures: 0, Errors: 0, Skipped: 0 → BUILD SUCCESS（58.2s）
AddressApiTest 7 / CartApiTest 6 / OrderApiTest 8 / OrderStateMachineTest 6 / OrderConcurrencyTest 2
AdminOrderApiTest 4 / 阶段二沿用 55（Auth 12/公开商品 12/后台分类 5/后台商品 10/个人中心 5/守卫 6/O03 2/阶段一 3）
```

**任务单要求的专项测试全部在位并通过**：
- **状态机非法流转全矩阵**：pay/cancel/confirm/ship × 5 状态逐一断言（合法 200、非法 409 统一文案）；重复支付/重复发货 409；完整合法链 0→10→20→30 四时间齐全；终态 30 全动作 409；守卫 0 行回查不存在 404。
- **并发抢库存**（CountDownLatch 双线程真实 MySQL 行锁）：抢最后一件——恰好一单 200 一单 400「库存不足：…（当前库存0）」，库存 0 不超卖、明细恰 1 条、失败方购物车保留（回滚）成功方清理；库存 3 抢 2+2——一单成功剩 1。
- **快照不变性**：下单后改价 999/改名/下架/删地址，订单详情名/价/地址快照全部不变。
- **取消回补库存**：10→7 下单扣、取消回 10；409 不回补。
- **归属越权**：他人地址 CRUD 404/他人购物车 404/他人订单详情与 pay 404/顾客 admin/orders 403。
- **地址默认事务**：新增/修改/设默认三入口清他设己，本人默认数恒 1；上限 20 第 21 条 400 定稿文案；删默认不补设。
- **购物车**：累加/种类 50 上限（第 51 种拒绝、已有品累加放行）/库存上限/下架拒绝/valid 三口径（下架 false/缺货 false/库存不足仍 true）。

**JaCoCo 整体行覆盖：1080/1128 = 95.74%（硬指标 ≥60% 超额）**
controller/controller.admin 100%、service.impl 96%、interceptor 93.5%、util 96.3%、vo 96.9%、common 92.6%。报告 backend/target/site/jacoco/（清 exec 重跑+单独重出报告规避竞态）。

### 2.4 清理与基线（DQ 内实测）

冒烟脚本自动清理（用户级联：order_item→orders→cart_item→address→SOMSTEST 商品/分类→用户）后复核：
```
user=2 category=4 product=8 address=1 cart_item=0 orders=0 order_item=0
双前缀残留=0  合法 $2a$ 60 字符哈希=2
种子 8 商品库存原值=100,50,200,300,150,80,500,120 ✓（全程零种子改动）
```
集成测试 @AfterEach 同口径自动清理（含应用生成订单号按 SOMSTEST 用户级联）。

### 2.5 停进程与释放
按 PID 停止（Stop-Process -Id 25424），8080 无监听确认（13:57:37），已发【释放】DQ-20261213-0011。最终 jar 13:57:25 重打包（含 FOR UPDATE 修正）。

## 3. 过程中发现并修复的问题（如实记录）

| # | 问题 | 定性 | 修复 |
|---|---|---|---|
| 1 | **并发失败文案库存值为快照旧值**：RR 隔离级别下扣库存 0 行后事务内普通 SELECT 读快照（当前库存1 而非实时 0） | **真 bug**（首跑并发测试抓出） | ProductMapper.selectStockForUpdate（SELECT...FOR UPDATE 当前读），失败分支改用之；复跑并发测试文案「当前库存0」✓ |
| 2 | 状态机矩阵测试复用同一购物车项，首单第 7 步消费后二次下单 400 | 测试设计问题 | orderWithStatus 每单新建购物车项 |
| 3 | createFailRollback fixture 加购 5 件库存 3 被加购校验正确拦截 | 测试设计问题 | 先充足库存加购再降库存构造不足 |
| 4 | 冒烟脚本 Sql 函数未选默认库，DELETE 报 No database selected 被吞 | 脚本 bug | 加 --database=soms；另修正越权用例（smk2 须用自有地址，七步事务第一步地址归属先拦是正确行为） |

首跑 88 用例 6 败 → 修复后 **88/88 全绿**；冒烟首跑 34/36 → 修正版 **37/37**（新增他人地址下单 400 断言）。

## 4. 设计决策备忘（契约未明说处的实现口径）

1. **订单详情 id 非法文案**：契约 §3.3 只写「400 id 非法」未定稿文案，沿用阶段二模式取「订单ID非法」（≤0 服务层校验；非数字控制器局部 MethodArgumentTypeMismatchException 处理器）。
2. **列表 status 非法**：400「状态值非法」（沿用阶段二口径）。
3. **下单「含失效项」语义**：购物车项不存在/非本人/商品行已删除 → 「购物车条目不存在或已失效」；商品下架 → 「商品已下架：{name}」；库存不足 → 「库存不足：{name}（当前库存{stock}）」（三档递进，具体文案优先）。
4. **cartItemIds 去重**：@Size(max=50) 校验原始列表，去重后处理（重复 id 只扣一次库存，测试覆盖）。
5. **订单号重试**：DuplicateKeyException 重试 1 次（重新生成随机段），仍冲突抛 IllegalStateException → O-03 业务路径 500「服务器繁忙，请稍后重试」，事务回滚。
6. **username 模糊筛选两步法**：先查 user id 集合再 orders.user_id IN（避免跨表 join XML）；无匹配用户 → 空 records。
7. **回补库存前提**：有 order_item 引用的商品不可删除（阶段二拦截），故取消回补必然命中商品行。
8. **购物车 orphan 防御**：商品行被物理删除时列表 valid=false、名「商品已失效」（正常不出现，阶段二删除同步清理）。
9. **明细首件**：order_item 按 id 升序=插入顺序（购物车项按 id 排序后插入），首件=最小 id。

## 5. 错误文案清单（阶段三新增，均已实测）

| 场景 | code | msg |
|---|---|---|
| 状态守卫非法流转/重复支付/重复发货/重复取消/终态操作 | 409 | 订单状态已变化，请刷新后重试 |
| 他人/不存在订单（详情/pay/cancel/confirm/ship） | 404 | 订单不存在 |
| 他人/不存在地址（CRUD/设默认） | 404 | 收货地址不存在 |
| 他人/不存在购物车项 | 404 | 购物车条目不存在 |
| 下单地址无效（≠CRUD 口径） | 400 | 收货地址不存在 |
| 下单购物车项无效 | 400 | 购物车条目不存在或已失效 |
| 下单商品下架 | 400 | 商品已下架：{productName} |
| 下单库存不足（含并发抢空回滚，实时库存） | 400 | 库存不足：{productName}（当前库存{stock}） |
| cartItemIds 空/超 50 | 400 | 请至少选择一件商品 / 单次下单商品种类不能超过50 |
| 加购商品不存在/下架 | 400 | 商品不存在或已下架 |
| 加购累加/改数量超库存 | 400 | 超出库存上限（当前库存{stock}） |
| 购物车种类达 50 | 400 | 购物车商品种类已达上限（50种） |
| 下架商品改数量 | 400 | 商品已下架，请删除该条目 |
| 地址达 20 | 400 | 收货地址数量已达上限（20条） |
| 订单详情 id 非法 | 400 | 订单ID非法 |
| 列表 status 非法 | 400 | 状态值非法 |
| 后台 orderNo>32 / username>20 | 400 | 订单号不能超过32个字符 / 用户名不能超过20个字符 |

## 6. 联调指引（dev-2/dev-3）

- jar：backend/target/soms-backend-0.1.0.jar（13:57:25 最终版，含 FOR UPDATE 修正）；JDK21 全路径启动，DQ 内自启自停。
- 库基线就绪（2/4/8/1/0/0/0+种子库存原值）；admin/admin123、demo/demo123 可登录。
- 下单失败文案带商品名与实时库存；409 统一文案；归属 404 三文案；**下单地址无效是 400 不是 404**。
- timeline 未发生为 null；valid=false（下架/缺货）与库存不足（valid 仍 true）前端标灰三口径按契约 §2.1。
- 测试数据纪律：用户 SOMSTEST_、商品/分类 SOMSTEST-；订单号应用生成，清理按用户级联（参考 AbstractApiTest.cleanupSomstest 与冒烟脚本 SQL）。

## 7. 遗留与移交

1. 阶段四复用点：AdminOrderService 筛选分页/OrderAssembler 可直接扩展统计；用户管理属阶段四。
2. 裁剪如实记录：无超时自动取消、已支付后不可取消/退款、发货不填物流单号（契约声明）。
3. JaCoCo exec 竞态预案沿用（清 exec+单独重出报告）；tester 复跑 mvn test 88 用例即可重建证据。
4. S-01/R-01 口径不变（lead 裁定）。

## 8. O-07 契约 v1.1 对齐（architect 知会，表述定稿不计 CR）

> 契约 v1.1 三处定稿：① 订单类接口（含 admin）路径 id 非数字/≤0 统一 400「订单ID非法」，先于归属/状态校验；
> ② valid=(productStatus=1 且 stock>0) 不含 quantity 比较，三档展示语义前端渲染，下单仍拒 0<stock<quantity；
> ③ order_item 插入顺序=去重后 cartItemIds 升序，首件=order_item.id 最小件。

### 8.1 差异分析与改动

- **②③零改动**：CartItemVO.valid 计算本就不含 quantity 比较；下单第 3 步对 stock<quantity（含 0）拒绝并带实时库存文案；明细插入按购物车项 id 升序（=去重后 cartItemIds 升序），首件取最小 id（批量联查按 id 升序装配，itemCount/itemKinds 本需全量明细，批量法已防 N+1，MIN(id) 子查询为可选优化不采纳）。
- **①补齐四处缺口**：pay/cancel/confirm 与 admin getDetail/ship 原 id≤0 走守卫 0 行回查→404，现前置 checkOrderId → 400「订单ID非法」（先于归属/状态）；AdminOrderController 补局部 MethodArgumentTypeMismatchException 处理器（非数字→400 同文案，原走全局「参数类型不正确」）。OrderController 局部处理器与 getDetail 前置校验原已在位。
- **测试 +1**（88→89）：OrderApiTest.invalidIdAllActions——pay/cancel/confirm/admin detail/ship × id=0/abc 全断言 400「订单ID非法」，另断言他人 token+非法 id 仍 400（先于归属校验）。
- mvn -DskipTests package BUILD SUCCESS（纯编译免申请）。

### 8.2 触库验证（DQ-20261213-0014，14:05 批准 → 14:06:37 完成释放，约 1.5 分钟）

- mvn package 含测试：**89/89 全绿**（新增 invalidIdAllActions 通过：全动作 × id=0/abc 统一 400「订单ID非法」，他人 token+非法 id 仍 400 先于归属）。
- jar：14:04:31 版 29,642,573 字节（已含 O-07 修正；测试运行无主代码变更，jar 插件未重建属正常）。
- JaCoCo 整体行覆盖：**1091/1139 = 95.79%**。
- 基线实测：2/4/8/1/0/0/0、双前缀残留 0、哈希 2/2、种子库存原值 100/50/200/300/150/80/500/120 ✓。
- 已发【释放】DQ-20261213-0014；结果已通知 tester/lead/architect。