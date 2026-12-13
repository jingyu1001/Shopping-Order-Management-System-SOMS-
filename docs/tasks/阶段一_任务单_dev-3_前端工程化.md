# 阶段一任务单 · dev-3 · 前端工程化与后台外壳

> 发布：lead ｜ 2026-12-13 ｜ 上游：架构设计 v1.1 §5、布局设计 v1.0 §2/§3.2、阶段一_总览与文件边界.md
> 边界：总览 §2 所列 dev-3 独占路径；不 git commit；注释简体中文。

## 1. 目标（骨架先行，供 dev-2 填页面）
Vite + Vue3 工程（VSCode 打开 frontend/ 即可开发），设计令牌全局落地，双外壳+路由守卫骨架，axios 统一封装，后台占位页，`npm run build` 通过。

## 2. 交付清单
1. `package.json`：vue 3.5.x、vue-router 4、pinia 2、element-plus 2.8.x、axios 1.x、vite 5.x/6.x + @vitejs/plugin-vue（架构 §2 清单内，无需另批；清单外依赖先报 lead）。scripts：dev/build/preview。
2. `vite.config.js`：port 5173；proxy `/api` → `http://127.0.0.1:8080`（changeOrigin）。
3. `index.html`：lang=zh-CN，title「SOMS 购物订单管理系统」，favicon 占位（素材到位替换）。
4. `.vscode/extensions.json`：推荐 Vue.volar、dbaeumer.vscode-eslint、esbenp.prettier-vscode；`.vscode/settings.json`：格式化约定（主人指定 VSCode，此为验收项）。
5. `src/assets/tokens.css`：布局 §2.6 的 :root 变量全量落地 + §2.2 订单状态色 class（.status-pending/.status-paid/.status-shipped/.status-done/.status-cancelled）；main.js 全局引入（element-plus 样式之后）。
6. `src/main.js`/`App.vue`：安装 router/pinia/element-plus；App 仅 router-view。
7. `src/api/http.js`：axios 实例 baseURL `/api`；请求拦截器预留 Authorization Bearer（读 user store）；响应拦截器按 code 分流：200 返回 data 外层 Result，401 清 token 跳 /login?redirect=当前路径，其余 ElMessage.error(msg) 并 reject；网络错误友好提示。`src/api/auth.js`：login/register 函数占位（真实调用，后端阶段二实现）。
8. `src/router/index.js`：14 路由（总览 §2 固定懒加载路径）+ 全局守卫：meta.requiresAuth（cart/checkout/orders/profile）与 meta.requiresAdmin（/admin/**）；阶段一 user store 无 token → 需登录页一律跳 /login?redirect=；/admin 顾客/未登录拦截。
9. `src/stores/user.js`：token/userInfo（localStorage 持久化）、setLogin/logout 动作（阶段二接真实接口）。
10. `src/layouts/AdminLayout.vue`（布局 §3.2）：208px 白底侧栏（Logo 占位+5 菜单项 44px 高，激活=主色文字+浅主色底+左 3px 竖条，图标用 Element Plus 内置线性单色图标）；56px 顶栏面包屑+管理员下拉（退出）；浅灰内容区 padding24。
11. `src/views/admin/`：Dashboard/CategoryManage/ProductManage/OrderManage/UserManage 五个占位视图（页面标题+EmptyState「该页面将在后续阶段实现」）。
12. `src/components/`：EmptyState（小尺寸单色线稿占位+文案+可选按钮插槽，素材 A4 到位后换插画）、OrderStatusTag（按 §2.2 五色，前后台统一）、PageTable（筛选条+表格+分页通用壳，阶段一最小实现供后续复用）。
13. `frontend/public/assets/{brand,products,empty}/`：目录建好+README 说明约定；artist 素材经 designer 确认后由你复制入位（商品图文件名与 schema.sql 完全一致：earphone/keyboard/powerbank/cup/organizer/se-book/pens/coffee.jpg）；未到位前全站灰色占位块不阻塞。

## 3. 集成与自测
1. `npm install`（网络 reset 重试 2-3 次，仍失败报 lead 申请镜像源）。
2. dev-2 视图文件齐后跑 `npm run build`（免申请），修复集成问题（越界问题报 lead 协调，不擅自改 dev-2 文件）。
3. 浏览器验证向 resource-mgr 申请 DQ（资源：5173+浏览器；与 dev-2 协调串行）：/login 渲染、/ 首页外壳、/admin 守卫拦截跳登录、令牌色值抽查（无渐变/无自定义彩色）。结束发【释放】。
4. 自测记录 `docs/tasks/阶段一_dev-3_自测记录.md`；完成交 tester 抄送 lead。

## 4. 禁止
不做真实业务逻辑；不引入重型图表库（仪表盘阶段四用纯 CSS 条形图）；不私自定义颜色；不动 dev-1/dev-2 边界；不 git commit。