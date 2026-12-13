# 阶段二任务单 · dev-1 · 后端认证+商品+后台 CRUD+个人中心

> 发布：lead ｜ 2026-12-13 ｜ 唯一实现依据：docs/architecture/阶段二接口契约.md（v1.0）
> 边界：backend/**；不 git commit；注释简体中文；硬边界见总览（地址/购物车/订单 API 不做）。

## 1. 交付清单
1. **JWT 基础设施**：JwtUtil（jjwt 0.12.6，HS256，claims sub/username/role/iat/exp，24h）；JwtInterceptor（白名单按契约 §0；解析失败 401「登录已失效，请重新登录」；/api/admin/** 校验 ADMIN 否则 403「无管理员权限」；UserContext ThreadLocal，afterCompletion 清理）；WebConfig 注册拦截器。
2. **jwt.secret 正式密钥（R-02）**：SecureRandom 生成 Base64 32 字节随机串替换占位；application.yml `jwt.secret: ${SOMS_JWT_SECRET:<开发密钥>}` + 强制注释口径（契约 §0.1 原文）。
3. **认证**：AuthController/AuthService——register（校验+查重+唯一索引兜底+BCrypt，不发 token）、login（防枚举统一 400「用户名或密码错误」；禁用 403 文案；返回 token/expiresIn/user）、me。role 数值→字符串映射在签发/VO 出口（v1.2 §7.1）。
4. **商品公开**：ProductController/CategoryController——categories 全量排序；products 分页（MP 分页插件，仅上架，createdAt/id 降序，categoryId 不存在→空 records，keyword 预编译 LIKE trim≤50）；详情（不存在/下架统一 404「商品不存在或已下架」）。
5. **后台分类**：AdminCategoryController——列表带 productCount（含下架）；CRUD；删除引用拦截 400 文案；重名 400「分类名已存在」。
6. **后台商品**：AdminProductController——分页列表（含下架，status 筛选）；**GET {id} 编辑回显（可查下架）**；POST/PUT（价格>0 两位小数/库存≥0/分类存在/名称 1~100/描述≤2000/imageUrl≤255）；PUT status 幂等；DELETE（order_item 引用拦截 400「该商品存在历史订单，无法删除，建议改为下架」；无引用事务删除+清理 cart_item 引用）。
7. **个人中心**：UserController——profile GET/PUT（userId 取自 JWT；部分更新 null=不改、空串清空 phone/email、nickname 空串不改；username/role/status 不接受前端改）；password（旧密码 BCrypt 校验「旧密码错误」/新旧相同拦截/confirm 一致/加密入库）。
8. **实体/Mapper/DTO**：User/Category/Product/CartItem/OrderItem（引用检查用）实体与 Mapper；请求 DTO 带 jakarta.validation 注解；VO 绝不外泄 password_hash。
9. **测试**：单元/集成测试覆盖认证（注册校验/重复/登录防枚举/禁用）、商品（分页边界/搜索/下架 404）、后台 CRUD（校验/引用拦截/幂等）、个人中心（部分更新/改密）；**JaCoCo 整体行覆盖 ≥60%**（硬指标）；测试触库走 DQ。

## 2. 执行步骤
写代码→mvn -DskipTests package（免申请）→申请 DQ（MySQL 写+8080，≤15 分钟）→启动自测（契约锚点 curl 实测+错误文案核对）→mvn test+JaCoCo→按 PID 停进程→【释放】→自测记录 docs/tasks/阶段二_dev-1_自测记录.md→交 tester 抄送 lead。

## 3. 禁止
不做地址/购物车/订单/统计 API；不改 schema.sql（表结构够用；CartItem/OrderItem 实体映射既有表）；不越界 frontend；密钥注释口径不得省略。