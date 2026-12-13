# 阶段四 · dev-1 · 用户管理与统计自测记录

> 记录人：dev-1 ｜ 日期：2026-12-13 ｜ 任务单：`docs/tasks/阶段四_任务单_dev-1_用户管理与统计.md`
> 唯一实现依据：`docs/architecture/阶段四接口契约.md` v1.0（字段/错误码/msg 逐字落地）
> DQ 窗口：**DQ-20261213-0017**（18:06 批准，18:09:31 释放，用时约 3.5 分钟，远早于 18:21 期限）
> 范围纪律：只动 `backend/**`；未改 schema.sql；未 git commit；不删用户（契约明示不实现 DELETE）；写库仅 SOMSTEST 双前缀并全清。

## 1. 交付概览

阶段四新增 **18 文件**（主 16 + 测试 2），修改 1（OrderStatus 加中文标签）；backend/ 累计 140 文件（Java 134：主 117 + 测试 17）。3 接口全量：

| 接口 | 关键实现 |
|---|---|
| GET /api/admin/users | page/size 默认 1/10（size 1~50）；keyword trim≤20 username OR nickname 预编译 LIKE + CR-07 通配符转义；role **字符串** CUSTOMER/ADMIN 校验（非法 400「角色值非法」）映射 DB 0/1；status 仅 0/1（非法「状态值非法」）；createdAt/id 降序；records 9 字段含 updatedAt，**绝不回传 passwordHash** |
| PUT /api/admin/users/{id}/status | 守卫按序：① id 非数字（控制器局部处理器）/≤0 → 400「用户ID非法」② 不存在 → 404「用户不存在」③ **目标 role=ADMIN（自身或他人）禁用/启用均拒** → 400「管理员账号不可禁用」（防锁死，管理员状态恒 1）④ 同状态幂等 200；生效口径=下次登录（旧 token 裁剪已声明）；**无 DELETE** |
| GET /api/admin/stats/overview | 7 字段一次返回；**4 条聚合 SQL**（今日 COUNT+CASE WHEN SUM 一条/累计一条/商品+顾客子查询 COUNT 一条/GROUP BY status 一条）+ COALESCE 归 0，**禁止内存全表统计**；todayOrderCount 今日全部状态（created_at>=CURDATE()）；todaySales/totalSales 仅 status∈{10,20,30}，**时间轴=下单日**（不用 pay_time）；productCount 含下架；userCount=role 0 不含管理员；statusDistribution 固定 5 项码升序零值补齐+中文标签（OrderStatus.label）；金额 BigDecimal setScale(2) |

新增文件：AdminUserQuery/UserStatusRequest、StatsMapper+4 投影（StatsTodayRow/StatsTotalRow/StatsCountRow/StatsStatusRow）、AdminUserVO/StatsOverviewVO/StatusDistributionVO、AdminUserService/AdminStatsService+impl×2、AdminUserController/AdminStatsController、AdminUserApiTest/AdminStatsApiTest。

## 2. 执行步骤与结果

### 2.1 纯编译（免申请，DQ 前）
```
mvn -B -DskipTests package → BUILD SUCCESS（主代码+测试全部编译通过）
```

### 2.2 冒烟（DQ 内，脚本 backend/target/smoke-phase4.ps1，修正版 30/30 全 PASS）

覆盖：health/db-check 回归 → 用户列表字段/role 字符串/无哈希 → keyword username 与 nickname OR 双分支 → role=ADMIN 筛选/BOSS 400「角色值非法」→ status=2 400「状态值非法」→ 禁用→登录 403「账号已被禁用，请联系管理员」→同状态幂等→启用恢复登录 → 自身管理员禁用/启用均 400「管理员账号不可禁用」→ id=0/abc 400「用户ID非法」→ 999999 404「用户不存在」→ 顾客 403 → 统计空库边界全 0 不 500/分布 5 项码升序中文/productCount+userCount 独立 SQL 对账 → 造数（支付单+取消单）今日下单含已取消=2/今日销售额仅支付单 20.00/独立 SQL 对账/分布 0/10/40 计数 → 新基线+主人账号在位+种子库存原值 → 按 PID 停 8080 释放。

### 2.3 mvn test + JaCoCo（DQ 内，18:07:59–18:08:55）

```
Tests run: 101, Failures: 0, Errors: 0, Skipped: 0 → BUILD SUCCESS（46.8s）
新增：AdminUserApiTest 8 / AdminStatsApiTest 4（89+12=101；申请预估 102 系口误已备注）
```

**任务单专项测试全部在位并通过**：
- 用户列表：筛选（keyword OR/role 字符串映射/status）/分页边界/9 字段/passwordHash 零回传/CR-07 % 字面转义。
- **状态守卫全矩阵**：自身管理员禁用/启用均拒、他人管理员（SOMSTEST 造 role=1）禁用/启用均拒且状态恒 1 未动、同状态幂等（禁用×2/启用×2）、404/400 id 非法（0/abc）/status 非法、禁用→登录 403→启用恢复闭环、顾客 403/未登录 401。
- **统计独立对账**：测试内 JdbcTemplate 独立书写口径 SQL（与 Mapper CASE WHEN 合并式不同写法）逐字段断言 7 字段+分布逐状态 COUNT；**空库边界**（订单表空时订单类字段全 0、分布 5 项零值、不 500）；**时间轴证明**（昨日下单今日支付单：UPDATE created_at 回昨日 → 不计今日下单数/今日销售额、计入累计）；userCount 新增管理员不变/新增顾客+1；productCount 含下架+1。

