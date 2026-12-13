# 阶段二 · 后端业务静态验收记录（dev-1 交付）

> 验收人：tester ｜ 日期：2026-12-13 12:15~12:20 ｜ 依据：阶段二测试计划 v0.5（契约对齐版）、阶段二接口契约 v1.0、任务单 dev-1、架构 v1.2
> 交付方：dev-1（自测记录：DQ-20261213-0006，12:08→12:13 释放，resource-mgr 复核无违规；冒烟 37 项全 PASS、mvn test 51/51、JaCoCo 95.21%）
> 性质：**静态验收（读代码 + 纯编译 + grep + 只读，全部免申请项）**；动态复测（独立 mvn test/契约抽测）待三人交付后联合 DQ 窗口。
> 结论先行：**静态验收通过，缺陷 0（P0/P1/P2=0）**。后续对齐批已静态核验：Q-01 裁定 A（CR-07 转义）实现 ✅、O-03 定稿对齐修正 ✅（单测 51→55）、O-02 关闭 ✅；动态验证待 dev-1 DQ-0009 窗口（mvn test 55+重打包）与联合窗口。

## 1. 交付物完整性与范围纪律

- 80 文件口径核对：主代码 65 Java（glob 逐一清点一致）+ 测试 9（AbstractApiTest 基类 + Auth/ProductPublic/AdminCategory/AdminProduct/UserCenter/Guard 六组 + 阶段一 Health×2）+ pom/yml/messages.properties/lombok.config/.gitignore/schema.sql。
- **硬边界未越**：无地址/购物车/订单/统计 API（controller 清点：Auth/Category/Product/User/Health + admin×2，契约 §6 范围内）；CartItem/OrderItem 实体仅作引用检查/清理映射 ✓。
- schema.sql 未改（architect 原文件）；未 git commit；注释全简体中文 ✓。
- pom 与阶段一逐 artifactId 比对**零新增依赖**（jjwt 三件阶段一预引入本阶段启用）✓ ST-04。

## 2. 契约逐条走查（核心路径全审）

| 契约 | 实现核对结论 |
|---|---|
| §0 通用 | HTTP 恒 200 + code 分流 ✓；白名单**路径+方法双重匹配**（GET products/categories/health/db-check；POST register/login）✓；401/403 定稿文案常量 ✓；userId 一律 UserContext（JWT），DTO 无 userId 入参 ✓；首条字段错误（BindException findFirst）✓ |
| §0.1 JWT | jjwt 0.12.6 API（builder.subject/claim/signWith HS256；parser.verifyWith）✓；claims sub=userId 字符串/username/role/iat/exp ✓；expire-seconds=86400 ✓；**ST-06 密钥**：Base64 32 字节=44 字符随机串、`${SOMS_JWT_SECRET:...}` 环境变量覆盖结构、yml 注释与契约原文**逐字一致** ✓；UserContext ThreadLocal + afterCompletion remove ✓ |
| §1.1 注册 | 正则/长度/NotBlank/confirmPassword 必填 ✓；首尾空白/两次一致 Service 兜底 ✓；查重+DuplicateKeyException 唯一索引兜底 ✓；BCrypt 入库、role=0/status=1 ✓；昵称缺省/空串取 username ✓；**不发 token** ✓ |
| §1.2 登录 | **防枚举**：user==null ‖ !matches 统一 400「用户名或密码错误」✓；**禁用在密码校验通过后** 403「账号已被禁用，请联系管理员」✓；LoginVO{token,expiresIn,user{userId,username,nickname,role}} ✓ role 字符串出口映射 ✓ |
| §1.3 me | 七字段 VO（phone/email 可 null、createdAt 时间格式走 JacksonConfig）✓；用户已删 401 同文案 ✓ |
| §2.1 分类 | 全量 sortOrder/id 升序 ✓ |
| §2.2 列表 | 仅 status=1 ✓；createdAt/id 降序 ✓；page 默认 1≥1、size 默认 12 1~50（注解校验）✓；categoryId 不存在→空 records ✓；keyword trim>50→400 定稿文案、空串不筛选 ✓；MP 分页插件 + 批量联查分类名（无 N+1）✓ |
| §2.3 详情 | 不存在/下架统一 404「商品不存在或已下架」✓；id≤0→400「商品ID非法」；非数字 id 局部 @ExceptionHandler→400 同文案 ✓ |
| §3 分类管理 | productCount 一次 GROUP BY（**含下架**，常量注解 SQL 预编译）✓；重名查重排除自身+唯一索引兜底 ✓；删除引用拦截 400 定稿文案（含下架）✓；404「分类不存在」✓；name trim、sortOrder 0~9999 默认 0 ✓ |
| §4 商品管理 | 列表含下架/status 筛选 0/1/size 默认 10 ✓；**§4.2 编辑回显可查下架** ✓；**price>0**（@DecimalMin inclusive=false「价格必须大于0」）/≤99999999.99/@Digits(8,2) ✓；stock≥0 ✓；name 1~100/description≤2000/imageUrl≤255 ✓；分类存在校验「所选分类不存在」✓；**§4.4 全量更新** LambdaUpdateWrapper 显式 set（description=null 可落库、imageUrl 缺省 ''、status 缺省 1）✓；**§4.5 status 幂等**同状态直接 return 200 ✓、非法值「状态值非法」✓；**§4.6 删除** @Transactional(rollbackFor) + order_item 引用拦截 400 定稿文案 + **cart_item 同步清理** + 物理删除 ✓ |
| §5 个人中心 | profile GET 七字段**不含哈希** ✓；**§5.2 部分更新**：nickname null/空串=不改、phone/email null=不改/空串置 NULL、无变更不发 UPDATE ✓；手机/邮箱正则（空串放行）+≤50 ✓；username/role/status DTO 无字段不可改 ✓；**§5.3 改密**：首尾空白/新旧相同/confirm/旧密码 BCrypt 校验链文案逐字 ✓、新密码 BCrypt 入库 ✓ |
| 异常兜底 | 类型不匹配 400「参数类型不正确」（messages.properties 中文兜底）；坏 JSON 400「请求体格式不正确」；500 分路径（见 §4 知悉口径）✓ |

