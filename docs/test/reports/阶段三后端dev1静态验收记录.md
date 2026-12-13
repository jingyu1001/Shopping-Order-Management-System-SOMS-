# 阶段三 · 订单核心静态验收记录（dev-1 交付）

> 验收人：tester ｜ 日期：2026-12-13 14:00 前后 ｜ 依据：阶段三测试计划 v0.7（含补记）、阶段三接口契约 v1.0（18 接口）、任务单 dev-1、总览 §4 锚点、lead 修复点指派①②③
> 交付方：dev-1（自测记录：DQ-20261213-0011，13:53→13:57:37 释放无违规；冒烟 37/37、mvn test 88/88、JaCoCo 95.74%；窗内真 bug 1 个自查自修留痕）
> 性质：**静态验收（核心代码全审 + 纯编译 + grep + 只读，全部免申请项）**；动态复测（88 复跑+矩阵/并发/快照实证+修复点①②）待联合 DQ 窗口。
> 结论先行：**静态验收通过，交付时点缺陷 0**；窗内真 bug（RR 快照读）已由 dev-1 修复闭环，修复点静态核验通过、动态验证纳入联合窗口（lead 指派）。

## 1. 交付物完整性与范围纪律

- 122 文件口径与自测记录一致（主 101+测试 15+基类 AbstractApiTest+配置；阶段三新增 42）；测试文件 glob 清点 16 个在位（Address 7/Cart 6/Order 8/StateMachine 6/Concurrency 2/AdminOrder 4 + 阶段二沿用）。
- **18 接口全量**：地址 5/购物车 4/订单 6/后台订单 3；硬边界零越界（无用户管理/统计/退款/自动取消）；schema.sql 未改；未 git commit；注释简体中文。
- pom 零新增依赖（阶段三复用既有栈）；jar 最终版 13:57:25（29,642,216B，含 FOR UPDATE 修正）与自测记录一致。

## 2. 契约逐条走查（核心四服务+两 Mapper+枚举+VO 全审）

| 契约 | 实现核对结论 |
|---|---|
| §0 归属 404 防探测 | ✅ Address/Cart/Order requireOwned 统一「XX不存在」同文案（不存在与非本人不区分）；**下单时地址无效 400「收货地址不存在」**（创建语义，与 CRUD 404 区分正确）；购物车项无效 400「购物车条目不存在或已失效」 |
| §0 状态守卫 | ✅ OrderMapper 四条显式 UPDATE（markPaid/markCancelled/markShipped/markFinished）WHERE id AND user_id AND status=旧（**ship 无 user_id**）；时间 NOW() DB 记录；rows=0 回查区分 404/409；**409 统一「订单状态已变化，请刷新后重试」常量** |
| §0 防超卖 | ✅ deductStock `UPDATE stock=stock-#{qty} WHERE id AND stock>=#{qty}` 预编译；rows=0 → **selectStockForUpdate 当前读** → 400 实时库存文案 → 整体回滚 |
| §1 地址 | ✅ 上限 20 定稿文案；默认唯一事务三入口（POST/PUT isDefault=1、PUT default 两步清他设己）；setDefault 幂等；**删默认不补设**；删除不影响订单快照；trim 全量覆盖；isDefault/updatedAt 降序 |
| §2 购物车 | ✅ 联查现价/库存/上架+**valid=status1&&stock>0**（CartItemVO）；orphan 防御「商品已失效」；累加单行≤库存（超出定稿文案带实时 stock）；种类 50 上限（**已有品累加放行**）；下架 PUT 拒绝「商品已下架，请删除该条目」；归属 404；updatedAt 降序 |
| §3.1 七步事务 | ✅ 逐字对照：地址归属→去重/本人/上架校验（三档递进文案）→库存预检→**当前价**总额 HALF_UP 两位→orderNo yyyyMMddHHmmss+6 位随机（**DuplicateKey 重试 1 次**，仍冲突 IllegalStateException→O-03 业务路径 500 繁忙回滚）→双快照（AddressSnapshotVO JSON+名/图/价/subtotal）→条件扣库存→删购物车项；@Transactional(rollbackFor)；明细按购物车 id 排序插入（首件=最小 id） |
| §3.2/3.3 列表/详情 | ✅ status 校验「状态值非法」/只本人/createdAt+id 降序/默认 10；itemCount(Σqty)/itemKinds/首件快照（OrderAssembler 批量联查防 N+1）；详情 id<1→400「订单ID非法」（设计决策①，契约未定稿沿用阶段二模式，认可）+局部 TypeMismatch 处理器同文案；addressSnapshot/items/timeline 五时间 null |
| §3.4~3.6 pay/cancel/confirm | ✅ 守卫仅 0→10/0→40/20→30；**cancel @Transactional 逐项 restoreStock 回补**（有订单引用商品不可删→必然命中）；409 不回补 |
| §4 后台订单 | ✅ status/orderNo **精确**/username **模糊两步法**（无匹配→空 records）；长度校验定稿文案；批量联查用户名+itemCount；详情=顾客全字段+userId/username；ship 守卫+回查（无归属条件） |
| §5 状态机 | ✅ OrderStatus 枚举 0/10/20/30/40 与核对表一致；终态无出边（矩阵动态验证） |

