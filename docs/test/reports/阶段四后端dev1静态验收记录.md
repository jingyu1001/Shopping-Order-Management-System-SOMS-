# 阶段四 · 用户管理与统计静态验收记录（dev-1 交付）

> 验收人：tester ｜ 日期：2026-12-13 18:1x ｜ 依据：阶段四测试计划 v1.0（契约对齐+基线更新）、阶段四接口契约 v1.0、任务单 dev-1、lead 基线裁定（18:09）与 resource-mgr 补充通告
> 交付方：dev-1（自测记录：DQ-20261213-0017，18:06→18:09:31 释放无违规；冒烟 30/30、mvn test 101/101、JaCoCo 96.06%；窗内主人账号事件处置规范留痕）
> 性质：**静态验收（核心代码全审 + 纯编译 + grep + 只读，全部免申请项）**；动态复测（101 复跑+守卫矩阵+stats 三段对账）待联合 DQ 窗口。
> 结论先行：**静态验收通过，缺陷 0**；新基线口径（3 用户/id=284 保护/动态 userCount）已同步计划 v1.0。

## 1. 交付物完整性与范围纪律

- 阶段四新增 18 文件（主 16+测试 2）改 1（OrderStatus 中文标签），与自测记录口径一致；backend 累计 140 文件。
- 3 接口全量（admin/users GET、PUT {id}/status、admin/stats/overview）；**硬边界零越界**：无 DELETE 用户实现、无评价/优惠券/退款、schema 未改、未 git commit、注释简体中文。
- pom 零新增依赖（阶段四复用既有栈）。

## 2. 契约逐条走查（核心全审）

