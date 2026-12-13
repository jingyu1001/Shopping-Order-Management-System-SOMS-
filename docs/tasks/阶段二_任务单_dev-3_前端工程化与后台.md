# 阶段二任务单 · dev-3 · 认证工程化 + 后台管理页

> 发布：lead ｜ 2026-12-13 ｜ 依据：阶段二接口契约 v1.0 + 架构 v1.2 §7.1 + 布局设计 §3.2/P11/P12
> 边界：总览 §1 dev-3 独占路径；不 git commit；令牌纪律不变。

## 1. 交付清单
1. **http.js 认证启用**：请求拦截器读 store.token 加 Authorization Bearer；响应 401→store.logout→跳 /login?redirect=当前路径；其余 code ElMessage(msg) 并 reject；网络错误友好提示。
2. **api 模块**：auth.js（register/login/me 真实函数）、product.js（categories/products/detail）、admin/category.js、admin/product.js（CRUD+status+详情回显）、user.js（profile/password）——字段严格按契约。
3. **userStore 收敛（role v1.2）**：setUser 为唯一归一化点（遗留数值 1/'1'→ADMIN、0/'0'→CUSTOMER 收进 setUser）；**删除 isAdmin getter 内数值兼容**（getter=role==='ADMIN'）；setLogin 存 token+user（localStorage）；logout 清空；刷新恢复：main.js 或路由守卫首次调 /api/auth/me 校验 token（401 则清）。
4. **路由守卫真实化**：requiresAuth 读 store.token；requiresAdmin 读 store.isAdmin；顾客入 /admin→403 提示跳 /；未登录→/login?redirect=。
5. **CategoryManage.vue**（P11）：PageTable 壳——表格（ID/分类名/排序值/商品数/创建时间/操作）；新增/编辑对话框（名称 1~30+排序 0~9999）；删除二次确认→后端 400 引用拦截文案原样 ElMessage；重名 400 展示。
6. **ProductManage.vue**（P12）：筛选条（关键词+分类下拉+状态+查询/重置）+新增按钮；表格（缩略图 48px/名/分类/价格右对齐/库存/状态 Switch/创建时间/操作）；Switch 调 PUT status（幂等，失败回滚 UI）；新增/编辑共用对话框（分类下拉/价格>0/库存≥0/图片 URL+小字约定/描述/状态）；**编辑回显走 GET /api/admin/products/{id}**；删除二次确认→订单引用拦截文案展示；分页 size=10。
7. **AdminLayout**：菜单激活态随路由；面包屑真实化；管理员昵称读 store；退出登录。
8. **Dashboard/OrderManage/UserManage 占位保留**（阶段四）。
9. **素材入位**：vision-2 核验+designer 核对后的商品图入 public/assets/products/（文件名与 schema 一致）；入位后 Home/详情/后台缩略图自动显示。

## 2. 协作与自测
- 与 dev-2 联调（登录态/守卫/错误分流）；统一 npm run build 修集成（越界报 lead）。
- DQ 浏览器自测（与 dev-2 串行）：admin 登录→分类 CRUD→商品 CRUD→上下架→编辑回显→顾客 403→未登录守卫；颜色纪律复查。
- 自测记录 docs/tasks/阶段二_dev-3_自测记录.md；交 tester 抄送 lead。

## 3. 禁止
不做订单/用户管理/统计真实页；不引入重型图表库；不私自定义颜色；不动 dev-1/dev-2 边界。