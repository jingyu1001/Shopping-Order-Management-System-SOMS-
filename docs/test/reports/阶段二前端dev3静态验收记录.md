# 阶段二 · 前端工程化与后台静态验收记录（dev-3 交付）

> 验收人：tester ｜ 日期：2026-12-13 12:2x~12:3x ｜ 依据：阶段二测试计划 v0.5（含补记2）、契约 v1.0（含 CR-07）、任务单 dev-3 阶段二 §1 清单 1~9、架构 v1.2 §7.1、布局 §3.2/P11/P12
> 交付方：dev-3（自测记录终版：DQ-20261213-0008，12:17 批准、窗口内释放办结；18 项断言全过 + 首跑 3 FAIL 均为脚本断言缺陷、修正补测 4/4 实证留痕）
> 性质：**静态验收（读代码 + 纯构建 + grep + 只读基线复核，全部免申请项）**；动态抽测待联合 DQ 窗口。
> 结论先行：**静态验收通过，缺陷 0（P0/P1/P2=0）**。三人交付齐备，CR-07/O-03 已闭环（dev-1 DQ-0009），进入联合窗口准备。

## 1. 任务单清单逐项核对（§1 1~8 全过，9 素材按分层口径）

| # | 项 | 核对结论 |
|---|---|---|
| 1 | http.js 认证启用 | ✅ 沿用阶段一契约实现（Bearer 读 store.token；401→logout→/login?redirect=fullPath；其余 ElMessage(msg)+reject；网络友好提示）——阶段一已逐行验收，本阶段复核未变 |
| 2 | api 全量 | ✅ auth（register/login/getMe）、product（getCategories/getProducts/getProductDetail）、admin/category（CRUD）、admin/product（list/get/create/update/updateStatus/delete）、user（getProfile/updateProfile/updatePassword）——路径/方法/字段注释与契约 v1.0 逐一一致；userId 不传（JWT） |
| 3 | **userStore 收敛（ST-07 核心）** | ✅ normalizeRole 仅在 setUser 内调用（1/'1'→ADMIN、0/'0'→CUSTOMER、字符串透传）；**isAdmin getter=role==='ADMIN'，数值兼容已删**；setLogin 契约形状 {token,user}+阶段一 {token,userInfo} 双兼容（过渡期注释明确）；logout 清双 key；损坏 JSON 安全回退；**全 src grep 数值 role 判断仅 stores/user.js L22-23 两处（归一化函数内），store 外零残留** ✓ |
| 3b | main.js /me 刷新恢复 | ✅ 持 token 挂载后 getMe→setUser；401 拦截器清 token；网络错误静默保留快照不阻塞首屏（注释明确） |
| 4 | 守卫真实化 | ✅ requiresAuth 读 isLoggedIn、requiresAdmin 读 isAdmin（归一化字符串）；顾客 403 提示跳 /；未登录带 redirect；守卫内零数值判断 |
| 5 | CategoryManage（P11） | ✅ PageTable 全量不分页（契约 §3.1）；列 ID/名/排序/商品数/创建时间/操作；对话框 CRUD（名 1~30/排序 0~9999 整数）；trim；400 重名/引用拦截拦截器原样、对话框保持；删除二次确认+productCount>0 前置提示 |
| 6 | ProductManage（P12） | ✅ 筛选（keyword≤50/分类/状态 0/1）+查询重置；size=10；缩略图 48px @error 灰占位；价格右对齐 toFixed(2)；**Switch :model-value+成功才写值=失败自动回滚**（S10R 实证）；**编辑回显走 GET /admin/products/{id}**（含下架/description，逐项相等 S11 实证）；全量 payload（§4.4）；校验 price min0.01（>0 语义）/stock≥0/name1~100/desc≤2000/imageUrl≤255+素材约定小字；删除二次确认+订单引用拦截文案原样 |
| 7 | AdminLayout 真实化 | ✅ 面包屑真实标题+首项 :to 可点回 /admin；昵称读 store（/me 恢复后自动更新）；退出清 token 跳 /login；**BUG-S1-001 border-box 修复保持**（阶段一复测口径不回退） |
| 8 | 占位保留 | ✅ Dashboard/OrderManage/UserManage 未动（阶段四） |
| 9 | 素材入位 | 🔄 cup.jpg 闭环（lead 裁定 A 口径）；powerbank/se-book/coffee 灰占位（lead 已裁不阻塞）；r4 四张待 designer 正式指令——按 TC-PROD-012 分层口径验收 |

