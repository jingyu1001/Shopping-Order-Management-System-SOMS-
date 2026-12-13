# SOMS · 购物订单管理系统（Shopping Order Management System）

前后端分离的购物系统：顾客浏览商品、加购、下单、支付（模拟）、跟踪订单状态；管理员维护分类/商品/订单/用户并查看经营统计。

**技术栈**：JDK 21 + Spring Boot 3.3.5 + MyBatis-Plus 3.5.9 + MySQL 8 ｜ Vue 3 + Vite 6 + Element Plus + Pinia + Axios ｜ JWT 认证

---

## 1. 目录结构

```
.
├─ backend/                 # Spring Boot 后端（IDEA 直接 Open 本目录）
│  ├─ pom.xml
│  ├─ sql/schema.sql        # 建库建表 + 种子数据（可重复执行）
│  └─ src/main/java/com/soms/
│     ├─ common/            # Result / 异常 / 分页 / 枚举
│     ├─ config/            # MyBatis-Plus 分页、Jackson、CORS
│     ├─ interceptor/       # JwtInterceptor（认证 + 角色 + 归属）
│     ├─ util/              # JwtUtil / UserContext
│     ├─ controller/        # 接口层（含 admin/ 后台）
│     ├─ service/           # 业务规则、事务、状态机守卫
│     ├─ mapper/ entity/ dto/
│     └─ resources/application.yml
└─ frontend/                # Vue 3 前端（VS Code 直接打开本目录）
   ├─ package.json / vite.config.js / index.html
   ├─ public/assets/        # 图片素材与品牌资源
   └─ src/{api,router,stores,layouts,views(front|admin),components,assets}
```

---

## 2. 环境要求

| 依赖 | 版本 | 说明 |
|---|---|---|
| JDK | **21** | `JAVA_HOME` 必须指向 JDK 21；若 PATH 默认 java 1.8 需显式指定 |
| Maven | 3.9+ | 后端构建 |
| Node.js | 20+ | 前端构建 |
| MySQL | 8.0+ | 默认连接 `127.0.0.1:3306`，账号 `root / 123456` |

---

## 3. 快速开始

### 3.1 初始化数据库

```bash
# 先启动 MySQL，再执行建库脚本（会重建 soms 库并写入种子数据）
mysql -h127.0.0.1 -uroot -p123456 --default-character-set=utf8mb4 -e "source backend/sql/schema.sql"
```

> `schema.sql` 中 admin / demo 的密码为占位符，后端首次启动时由 `SeedPasswordRunner` 自动补全为 BCrypt 哈希（幂等，重复执行安全）。

### 3.2 启动后端

```bash
cd backend
mvn spring-boot:run
# 或在 IntelliJ IDEA 中打开 backend 目录，运行 com.soms.SomsApplication
```

- 服务地址：`http://127.0.0.1:8080`
- 健康检查：`GET /api/health`、`GET /api/db-check`

### 3.3 启动前端

```bash
cd frontend
npm install        # 首次
npm run dev        # http://localhost:5173（/api 已代理到 8080）
npm run build      # 生产构建，产物在 dist/
```

---

## 4. 体验账号

| 角色 | 账号 | 密码 |
|---|---|---|
| 管理员（后台） | `admin` | `admin123` |
| 演示顾客 | `demo` | `demo123` |

---

## 5. 功能清单

**前台（游客 / 顾客）**
- 商品浏览、分类筛选、关键词搜索、商品详情
- 注册 / 登录 / 退出、个人中心（资料、改密）
- 购物车（加购、改量、删除、勾选、失效提示）
- 下单结算（地址选择、金额汇总、库存校验、地址与商品快照）
- 模拟支付、取消订单（回补库存）、订单列表 / 详情 / 确认收货
- 收货地址管理（增删改、设为默认）

**后台（管理员）**
- 统计仪表盘（今日/累计订单与销售额、商品数、用户数、订单状态分布）
- 分类管理、商品管理（上下架、库存、价格）、订单管理（筛选、发货）、用户管理（禁用 / 启用）

---

## 6. 接口约定

- 统一响应体：`{ "code": 0, "msg": "ok", "data": ... }`，HTTP 状态码恒 200，业务错误通过 `code` 区分
- 认证：登录返回 JWT，前端存 `localStorage`；`Authorization: Bearer <token>` 请求头携带
- 后台接口统一前缀 `/api/admin/**`（需 ADMIN 角色）
- 订单状态机：待支付(0) → 已支付(10) → 已发货(20) → 已完成(30)；待支付可取消(40) 并回补库存
- 防超卖：扣库存使用条件更新 `UPDATE product SET stock = stock - ? WHERE id = ? AND stock >= ?`

---

## 7. 常见问题

| 现象 | 处理 |
|---|---|
| 后端启动报数据库连接失败 | 确认 MySQL 已启动；密码不同请修改 `backend/src/main/resources/application.yml` 的 `spring.datasource.password` |
| 前端 401 / 请求失败 | 确认后端 8080 已启动；生产部署时需配置 `/api` 反向代理 |
| 登录提示密码错误 | 需先执行 `schema.sql` 并让后端成功启动一次（自动补全 BCrypt 密码） |
| `npm install` 失败 | 需联网下载依赖；可配置国内 npm 镜像 |
| 编译报「无效的目标发行版」 | JDK 版本不是 21，检查 `JAVA_HOME` 与 IDE SDK 设置 |

---

## 8. 素材与许可

- 品牌图标、空态插画：本项目自绘（可商用）
- 商品示例图：来自 Unsplash / Pexels 免费图库（Unsplash License / Pexels License，可免费商用）
- 项目仅供学习交流使用