## 3. 静态检查与独立复核（ST-01~10）

| 编号 | 结果 | 证据 |
|---|---|---|
| ST-01 编译告警 | ✅ | tester 独立 `mvn -B -DskipTests package` BUILD SUCCESS 4.15s，[WARNING]/[ERROR] **0 命中**（mvn-package-tester-s2.log） |
| ST-02 SQL 注入 | ✅ | Java 源码 `\$\{` **0 命中**；MP wrapper 参数绑定 + 常量注解 SQL（countGroupByCategory）+ Runner JdbcTemplate ? 占位 |
| ST-03 密码明文 | ✅ | vo/ 目录 passwordHash|password_hash **0 命中**（VO 零哈希外泄）；BCrypt 全链；System.out/printStackTrace 0 命中 |
| ST-04 依赖审批 | ✅ | pom 零新增（jjwt 阶段一预引入）；lombok.config/messages.properties 属配置非依赖 |
| ST-05 残留/注释 | ✅ | 无调试残留；注释全简体中文 |
| ST-06 jwt 密钥（R-02） | ✅ | 见 §2 契约 §0.1 行：44 字符 Base64 随机、环境变量覆盖、注释逐字、86400 |
| ST-07 role 口径（后端侧） | ✅ | Role 枚举唯一映射点（签发/VO 出口）；claims/VO 恒字符串；DB TINYINT 不出接口。前端收敛归 dev-3 验收（其记录称 setUser 归一化+数值兼容已删，待核） |
| ST-08 LIKE 转义 | ⚠️ **口径问题 Q-01** | MP `.like()` 预编译 CONCAT('%',?,'%')——**注入安全 ✓**，但 keyword 内 %/_ 通配符**未转义**（搜「%」会匹配全表）。契约 §2.2 仅写「预编译 LIKE」未明确要求转义；测试计划 TC-PROD-003/ST-08 按最佳实践预期了转义。**属测试预期与契约措辞的口径差，非实现违约**，报 lead/architect 裁定（见 §5） |
| ST-09 事务与守卫 | ✅ | 删除商品 @Transactional(rollbackFor=Exception.class)+cart 清理；分类删除前置拦截；查重+唯一索引双兜底 |
| ST-10 JWT 实现 | ✅ | 见 §2；另核：OPTIONS 预检放行（CORS）、token 解析失败统一 401 不区分原因（防探测）、sub 非数字 401 |

## 4. 知悉口径（dev-1 自测记录 §4 设计决策，tester 核对认可）

