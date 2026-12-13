# 阶段二自测记录 · dev-2 · 前台接真实接口

> 任务单：`docs/tasks/阶段二_任务单_dev-2_前台接真实接口.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：阶段二接口契约 v1.0（字段级唯一实现依据）、布局设计 v1.0 §5 P01~P04/P09、架构 v1.2 §7.1（role 字符串口径）
> 状态：**全部完成 ✅**（静态自测 + 统一构建 + 全链路浏览器自测 20/20 通过）
> 调试审批：DQ-20261213-0007（12:14 批准，12:17 释放受理，实际占用约 3 分钟，未超期限无违规——以 resource-mgr 调度时钟实测为准；我自报「12:22/约 8 分钟」系时间估计偏差（第二次），已按实测更正，后续以实际发消息时刻为准）

## 1. 交付清单（边界：FrontLayout.vue / views/front/** / front.css）

| # | 文件 | 阶段二变更 |
|---|---|---|
| 1 | `Login.vue` | 接 POST /api/auth/login；成功 `store.setLogin(res.data)`（契约形状 {token,expiresIn,user}，store 唯一归一化点）→ 只消费 store.isAdmin：ADMIN→/admin，CUSTOMER→redirect 回跳（默认 /，防开放重定向）；错误文案拦截器原样展示，不重复弹错不 mock |
| 2 | `Register.vue` | payload 含 confirmPassword（契约 §1.1 必填）；前端校验 4~20 正则/6~20/两次一致联动/昵称≤30；成功 ElMessage→/login，**不发 token**；后端 400 文案原样展示 |
| 3 | `Home.vue` | 分类接 GET /api/categories；商品接 GET /api/products（page/size=12/categoryId/keyword，空值不传）；搜索回车与分类叠加（URL query 唯一事实源）；分页真实 total；v-loading；空态 EmptyState+search.svg；imageUrl 空串/加载失败→灰占位（@error 回退）；**home-seeds.js 已删除** |
| 4 | `ProductDetail.vue` | 接 getProductDetail(id)；面包屑分类名；左 420px 图右信息（价格块 ¥12px+28px 主色/分类/库存「有货（剩余 n 件）」/「缺货」灰字/描述/步进器 1~库存）；**加购阶段二口径（总监裁定）**：已登录→ElMessage.info「购物车功能将在阶段三开放」，游客→/login?redirect=/product/:id（验收锚点 5）；缺货禁用；404/400→空态（msg 原样）+返回首页按钮 |
| 5 | `Profile.vue` | 左 160px 子导航三 tab；资料 GET/PUT **部分更新**（未改字段不提交；phone/email 空串=清空；nickname 空串=不修改；手机/邮箱前端格式校验）；保存成功 setUser(res.data) 刷新顶栏昵称；改密 PUT（新旧不同+两次一致联动）成功→store.logout→/login；地址 tab 占位「阶段三开放」；A5 头像 |
| 6 | `FrontLayout.vue` | 分类下拉接 getCategories()（失败容空）；用户菜单真实化（昵称下拉/个人中心/我的订单占位/退出清 token 跳 /；ADMIN 额外进入后台）；购物车徽标恒 0；搜索回车→/ 带 keyword |
| 7 | Cart/Checkout/OrderList/OrderDetail | 维持阶段三占位（EmptyState 文案不变） |
| 8 | `home-seeds.js` | **已删除**（grep 确认代码引用零残留） |

契约对齐（dev-3 落盘并逐一 grep 核对）：api/product.js（getCategories/getProducts/getProductDetail）、api/user.js（getProfile/updateProfile/updatePassword）、api/auth.js（register/login/getMe）；store setLogin({token,user,userInfo})/setUser(user) 归一化/isAdmin=role==='ADMIN'；http.js 200 resolve Result、非 200 ElMessage(msg)+reject、401 清 token 带 redirect；main.js 刷新自动 getMe 恢复。

## 2. 静态自测（纯编译免申请 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | @vue/compiler-sfc parse+compileScript+compileTemplate，10 个 .vue | **10/10 PASS**（seeds 删除后复跑） |
| 纪律 grep | gradient / #hex / rgb(a) / hsl(a) / console.（我边界全部文件） | **0 命中** |
| 引用核对 | grep dev-3 api 导出名与 store 签名，与我 import/调用逐一比对 | **一致** |
| 统一构建 | dev-3 npm run build | 首跑撞旧 import 时序差失败→修正后复跑 **✅ 6.42s 零集成问题**（dev-3 确认） |

## 3. 全链路浏览器自测（DQ-20261213-0007 ✅ 20/20）

环境：8080 后端（我按 JDK21 全路径启动 dev-1 最终态 jar，health/categories 先验通过）+ 5173 + Edge 无头 CDP 1440×900；MySQL 写仅 SOMSTEST_ 用户（注册 2 个+1 个 SQL 置禁用）。

> jar 版本备注：我 DQ-0007 使用 12:04:44 打包版；dev-1 于 12:23:52 重打包（CR-07 keyword 通配符 %/_ 转义字面量 + O-03 业务接口 500 文案统一「服务器繁忙，请稍后重试」，55/55 绿）。我的断言不含 %/_ 关键词与 500 路径，正常关键词行为不变，20/20 结论不受影响；后续复测与 tester 联合窗口用新 jar。

| # | 检查项 | 结果 | 关键证据 |
|---|---|---|---|
| C1 | 注册 SOMSTEST_d2u | ✅ | 「注册成功，请登录」→/login；localStorage 无 token（不发 token） |
| C2 | 重复用户名 | ✅ | 「用户名已被注册」逐字 |
| C3 | 防枚举 | ✅ | 错密码与不存在用户均「用户名或密码错误」同文案 |
| C4 | CUSTOMER 登录 | ✅ | →/；顶栏昵称「测试同学」；token 落地；role='CUSTOMER'（字符串） |
| C5 | admin/admin123 | ✅ | →/admin（ADMIN 跳转） |
| C6 | 禁用账号（SQL status=0 样本） | ✅ | 「账号已被禁用，请联系管理员」逐字（403） |
| C7 | 首页真实数据 | ✅ | 5 标签（全部+4 真实分类）；8 商品；id=4「简约运动水壶 750ml」（CR-04）；分页器在；图 1 张加载（cup.jpg，id=4）+7 张灰占位回退（products/ 实况仅 cup.jpg，earphone 等尚在 vision-2 r4 核验；@error 行为正确。表述按 tester 文件系统实测更正） |
| C8 | 过滤/搜索/空态 | ✅ | 数码电子→3；耳机→1+「关键词「耳机」 · 共 1 件结果」；无结果→search.svg+「换个关键词试试」 |
| C9 | 详情页结构 | ✅（定向复测） | 面包屑「首页/数码电子/无线蓝牙耳机」、199.00/28px、左栏 420px、「有货（剩余 100 件）」、描述/步进器/加购按钮；见下方 C9 说明 |
| C10 | 已登录加购口径 | ✅ | ElMessage.info「购物车功能将在阶段三开放」逐字 |
| C11 | 游客加购引导（锚点 5） | ✅ | →/login?redirect=/product/1；登录后回跳 /product/1 |
| C12 | 404/400 空态 | ✅ | 「商品不存在或已下架」/「商品ID非法」逐字；返回首页按钮可用 |
| C13 | 资料部分更新 | ✅ | CDP Network 抓包：PUT payload 仅 {nickname:"测试同学二号"}；顶栏昵称同步刷新（setUser） |
| C14 | 手机校验/空串清空 | ✅ | 非法格式红字「手机号格式不正确」；抓包 p1 仅 {phone:"13800001111"}、p2 仅 {phone:""}；重载后输入框空（后端返回 null） |
| C15 | 改密错误路径 | ✅ | 「旧密码错误」逐字；新旧相同前端拦截「新密码不能与旧密码相同」 |
| C16 | 改密成功重登 | ✅ | 「密码已修改，请重新登录」→token 清空→/login；旧密码「用户名或密码错误」；新密码登录成功 |
| C17 | 用户菜单/退出 | ✅ | 我的订单→/orders 占位文案；退出→token 清、跳 /、显示登录/注册链接 |
| C18 | 游客守卫 | ✅ | /cart→/login?redirect=/cart |
| C19 | 颜色纪律复查 | ✅ | / /login /register /product/1 全元素色值∈令牌/EP 主题色板，违规 0、渐变 0 |
| C20 | 清理恢复基线 | ✅ | DELETE 双前缀后实测：2 用户/4 分类/8 商品/1 地址/0 购物车/0 订单，SOMSTEST 残留 0 |

**C9 说明（首跑 FAIL → 定向复测 PASS，实现零缺陷）**：首跑断言正则 `/有货（剩余 \\d+ 件）/` 在脚本文件中为双反斜杠（匹配字面反斜杠），永远不命中——脚本转义 bug；证据 JSON 中各字段值本就全部正确。定向复测改 includes 断言（无正则），PASS（含左栏 420px 加验）。

**前缀纪律说明（resource-mgr 批准附加条件）**：用户名用 SOMSTEST_ 下划线系技术必然——契约 §1.1 正则 `^[A-Za-z0-9_]{4,20}$` 不含连字符（dev-1 交付提醒）；未创建分类/商品测试数据；清理 DELETE 双前缀（'SOMSTEST\_%' OR 'SOMSTEST-%'），基线复核零残留。偏差理由已随释放回报 resource-mgr 记日志报 lead。

证据：
- 原始结果 JSON：`docs/tasks/阶段二_dev-2_浏览器自测结果.json`（20 项明细，已持久存档）
- 截图：`docs/tasks/阶段二_dev-2_自测截图/home.png`（登录后首页）、`product-detail.png`（详情页）、`home-guest.png`（游客首页）
- 后端文案对照：dev-1 交付清单（docs/tasks/阶段二_dev-1_自测记录.md §5）逐字一致

## 4. 阶段二已知限制（预期，非缺陷）

- 购物车/订单/地址无真实逻辑（阶段三）；加购按钮为总监裁定的阶段二口径；徽标恒 0。
- 商品图素材实况仅 cup.jpg 入位（id=4；earphone 等尚在 vision-2 r4 核验，按 tester 文件系统实测更正表述）：其余 7 张 imageUrl 非空但 404 → @error 灰占位回退（布局 §6 行为正确；素材入位后自动显示，无需改码）。
- 改密后旧 token 24h 内仍有效为契约声明裁剪；前端已主动清 token 跳登录（C16 实证）。
- 禁用账号样本经 SQL 构造（阶段四才有后台用户管理），已随清理删除。