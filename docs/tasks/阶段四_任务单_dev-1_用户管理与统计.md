# 阶段四任务单 · dev-1 · 后台用户管理 + 统计后端

> 发布：lead ｜ 2026-12-13 ｜ 唯一依据：docs/architecture/阶段四接口契约.md（v1.0）
> 边界：backend/**；不 git commit；注释简体中文。

## 1. 交付清单
1. **用户管理 FR-17**（AdminUserController/Service）：
   - GET /api/admin/users：page/size（默认 1/10，size 1~50）、keyword≤20（username OR nickname 模糊，预编译 LIKE + 通配符转义按 CR-07 口径）、role 筛选（**字符串 CUSTOMER/ADMIN**，映射 DB 0/1）、status 0/1；分页只读字段（id/username/nickname/phone/email/role 字符串/status/createdAt），**绝不回传 password_hash**。
   - PUT /{id}/status：守卫顺序——id 非法 400「用户ID非法」→ 404「用户不存在」→ **目标为管理员（自身或他人）400「管理员账号不可禁用」**（禁用/启用均拒）→ 同状态幂等 200；生效口径=下次登录（旧 token 裁剪已声明，不改）。
   - **不实现 DELETE**（契约明示）。
2. **统计 FR-18**（AdminStatsController）：GET /api/admin/stats/overview 一次返回 7 字段：
   todayOrderCount（今日 created_at 全部状态）、todaySales（**时间轴=下单日** 且 status∈{10,20,30}）、totalSales（同状态不限时）、totalOrderCount、productCount（含下架）、userCount（role=CUSTOMER，不含管理员）、statusDistribution（5 项按码升序零值补齐 + statusName 中文）。
   实现：3~4 条聚合 SQL + COALESCE 归 0；**禁止全表加载内存统计**；金额 BigDecimal→number 两位小数。
3. **测试**：用户列表筛选/分页/role 字符串映射/密码不外泄、状态守卫全矩阵（自身/他人管理员拒、同状态幂等、404/400）、统计对账（独立 SQL 断言 7 字段）+空库边界+403 权限；**JaCoCo≥60%**；触库走 DQ。
4. 自测记录 docs/tasks/阶段四_dev-1_自测记录.md；交 tester 抄送 lead。

## 2. 禁止
不删用户；不改 schema；不做评价/优惠券/退款；不越界 frontend。