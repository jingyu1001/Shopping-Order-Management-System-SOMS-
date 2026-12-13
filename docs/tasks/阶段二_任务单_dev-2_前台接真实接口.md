# 阶段二任务单 · dev-2 · 前台页面接真实接口

> 发布：lead ｜ 2026-12-13 ｜ 依据：阶段二接口契约 v1.0 + 布局设计 v1.0（§5 P01~P05/P09）
> 边界：FrontLayout.vue、views/front/**、front.css；不 git commit；令牌纪律不变（var(--*)，禁渐变私彩）。

## 1. 交付清单
1. **Login.vue**：接 POST /api/auth/login（api/auth.js 由 dev-3 提供真实函数）；成功→store.setLogin→按 role 跳转（ADMIN→/admin，CUSTOMER→redirect 回跳默认 /）；错误 ElMessage 显示后端 msg（防枚举文案原样展示）；禁用 403 文案展示。
2. **Register.vue**：接 register；前端校验（4~20 正则/6~20/两次一致/昵称≤30）+后端 400 文案展示；成功 ElMessage→跳 /login；**注册不发 token**。
3. **Home.vue**：分类标签接 GET /api/categories（激活态联动 categoryId）；商品栅格接 GET /api/products（page/size=12/categoryId/keyword）；搜索框回车触发（与分类叠加）；分页器真实 total；加载 v-loading/skeleton；空态 EmptyState+search.svg「换个关键词试试」；**删除 home-seeds.js 占位常量**（真实数据替代）；商品图 imageUrl 空串→灰占位。
4. **ProductDetail.vue**：接 GET /api/products/{id}；面包屑分类名；左图右信息按布局 P04；库存「有货（剩余 n 件）」/「缺货」；数量步进器 1~库存；**加购按钮阶段二口径（总监裁定）**：按钮渲染，已登录点击→ElMessage.info「购物车功能将在阶段三开放」；**游客点击→跳 /login?redirect=/product/:id**（守卫逻辑本阶段验收点）；404→空态+返回首页链接。
5. **Profile.vue**：左侧子导航三 tab——个人资料（GET/PUT profile，部分更新语义：未改字段不提交；手机/邮箱格式前端校验）、修改密码（PUT password，成功→store.logout→跳 /login）、收货地址 tab 占位「阶段三开放」；头像用 avatar-default.svg。
6. **FrontLayout.vue**：用户菜单真实化——未登录「登录/注册」；已登录昵称下拉（个人中心/我的订单[占位跳 /orders 显示阶段三占位页]/退出登录[清 token 跳 /]）；ADMIN 额外「进入后台」；购物车徽标阶段二恒 0（点击跳 /cart 占位页）；搜索框与 Home 联动（顶栏搜索回车→跳 / 带 keyword）。
7. **占位视图保留**：Cart/Checkout/OrderList/OrderDetail 维持阶段三占位（EmptyState 文案）。

## 2. 协作与自测
- dev-3 的 http.js/store/auth.js 就绪后联调；字段名以契约为准（user.userId/nickname/role）。
- 浏览器自测申请 DQ（与 dev-3 串行）：注册→登录→浏览→搜索→详情→个人中心→改密重登→游客加购引导全链路；错误文案核对；颜色纪律复查。
- 自测记录 docs/tasks/阶段二_dev-2_自测记录.md；交 tester 抄送 lead。

## 3. 禁止
不做购物车/订单真实逻辑；不私自定义颜色；不动 dev-1/dev-3 边界。