# 阶段一 · dev-1 · 后端脚手架自测记录

> 记录人：dev-1 ｜ 日期：2026-12-13 ｜ 任务单：`docs/tasks/阶段一_任务单_dev-1_后端脚手架.md`
> DQ 窗口：**DQ-20261213-0001**（resource-mgr 2026-12-13 11:10 批准，11:16 释放，用时约 6 分钟，未超 15 分钟期限）
> 范围纪律：只动 `backend/**`；schema.sql 只执行未改文件；未 git commit；写库仅限 soms 库。

## 1. 环境

| 项 | 值 |
|---|---|
| JDK | 21.0.9（`C:\Users\ASUS\.jdks\ms-21.0.9`，JAVA_HOME 已指向；运行 jar 用全路径 java.exe） |
| Maven | 3.9.16（运行于 Java 21；`~/.m2/settings.xml` 已配阿里云镜像，拉依赖无失败） |
| MySQL | 8.0.44 @ 127.0.0.1:3306（root/123456），soms 库本次新建 |
| 工程 | `backend/` 单模块标准 Maven 布局，IDEA 直接 Open 即可 |

## 2. 依赖审批记录

- 任务单清单依赖全部引入：web、validation、mybatis-plus-spring-boot3-starter 3.5.9、mysql-connector-j（Boot 管理）、spring-security-crypto、lombok、jjwt 0.12.6（api/impl/jackson）、spring-boot-starter-test。
- **清单外补全 1 项（lead 已批准）**：`com.baomidou:mybatis-plus-jsqlparser:3.5.9`。原因：MP 3.5.9 起分页插件 `PaginationInnerInterceptor` 拆到该官方伴生模块，starter 不再传递（首次 package 编译报「找不到符号」，dependency:tree 证实无 jsqlparser）。lead 2026-12-13 裁定属清单内依赖的技术性补全，架构 §2 已补记。引入后依赖树：`mybatis-plus-jsqlparser:3.5.9 → com.github.jsqlparser:jsqlparser:5.0`。

## 3. 执行步骤与输出摘要

### 3.1 纯编译（免申请，DQ 前完成）

```
mvn -B -DskipTests package
→ BUILD SUCCESS（Total time 2.889 s，依赖缓存后）
→ 产物 target/soms-backend-0.1.0.jar（29,506,226 字节，spring-boot repackage 可执行 jar）
```

### 3.2 执行 schema.sql（DQ 内，11:10:59）

命令（cmd  stdin 重定向，字节级原样执行，规避中文路径经 `source` 的编码风险；schema.sql 文件未改动）：

```
cmd /c ""C:\mysql\mysql-8.0.44\bin\mysql.exe" --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 < "<workspace>\backend\sql\schema.sql""
→ exit=0
```

只读核验：7 表齐全（address / cart_item / category / order_item / orders / product / user）；种子 2 用户、4 分类、8 商品、1 地址 ✓

### 3.3 启动应用 + 种子密码重置（DQ 内，11:11:09）

```
Start-Process "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe" -jar target\soms-backend-0.1.0.jar（PID=2868，日志 target/app-stdout.log）
→ Started SomsApplication in 3.195 seconds；Tomcat started on port 8080
→ SeedPasswordRunner：
  种子密码重置：用户 admin 检测到占位符，已重置为真实 BCrypt 哈希（影响 1 行）
  种子密码重置：用户 demo  检测到占位符，已重置为真实 BCrypt 哈希（影响 1 行）
```

### 3.4 锚点接口验证（DQ 内，UTF-8 正确解码后的原始响应）

```
GET http://127.0.0.1:8080/api/health
→ {"code":200,"msg":"成功","data":{"app":"soms","status":"up","time":"2026-12-13 11:11:29"}}

GET http://127.0.0.1:8080/api/db-check
→ {"code":200,"msg":"成功","data":{"db":"up","product":"MySQL","version":"8.0.44"}}
```

与架构 §8.1 契约一致；time 为 yyyy-MM-dd HH:mm:ss（JacksonConfig 生效）✓

### 3.5 种子哈希只读核验（DQ 内）

```
SELECT username, LEFT(password_hash,4), CHAR_LENGTH(password_hash), password_hash LIKE '%PLACEHOLDER%' FROM soms.user ...
→ admin：$2a$ 开头，60 字符，无 PLACEHOLDER ✓
→ demo ：$2a$ 开头，60 字符，无 PLACEHOLDER ✓
→ information_schema 计 soms 表数 = 7 ✓
```

### 3.6 mvn test + JaCoCo（DQ 内，11:15:33）

```
mvn -B test
→ HealthControllerDbDownTest：Tests run 1, Failures 0, Errors 0（db-check 故障路径：HTTP 200 + code=500 + 通用提示）
→ HealthControllerTest：Tests run 2, Failures 0, Errors 0（health / db-check 真实触库）
→ 合计 Tests run: 3, Failures: 0, Errors 0, Skipped: 0；BUILD SUCCESS（14.3 s）
```

**JaCoCo 环境 workaround（实测定位，已写入 pom 注释）**：工程路径含中文与全角括号，JaCoCo agent 的 `destfile` 经 `-javaagent` 传递后无法在中文路径落盘（对照实验：ASCII 路径 ✓、8.3 短路径 ✓、中文路径 ✗，强制 `-Dsun.jnu.encoding=UTF-8` 亦 ✗；插件源码 `getDestFile().getAbsolutePath()` 证实相对路径会被绝对化，不可绕过）。解决：exec 数据文件改存 `${user.home}/.soms-build/jacoco.exec`（纯 ASCII，构建数据目录，类比 .m2）；**HTML/CSV 报告仍生成在工程内 `backend/target/site/jacoco/`**（report 在 Maven 进程内执行不受限制）。

