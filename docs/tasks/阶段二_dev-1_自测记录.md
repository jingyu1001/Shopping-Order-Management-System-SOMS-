# 阶段二 · dev-1 · 后端业务自测记录

> 记录人：dev-1 ｜ 日期：2026-12-13 ｜ 任务单：`docs/tasks/阶段二_任务单_dev-1_后端业务.md`
> 唯一实现依据：`docs/architecture/阶段二接口契约.md` v1.0（字段/错误码/msg 文案照抄实现）
> DQ 窗口：**DQ-20261213-0006**（12:08 批准，12:12:53 释放，用时约 4 分钟，远早于 12:23 期限）
> 范围纪律：只动 `backend/**`；未改 schema.sql；未 git commit；写库仅 SOMSTEST 前缀测试数据并全部清理；硬边界（地址/购物车/订单/统计 API）未越。

## 1. 交付概览

backend/ 共 **80 文件**（Java 74：主代码 65 + 测试 9；另 pom.xml / application.yml / messages.properties / lombok.config / .gitignore / sql/schema.sql）。阶段二新增 53 个 Java 文件、修改 3 个（GlobalExceptionHandler / WebConfig / application.yml）。

| 模块 | 交付 | 契约依据 |
|---|---|---|
| JWT 基础设施 | JwtUtil（jjwt 0.12.6 HS256，claims sub/username/role/iat/exp）、JwtInterceptor（白名单+401/403+UserContext ThreadLocal+afterCompletion 清理）、WebConfig 注册、JwtProperties | §0/§0.1 |
| 正式密钥（R-02） | SecureRandom 32 字节 Base64（44 字符）替换占位；`jwt.secret: ${SOMS_JWT_SECRET:<开发密钥>}` 环境变量可覆盖；注释口径契约原文照抄；`jwt.expire-seconds: 86400` | §0.1 |
| 认证 | AuthController/AuthService：register（校验+查重+DuplicateKeyException 兜底+BCrypt，不发 token）、login（防枚举统一文案；禁用在密码校验通过后 403）、me | §1 |
| 商品公开 | CategoryController（sortOrder/id 升序全量）、ProductController（MP 分页仅上架 createdAt/id 降序、categoryId 不存在→空 records、keyword trim≤50 预编译 LIKE、详情不存在/下架统一 404、非数字 id→400「商品ID非法」局部处理器） | §2 |
| 后台分类 | AdminCategoryController：列表带 productCount（GROUP BY 含下架）、CRUD、重名 400、删除引用拦截 400 | §3 |
| 后台商品 | AdminProductController：分页含下架 status 筛选（size 默认 10）、GET {id} 编辑回显可查下架、POST/PUT 全字段校验、PUT 全量更新缺省语义（UpdateWrapper 显式 set 含 description=null）、status 幂等、DELETE order_item 引用拦截+事务删除+cart_item 清理 | §4 |
| 个人中心 | UserController：profile GET/PUT（userId 取自 JWT；null=不改/空串清空 phone/email/nickname 空串不改；username/role/status 不接受前端改）、password（旧密码 BCrypt/新旧相同/confirm/首尾空白校验链） | §5 |
| 实体/Mapper/DTO/VO | User/Category/Product/CartItem/OrderItem 实体+Mapper；请求 DTO 7 件带 jakarta.validation；查询对象 2 件；VO 9 件（role 出口映射字符串，绝不外泄 passwordHash） | §0/任务单 §1.8 |
| 角色口径 | common/Role 枚举：DB 0/1 ↔ CUSTOMER/ADMIN 仅在签发/VO 出口映射 | 架构 v1.2 §7.1 |

## 2. 执行步骤与结果

### 2.1 纯编译（免申请，DQ 前）

```
mvn -B -DskipTests package → BUILD SUCCESS（主代码+测试代码全部编译通过）
产物 target/soms-backend-0.1.0.jar（可执行）
```

### 2.2 启动与冒烟（DQ 内，12:09:31 启动 PID=25524）