## 3. 静态检查与独立复核

| 项 | 结果 |
|---|---|
| ST-01 编译 | ✅ 独立 mvn -B -DskipTests package BUILD SUCCESS 11.3s，[WARNING]/[ERROR] **0 命中**（mvn-package-tester-s3.log） |
| ST-02 注入 | ✅ Java ${} 0 命中；四条守卫 UPDATE/扣库存/回补/FOR UPDATE 全 #{} 预编译；username 模糊走 MP wrapper |
| ST-03 明文 | ✅ vo/ 目录 passwordHash/password_hash/$2a$ 0 命中；System.out/printStackTrace 0 命中 |
| ST-04 依赖 | ✅ pom 零新增 |
| ST-12~18 | ✅ 走查通过（§2 表）；ST-14 七步逐字对照 ✓ |
| **ST-19 FOR UPDATE（lead 指派③）** | ✅ **selectStockForUpdate 仅用于扣库存失败回查路径**（正常下单路径不加锁，锁范围不扩大；锁随事务回滚即释放）；守卫回查 selectById 读视图时序分析：cancel 事务首语句为 UPDATE（无前置 SELECT，回查读视图新鲜）、pay/confirm 非事务逐语句独立 → 并发下 404/409 区分正确（TC-RACE-005 动态实证待联合窗口） |
| JaCoCo 独立核算 | ✅ CSV 求和 **1080/1128=95.74%** 与自测一致；OrderServiceImpl 124/132、CartServiceImpl 60/61、AddressServiceImpl 57/57、AdminOrderServiceImpl 68/68；≥60% 硬指标超额（联合窗口独立复跑重建） |

## 4. 窗内真 bug 修复点核验（lead 指派①②③）

| 指派 | 静态核验 | 动态安排 |
|---|---|---|
| ① 并发失败方回查当前读 | ✅ ProductMapper.selectStockForUpdate（SELECT stock FOR UPDATE）+ OrderServiceImpl L170-176 失败分支改用之；注释明确 RR 快照旧值根因 | TC-RACE-001 强化断言：失败 msg「当前库存0」为实时值（≥3 轮） |
| ② 并发守卫回查 404/409 | ✅ 读视图时序分析正确（§3 ST-19） | TC-RACE-005：同单并发 pay+cancel 恰一 200 一 409（不得误 404）+已删订单 404（≥3 轮） |
| ③ FOR UPDATE 锁范围 | ✅ 仅回查路径，正常路径不加锁 | 走查已闭环；动态并发轮次观察无死锁/超时 |

**bug 定性**：dev-1 自测首跑并发测试抓出（RR 下事务内普通 SELECT 读快照，文案「当前库存1」应为 0），窗内修复+复跑断言通过+jar 重打包，自测记录 §3 如实留痕——**交付时点已闭环，不计交付缺陷**；tester 联合窗口独立回归验证后正式关闭跟踪。另 3 个测试设计/脚本问题同批修复（非实现缺陷）。

## 5. 设计决策备忘核对（自测记录 §4，tester 认可）

