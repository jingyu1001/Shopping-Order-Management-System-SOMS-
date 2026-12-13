# 阶段二 · dev-3 自测记录（认证工程化 + 后台管理页）

> 记录人：dev-3 ｜ 任务单：`docs/tasks/阶段二_任务单_dev-3_前端工程化与后台.md`
> 依据：阶段二接口契约 v1.0（字段级）、架构 v1.2 §7.1、布局 §3.2/P11/P12
> 状态：**tester 静态验收通过（缺陷 0）**，待联合 DQ 动态抽测；DQ-0008 已办结释放、基线恢复
> 最后更新：2026-12-13（tester 静态验收结论落痕）

## 1. 交付清单进度（任务单 §1）

| # | 项 | 状态 | 说明 |
|---|---|---|---|
| 1 | http.js 认证启用 | ✅ | 阶段一已实现并沿用：Bearer 读 store.token；401→logout→/login?redirect=；其余 ElMessage(msg)+reject；网络友好提示 |
| 2 | api 模块全量 | ✅ | auth.js（register/login/getMe）、product.js（getCategories/getProducts/getProductDetail）、admin/category.js（list/create/update/delete）、admin/product.js（list/get/create/update/updateStatus/delete）、user.js（getProfile/updateProfile/updatePassword）——字段/路径/错误语义严格按契约 v1.0 |
| 3 | userStore 收敛 + /me 刷新恢复 | ✅ | setUser 唯一归一化点（1/'1'→ADMIN、0/'0'→CUSTOMER、字符串透传）；isAdmin getter 数值兼容已删（=role==='ADMIN'）；setLogin({token,user,userInfo}) 兼容契约形状与阶段一 dev-2 签名；main.js 挂载后持 token 调 getMe→setUser，401 拦截器清 token |
| 4 | 守卫真实化 | ✅ | requiresAuth 读 store.isLoggedIn(token)、requiresAdmin 读 store.isAdmin（归一化字符串）；顾客入 /admin→403 提示跳 /；未登录→/login?redirect=；守卫内零数值判断 |
| 5 | CategoryManage（P11） | ✅ | PageTable 壳全量不分页；列 ID/名/排序/商品数/创建时间/操作；新增/编辑对话框（名 1~30、排序 0~9999）；删除二次确认；400 引用拦截/重名文案拦截器原样展示 |
| 6 | ProductManage（P12） | ✅ | 筛选（关键词≤50/分类/状态）+查询/重置；表格缩略图 48px（加载失败灰占位）/名/分类/价格右对齐两位小数/库存/Switch/创建时间/操作；Switch PUT status 幂等、失败不写值自动回滚；编辑回显走 GET /admin/products/{id}（含下架+description）；删除二次确认+订单引用拦截文案；分页 size=10 |
| 7 | AdminLayout 真实化 | ✅ | 菜单激活随路由（既有）；面包屑当前页真实标题+首项可点回 /admin；昵称读 store（/me 恢复后自动更新）；退出清 token 跳登录 |
| 8 | Dashboard/OrderManage/UserManage 占位保留 | ✅ | 未动（阶段四） |
| 9 | 素材入位 | 🔄 | **已入位并闭环 3/8：cup（lead 裁定 A 口径）+ organizer + earphone**（designer 正式指令+独立 MD5 复核通过：organizer DCAA5C67…7D9 / earphone A43E3B90…CB5E，字节数吻合；台账 §2 齐全，README 留痕口径获认可）；earphone 灰占位撤销闭环（零代码改动）；排版观察项 lead 裁定不加描边保持摄影原样；**pens 已入位并全流程闭环（4/8，designer 独立 MD5 复核通过 B7961C22…41CE/20089B，本批素材设计侧全部闭环）**：台账 §2 齐全，README 留痕已追加（含后期备案与构图裁定）；**缺 4 类 keyboard/powerbank/se-book/coffee 灰占位并行**（lead 裁定报缺不阻塞；keyboard 转灰占位兜底覆盖零改动；artist 网络恢复再试缺项） |

## 2. 已执行自测（免申请项）

| # | 项目 | 方法 | 结果 |
|---|---|---|---|
| 1 | 3 个改动 .vue 静态编译 | compiler-sfc parse+compileScript+compileTemplate | ✅ AdminLayout/CategoryManage/ProductManage 全过 |
| 2 | 8 个 .js 语法 | node --check | ✅ main/user store/auth/product/user/admin×2/router 全过 |
| 3 | 统一 build（第一次） | npm run build | ❌→✅ 集成问题：dev-2 Home.vue 旧文件引用 '@/api/catalog'（时序差）；知会后 dev-2 修正 import 为 '@/api/product'，复跑通过（6.42s，零集成问题） |
| 5 | 统一 build（dev-2 五项修正后） | npm run build | ✅ 6.42s；home-seeds.js 删除零残留；chunk 口径与阶段一一致 |
| 4 | 契约面同步 dev-2 | send_message 逐条 | ✅ 模块名/函数名/setLogin 双兼容/setUser 提供/http.js 不变 |

