# 阶段四自测记录 · dev-2 · 前台收尾打磨

> 任务单：`docs/tasks/阶段四_任务单_dev-2_前台打磨.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：阶段四接口契约 v1.0 §3 打磨规格、阶段二/三契约 msg 定稿、布局设计 v1.0
> 状态：**打磨交付完成，静态自测通过；浏览器回归待 dev-3 统一 build/O-01 时序 + DQ 批准执行**

## 1. 交付清单（边界：FrontLayout.vue / views/front/** / front.css；不新增页面）

| # | 打磨项 | 落地 |
|---|---|---|
| 1 | 错误文案统一回归 | 我边界 catch 全部静默（错误统一由 http.js 拦截器按契约 msg 原样 ElMessage，401 跳登录）；grep 审计 ElMessage.error **0 命中**（无两层弹）；前端表单校验内联红字优先、后端兜底。浏览器回归逐条对照阶段二/三契约文案（F7） |
| 2 | 提交类按钮 loading 防重复 | 原有：登录/注册/提交订单/地址保存（对话框 loading prop）/改密/资料保存 ✓；**本阶段新增**：ProductDetail 加购（adding）、OrderList 支付/取消/收货（actingId 行级，操作期间全列表禁用）、OrderDetail 支付/取消/收货（acting）、Cart 删除（deletingId 行级）。失败 finally 恢复可点；服务端幂等/409 兜底不变 |
| 3 | 空态与加载统一 | 空购物车 cart.svg+去逛逛 / 无订单 order.svg+去下单 / 搜索无结果 search.svg+换个关键词试试（阶段三已就位）；**本阶段新增**：Profile 地址列表空态 EmptyState（内置线稿）+「还没有收货地址」+新增地址按钮；列表 v-loading 全覆盖（Cart/Home/Checkout/OrderList/OrderDetail/Profile 资料与地址 tab），min-height 防闪烁 |
| 4 | 图片兜底 | 商品图 @error→灰占位「暂无图片」全页面在位（Home/Cart/Checkout/OrderList/OrderDetail/ProductDetail）；imageUrl 空串同路径；**空态图 @error 回退属 dev-3 EmptyState 组件边界，已发建议知会**（素材已入位核验，非阻塞） |
| 5 | 细节收敛 | 金额 toFixed(2) 全量、时间后端 yyyy-MM-dd HH:mm:ss 原样展示、分页 {records,total,page,size}（Home size12/OrderList size10）；移动端不做；不新增页面 |

边界备注：阶段四总览 §1 写作 src/styles/front.css 系笔误，实际沿用前三阶段 src/assets/styles/front.css（已提请 lead 更正）。

## 2. 静态自测（纯编译免申请 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | @vue/compiler-sfc 11 个 .vue | **11/11 PASS** |
| 纪律 grep | gradient/#hex（词边界）/rgb(a)/hsl(a)/console. | **0 命中** |
| 错误分流审计 | grep ElMessage.error（我边界） | **0 命中**（拦截器统一，无重复弹） |
| 统一构建 | dev-3 npm run build（含我全部打磨项 + O-01 方案 A 按需引入） | **✅ 8.56s**；产物对比 EP JS 828→351kB（-57.6%）/EP CSS 331.5→130.7kB（-60.6%）/dist 总 1.56→0.88MB（-43.7%），dev-3 留痕 |
| 空态图兜底 | dev-3 EmptyState 采纳 @error 建议（imgFailed 切内置线稿+image 变化重置） | **已落地**（他边界） |

DQ 时序（与 dev-3 约定）：**dev-3 先**（14 页冒烟+仪表盘对账+用户管理，O-01 在其关键路径）→ 释放通知我 → **我接棒** F 系列打磨验证（兼作按需引入后我页面 EP 组件行为复核）。

## 3. 浏览器回归（需 DQ，待执行 ⏳）

资源：8080（自启 dev-1 jar）+5173+无头浏览器+MySQL 写（SOMSTEST_ 用户/SOMSTEST- 样本，零种子改动，级联清理基线 **3/4/8/1/0/0/0**——lead 基线更新：主人账号 id=284「大鲸鱼」绝不触碰，清理仅按 SOMSTEST 前缀匹配）。与 dev-3 串行；保护已解除可直接自启。

| # | 检查项 | 预期 | 结果 |
|---|---|---|---|
| F1 | 登录防重复 | CDP 节流 600ms 下双击提交→Network 计数 /auth/login=1+loading 态可见 | 待执行 |
| F2 | 加购防重复 | 双击加购→POST /cart/items=1+徽标=数量单次 | 待执行 |
| F3 | 下单防重复 | 双击提交订单→POST /orders=1+跳详情 | 待执行 |
| F4 | 支付/取消/收货防重复 | 确认后 acting 禁用可见；重复支付 API 409 兜底 | 待执行 |
| F5 | 空态四处 | cart.svg 去逛逛/order.svg 去下单/search.svg 换个关键词试试/地址 EmptyState+新增按钮 | 待执行 |
| F6 | 图片兜底 | 首页缺图商品灰占位「暂无图片」；空串同路径 | 待执行 |
| F7 | 错误文案回归 | 防枚举/已被注册/超库存/库存不足带名与实时库存/409 统一/404 商品不存在或已下架/旧密码错误 逐字 | 待执行 |
| F8 | 金额/时间/分页 | 两位小数正则/时间格式正则/分页结构 | 待执行 |
| F9 | 颜色纪律 | 全色板审计 0 违规无渐变 | 待执行 |
| F10 | 清理基线（三重复核·动态基线） | 窗口开始只读快照→结束对比非 SOMSTEST 数据零变化（不硬编码总数）；SOMSTEST 残留 0+种子库存原值 100/50/200/300/150/80/500/120+合法哈希全量+id=284「大鲸鱼」在位；统计 userCount（仅 CUSTOMER）口径=2 属 dev-3 仪表盘断言，我 F 系列不涉及 | 待执行 |

## 4. 已知限制（预期，非缺陷）

- O-01 按需引入属 dev-3 配置边界；我 DQ 回归时序与其协调（一次覆盖打磨+渲染回归，或 tester 联合窗口补回归）。
- 空态图 @error 回退在 dev-3 EmptyState 组件（已知会建议）；素材已入位核验，当前无破图风险。
- 发货按钮属 dev-3 后台 P13（其 loading 由他打磨）。