# SOMS 购物订单管理系统（Shopping Order Management System）

> 软件工程实训项目二 · 前后端分离购物订单管理系统
> 技术栈：JDK 21 + Spring Boot 3.3.5 + MyBatis-Plus + MySQL 8.0.44 ｜ Vue3 + Vite + Element Plus ｜ JWT
> 仓库：https://github.com/jingyu1001/Shopping-Order-Management-System-SOMS-

---

## 1. 项目概览

单商家自营模式的购物系统：顾客浏览商品、加入购物车、下单支付（模拟）、跟踪订单状态；管理员维护分类与商品、处理订单发货、管理用户并查看经营统计。

- **角色**：游客（浏览）/ 顾客（注册用户）/ 管理员（后台）
- **订单状态机**：待支付(0) → 已支付(10) → 已发货(20) → 已完成(30)；待支付可取消(40)并回补库存
- **关键设计**：七步下单事务（防超卖条件扣库存）、地址/商品双快照、JWT 认证、统一响应体 `{code,msg,data}`

## 2. 目录结构

```
├─ backend/                 # Spring Boot 工程（IDEA 直接 Open）
│  ├─ pom.xml
│  ├─ sql/schema.sql        # 建库建表 + 种子数据（可重复执行）
│  └─ src/main/java/com/soms/
│     ├─ common/ config/ interceptor/ util/
│     ├─ controller/ (含 admin/)  service/  mapper/  entity/  dto/
│     └─ resources/application.yml
├─ frontend/                # Vue3 + Vite 工程（VSCode 打开）
│  └─ src/{api,router,stores,layouts,views(front|admin),components,assets}
├─ docs/
│  ├─ requirements/         # 需求分析（角色/功能/怎样实现 + 变更记录）
│  ├─ architecture/         # 架构设计 + 阶段二/三/四字段级接口契约
│  ├─ uml/                  # 五种 UML 六张图（.puml 源 + .png 渲染）
│  ├─ design/               # 布局设计（令牌/线框稿）+ 素材清单
│  ├─ tasks/                # 各阶段任务单与自测记录（含截图证据）
│  ├─ test/                 # 测试计划/报告/脚本/缺陷单
│  └─ team/                 # 团队章程、任务板、小组讨论记录
├─ assets/                  # 美术素材与来源许可台账
└─ PROJECT-STATE.md         # 项目交接文档（进度/环境/决策）
```

## 3. 快速启动

### 3.1 环境要求
| 项 | 版本 |
|---|---|
| JDK | 21（`JAVA_HOME` 指向 JDK21；PATH 默认若为 1.8 需显式指定） |
| Maven | 3.9+ |
| Node.js | 20+（开发实测 v24） |
| MySQL | 8.0+（本机 `127.0.0.1:3306`，root/123456） |

### 3.2 数据库初始化
```powershell
# 路径含中文，务必加引号；执行前确认 MySQL 已启动
& "C:\mysql\mysql-8.0.44\bin\mysql.exe" --host=127.0.0.1 --user=root --password=123456 --default-character-set=utf8mb4 -e "source backend\sql\schema.sql"
```
> `schema.sql` 可重复执行（DROP 后重建 + INSERT IGNORE 种子）；种子密码由后端启动时的 `CommandLineRunner` 自动补为 BCrypt。

### 3.3 后端（IDEA 推荐）
- IntelliJ IDEA → `Open` → 选择 `backend/` 目录（标准 Maven 工程）→ SDK 选 JDK 21 → 运行 `com.soms.SomsApplication`
- 或命令行：
```powershell
& "C:\Users\ASUS\.jdks\ms-21.0.9\bin\java.exe" -jar backend\target\soms-backend-0.1.0.jar
```
- 服务：`http://127.0.0.1:8080`；验收锚点 `GET /api/health`、`GET /api/db-check`

### 3.4 前端（VSCode 推荐）
```powershell
cd frontend
npm install        # 首次
npm run dev        # http://localhost:5173 （/api 代理到 8080）
npm run build      # 生产构建
```

### 3.5 体验账号
| 角色 | 账号 | 密码 |
|---|---|---|
| 管理员 | `admin` | `admin123` |
| 演示顾客 | `demo` | `demo123` |

## 4. 功能清单

- **账户**：注册、登录/退出（JWT）、个人中心（资料/改密）
- **商品**：分类浏览、搜索（通配符转义）、详情、后台分类/商品 CRUD、上下架
- **购物**：收货地址（默认唯一/快照）、购物车（累加/库存上限/失效标灰）、下单（事务/快照/防超卖）、模拟支付、取消（回补库存）、确认收货
- **后台**：订单管理（筛选/详情/发货）、用户管理（禁用/启用/防锁死）、统计仪表盘（今日/累计/状态分布，纯 CSS 图表）
- **工程**：EP 按需引入（JS -57.6%）、按钮防重复提交、空态/图片兜底、统一错误文案

## 5. 文档索引

| 文档 | 路径 |
|---|---|
| 需求分析（角色/功能/怎样实现 + CR 记录） | [docs/requirements/需求分析.md](docs/requirements/需求分析.md) |
| 架构设计（技术栈/分层/数据库/JWT/状态机） | [docs/architecture/架构设计.md](docs/architecture/架构设计.md) |
| 接口契约（阶段二/三/四，字段级） | [docs/architecture/阶段二接口契约.md](docs/architecture/阶段二接口契约.md) 等 |
| UML 六图（用例/类/顺序×2/状态/活动） | [docs/uml/](docs/uml/) |
| 布局设计 + 线框稿 | [docs/design/布局设计.md](docs/design/布局设计.md) · [docs/design/wireframes/](docs/design/wireframes/) |
| 测试计划/报告 | [docs/test/](docs/test/) |
| 项目交接（进度/环境/决策） | [PROJECT-STATE.md](PROJECT-STATE.md) |

## 6. 测试与质量

| 阶段 | 结果 |
|---|---|
| 阶段一（脚手架） | 冒烟 14/14、后端动态 26/26、前端集成 12/12，缺陷 0 |
| 阶段二（用户+商品） | 55/55 测试、API 30/30、CDP 15/15，覆盖率 95.39%，缺陷 0 |
| 阶段三（购物闭环） | 89/89、黑盒 22/22、CDP 12/12，覆盖率 95.79%，缺陷 0 |
| 阶段四（后台+统计+打磨） | 101/101、黑盒 22/22、CDP 13/13，覆盖率 96.06%，缺陷 0 |

调试资源采用 **FIFO 串行调度**（21 个窗口零违规），每次窗口前/后实测端口与数据库基线。

## 7. 已知限制（实训裁剪，如实记录）

1. 商品图 4/8 有素材（cup/organizer/earphone/pens），其余 4 类（keyboard/powerbank/se-book/coffee）因免费图源网络受限暂用灰占位；素材来源与许可见 [assets/来源与许可.md](assets/来源与许可.md)
2. 支付为模拟（不接真实渠道）；无退款/物流单号/超时自动取消
3. JWT 无状态裁剪：禁用/改密后旧 token 有效期内仍有效（24h）
4. `application.yml` 数据源口令为实训本机约定（生产部署前须外置环境变量）；`jwt.secret` 为开发密钥（可用 `SOMS_JWT_SECRET` 覆盖）
5. 桌面优先（≥1280px），不做移动端适配

## 8. 版权与素材

- 代码：实训小组作业
- 美术素材：均为免费可商用来源（Pexels / Pixabay / Unsplash License 等），逐张登记于 [assets/来源与许可.md](assets/来源与许可.md)；品牌 logo/favicon/空态插画为本项目自绘