| 契约 | 实现核对结论 |
|---|---|
| §1.1 用户列表 | ✅ AdminUserQuery：page≥1/size 1~50 默认 1/10 定稿文案；keyword Service trim≤20（「搜索关键词不能超过20个字符」）+**CR-07 转义（先 \ 后 %/_，与商品搜索同口径）**+username OR nickname 预编译 LIKE；role 字符串校验（非法「角色值非法」）映射 DB 0/1、**空串=不筛选**（设计决策③认可）；status 仅 0/1「状态值非法」；createdAt/id 降序；AdminUserVO 九字段含 updatedAt、**零 passwordHash**（grep 证实仅注释提及）、role 经 Role.nameOf 字符串出口 |
| §1.2 状态守卫 | ✅ **按序四守卫**：id≤0→400「用户ID非法」（非数字由控制器局部 TypeMismatch 处理器同文案）→不存在 404「用户不存在」→**目标 role=ADMIN（自身/他人，禁用与启用均拒）400「管理员账号不可禁用」**（管理员状态恒 1）→同状态幂等 200；UserStatusRequest @NotNull/@Min/@Max 统一「状态值非法」；**body @Valid 前置于路径守卫链**（设计决策①：契约「按序」指四守卫，框架校验前置不冲突，认可）；生效口径=下次登录（login status 校验阶段二已在位） |
| §1.2 无 DELETE | ✅ **AdminUserController 无 DELETE 映射**（全 backend DeleteMapping grep：仅 Cart/AdminProduct/AdminCategory/Address 四处合法删除）；ST-20 白盒核验通过 |
| §2.1 统计 | ✅ StatsMapper **4 条聚合 SQL**（今日 COUNT+CASE WHEN SUM 合并/累计同式/商品+顾客子查询 COUNT/GROUP BY status），全常量预编译；**COALESCE 归 0**；todayOrderCount created_at>=CURDATE() 全状态；todaySales/totalSales **CASE WHEN status IN (10,20,30)**、时间轴=下单日非 pay_time；productCount 全部商品含下架；userCount **role=0 不含管理员**；**无全表加载内存统计**（ST-21 通过） |
| §2.1 组装 | ✅ AdminStatsServiceImpl：null 防御归 0、金额 setScale(2,HALF_UP)、**分布按 OrderStatus 枚举声明序（=码升序 0/10/20/30/40）零值补齐**、statusName 中文标签（OrderStatus.label 待支付/已支付/已发货/已完成/已取消逐字）；StatsOverviewVO 七字段名与契约一致；AdminStatsController 仅 GET overview（权限经拦截器 /api/admin/** ADMIN） |

## 3. 静态检查与独立复核

| 项 | 结果 |
|---|---|
| ST-01 编译 | ✅ 独立 mvn -B -DskipTests package BUILD SUCCESS 12.25s，[WARNING]/[ERROR] **0 命中**（mvn-package-tester-s4.log） |
| ST-02 注入 | ✅ Java ${} 0 命中；统计 4 条 SQL 全常量预编译；keyword OR LIKE 走 MP wrapper+转义 |
| ST-03 明文 | ✅ vo/ passwordHash 字段 0 命中（仅注释）；AdminUserVO 零哈希回传 |
| ST-04 依赖 | ✅ pom 零新增 |
| ST-20/21 | ✅ 见 §2（守卫按序/无 DELETE/4 条聚合/COALESCE/禁内存统计/时区 CURDATE） |
| JaCoCo 独立核算 | ✅ CSV 求和 **1196/1245=96.06%** 与自测一致；AdminUserServiceImpl 42/43、AdminStatsServiceImpl 22/22；≥60% 硬指标超额（联合窗口独立复跑重建） |
| 测试文件 | ✅ AdminUserApiTest/AdminStatsApiTest 在位（101=89+12；申请预估 102 系口误已备注，采信 101） |

## 4. 设计决策备忘核对（自测记录 §4，tester 认可）

①body @Valid 前置路径守卫（契约按序指四守卫）②keyword 转义在 trim≤20 校验后（转义增长不占用户额度）③role 空串=不筛选④统计 4 条 SQL 合并式+枚举序零补⑤金额 COALESCE 后 setScale(2,HALF_UP)⑥今日口径 created_at>=CURDATE() 服务器本地时区、不用 pay_time（**测试含昨日下单今日支付反例证明**，专项采信）。全部与契约不冲突。

## 5. 基线核验（新口径+窗口纪律）

- **新基线口径已同步**（lead 18:09 裁定+resource-mgr 补充）：3/4/8/1/0/0/0、合法哈希 3/3、种子库存原值、**id=284（user/大鲸鱼）永不删除/禁用/修改**、清理只匹配 SOMSTEST 前缀、**userCount（仅 CUSTOMER）基线=2 动态取数不硬编码**——计划 v1.0 已全量落实（TC-STAT-004/006/010、TC-UM-011、SM4-D01、§9 保护条款）。
- **tester 18:11 只读核对**：counts=4,4,8,2,0,1,1/customers=3/hash=4/stocks 首项 99/somstest=1——查 LOCK 确认为 **DQ-20261213-0018（dev-3，18:10:24→18:25:24）窗内合法测试态**（其自测造数），**非 dev-1 清理失败**；**id=284 在位未触碰 ✓（user/大鲸鱼/role=0/status=1）**。dev-1 基线证据（DQ-0017 内 3/4/8/1/0/0/0+哈希 3/3+种子库存原值+主人账号在位专项，resource-mgr 复核）采信；tester 独立基线复核顺延至 DQ-0018 释放后/联合窗口（**释放附「基线+库存原值+id284 在位」三重复核**，resource-mgr 建议采纳）。
- 纯编译免申请项执行期间 jar 重打包与 dev-3 窗内运行进程同源同行为（已知会）。

## 6. 结论与下一步

1. **dev-1 阶段四静态验收通过**：3 接口契约逐条落地、守卫链/无 DELETE/统计口径全走查通过、缺陷 0、覆盖率 96.06% 独立核算一致、新基线口径同步。
2. 动态复测待 dev-2/dev-3 交付后联合 DQ：mvn test 101 独立复跑+JaCoCo 重建、守卫全矩阵（含管理员禁用/启用均拒+幂等）、禁用→登录 403→启用闭环、**stats 三段对账（动态基线：空库边界/造数同时点/清理后复对照）+时间轴反例**、TC-UM-011 主人账号搜索与保护、id=284 完整性断言。
3. 联合窗口脚本将原生动态基线设计（窗口初 SELECT COUNT 取数），严禁 id=284 任何写操作。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项；未启动服务、未写库、未触碰 DQ-0018 窗口数据与主人账号。*