冒烟脚本 `backend/target/smoke-phase2.ps1`（37 项断言）**全 PASS**，覆盖：
- 阶段一锚点回归：health/db-check 契约不变 ✓
- 注册→登录（CUSTOMER/ADMIN、expiresIn=86400）→me→无 token/伪造 token 401 ✓
- 分类 4 项/keyword 搜索/详情/404 文案/非法 ID ✓
- 后台：顾客 403「无管理员权限」、分类列表 productCount=3、新增/重名/删除引用拦截、商品新增/价格校验/编辑回显/下架后公开 404/status 幂等/下架可回显/全量修改缺省语义（description=null、imageUrl=""、status=1）/删除商品/删除空分类 ✓
- 个人中心：profile GET/部分更新/空串清空+昵称空串不改/改密成功/新密码可登录/旧密码失效/旧密码错误文案 ✓
- SeedPasswordRunner 日志：admin/demo「已是合法 BCrypt 哈希，跳过重置（幂等）」✓

### 2.3 mvn test + JaCoCo（DQ 内，12:11:55）

```
Tests run: 51, Failures: 0, Errors 0, Skipped: 0 → BUILD SUCCESS（25.45 s）
AuthApiTest 12 / ProductPublicApiTest 11 / AdminCategoryApiTest 5 / AdminProductApiTest 9
UserCenterApiTest 5 / GuardApiTest 6 / HealthControllerTest 2 / HealthControllerDbDownTest 1
```

**JaCoCo 整体行覆盖：576/605 = 95.21%（硬指标 ≥60% 超额达成）**

| 包 | 行覆盖 |
|---|---|
| controller / controller.admin | 100%（38/38）/ 100%（19/19） |
| service.impl | 95.3%（242/254） |
| interceptor | 93.5%（43/46） |
| util | 96.3%（26/27） |
| common | 92.4%（61/66） |
| config / entity / vo / dto.* | 100% |
| runner | 75%（18/24，CommandLineRunner 不在测试上下文执行，由真实启动日志验证） |
| SomsApplication | 33.3%（main 方法不计） |

报告：`backend/target/site/jacoco/index.html`（CSV/XML 同目录）。lombok.config 已加 `lombok.addLombokGeneratedAnnotation=true`，生成代码（equals/hashCode 等）按行业惯例不计入覆盖。

### 2.4 清理与基线（DQ 内，两次复核）

冒烟后与 mvn test 后各复核一次，均：
```
user=2 category=4 product=8 address=1 cart_item=0 orders=0 order_item=0
SOMSTEST 残留=0（含 PLACEHOLDER 检查=0）  合法 $2a$ 60 字符哈希=2
```
测试数据纪律：用户名 SOMSTEST_（契约正则不含连字符）、分类/商品/订单号 SOMSTEST-；集成测试 @AfterEach 自动清理 + 冒烟脚本显式清理 SQL 双保险。

### 2.5 停进程与释放

按 PID 停止（Stop-Process -Id 25524），8080 无监听确认（12:12:53），已发【释放】DQ-20261213-0006。

## 3. 过程中发现并解决的问题（如实记录）

| # | 问题 | 定位 | 解决 |
|---|---|---|---|
| 1 | MockMvc 不解码 URL 中 %20，keyword trim 用例首跑失败 | surefire 报告 expected 1 but was 0 | 改用 `.param("keyword"," 耳机 ")` 直传原值；真实 HTTP（冒烟 Invoke-WebRequest）解码正常不受影响 |
| 2 | JaCoCo 报告偶发读到旧 exec（fork JVM 退出 dump 与 report 竞态 + exec 追加模式混旧会话），首跑显示 11% 假象 | exec 时间戳与 mvn 结束时间同秒 | 清空 exec 重跑即 95.21%。**tester 复跑提示：mvn test 后若覆盖率异常偏低，单独重跑 `mvn jacoco:report` 即可**（exec 在 `${user.home}/.soms-build/jacoco.exec`） |
| 3 | PS 5.1 读无 BOM UTF-8 脚本按 ANSI 解析致中文乱码报错 | 冒烟脚本首跑 ParseException | 补 UTF-8 BOM 后正常（脚本在 target/，不入库） |
| 4 | mysql stderr 警告在 EAP=Stop 下中断脚本 | 冒烟脚本清理步 | 清理/基线改直连方式补完，结果已复核 |

## 4. 设计决策备忘（契约未明说处的实现口径）

