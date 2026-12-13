# 阶段一任务单 · dev-1 · 后端脚手架

> 发布：lead ｜ 2026-12-13 ｜ 上游：架构设计 v1.1、schema.sql v1.0、阶段一_总览与文件边界.md
> 边界：只动 `backend/**`；schema.sql 只执行不改文件；不 git commit；注释简体中文。

## 1. 目标
标准 Maven 工程（**IDEA 直接 Open backend/ 即可运行**），Spring Boot 3.3.5 + JDK 21，交付两个验收锚点接口 + 建库建表 + 种子密码落地 + JaCoCo。**不做任何业务功能**（注册/登录/商品/订单属阶段二~四）。

## 2. 工程结构（按架构 §4，pom 在 backend/ 根，禁止嵌套多模块）
- `pom.xml`：parent spring-boot-starter-parent 3.3.5；java.version=21；依赖：web、validation、mybatis-plus-spring-boot3-starter 3.5.9、mysql-connector-j（Boot 管理）、spring-security-crypto、lombok、jjwt 0.12.6（api/impl/jackson，阶段二用，先引入）、spring-boot-starter-test；插件：spring-boot-maven-plugin、jacoco-maven-plugin（prepare-agent + report）。
- `src/main/java/com/soms/`：
  - `SomsApplication.java`
  - `common/`：Result<T>（code/msg/data，ok/fail 静态工厂）、ResultCode（200/400/401/403/404/409/500）、BusinessException、GlobalExceptionHandler（BusinessException→其 code；参数校验→400+首条错误；其余→500 不泄内部细节）、PageResult（records/total/page/size）
  - `config/`：MybatisPlusConfig（PaginationInnerInterceptor）、JacksonConfig（时间 yyyy-MM-dd HH:mm:ss）、WebConfig（CORS 允许 http://localhost:5173 与 http://127.0.0.1:5173）
  - `controller/HealthController.java`：GET /api/health → {app:"soms",status:"up",time}；GET /api/db-check → 调 HealthMapper SELECT 1，成功 {db:"up",product:"MySQL",version}（version 可 SELECT VERSION()），异常走全局处理 code=500
  - `mapper/HealthMapper.java`：@Select("SELECT 1") Integer ping();（+ VERSION() 查询）
  - `runner/SeedPasswordRunner.java`（CommandLineRunner，方案 b）：启动时查 admin/demo 的 password_hash，若为占位符（含 PLACEHOLDER 或长度≠60）则用 BCryptPasswordEncoder 编码 admin123/demo123 并 UPDATE；幂等（已是合法哈希则跳过）；日志注明重置动作
- `src/main/resources/application.yml`：port 8080；datasource url `jdbc:mysql://127.0.0.1:3306/soms?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai`，root/123456；mybatis-plus 开发期 SQL stdout 日志；jwt.secret/expire 占位配置（阶段二启用）。
- `src/test/java/com/soms/`：HealthControllerTest（@SpringBootTest + MockMvc：health 200 且 data.status=up；db-check 200 且 data.db=up）——供 JaCoCo 核心路径覆盖证据。

## 3. 执行步骤（审批纪律）
1. 写代码（免申请）。
2. `mvn -DskipTests package`（免申请；JAVA_HOME 已是 JDK21；PATH 默认 java 是 1.8，**运行 jar 必须用 JDK21 全路径或确认 JAVA_HOME**）。网络拉依赖失败重试 2-3 次，仍失败报 lead 申请镜像源。
3. **向 resource-mgr 申请一个 DQ 窗口**（资源：MySQL 写 + 8080；目的：建库建表+种子重置+启动自测+mvn test；预计≤15 分钟）。批准后：
   a. 执行 schema.sql：`& "C:\mysql\mysql-8.0.44\bin\mysql.exe" --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -e "source '<schema.sql 绝对路径>'"`（路径加引号）
   b. 启动应用（java -jar 或 mvn spring-boot:run），确认 SeedPasswordRunner 日志
   c. curl/Invoke-WebRequest 验证 /api/health、/api/db-check
   d. 只读核验种子：7 表存在、admin/demo 哈希为 $2a$ 开头 60 字符、4 分类 8 商品 1 地址
   e. `mvn test`（触库，已含在本 DQ 内）+ JaCoCo report 生成，记录核心路径覆盖
   f. 停止应用进程（按 PID，禁止按名批量杀），**发【释放】DQ-xxxx**
4. 自测记录写 `docs/tasks/阶段一_dev-1_自测记录.md`（命令+输出摘要+DQ 编号）。
5. send_message 交 tester 验收，抄送 lead（附文件清单与自测记录路径）。

## 4. 验收锚点（对照总览 §4）
package 成功；IDEA 可识别；health/db-check 契约一致；种子真实哈希；schema 可重复执行；核心路径覆盖 100%（JaCoCo）；无明文密码、SQL 预编译。

## 5. 禁止
不做 JWT 拦截器/业务接口（阶段二）；不改 schema.sql 文件；不动其他数据库；不越界改 frontend；不 git commit。