## 2. tester 独立复核（免申请项）

| 项 | 结果 |
|---|---|
| **ST-07 全 src 扫描** | ✅ 数值 role 判断仅 stores/user.js 归一化函数内 2 处；守卫/AdminLayout/两管理页/dev-2 视图均只消费 store getter |
| 纪律 grep（admin 视图：console/gradient/debugger/hex/rgb/hsl） | ✅ 0 命中 |
| 独立 npm run build | ✅ **6.55s**（npm-build-tester-s2.log；含 dev-2 全部真实接口视图；>500kB 警告 O-01 跟踪） |
| **基线独立复核（DQ-0008 释放后）** | ✅ counts=2,4,8,1,0,0,0 / 合法哈希 2/2 / SOMSTEST 双前缀残留 0 / 8080、5173 FREE——dev-3 S17R 清理结论独立证实 |
| 边界纪律 | ✅ 未动 dev-1/dev-2 文件；未 git commit；注释简体中文；无清单外依赖 |

## 3. 自测证据采信（DQ-0008，18 项+补测 4 项）

- S0~S17R 全过采信：admin 登录/分类 CRUD/重名引用拦截文案原样/商品 CRUD/Switch 幂等回滚/编辑回显逐项相等/顾客 403/伪造 token 401/刷新恢复/基线复核——与代码走查逐一吻合。
- **首跑 3 FAIL（S8R/S10R/S13R）均为自测脚本断言缺陷**（旧 MessageBox 残留误判/aria 属性取错+旧消息未清/确认框时序误判），修正补测 4/4 实证，如实留痕不掩盖——与阶段一 B4/C9 同族口径，**非实现缺陷，采信**。
- 清理实测与停进程（java 按 PID/vite/Edge 16 进程清零/三端口 FINAL 无监听）与 resource-mgr 办结一致 ✓。
- 证据文件在位：dq8-results.json / dq8-retest-results.json / 截图×6。

## 4. 观察项（非缺陷）

| 编号 | 内容 | 处置 |
|---|---|---|
| O-05 | store state 初始化直接读 localStorage 快照（未经 setUser 归一化）：遗留数值 role 数据在 /me 成功前 isAdmin 暂为 false | 稳态下 setUser 写入的已是字符串；持 token 刷新即 /me 归一化；无 token 时 isAdmin=false 语义正确。**过渡期边缘行为，不判缺陷**；阶段二动态抽测覆盖「阶段一遗留 localStorage 数值 role→刷新恢复」场景确认收敛 |
| O-01 | EP chunk 警告（沿用跟踪） | 阶段五评估 |

## 5. 结论与下一步

1. **dev-3 阶段二静态验收通过**：任务单 1~8 全过、ST-07 收敛核验通过、独立构建/grep/基线全过、缺陷 0。
2. **三人交付齐备**：dev-1 ✅（含 CR-07+O-03 闭环，DQ-0009 动态 55/55、JaCoCo 95.39%、新 jar 29,582,546B）/ dev-2 ✅ / dev-3 ✅。
3. 下一步：tester 编写阶段二联合窗口脚本（后端 API 黑盒抽测+JWT 自签工具+前端 CDP 真实链路回归）→ 申请联合 DQ → mvn test 55 独立复跑+JaCoCo 重建+契约抽测（TC-PROD-003 转义/ST-11 繁忙文案/63 用例抽测）+基线复核 → 阶段二验收报告。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项；未启动服务、未写库、未触碰他人窗口。*