1. **500 文案分路径（O-03 定稿对齐版）**：契约 §0 O-03 定稿「/api/health、/api/db-check 维持阶段一行为零变化；其余业务接口统一『服务器繁忙，请稍后重试』」。GlobalExceptionHandler 兜底仅对两个阶段一锚点返回「服务器内部错误」，**其余全部业务接口（含 admin/user）返回「服务器繁忙，请稍后重试」**。初版实现曾按 §1.1/§1.2/§2.3 局部文案将 admin/user 归入旧文案，tester 静态核验指出与 §0 定稿不符（定稿晚于实现，不判缺陷），已于 CR-07 同批修正（见 §8.3）。
2. **商品详情非数字 id**：ProductController 局部 @ExceptionHandler(MethodArgumentTypeMismatchException) → 400「商品ID非法」（契约 §2.3）；后台同类型错误走全局 400「参数类型不正确」（契约未定稿，合理兜底）。
3. **JSON 语法错误/缺失** → 全局 400「请求体格式不正确」（契约未定稿，合理兜底）；query 类型不匹配中文提示见 messages.properties。
4. **PUT 商品全量更新**：MP updateById 忽略 null，改用 LambdaUpdateWrapper 显式 set 实现「未提交可选字段置缺省」（description=null 可落库）。
5. **profile 清空语义**：空串 → DB NULL（VO 输出 null）；无任何变更字段时不发 UPDATE。
6. **登录防枚举**：用户不存在与密码错误同文案同 code；禁用判断在密码校验通过后（契约顺序）。
7. **keyword 校验**：trim 后 >50 → 400「搜索关键词不能超过50个字符」；空串不筛选。
8. **分类/商品名 trim 后入库**；重名查重排除自身（修改场景）。

## 5. 错误文案清单（供 tester/dev-2/dev-3 逐字核对，均已实测）