1. **500 文案分路径**：/api/auth/** 与 /api/products** → 「服务器繁忙，请稍后重试」（契约 §1/§2.3 定稿）；其余（db-check/admin/user）→ 「服务器内部错误」（契约未指定，保阶段一已验收行为零变化）。核对 GlobalExceptionHandler 实现一致，**认可**（建议 architect 在契约补记一句以免后续歧义，非阻塞）。
2. 后台非数字 id → 400「参数类型不正确」、坏 JSON → 400「请求体格式不正确」：契约未定稿处的合理兜底，**认可**，用例按此断言。
3. PUT 全量更新用 UpdateWrapper 显式 set（MP updateById 忽略 null 的规避）：**与契约 §4.4 语义一致**，TC-ADM-012 按此验证。
4. profile 空串→DB NULL（VO 输出 null）、无变更不发 UPDATE：与 §5.2 一致 ✓。
5. lombok.config 排除生成代码计入覆盖：行业惯例（JaCoCo 0.8.12 自动排除 @Generated），**认可**。
6. JaCoCo exec 竞态提示（覆盖率异常偏低时单独重跑 mvn jacoco:report）：已知悉，联合窗口复跑按此预案。

## 5. 口径问题与观察项

| 编号 | 级别 | 内容 | 处置 |
|---|---|---|---|
| **Q-01** | 口径裁定 A（已闭环） | keyword LIKE 通配符未转义（契约原措辞差，非缺陷） | ✅ lead 裁定 A → CR-07 入契约 §2.2/§4.1 → dev-1 实现（normalizeKeyword 先 \ 后 %/_ 转义，公开+后台共用入口）+单测 ×2；tester 静态核验通过（见 §9）；TC-PROD-003 解除挂起待动态执行 |
| O-02 | P3 观察（已关闭） | application.yml 头部注释陈旧 | ✅ dev-1 随 CR-07 批更新（阶段二/架构 v1.2/契约 v1.0 含 CR-07），tester 读回确认 |
| O-03 | 定稿对齐项（已闭环） | 500 分路径：契约 §0 定稿「除 health/db-check 外统一繁忙文案」，初版实现 admin/user 旧文案且 dev-1 曾误读为一致 | ✅ tester 引契约原文提请 → dev-1 核对修正（仅两锚点精确匹配保留旧文案，其余全繁忙）+自测记录 §4.1/§5/§8.3 如实更正 + O03BusyMessageTest ×2（总 55）；tester 静态核验通过（见 §9）；ST-11 动态断言待 DQ-0009/联合窗口 |

## 6. 覆盖率与基线核验

- **JaCoCo 独立核算**（读 dev-1 DQ-0006 生成的 CSV 逐行求和）：LINE_COVERED=576 / (576+29)=605 → **95.21%，≥60% 硬指标超额达标** ✓；分包：HealthController 15/15、JwtInterceptor 43/46、AuthServiceImpl 38/41、AdminProductServiceImpl 76/78、UserServiceImpl 40/41。tester 独立 mvn test 复跑+报告重建在联合 DQ 窗口执行（竞态预案已知悉）。
- **基线核验顺延说明**：tester 12:15 只读核对时 user=4/SOMSTEST 残留=2/8080 BUSY——经查调度日志为 **DQ-20261213-0007（dev-2，12:14 批准，12:29 到期）窗口内合法测试状态**（其申请含注册 2 用户+1 禁用），**非 dev-1 清理失败**。dev-1 基线证据（DQ-0006 内两次复核 2/4/8/1/0/0/0、残留 0、哈希 2/2，resource-mgr 12:13 复查端口全 FREE）采信；tester 独立基线复核顺延至 DQ-0007 释放后/联合窗口内执行。**不触碰他人窗口内数据。**

## 7. 冒烟/用例判定（静态可验部分）

- 契约走查全过（§2 表）；ST-01~07/09/10 ✅；ST-08 挂 Q-01 待裁定。
- TC-REG/TC-LOGIN/TC-PROD/TC-ADM/TC-USER 静态可验预期全部与实现一致（动态实测留联合窗口）；TC-PROD-003 挂起待 Q-01。
- dev-2 阶段二口径变化知悉：home-seeds.js 已删除、首页接真实 API、加购阶段二口径（已登录→info 提示阶段三开放；游客→/login?redirect=）——TC-PROD-009/010 与前端用例在 dev-2/dev-3 验收时对齐，阶段一脚本为历史版本不复用断言。

## 8. 结论与下一步

1. **dev-1 阶段二后端静态验收通过**：契约 v1.0 逐条落地（含三处点名语义 §4.2/§4.5/§5.2）、缺陷 0、覆盖率硬指标超额（95.21%，CR-07/O-03 批后待重建核验）、R-02 密钥核验通过。
2. Q-01/O-02/O-03 全部闭环（§5/§9）；TC-PROD-003/ST-08/ST-11 断言维持定稿口径，待动态执行。
3. 动态复测：dev-1 DQ-0009 短窗（mvn test 55 复跑+重打包+JaCoCo/基线复核，排 dev-3 DQ-0008 后）→ 结果归档；联合窗口（三人齐后）独立复跑+契约抽测+基线独立复核。
4. 阶段一锚点回归（health/db-check 旧文案保持）纳入联合窗口冒烟 SM2-B02 与 ST-11。

## 9. 对齐批静态核验记录（CR-07 + O-03，2026-12-13 12:2x）

| 项 | 核验内容 | 结论 |
|---|---|---|
| CR-07 转义 | ProductServiceImpl.normalizeKeyword：trim→≤50 校验→空串 null→**先 \→\\ 再 %→\%、_→\_**（顺序正确防双重转义；MySQL LIKE 默认转义符 \ 随 MP .like() 预编译参数生效，等价 ESCAPE）；AdminProductServiceImpl L58 共用入口确认，公开+后台同时生效 | ✅ 与契约 §2.2/§4.1 CR-07 语义一致 |
| CR-07 单测 | ProductPublicApiTest.keywordWildcardsLiteral + AdminProductApiTest.keywordWildcardsLiteralAdmin 在位（grep 确认；字面 %/_ 商品命中断言，种子名无 %/_ 不误命中） | ✅ 51→53 |
| O-02 | application.yml 头注释更新为「阶段二/架构 v1.2/契约 v1.0（含 CR-07）」 | ✅ 关闭 |
| O-03 修正 | GlobalExceptionHandler.handleException：phase1Anchor=精确 equals /api/health、/api/db-check → 旧文案；**其余全部 → MSG_BUSY**；类注释同步 | ✅ 与契约 §0 L20 定稿逐字一致 |
| O-03 单测 | O03BusyMessageTest ×2：自签 token（JwtUtil.sign）+ @MockBean Mapper 抛故障（不触库）；auth 路径 /api/auth/me 与 admin 路径 /api/admin/categories 均断言 HTTP 200+code 500+「服务器繁忙，请稍后重试」；锚点旧文案回归由 HealthControllerDbDownTest 维持 | ✅ 53→55，与 ST-11 口径一致 |
| 记录更正 | dev-1 自测记录 §4.1（定稿口径+初版偏差如实记录）/§5 文案表/§8.3 对齐说明 | ✅ grep 复核在位 |
| 编译 | dev-1 报告 mvn test-compile BUILD SUCCESS（纯编译免申请）；tester 独立 package 复验安排在其 DQ-0009 重打包后/联合窗口 | ⏳ 动态待验 |

## 10. CR-07+O-03 动态验证归档（dev-1 DQ-20261213-0009，2026-12-13 12:22–12:23:55）

- **mvn package 含测试 55/55 全绿**：CR-07 转义 ×2（公开搜 %/_ 字面命中 1 条不匹配全表、组合「50%」字面匹配；后台含下架同断言）+ O-03 繁忙文案 ×2（auth/admin 路径 500 定稿文案）+ 原 51（含 db-check 锚点旧文案回归）。
- **jar 重打包**：12:23:52，29,582,546 字节（含两项修正）；dev-3 联调用新 jar（已知会）。
- **JaCoCo 整体行覆盖 95.39%（579/607）**：清 exec 重跑+单独重出报告（竞态预案生效），≥60% 硬指标超额。
- **基线复核**：2/4/8/1/0/0/0、双前缀残留 0、合法哈希 2/2；未复跑 schema、未动种子。窗口约 2 分钟已释放。
- 自测记录 §8.2 补记在位。**Q-01/CR-07/O-03 全链路闭环**；TC-PROD-003/ST-08/ST-11 断言可执行，tester 联合窗口独立复跑归档。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项；未启动服务、未写库、未触碰他人窗口。*
