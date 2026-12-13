# 阶段二自测记录 · dev-2 · 前台接真实接口

> 任务单：`docs/tasks/阶段二_任务单_dev-2_前台接真实接口.md` ｜ 记录人：dev-2 ｜ 日期：2026-12-13
> 依据：阶段二接口契约 v1.0（字段级唯一实现依据）、布局设计 v1.0 §5 P01~P04/P09、架构 v1.2 §7.1（role 字符串口径）
> 状态：**视图交付完成，静态自测通过；全链路浏览器自测待 DQ 批准执行**

## 1. 交付清单（边界：FrontLayout.vue / views/front/** / front.css）

| # | 文件 | 阶段二变更 |
|---|---|---|
| 1 | `Login.vue` | 接 POST /api/auth/login；成功 `store.setLogin(res.data)`（契约形状 {token,expiresIn,user}，store 唯一归一化点）→ 只消费 store.isAdmin：ADMIN→/admin，CUSTOMER→redirect 回跳（默认 /，防开放重定向）；错误文案拦截器原样展示（防枚举/禁用 403），不重复弹错不 mock |
| 2 | `Register.vue` | payload 含 confirmPassword（契约 §1.1 必填）；前端校验 4~20 正则/6~20/两次一致联动/昵称≤30；成功 ElMessage→/login，**不发 token**；后端 400「用户名已被注册」等原样展示 |
| 3 | `Home.vue` | 分类接 GET /api/categories（激活态联动 URL query）；商品接 GET /api/products（page/size=12/categoryId/keyword，空值不传）；搜索回车与分类叠加；分页真实 total；v-loading；空态 EmptyState+search.svg；imageUrl 空串/加载失败→灰占位（@error 回退）；**home-seeds.js 已删除** |
| 4 | `ProductDetail.vue` | 接 GET /api/products/{id}（getProductDetail）；面包屑分类名；左 420px 图右信息（价格块 ¥12px+28px 主色/分类/库存「有货（剩余 n 件）」/「缺货」灰字/描述/步进器 1~库存）；**加购阶段二口径（总监裁定）**：已登录→ElMessage.info「购物车功能将在阶段三开放」，游客→/login?redirect=/product/:id（验收锚点 5）；缺货禁用；404/400→空态（msg 原样）+返回首页按钮 |
| 5 | `Profile.vue` | 左 160px 子导航三 tab；资料 GET/PUT **部分更新**（未改字段不提交；phone/email 空串=清空；nickname 空串=不修改；手机 ^1[3-9]\d{9}$、邮箱格式≤50 前端校验）；保存成功 setUser(res.data) 刷新顶栏昵称；改密 PUT（旧/新/确认，新旧不同+两次一致联动）成功→store.logout→/login；地址 tab 占位「阶段三开放」；A5 头像 |
| 6 | `FrontLayout.vue` | 分类下拉接 getCategories()（失败容错空列表）；用户菜单真实化（store 消费：昵称下拉/个人中心/我的订单占位/退出清 token 跳 /；ADMIN 额外进入后台）；购物车徽标恒 0；搜索回车→/ 带 keyword |
| 7 | Cart/Checkout/OrderList/OrderDetail | 维持阶段三占位（EmptyState 文案不变） |
| 8 | `home-seeds.js` | **已删除**（grep 确认代码引用零残留） |

契约对齐（dev-3 已落盘并逐一 grep 核对）：api/product.js（getCategories/getProducts/getProductDetail）、api/user.js（getProfile/updateProfile/updatePassword）、api/auth.js（register/login/getMe）；store setLogin({token,user,userInfo})/setUser(user) 归一化/isAdmin=role==='ADMIN'；http.js 维持 200 resolve Result、非 200 ElMessage(msg)+reject、401 清 token 带 redirect；main.js 刷新自动 getMe 恢复（组件不重复调 /me）。

## 2. 静态自测（纯编译免申请 ✅）

