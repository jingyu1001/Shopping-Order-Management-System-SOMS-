# SOMS 项目状态存档（总监交接文档）

> 本文件由总监（鲸鱼娘/lead）维护，记录项目关键决策与进度，供任何新会话接续工作。
> 最后更新：2026-12-13 11:00（会话：阶段一启动，团队已组建）

## 1. 项目概况
- **项目**：软件工程实训项目二 —— 购物订单管理系统（SOMS, Shopping Order Management System）
- **作业要求**（来自 text.jpg，OCR 文本见 `.tools/requirements-ocr.txt`）：
  - 6 人小组形式完成实训项目
  - 写出系统需求分析：有什么角色、需要实现什么功能、怎样实现这些功能
  - 画出涉及的 UML，**必须包含：用例图、类图、顺序图、状态图、活动图**
- **交付物**：可运行的系统 + 需求分析文档 + 五种 UML 图 + 实训报告（模板：`软件工程实训报告模板.docx`）
- **GitHub 仓库**：https://github.com/jingyu1001/Shopping-Order-Management-System-SOMS-

## 2. 技术栈与环境（已实测）
| 项 | 版本/位置 | 备注 |
|---|---|---|
| Java（PATH 默认） | 1.8.0_503（JRE 8） | ⚠️ 只是 PATH 默认，**不是唯一 JDK** |
| **JDK 21** | `C:\Users\ASUS\.jdks\ms-21.0.9`（OpenJDK 21.0.9 LTS） | ✅ 推荐后端用这个：Spring Boot 3.x 可用；构建时设 `JAVA_HOME` 指向它 |
| Maven | 3.9.16，`C:\Users\ASUS\.maven\apache-maven-3.9.16\bin\mvn.cmd` | 已在 PATH |
| Node.js | v24.21.0 | Vue3 前端构建（Vite） |
| MySQL | 8.0.44，`C:\mysql\mysql-8.0.44\bin\mysql.exe` | 密码 `123456` |
| Git | 2.52.0.windows.1 | 版本管理 |
| 前端 | Vue3 + HTML/CSS/JS | 不限于此四种 |
| 子代理模型 | 2026-12-13 18:05 起：会话主模型切 deepseek-flash；**新开子代理不指定 provider/model 即继承 deepseek**（本会话子代理白名单仅 soms/qwen*，千问额度不足；deepseek provider 对子代理选择器锁定） | 旧 qwen 代理保留，失败则用继承模式重开替补 |
| 工作区 | `C:\Users\ASUS\Desktop\Shopping Order Management System（SOMS）` | 路径含中文与全角括号，脚本注意引号 |

## 3. 智能体团队编制（主人指定）
| 角色 | 职责 |
|---|---|
| 总监（lead/鲸鱼娘） | 总调度；接收架构与布局；给 3 名程序员分发任务；阶段完成后向主人汇报，**由主人决定下一阶段开始** |
| 架构师 | 需求分析 + 架构设计 + 五种 UML（用例/类/顺序/状态/活动），架构下发给设计师 |
| 设计师 | 网站布局设计；**配色简洁、不过度使用颜色（拒绝 AI 味）**；素材需求提交给美术；布局完成后上传总监 |
| 美术 | 按设计师需求在互联网搜索下载**免费**素材，交回设计师；设计师告知架构素材使用位置 |
| 程序员 ×3 | 按架构与布局实现代码；**启动调试前必须向资源管理员申请**；完成后交测试 |
| 资源管理员 | 接收调试/测试启动请求，**按时间先后串行批准**：上一名完成后才准下一名，避免资源争夺 |
| 测试 | 黑盒 + 白盒等测试技术验收；测试脚本写完后向资源管理员申请启动；无 bug 才向总监报告阶段完成 |

## 4. 开发流程（阶段制）
1. 架构师：需求分析 + UML + 架构 → 下发设计师
2. 设计师：布局设计（素材走美术）→ 上传总监
3. 总监：按布局与架构给 3 名程序员分发**当前阶段**任务（不要一次性全做）
4. 程序员：实现 → 向资源管理员申请调试 → 批准后调试 → 交测试
5. 测试：写测试脚本 → 向资源管理员申请 → 批准后测试 → 无 bug → 报告总监
6. 总监：向主人汇报本阶段效果 → **主人点头后才开下一阶段**