| 场景 | code | msg |
|---|---|---|
| 未登录/过期/伪造 token | 401 | 登录已失效，请重新登录 |
| 顾客访问 /api/admin/** | 403 | 无管理员权限 |
| 登录用户不存在或密码错误 | 400 | 用户名或密码错误 |
| 禁用账号登录 | 403 | 账号已被禁用，请联系管理员 |
| 注册重复用户名 | 400 | 用户名已被注册 |
| 用户名格式非法 | 400 | 用户名须为4~20位字母、数字或下划线 |
| 两次密码不一致 | 400 | 两次输入的密码不一致 |
| 密码首尾空白 | 400 | 密码不能包含首尾空白 |
| 公开详情不存在/下架 | 404 | 商品不存在或已下架 |
| 公开详情 id 非法 | 400 | 商品ID非法 |
| 后台分类/商品不存在 | 404 | 分类不存在 / 商品不存在 |
| 分类重名 | 400 | 分类名已存在 |
| 分类删除引用拦截 | 400 | 该分类下存在商品，无法删除，请先移除或转移商品 |
| 商品删除订单引用拦截 | 400 | 该商品存在历史订单，无法删除，建议改为下架 |
| 所选分类不存在 | 400 | 所选分类不存在 |
| status 非 0/1 | 400 | 状态值非法 |
| 价格/库存/名称/描述校验 | 400 | 价格必须大于0 / 价格最多两位小数 / 库存不能为负数 / 商品名称不能为空 / 商品描述不能超过2000个字符 等 |
| 旧密码错误 | 400 | 旧密码错误 |
| 新旧密码相同 | 400 | 新密码不能与旧密码相同 |
| 手机号/邮箱格式 | 400 | 手机号格式不正确 / 邮箱格式不正确 |
| 昵称超长 | 400 | 昵称不能超过30个字符 |
| 阶段一锚点（/api/health、/api/db-check）500 | 500 | 服务器内部错误 |
| 其余全部业务接口 500（含 auth/products/admin/user，O-03 定稿） | 500 | 服务器繁忙，请稍后重试 |

## 6. 联调指引（dev-2/dev-3）

- 启动：`& "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe" -jar "<workspace>\backend\target\soms-backend-0.1.0.jar"`（JDK21 全路径；PATH 默认 java 是 1.8）。jar 已 package。
- 库基线就绪（schema v1.1，CR-04 文案在库），admin/admin123、demo/demo123 可登录。
- 注册用户名正则 `^[A-Za-z0-9_]{4,20}$` 不含连字符 → SOMSTEST_ 下划线前缀。
- role 响应恒字符串 CUSTOMER/ADMIN；分页 {records,total,page,size}；时间 yyyy-MM-dd HH:mm:ss；金额 number 两位小数。
- 改密成功后旧 token 24h 内仍有效（契约 §0.1 已声明裁剪），前端须主动清 token 跳登录。
- 环境变量 SOMS_JWT_SECRET 可覆盖开发密钥（生产口径，注释已按契约原文落地）。

## 7. 遗留与移交

1. S-01（@MockBean 迁移）：Boot 升级时处理，本阶段不动（lead 口径）。
2. R-01（yml 口令外置）：实训接受硬编码，阶段五交付清单列已知限制（lead 口径）。
3. 阶段三复用点：cart_item 清理逻辑已实现；OrderItem 实体/Mapper 已就绪；订单状态机/防超卖属阶段三。
4. JaCoCo exec 竞态提示见 §3.2；tester 复跑 mvn test 后如覆盖率异常，单独重跑 mvn jacoco:report。

## 8. CR-07 增补（keyword 通配符转义，2026-12-13 中午 lead 派单）

> 背景：tester 静态验收 Q-01 提出 LIKE 通配符未转义（搜「%」匹配全表）；lead 裁定采 A，
> architect/lead 落契约 CR-07（§2.2/§4.1：用户输入通配符 %/_ 须转义为字面量，按字面子串匹配）。

### 8.1 实现（已完成，mvn test-compile BUILD SUCCESS）

- `ProductServiceImpl.normalizeKeyword`：trim/长度校验后转义 `\→\\`、`%→\%`、`_→\_`
  （MySQL LIKE 默认转义符 `\`，随 MP `.like()` 预编译参数生效，等价 `ESCAPE '\'`）。
- **公开列表与后台列表共用该入口**（`AdminProductServiceImpl` 复用调用），一处修改两处生效。
- 单测 +2（总用例 51→53）：
  - `ProductPublicApiTest.keywordWildcardsLiteral`：搜 % 命中 1 条字面 % 商品、搜 _ 命中 1 条字面 _ 商品、组合「50%」字面匹配（种子 8 商品名无 %/_，不误命中）。
  - `AdminProductApiTest.keywordWildcardsLiteralAdmin`：后台含下架商品同断言。
- O-03 对齐再 +2（总用例 53→55）：`O03BusyMessageTest`（@MockBean 模拟 Mapper 故障，不触库）——auth 路径与 admin 路径未处理异常均 500「服务器繁忙，请稍后重试」；阶段一锚点旧文案回归由 HealthControllerDbDownTest 维持。
- O-02 顺手关闭：application.yml 头注释更新为阶段二/架构 v1.2/契约 v1.0（含 CR-07）。
- 契约 §0 O-03（500 分路径）已由 lead 补记，与 §4.1 实现口径一致。

### 8.2 触库验证（DQ-20261213-0009，12:22 批准 → 12:23:55 完成释放，用时约 2 分钟）

- mvn package（含测试）：**55/55 全绿**（原 51 + CR-07 转义 2 + O-03 繁忙文案 2），BUILD SUCCESS 24.8s。
- jar 重打包：12:23:52，29,582,546 字节（含 CR-07/O-03 修正；dev-3 DQ-0008 释放、resource-mgr 实测 8080 无监听后覆盖，无文件锁风险）。
- JaCoCo 整体行覆盖：**579/607 = 95.39%**（清 exec 重跑 + 单独重出报告规避 dump 竞态）。
- 基线复核：2/4/8/1/0/0/0、双前缀残留 0、合法哈希 2/2 ✓；未复跑 schema、未动种子。
- 已发【释放】DQ-20261213-0009；结果已通知 tester（TC-PROD-003/ST-08/ST-11 断言可执行）抄送 lead，新 jar 知会 dev-2/dev-3。

### 8.3 O-03 定稿对齐修正（tester 静态核验提出，随 CR-07 同批处理）

- 契约 §0 L20 定稿：/api/health、/api/db-check 维持阶段一行为零变化；**其余业务接口统一「服务器繁忙，请稍后重试」**。
- 初版实现将 admin/user 归入「服务器内部错误」与定稿不符（定稿晚于实现，tester 不判缺陷）；已修正 GlobalExceptionHandler：仅两个阶段一锚点保留旧文案，其余全部业务接口繁忙文案。§4.1/§5 表述已同步更正。
- 阶段一回归不受影响：HealthControllerDbDownTest 断言 /api/db-check →「服务器内部错误」维持通过。
- tester 计划新增 ST-11 按定稿断言（health/db-check 旧文案回归 + 其余业务接口繁忙文案），联合窗口抽测。