①订单ID非法文案（契约未定稿，沿用阶段二模式）②列表 status 非法沿用「状态值非法」③含失效项三档递进（具体文案优先）④cartItemIds @Size 校验原始列表+去重处理（重复 id 只扣一次）⑤订单号重试 1 次→500 繁忙回滚⑥username 两步法⑦回补必然命中（删除拦截前提）⑧orphan 防御⑨首件=最小 id。**全部与契约不冲突，认可**；建议 architect 契约补记①③⑨细节（非阻塞，O-03 先例）。

## 6. 观察项（非缺陷）

| 编号 | 内容 | 处置 |
|---|---|---|
| O-06 | 加购累加的 checkStock 为「先查后改」，并发加购存在理论竞态窗口（merged 可能瞬时>库存）；**库存最终防线在下单条件更新+结算二次校验**，购物车非库存预留，契约语义未被破坏 | 记录观察；联合窗口可选并发加购探针（若超库存实证，验证结算拒绝兜底仍有效，报 lead 定级）；不判缺陷 |
| O-07 | 契约未定稿细节（订单ID非法/三档递进/首件规则）建议契约补记 | 报 architect 知悉，非阻塞 |

## 7. 基线核验顺延说明

tester 14:00 只读核对见 user=4/product=14/cart=1/residue=8/8080 BUSY——查 LOCK.json 确认为 **DQ-20261213-0012（dev-2，13:59:13 批准，14:14:13 到期）窗口内合法测试状态**，非 dev-1 清理失败。dev-1 基线证据（DQ-0011 内实测 2/4/8/1/0/0/0+**种子 8 商品库存原值 100,50,200,300,150,80,500,120**+双前缀残留 0+哈希 2/2，resource-mgr 复核）采信；tester 独立基线复核顺延至 DQ-0012 释放后/联合窗口。**未触碰他人窗口数据**；纯编译免申请项执行期间重建 jar 与运行中进程同源同行为（已知会 dev-2）。

## 8. 结论与下一步

1. **dev-1 阶段三订单核心静态验收通过**：18 接口契约逐条落地、七步事务/守卫/防超卖/快照/归属全走查通过、缺陷 0（窗内 bug 已闭环）、覆盖率 95.74% 独立核算一致、修复点①②③静态核验通过。
2. 动态复测待 dev-2/dev-3 交付后联合 DQ：mvn test 独立复跑+JaCoCo 重建、16 矩阵+并发 ≥3 轮（含修复点回归）+快照四组+归属 404+取消回补逐项+基线独立复核（含种子库存原值断言）。
3. 计划 v0.7 补记已登记修复点纳入（TC-RACE-001 强化/TC-RACE-005 新增/ST-19 新增）。

## 9. 契约 v1.1（O-07）对齐归档（dev-1 DQ-20261213-0014，14:05→14:06:37）

- **①四处缺口补齐**：pay/cancel/confirm/admin getDetail/ship 前置 checkOrderId（≤0→400「订单ID非法」先于归属/状态）；AdminOrderController 补局部类型不匹配处理器（非数字同文案）。tester 静态核验：六路径全覆盖 ✓（OrderServiceImpl L240/251/268/277、AdminOrderServiceImpl L104/127/140、两控制器局部处理器）。
- **②③零改动**：valid 口径/插入升序/首件最小 id 本就符合（OrderAssembler id 升序+groupingBy  encounter order 核验 ✓）；自测记录 §8.1 差异分析留痕。
- **动态验证（dev-1 DQ-0014）**：mvn package 含测试 **89/89 全绿**（新增 invalidIdAllActions：全动作×id=0/abc+他人 token 非法 id 仍 400）；JaCoCo **95.79%（1091/1139）**；**jar 14:04:31 版 29,642,573B 含修正（联合窗口用此 jar）**；基线 2/4/8/1/0/0/0+种子库存原值+残留 0+哈希 2/2。
- tester 脚本已增 TC-ORD-011（6 路径×非数字/0/-1 全 400 断言）；联合窗口独立复跑 89+重建覆盖率后 O-07 正式关闭。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项；未启动服务、未写库、未触碰 DQ-0012 窗口数据。*