## 5. 模型与识图能力（重要）
- 主模型：`soms/qwen4-max`（纯文本，不能读图）
- 视觉模型：`soms/qwen3.8-omni-flash`（已注册并声明 `input: [text, image]`）
- **宿主设置已完成**（2026-12-13 10:38，写入 cordis.patch.yml）：
  `subagent-model-selection-settings` → `enabled: true`，allowedModels = [soms/qwen3.8-omni-flash, soms/qwen4-max]
- **限制**：授权策略只在**新会话创建时**记录（"Applies only to new sessions"）；旧会话无法补记
- **新会话开工流程**：总监先派视觉子代理（provider=soms, model=qwen3.8-omni-flash）read_image 实测 `text.jpg` → 向主人确认 → 组建团队
- 视觉子代理用途：读作业图、验收 UML 渲染图、检查页面截图/布局效果
- 备用识图方案：Windows OCR 脚本 `.tools/ocr.ps1`（powershell.exe 5.1 运行，zh-Hans-CN 引擎可用）

## 6. 当前进度
- [x] 作业要求 OCR 提取
- [x] 开发环境核查（JDK8/JDK21/Maven/Node/MySQL/Git）
- [x] 视觉模型注册 + input 声明修复
- [x] 主人开启子代理模型选择设置（2026-12-13 10:38 已确认写入）
- [x] **开新会话**验证识图（2026-12-13 vision-1 用 qwen3.8-omni-flash 实测成功，需求权威文本 `.tools/requirements-vision.md`；注意：旧 OCR 文件不存在，以识图版为准）
- [x] git 仓库初始化 + 远端合并（远端仅 README，main 已跟踪 origin/main）
- [x] 团队章程 + 任务板（docs/team/）；团队已组建：architect/designer/artist/dev-1/dev-2/dev-3/tester/resource-mgr/vision-1
- [x] 阶段一设计：需求分析 v1.1 + 架构 v1.1 + 六张 UML（vision 核验 6/6 PASS，含勘误留痕）+ schema.sql + 报告模板解析（architect 交付，lead 评审 PASS；发货提前阶段三裁定 CR-02 已落文档）
- [x] 布局设计 v1.0（designer，lead 评审通过：单主色 #3D6B99、14 页+2 外壳）；线框稿+素材清单制作中
- [x] 小组讨论记录汇编启动（docs/team/小组讨论记录.md，D-01~08，必交物）
- [x] 三份程序员任务单已拟（docs/tasks/阶段一_任务单_dev-1/2/3 + 总览与文件边界），**待设计师正式上传布局后分派**
- [x] **阶段一完成**（2026-12-13 11:50 tester 正式报完成）：脚手架三人交付+静态验收缺陷0；联合DQ动态26/26+集成12/12+冒烟14/14；BUG-S1-001(P3)闭环；核心路径覆盖100%；5个DQ窗口零违规；终版报告 docs/test/阶段一测试报告.md；git 4e6c090 已推送。**等主人批准阶段二**
- [ ] 素材并行项：品牌/空态8件已入位；商品图8张 vision-2 批量核验中（coffee_b 合格触发 CR-05、earphone_d 合格撤占位），定稿后 designer 核对→dev-3 入位
- ⚠️ 待主人确认：① 评分标准/截止时间/提交格式（作业图缺失，问老师）；② 报告实名信息（姓名/学号/班级/组长/小组编号；作业 6 人 vs 模板 5 人，按实际扩行）；③ 个人小结签名形式
- 📌 主人指示（2026-12-13 11:40）：**报告先不填写**，UML 图先行产出交付（六图已交付主人审阅）；报告相关问题延后到阶段五再确认
- ✅ **主人批准阶段二**（2026-12-13 11:55）：用户模块+商品模块
- [x] **阶段二完成**（2026-12-13 12:34 tester 正式报完成）：实现侧缺陷 0（全等级）；冒烟 10/10 + mvn test 55/55 + API 黑盒 30/30 + CDP 集成 15/15；JaCoCo 95.39%（≥60% 硬指标）；CR-07 搜索转义/O-03 文案对齐闭环；调度累计 10 窗口零违规；终版报告 docs/test/阶段二测试报告.md；**等主人批准阶段三**（地址+购物车+订单全流程，发货已按 CR-02 提前至阶段三）
- 素材状态：**4/8 入位全链闭环**（cup/organizer/earphone/pens，七关+规格+MD5+台账四重核验）；缺 4 类（keyboard/powerbank/se-book/coffee）灰占位并行（keyboard 五轮 4 源免费库分布问题正式报缺；阶段三网络恢复重试）
- ✅ **主人批准阶段三**（2026-12-13 13:40）：地址+购物车+订单全流程+发货
- [x] **阶段三完成**（2026-12-13 14:23 tester 正式报完成）：实现侧缺陷 0；冒烟 13/13 + 89/89 + 黑盒 22/22（16 非法矩阵/并发×3 轮/快照四组）+ CDP 12/12；JaCoCo 95.79%；窗内 RR 快照旧值真 bug 自查自修（FOR UPDATE）+ O-07 契约 v1.1 对齐均独立复跑闭环；调度累计 15 窗口零违规；终版报告 docs/test/阶段三测试报告.md
- ✅ **主人批准阶段四**（2026-12-13 18:01）：后台用户管理 + 统计仪表盘 + 前台打磨 + EP 按需引入（方案 A 批准）
- [x] **阶段四完成**（2026-12-13 18:30 tester-2 正式报完成）：实现侧缺陷 0；冒烟 9/9 + 101/101 + API 黑盒 22/22 + CDP 13/13；JaCoCo 96.06%；**EP 按需引入 O-01 关闭（JS -57.6%/CSS -60.6%/dist -43.7%）**；守卫链/防锁死/stats 三段对账全实证；21 个 DQ 窗口零违规；**dev-3 断线遗留已处置留痕**（1 用户/1 地址/1 订单/库存-1，授权 1 行恢复）；终版报告 docs/test/阶段四测试报告.md；**等主人批准阶段五**（集成测试+实训报告+交付）
- ℹ️ 2026-12-13 15:17 体验服务已按主人指令关闭（8080/5173 停，MySQL 3306 基线保留）；保留实例保护台账已解除
- ⚠️ **基线变更（2026-12-13 18:0x）**：主人体验时（14:38）自行注册账号 **id=284 username=user 昵称「大鲸鱼」**（CUSTOMER，合法），**永不删/禁/改**；数据基线改为 **3/4/8/1/0/0/0**（用户/分类/商品/地址/订单/订单项/购物车），统计 userCount（仅 CUSTOMER）基线=2；所有断言须动态基线或仅清 SOMSTEST 前缀