| 项 | 方法 | 结果 |
|---|---|---|
| SFC 编译 | @vue/compiler-sfc parse+compileScript+compileTemplate，10 个 .vue | **10/10 PASS**（seeds 删除后复跑） |
| 纪律 grep | gradient / #hex / rgb(a) / hsl(a) / console.（front 视图+FrontLayout+front.css） | **0 命中** |
| 引用核对 | grep dev-3 api 导出名与 store 签名，与我 import/调用逐一比对 | **一致** |
| 统一构建 | dev-3 npm run build | 首跑撞旧 import 时序差失败→修正后复跑 **✅ 6.42s 零集成问题**（seeds 删除后引用零残留，dev-3 确认） |

## 3. 全链路浏览器自测（需 DQ，待执行 ⏳）

资源：5173 dev server + 浏览器 + 8080 后端 + MySQL 写（SOMSTEST- 纪律，结束清理恢复基线）。与 dev-3 串行；后端就绪状态等 dev-1 确认。

| # | 检查项 | 预期（契约文案） | 结果 |
|---|---|---|---|
| C1 | 注册 SOMSTEST_d2u | 成功 ElMessage→/login；localStorage 无 token | 待执行 |
| C2 | 重复用户名注册 | 「用户名已被注册」原样 | 待执行 |
| C3 | 登录错密码/不存在用户 | 均「用户名或密码错误」（防枚举同文案） | 待执行 |
| C4 | 正确登录（CUSTOMER） | 成功→/（或 redirect 回跳）；顶栏昵称；token 落地 | 待执行 |
| C5 | admin/admin123 登录 | →/admin（ADMIN 跳转） | 待执行 |
| C6 | 禁用账号登录 | 「账号已被禁用，请联系管理员」（403；需 SOMSTEST 禁用样本，SQL 置 status=0 测后恢复） | 待执行 |
| C7 | 首页真实数据 | 4 分类+全部；8 商品；id=4 名「简约运动水壶 750ml」（CR-04）；缺图商品灰占位回退 | 待执行 |
| C8 | 分类过滤/搜索/叠加/分页 | 数码电子→3；耳机→1+回显；真实 total；空态 search.svg | 待执行 |
| C9 | 详情页 /product/1 | 面包屑/价格 199.00/库存「有货（剩余 100 件）」/描述/步进器 | 待执行 |
| C10 | 已登录点加购 | ElMessage.info「购物车功能将在阶段三开放」 | 待执行 |
| C11 | 游客点加购（锚点 5） | →/login?redirect=/product/1 | 待执行 |
| C12 | /product/999 与 /product/abc | 「商品不存在或已下架」/「商品ID非法」空态+返回首页可用 | 待执行 |
| C13 | 资料加载/部分更新 | GET 回显；只改昵称→payload 仅 nickname（CDP Network 抓包）；顶栏昵称同步 | 待执行 |
| C14 | 手机/邮箱校验与清空 | 非法格式红字；空串提交=清空（GET 复核 null/空） | 待执行 |
| C15 | 改密错误路径 | 旧密码错→「旧密码错误」；新旧相同→前端拦截「新密码不能与旧密码相同」 | 待执行 |
| C16 | 改密成功重登 | 成功→清 token→/login；新密码可登、旧密码「用户名或密码错误」 | 待执行 |
| C17 | 用户菜单/退出 | 个人中心/我的订单（占位页）/退出清 token 跳 /；ADMIN 额外进入后台 | 待执行 |
| C18 | 守卫复查 | 游客 /cart 等→/login?redirect=原路径 | 待执行 |
| C19 | 颜色纪律复查 | / /login /product/1 /profile 全色板审计 0 违规、无渐变 | 待执行 |
| C20 | 清理恢复基线 | SOMSTEST 用户删除/状态恢复；种子 2 用户/4 分类/8 商品/1 地址不变 | 待执行 |

## 4. 阶段二已知限制（预期，非缺陷）

- 购物车/订单/地址无真实逻辑（阶段三）；加购按钮为总监裁定的阶段二口径；徽标恒 0。
- 商品图素材缺 cup/organizer/pens 三张：imageUrl 非空但 404 → @error 灰占位回退（布局 §6 行为）。
- 禁用账号测试样本需 SQL 构造（阶段四才有后台用户管理），DQ 申请中声明并测后恢复。