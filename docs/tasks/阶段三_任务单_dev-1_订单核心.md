# 阶段三任务单 · dev-1 · 地址+购物车+订单+后台订单后端

> 发布：lead ｜ 2026-12-13 ｜ 唯一实现依据：docs/architecture/阶段三接口契约.md（v1.0，18 接口）
> 边界：backend/**；不 git commit；注释简体中文；硬边界见总览。

## 1. 交付清单
1. **地址 5 接口**（AddressController/Service）：列表（上限 20、默认优先排序）；POST/PUT（校验+isDefault=1 事务清他设己）；DELETE（不影响订单快照；删默认不补设）；PUT default（事务两步+幂等）；归属统一 404。
2. **购物车 4 接口**（CartController/Service）：列表联查现价/库存/上架+valid 字段；POST 累加（累加后≤库存、种类≤50、商品须上架）；PUT 数量（1~库存、下架拒绝提示删除）；DELETE；归属 404。
3. **订单 6 接口**（OrderController/Service）：
   - POST /api/orders **七步事务**（契约 §3.1 逐字）：地址归属→上架→库存→当前价总额→订单号 yyyyMMddHHmmss+6位随机（唯一索引兜底冲突重试1次）→orders 地址 JSON 快照+order_item 名/图/价快照→**条件扣库存 stock>=? 影响行数0回滚**→删购物车项；
   - GET 列表（status 筛选分页只本人，records 含 itemCount/itemKinds/首件快照）；GET 详情（addressSnapshot/items/timeline 五时间）；
   - pay 仅 0→10、cancel 仅 0→40 **事务回补库存**、confirm 仅 20→30；守卫 UPDATE WHERE status=旧值，0 行回查区分 404/409 统一文案。
4. **后台订单 3 接口**（AdminOrderController）：列表（status/orderNo 精确/username 模糊筛选分页联查用户名）；详情（顾客视角+userId/username）；ship 仅 10→20 记 ship_time（无 user_id 条件）。
5. **实体/Mapper/DTO**：Address/CartItem/Order/OrderItem 完善（阶段一/二已建部分复用）；OrderStatus 枚举；快照 JSON 序列化（Jackson）；VO 不泄哈希。
6. **测试**：状态机非法流转全矩阵、重复支付、取消回补库存断言、**并发抢库存测试**（多线程/CountDownLatch 抢最后一件）、快照不变性（改价/下架后详情不变）、归属越权、地址默认事务、购物车累加/上限；**JaCoCo≥60%**；触库走 DQ。

## 2. 执行步骤
写代码→package（免申请）→DQ（MySQL 写+8080≤15分钟）→启动自测（全闭环 curl 实测+错误文案核对+并发实证）→mvn test+JaCoCo→按 PID 停→【释放】→自测记录 docs/tasks/阶段三_dev-1_自测记录.md→交 tester 抄送 lead。

## 3. 禁止
不做用户管理/统计/退款/自动取消；不改 schema.sql（表结构够用）；不越界 frontend。