## 3. DQ 自测预案（待 dev-1 交付后执行，与 dev-2 串行）

后端状态（dev-1 同步）：阶段二接口预计 40~60 分钟交付；8080 当前空闲无常驻进程；库已就绪（schema v1.1、CR-04 在库、admin/demo 真实哈希、基线 2/4/8/1、无 SOMSTEST 残留）。

- 启动方式（DQ 内由我启动，结束按 PID 停）：`C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe -jar backend\target\soms-backend-0.1.0.jar`（勿用 PATH 默认 java 1.8）
- 资源申请写清：5173 + 浏览器 + 8080（由我启动）+ MySQL 写（SOMSTEST 纪律）；≤15 分钟
- **命名纪律（dev-1 提醒）**：注册用户名正则不含连字符 → 测试用户用 `SOMSTEST_xxx`（下划线）；分类/商品名可用 `SOMSTEST-` 前缀
- 顺序：dev-2 先申请（其视图侧已就绪），释放后通知我 → 我申请 → 批准才启动
- 自测清单（任务单 §2）：
  1. admin/admin123 登录 → 跳 /admin（role=ADMIN 字符串）
  2. 分类 CRUD：新增 SOMSTEST-分类 → 编辑改名/排序 → 重名 400 文案 → 删除（空分类成功；有商品分类 400 引用拦截文案原样）
  3. 商品 CRUD：新增 SOMSTEST-商品（价格/库存/分类校验）→ 编辑回显（含 description、下架商品可查）→ 删除（无订单引用成功）
  4. 上下架 Switch：即时生效、幂等（重复同状态 200）、失败回滚 UI（可断网模拟）
  5. 顾客 demo 登录访问 /admin → 403 提示跳 /；顾客 token 调 /api/admin/** → 403「无管理员权限」
  6. 未登录访问 /admin、/profile → /login?redirect=；伪造 token → 401 清 token 跳登录
  7. 刷新恢复：登录后 F5 → /me 恢复昵称/角色
  8. 颜色纪律复查：无渐变/无自定义彩色（截图像素分析复用阶段一方法）
  9. 清理：删除 SOMSTEST_ 用户与 SOMSTEST- 分类/商品，恢复基线 2/4/8/1；停 5173/8080（按 PID）/浏览器 → 【释放】

## 3.1 联调准备（dev-1 已正式交付）

- 后端交付信号（dev-1）：契约 v1.0 全量落地；冒烟 37 PASS、mvn test 51/51、JaCoCo 95.21%；jar 12:04 package；8080 空闲。
- 断言依据：`docs/tasks/阶段二_dev-1_自测记录.md` §5 错误文案清单（401「登录已失效，请重新登录」/403「无管理员权限」/分类删除引用拦截/商品订单引用拦截/重名/状态值非法等逐字核对）+ §4 实现口径（profile 清空→null、PUT 全量更新、keyword>50 文案）。
- 我的 http.js/两管理页均原样展示后端 msg（拦截器统一），前端预校验文案与后端文案独立不冲突。
- DQ 顺序：dev-2 已正式申请在前（12:1x），其释放通知我后我即提【调试申请】。

## 3.2 DQ-20261213-0008 浏览器自测结果（12:17 批准，窗口内释放办结）

方法：双服务自启（JDK21 jar + vite）+ Edge headless CDP（Node 内置 WebSocket 脚本，无新依赖）+ API 断言 + MySQL 只读复核。
证据：`docs/tasks/阶段二_dev-3_自测截图/dq8-results.json`（首跑 18 项）、`dq8-retest-results.json`（修正补测 4 项）、截图 dq8-{admin-dashboard,category-list,product-list,admin-restored,category-blocked,product-switch}.png。

| 项 | 断言 | 结果 |
|---|---|---|
| S0 | 双服务就绪（health/5173） | ✅ |
| S1 | 未登录 /admin → /login?redirect=/admin | ✅ |
| S2 | admin/admin123 登录 → /admin，5 菜单，昵称「系统管理员」 | ✅ |
| S3 | 分类列表基线 4 行 | ✅ |
| S4 | 新增 SOMSTEST-分类A（排序 99）→ 5 行 | ✅ |
| S5 | 重名 → 400「分类名已存在」原样展示，对话框保持 | ✅ |
| S6 | 编辑回显+改名 → 列表更新 | ✅ |
| S7 | 删除空分类（二次确认）→ 回 4 行 | ✅ |
| S8R | 删除有商品分类 → 400「该分类下存在商品，无法删除，请先移除或转移商品」原样 | ✅（首跑 FAIL 为脚本旧 MessageBox 残留误判，补测实证） |
| S9 | 商品列表 8 行「共 8 条」size=10 | ✅ |
| S10R | Switch 下架→上架即时生效并还原（is-checked 翻转+「已下架」「已上架」消息） | ✅（首跑 aria 属性取错+旧消息未清，补测实证；幂等由 dev-1 冒烟覆盖） |
| S11 | 编辑回显 = GET /admin/products/{id}（name/price/stock/description/imageUrl 逐项相等，含下架可查） | ✅ |
| S12 | UI 对话框新增 SOMSTEST-商品T（分类下拉/价格 9.90/库存 5）→ 9 行 | ✅ |
| S13R | 删除商品（二次确认）→ 回 8 行 | ✅（首跑脚本确认框时序误判，补测实证） |
| S14 | 顾客 demo 入 /admin → 「无权限访问后台管理（403）」跳 / | ✅ |
| S15 | 伪造 token → /me 401 清 token 跳 /login?redirect= | ✅ |
| S16 | 登录后刷新 → /me 恢复昵称「系统管理员」 | ✅ |
| S17R | 基线复核：分类 4/商品 8/双前缀 SOMSTEST 零残留 | ✅ |

清理与停进程实测：users=2/addresses=1/cart=0/orders=0（只读 SELECT）；SOMSTEST-分类A/A改 UI 删除、SOMSTEST-商品T(id=40) 删除；java 按 PID 停、vite 停、Edge 16 进程清零；8080/5173/9222 FINAL 均无监听。【释放】已发 resource-mgr 办结。
首跑 3 个 FAIL 均为**自测脚本断言缺陷**（非产品缺陷），修正后 4/4 实证通过；如实留痕不掩盖。

## 3.3 待执行

- [x] dev-2 视图齐后统一 npm run build（✅ 6.42s）
- [x] dev-1 交付确认 + 文案清单备妥
- [x] DQ-0008 浏览器自测 18 项全过 + 清理 + 释放办结
- [ ] 素材入位（cup 已闭环 1/8；r4 四张等正式指令；三张灰占位 lead 已裁）
- [ ] 交 tester 抄送 lead

## 3.4 后端 jar 更新知会（dev-1，12:23:52 重打包）

- 新 jar 29,582,546 字节，含 CR-07（keyword 通配符 %/_ 转义字面量）+ O-03 定稿（除 health/db-check 外业务接口 500 统一「服务器繁忙，请稍后重试」，取代其早期 §4.1 分路径口径）；55/55 测试全绿、JaCoCo 95.39%。
- 前端影响：**零改动**——http.js 原样展示后端 msg，O-03 文案变化自动生效；CR-07 属后端行为。DQ-0008 结果仍有效（后台 CRUD 正常路径行为不变）；后续复测（如需）用新 jar，tester 联合窗口亦用此 jar。

## 3.5 tester 静态验收（已通过，缺陷 0）

- 证据：`docs/test/reports/阶段二前端dev3静态验收记录.md`。
- 范围：清单 1~8 逐项核对；ST-07 核心核验（normalizeRole 仅 setUser 内调用、isAdmin 字符串判断、store 外数值 role 判断零残留）；两管理页走查（Switch 回滚/编辑回显/全量 payload/灰占位/价格右对齐）；独立 build ✓6.55s；纪律 grep 0 命中；基线独立复核证实 S17R；DQ-0008 18+4 项采信。
- 观察项 O-05（非缺陷，不动代码）：store 初始化直读 localStorage 快照，/me 成功前遗留数值 role 暂不归一化——tester 动态抽测覆盖「遗留数值 role→刷新恢复」场景确认收敛。
- 后续：tester 联合窗口脚本编写中（后端 API 抽测+JWT 自签+前端 CDP 真实链路），就绪申请 DQ，dev-3 待命配合。

## 4. 备注

- 测试数据纪律：DQ 自测写库只用 SOMSTEST- 前缀，结束清理恢复基线（种子 2 用户/4 分类/8 商品/1 地址）。
- role 口径：store 外零数值判断（守卫/AdminLayout/两管理页均只消费 store.isAdmin/userInfo）。
- 不 git commit；注释简体中文；未引入清单外依赖。