**JaCoCo 整体行覆盖：1196/1245 = 96.06%（硬指标 ≥60% 超额）**。报告 backend/target/site/jacoco/（清 exec 重跑+单独重出报告规避竞态）。

### 2.4 窗内重要事件：主人账号发现与基线裁定（如实留痕）

- 冒烟首跑发现 user 表第三账号 **id=284 username=user 昵称「大鲸鱼」createdAt=14:38:54**——落在主人体验保留实例窗口（14:35–15:17），判定为主人自行注册。
- 处置：**未做任何改动/删除**（清理只匹配 SOMSTEST%）；立即上报 lead 请示并知会 resource-mgr（18:08 登记）。
- **lead 18:09 裁定：新基线 = 3/4/8/1/0/0/0（含主人账号），绝不删除/禁用/修改该账号**；tester/dev-2/dev-3 基线断言由 lead 同步。
- 冒烟脚本按新裁定更新断言并加「主人账号在位未触碰」专项检查（id=284/username/nickname/status=1/role=0 核验）。

### 2.5 清理与基线（DQ 内实测，新口径）

```
user=3（admin/demo/主人账号） category=4 product=8 address=1 cart_item=0 orders=0 order_item=0
双前缀残留=0  合法 $2a$ 60 字符哈希=3/3  主人账号在位核验=1
种子 8 商品库存原值=100,50,200,300,150,80,500,120 ✓
```

### 2.6 停进程与释放
按 PID 停止（Stop-Process -Id 26588），8080 无监听确认（18:09:31），已发【释放】DQ-20261213-0017。

## 3. 过程中发现并修复的问题

| # | 问题 | 定性 | 修复 |
|---|---|---|---|
| 1 | 冒烟首跑「列表字段」断言失败：PS 5.1 单对象管道结果无 .Count 属性 | 脚本 bug | @() 包裹强制数组 |
| 2 | 冒烟首跑基线断言失败：主人体验注册账号使用户 2→3 | **事实变化非缺陷** | 上报 lead 裁定新基线 3 用户，脚本断言更新+主人账号在位专项检查 |
| 3 | edit 工具重写脚本丢失 UTF-8 BOM 致 PS 解析乱码 | 工具链坑（阶段二已遇） | 执行前补 BOM（流程固化） |
| 4 | AdminUserApiTest % 转义用例若用 URL %25 会被 MockMvc 字面传参 | 测试设计预防（阶段二经验） | 直接 .param("keyword","%") 传原值 |

## 4. 设计决策备忘（契约未明说处的实现口径）

1. **守卫顺序与 @Valid**：body status 校验（Bean Validation「状态值非法」）为框架前置，先于路径守卫链；契约「按序判定」指 id→404→管理员→幂等四守卫，实现一致。
2. **keyword 转义**：与商品搜索同口径（CR-07），trim≤20 校验在转义前（转义增长不占用户额度）。
3. **role 空串**：视为不筛选（与缺省一致）；非空非 CUSTOMER/ADMIN → 400「角色值非法」。
4. **统计 SQL 形态**：今日/累计各一条 COUNT+CASE WHEN SUM 合并式（契约建议 3~4 条，实取 4 条）；分布 GROUP BY 后 Service 按 OrderStatus 枚举序（=码升序）零值补齐。
5. **金额 scale**：COALESCE 归 0 后统一 setScale(2, HALF_UP)，JSON number 两位小数。
6. **今日口径**：created_at >= CURDATE()（MySQL 服务器本地时区=Asia/Shanghai），与契约逐字一致；不用 pay_time（测试含昨日下单今日支付反例证明）。

## 5. 错误文案清单（阶段四新增，均已实测）

| 场景 | code | msg |
|---|---|---|
| 用户状态路径 id 非数字/≤0 | 400 | 用户ID非法 |
| 目标用户不存在 | 404 | 用户不存在 |
| 目标为管理员（自身/他人，禁用或启用） | 400 | 管理员账号不可禁用 |
| status 非 0/1（body 或筛选） | 400 | 状态值非法 |
| role 非 CUSTOMER/ADMIN | 400 | 角色值非法 |
| keyword trim 后超 20 | 400 | 搜索关键词不能超过20个字符 |
| page/size 越界 | 400 | 页码须≥1 / 每页条数须在1~50之间 |
| 顾客访问 /api/admin/users、/api/admin/stats | 403 | 无管理员权限 |
| 未登录 | 401 | 登录已失效，请重新登录 |
| 禁用后登录 | 403 | 账号已被禁用，请联系管理员（阶段二文案复用） |

## 6. 联调指引（dev-2/dev-3）

- jar：backend/target/soms-backend-0.1.0.jar（18:04 版含阶段四全部代码）；JDK21 全路径 DQ 内自启自停。
- **新基线（lead 裁定）：3/4/8/1/0/0/0**，含主人账号 id=284「大鲸鱼」——**绝不删除/禁用/修改**，清理只匹配 SOMSTEST 前缀；userCount 现值 2（demo+主人账号，role=0）。
- 统计对账建议独立 SQL（与我的测试同法）；今日口径 created_at>=CURDATE() 全部状态；销售额仅 10/20/30 下单日轴。
- 用户列表 role 为字符串；禁用生效=下次登录；无 DELETE 路由（勿设删除用例）。

## 7. 遗留与移交

1. 阶段五（集成测试+实训报告+交付推送）后端无新增业务接口；全量 101 用例可供 tester 集成复跑。
2. 主人账号保护为长期纪律（lead 裁定），后续一切清理/基线断言按 3 用户口径。
3. JaCoCo exec 竞态预案沿用；S-01/R-01 口径不变。