覆盖率（jacoco.csv，指令覆盖）：

| 类 | 指令覆盖 | 说明 |
|---|---|---|
| **controller.HealthController** | **100%（58/58）** | **核心路径达标（health + db-check 含异常分支）** |
| config.MybatisPlusConfig | 100%（15/15） | |
| config.JacksonConfig | 100%（37/37） | |
| config.WebConfig | 100%（53/53） | |
| common.ResultCode | 100%（70/70） | |
| common.Result | 92.1%（35/38） | 未覆盖为无参 ok() 工厂（阶段一无调用方） |
| common.GlobalExceptionHandler | 28.6%（14/49） | Exception 兜底分支已覆盖（db-check 故障测试触发）；BusinessException/BindException 分支属阶段二业务路径 |
| runner.SeedPasswordRunner | 68.2%（73/107） | @SpringBootTest 不执行 CommandLineRunner；重置/跳过逻辑已由两次真实启动日志验证（3.3/3.7） |
| common.PageResult / BusinessException | 0% | 阶段二起启用的脚手架件，阶段一无调用方 |
| mapper.HealthMapper | —（接口无字节码） | 注解 SQL 由 MyBatis 预编译执行，真实触库已由 db-check 200 证明 |

报告位置：`backend/target/site/jacoco/index.html`（含 jacoco.csv / jacoco.xml）。

### 3.7 幂等性验证 + 停止进程（DQ 内，11:16）

```
按 PID 停止首次实例（Stop-Process -Id 2868）→ 二次启动（PID=22556）
→ SeedPasswordRunner：
  种子密码检查：用户 admin 已是合法 BCrypt 哈希，跳过重置（幂等）
  种子密码检查：用户 demo  已是合法 BCrypt 哈希，跳过重置（幂等）
→ 二次 GET /api/db-check 仍 200 / db=up ✓
按 PID 停止二次实例（Stop-Process -Id 22556）→ Get-NetTCPConnection 8080 无监听 ✓（11:16:14）
→ 已发【释放】DQ-20261213-0001
```

schema.sql 可重复执行（DROP IF EXISTS + CREATE + INSERT IGNORE）与 Runner 幂等（占位符检测→重置；合法哈希→跳过）双重保证 ✓

## 4. 验收锚点自查（对照任务单 §4 / 总览 §4）

| 锚点 | 结果 |
|---|---|
| mvn -DskipTests package 成功（JDK21） | ✓ BUILD SUCCESS |
| IDEA 可识别（pom 在 backend/ 根，标准单模块布局） | ✓ 结构符合架构 §3/§4（tester 可 Open 复核） |
| health/db-check 契约一致 | ✓ 见 3.4 原始响应 |
| 种子真实哈希（$2a$、60 字符、非占位） | ✓ 见 3.5 |
| schema 可重复执行 + 种子幂等 | ✓ 见 3.7 |
| 核心路径覆盖 100%（JaCoCo） | ✓ HealthController 58/58 |
| 无明文密码（库内全哈希；yml 仅本机 dev 库口令 root/123456 为章程公开约定） | ✓ |
| SQL 预编译（注解 SQL + JdbcTemplate ? 占位） | ✓ |
| 中文注释 | ✓ 全部源码 |
| 不做业务功能/JWT 拦截器 | ✓ 仅 2 锚点接口；jjwt 依赖按任务单预引入未使用 |

## 5. 交付文件清单（backend/，共 17 文件）

```
backend/
├─ pom.xml                          # Boot 3.3.5 parent / JDK21 / 任务单依赖 + 批准的 jsqlparser 伴生模块 / JaCoCo
├─ .gitignore                       # target/、.idea/、*.iml 等
├─ sql/schema.sql                   # architect 原文件，只执行未改动
└─ src/
   ├─ main/java/com/soms/
   │  ├─ SomsApplication.java       # @SpringBootApplication + @MapperScan
   │  ├─ common/Result.java、ResultCode.java、BusinessException.java、GlobalExceptionHandler.java、PageResult.java
   │  ├─ config/MybatisPlusConfig.java、JacksonConfig.java、WebConfig.java
   │  ├─ controller/HealthController.java
   │  ├─ mapper/HealthMapper.java
   │  └─ runner/SeedPasswordRunner.java
   ├─ main/resources/application.yml
   └─ test/java/com/soms/HealthControllerTest.java、HealthControllerDbDownTest.java
```

构建产物（不入库）：`target/soms-backend-0.1.0.jar`、`target/site/jacoco/`、自测日志 `target/app-stdout*.log`、`target/app.pid`。

## 6. 遗留与移交说明

1. `jwt.secret/expire` 为占位配置，阶段二启用时须换正式密钥（≥32 字符）。
2. `GlobalExceptionHandler` 的 BusinessException/BindException 分支与 PageResult 待阶段二业务接口投用后自然覆盖。
3. JaCoCo exec 存于 `C:\Users\ASUS\.soms-build\jacoco.exec`（pom 内 `${user.home}/.soms-build/`，换机器自动适配）；tester 复跑 `mvn test` 即可重建报告。
4. 运行方式：IDEA Open backend/ 运行 SomsApplication；或 `mvn -DskipTests package` 后用 JDK21 全路径 `java -jar target/soms-backend-0.1.0.jar`（PATH 默认 java 是 1.8，勿用）。启动/测试触库前按章程申请 DQ。