## 6.1 新会话总监开工清单（按序）
1. 读本文件 + `.tools/requirements-ocr.txt`
2. 派视觉子代理读 `text.jpg` 验证识图，向主人汇报
3. git：克隆/初始化仓库（remote: https://github.com/jingyu1001/Shopping-Order-Management-System-SOMS-），建目录骨架（docs/uml、docs/design、backend、frontend、assets）
4. 创建团队任务板 + 生成 goal（阶段一）
5. 派架构师（需求分析+五种UML+架构，JDK21+SpringBoot3.x+Vue3+MySQL）→ 设计师（简洁布局）→ 美术（免费素材）
6. 总监按布局+架构给 3 程序员分发阶段一任务；调试/测试一律走资源管理员串行审批
7. 测试无 bug → 总监向主人汇报 → 主人批准后才进下一阶段

## 7. 设计约束备忘
- 页面风格：简洁清爽，少颜色、无渐变堆砌（主人明确反感 AI 味配色）
- 数据库连接：root / 123456，库名建议 `soms`
- 后端 JDK 21 + Spring Boot 3.x + MyBatis-Plus（JAVA_HOME 已指向 JDK21，弃用 JDK8 方案）
- **IDE（主人指定）**：Java 后端用 IntelliJ IDEA（标准 Maven 工程直接 Open backend/）；前端 HTML/JS/CSS/Vue3 用 VSCode（frontend/ 附 .vscode 推荐配置）
- 所有文档用简体中文

## 8. 环境坑备忘（实测）
- **JaCoCo agent destfile 不支持中文路径**（工作区含中文与全角括号）：dev-1 对照实验实锤，exec 文件改存 `${user.home}/.soms-build/`，HTML 报告仍在 backend/target/site/jacoco/；pom 内有注释，复跑 mvn test 可重建。
- PowerShell 调 mysql.exe 参数用等号形式（--host= --user= --password=），-h127.0.0.1 连写会被解析错。
- PATH 默认 java 是 1.8，运行 jar/构建一律确认 JAVA_HOME（JDK21）或用全路径。
- 外网（github/maven/npm）偶发 connection reset：重试 2-3 次通常成功。