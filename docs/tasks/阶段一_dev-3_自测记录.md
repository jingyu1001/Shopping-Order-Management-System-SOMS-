# 阶段一 · dev-3 自测记录（前端工程化与后台外壳）

> 记录人：dev-3 ｜ 任务单：`docs/tasks/阶段一_任务单_dev-3_前端工程化.md`
> 状态：**tester 静态验收通过（缺陷 0）**，待联合 DQ 动态抽测；DQ-20261213-0003 已办结释放
> 最后更新：2026-12-13（tester 静态验收结论落痕）

## 1. 交付文件清单（dev-3 边界内）

| 文件 | 说明 |
|---|---|
| `frontend/package.json` | vue 3.5.x / vue-router 4 / pinia 2 / element-plus 2.8.x / axios 1.x / vite 6.x / @vitejs/plugin-vue；@element-plus/icons-vue ^2.3.1（lead 已批）；scripts dev/build/preview |
| `frontend/vite.config.js` | port 5173；proxy /api → http://127.0.0.1:8080（changeOrigin）；@ 别名 |
| `frontend/index.html` | lang=zh-CN；title「SOMS 购物订单管理系统」；favicon 占位 |
| `frontend/.vscode/extensions.json` | 推荐 Vue.volar / dbaeumer.vscode-eslint / esbenp.prettier-vscode |
| `frontend/.vscode/settings.json` | Prettier 格式化约定（2 空格/单引号/无分号/行宽 100） |
| `frontend/src/assets/tokens.css` | 布局 §2.1 全量基础令牌 + §2.6 Element Plus 映射 + §2.2 五色状态 class + 间距/字号/圆角/阴影/外壳尺寸令牌 + 全局助手类 |
| `frontend/src/main.js` / `App.vue` | pinia→router→element-plus(zh-cn)；样式顺序 element-plus → tokens.css；App 仅 router-view |
| `frontend/src/api/http.js` | baseURL /api；请求拦截器 Bearer；响应按 code 分流（200 resolve 整个 Result；401 清 token 跳 /login?redirect=；其余 ElMessage.error+reject；网络错误友好提示） |
| `frontend/src/api/auth.js` | login/register 真实调用占位（后端阶段二） |
| `frontend/src/router/index.js` | 14 页面路由（固定懒加载路径）+ 兜底 redirect；守卫 requiresAuth / requiresAdmin；afterEach 设标题 |
| `frontend/src/stores/user.js` | token/userInfo localStorage 持久化；setLogin/logout；isAdmin 兼容 1/'ADMIN'（阶段二与 architect 定稿） |
| `frontend/src/layouts/AdminLayout.vue` | 208px 白底侧栏（Logo 占位+5 菜单 44px，激活=主色文字+浅主色底+左 3px 竖条，官方单色线性图标）；56px 顶栏面包屑+管理员下拉（退出）；浅灰内容区 padding24 |
| `frontend/src/views/admin/{Dashboard,CategoryManage,ProductManage,OrderManage,UserManage}.vue` | 5 占位视图：页面标题 + EmptyState「该页面将在后续阶段实现」 |
| `frontend/src/components/EmptyState.vue` | prop description（默认文案）+ 可选 image（A4 到位替换）+ 按钮插槽；内置单色线稿 |
| `frontend/src/components/OrderStatusTag.vue` | 0/10/20/30/40 → §2.2 五色 class，前后台统一；large 变体 |
| `frontend/src/components/PageTable.vue` | 筛选条（内置查询/重置）+ el-table + 分页壳；v-model:page/size；对齐 {records,total,page,size} |
| `frontend/public/assets/{brand,products,empty}/` | 目录 + README 约定 + .gitkeep；brand/favicon.svg 单主色占位 |

## 2. 已执行自测（免申请项）

| # | 项目 | 方法 | 结果 |
|---|---|---|---|
| 1 | npm install | `npm install --no-audit --no-fund`（一次成功，未触发网络重试） | ✅ 85 包；版本实测 vue 3.5.47 / vue-router 4.6.5 / pinia 2.3.1 / element-plus 2.8.8 / axios 1.22.0 / vite 6.4.6 / plugin-vue 5.2.4 / icons-vue 2.3.2 |
| 2 | esbuild 二进制（install-scripts 警告排查） | `node node_modules/esbuild/bin/esbuild --version` | ✅ 0.25.12 正常，postinstall 未执行不影响 |
| 3 | 10 个 .vue 静态编译 | vue/compiler-sfc parse+compileScript+compileTemplate | ✅ ALL OK（App/AdminLayout/3 组件/5 后台占位页） |
| 4 | 6 个 .js 语法 | `node --check` | ✅ main/http/auth/router/user/vite.config 全过 |
| 5 | 商品图文件名契约 | grep schema.sql image_url | ✅ 8 个文件名与 README 约定一致 |
| 6 | 共享契约对齐 | 与 dev-2 send_message 逐条确认 | ✅ 令牌名/Result 不剥壳/setLogin 签名/EmptyState prop=description/路由路径 |

## 2.1 统一构建（dev-2 视图交付后）

| # | 项目 | 方法 | 结果 |
|---|---|---|---|
| 7 | 统一构建 | `npm run build`（免申请） | ✅ 通过：1533 模块，6.23s；dev-2 边界 12 文件零集成问题 |
| 8 | 包体拆分 | vite.config.js manualChunks（element-plus / vue-vendor） | ✅ index 9.9kB / vue-vendor 116kB / element-plus 828kB（组件库全量引入固有体积，>500kB 警告仅提示，未改限额掩盖） |
| 9 | public 素材目录随构建复制 | 检查 dist/assets/ | ✅ brand/empty/products 三目录在产物中 |
| 10 | auth.js 注释口径 | dev-2 提醒 → 统一为 data{token,userInfo{...}} | ✅ 已修，与 setLogin 契约一致 |

## 2.2 白盒静态交叉检查（全 frontend/src，含 dev-2 边界，只读）

| # | 项目 | 方法 | 结果 |
|---|---|---|---|
| 11 | console.log/debug/info 残留 | grep 全 src | ✅ 零命中 |
| 12 | linear-gradient / radial-gradient | grep 全 src | ✅ 零命中 |
| 13 | 页面私自彩色值 | grep hex 色值（*.vue/*.css/*.js） | ✅ 49 处命中全部位于 tokens.css（令牌与状态色定义处），页面零私彩 |
| 14 | Login.vue ↔ user store 契约 | 只读核对 | ✅ setLogin({token,userInfo}) 签名一致；redirect 回跳带防开放重定向；userInfo 兜底 data.user 为阶段二防御 |

## 3. 浏览器验证（DQ-20261213-0003，已办结）

审批时钟以 resource-mgr 调度日志实测为准：11:25 批准 → 11:28 释放（约 3 分钟，低于 10 分钟预计，无违规）；LOCK.json 已置 free。
方法：Vite dev server（5173，后台 job）+ Edge headless=new 截图（1440×900，virtual-time-budget=8000）+ Python/Pillow/numpy 像素分析 + --dump-dom DOM 取证。不启动后端、不写库。
证据文件：`docs/tasks/阶段一_dev-3_自测截图/{login,home,admin-guard,login-noautofill}.png`、`admin-dom.html`。

| # | 验证项（任务单 §3.3 / 总览锚点 4） | 证据 | 结果 |
|---|---|---|---|
| 20 | /login 按令牌渲染 | 像素：#F5F6F8 页底主导（223212 采样）、白卡片 #FFFFFF、主按钮 #3D6B99 共 13651px（通栏）；top8 色全部为令牌色 | ✅ |
| 21 | / 首页外壳+分类标签+商品卡片栅格 | y=250/300/350 扫描：4 列灰色占位图段 x=145-418/437-710/729-1002/1021-1294，各宽 274px（+2px 边框=276 口径），gap≈16，容器内容≈1152；#EEF3F8 激活分类标签底存在；占位数据 8 商品 | ✅ |
| 22 | /admin 未登录守卫拦截跳登录 | admin-guard.png 与 login.png **MD5 完全一致**（EA4BA451C78A0DFD4A8B830DF097A6FF）；/admin 的 dump-dom 为纯登录页（auth-card×3、标题「登录 · SOMS」、无 AdminLayout 渲染；DOM 中 admin-sidebar 字样仅为 tokens.css 变量名 --admin-sidebar-w） | ✅ |
| 23 | 令牌色值抽查（无渐变/无自定义彩色） | 静态：hex 色值 49 处全在 tokens.css，gradient 零命中；运行时：三图 top 色全为令牌色；唯一非令牌色 #FFFFE8 共 149px，**149/149 紧邻文字像素 2px 内**＝浏览器文字抗锯齿彩色边缘（禁 Autofill 重拍对照仍存在，排除自动填充），非页面样式 | ✅ |
| 24 | 资源释放 | 5173 无监听（Get-NetTCPConnection 实测，resource-mgr 11:28 复查一致）、headless Edge 残留进程 0；【释放】已发并办结 | ✅ |

备注：登录接口阶段二才有，本次未测真实登录（网络错误提示由 http.js 拦截器负责，静态已核）；/login?redirect= 回跳逻辑 dev-2 已自测（15/15）。vision-1 视觉复核已请求，结论回传后补记。

## 3.1 tester 静态验收（已通过）

- 结论：**通过，缺陷 0**（tester 独立完成，证据：`docs/test/reports/阶段一前端dev3静态验收记录.md`）。
- 范围：任务单 §2 清单 1~13 逐项核对；独立扫描 console/gradient/debugger 0 命中、51 处色值全在 tokens.css；node --check×6；最终态 npm run build ✓6.81s（含 dev-2 CR-04 同步）；DQ-0003 四项浏览器证据采信（MD5+dump-dom 方法、抗锯齿判定 149/149 获认可）；#24 释放办结确认。
- 遗留知悉不阻塞：商品图待 artist、role 收敛在阶段二（口径已定稿 v1.2 §7.1）、vision-1 结论补记。
- 后续：tester 计划 v0.3 联合 DQ 窗口（8080+5173+MySQL 写+浏览器）动态抽测 F1~F12，dev-3 待命配合。

## 3.2 缺陷修复：BUG-S1-001（F8，lead 终裁 P3）

| # | 项目 | 结果 |
|---|---|---|
| 25 | AdminLayout 顶栏外高 57→56 / 侧栏外宽 209→208 / logo 外高 57→56 | ✅ scoped 顶部加 :where(.admin-layout,.admin-sidebar,.admin-logo,.admin-header,.admin-content){box-sizing:border-box}（与缺陷单建议一致）；margin-left 208 与侧栏外宽对齐，1px 搭接消除 |
| 26 | FrontLayout 同族自查（只读，dev-2 边界） | ✅ L157-159 已有 :where border-box（含 .front-header），顶栏 64 含边框（F5 实测 64 ✓），无需改动 |
| 27 | 修复后统一 build | ✅ 9.33s 通过（免申请） |
| 28 | 缺陷单修复记录回填 | ✅ docs/test/缺陷单/BUG-S1-001.md「修复记录」已填（改动文件/说明/效果/自查/验证）；复测记录留 tester |

## 3.3 待办

- [ ] tester 短 DQ 复测 F8 尺寸断言（headerH=56/侧栏外宽 208）+ 回归 → 关单
- [ ] vision-1 视觉复核结论补记

## 2.3 素材入位（designer 核验 + lead 批准）

| # | 项目 | 结果 |
|---|---|---|
| 15 | A1 Logo（logo.svg/logo.png）+ A2 favicon（32/16）入位 brand/ | ✅ index.html 切真 favicon、占位 favicon.svg 删除；AdminLayout 侧栏 Logo 高 28px |
| 16 | A4 空态 ×3（cart/order/search.svg）+ A5 头像入位 | ✅ designer 逐文件核验 PASS；EmptyState image prop 引用路径已注明；dev-2 边界引用已知会 |
| 17 | 入位后统一 build 复跑 | ✅ 7.08s 通过，public 素材随构建复制 |
| 18 | 商品图 products/ | ⏳ 仓库根现有 5/8（缺 cup/organizer/pens），等 artist 补齐 + designer 核对；首页灰占位不阻塞 |
| 19 | 许可留痕 | ✅ artist 台账已落盘（8 件自绘原创+拒收留档）；已复制留痕到 public/assets/README（含 _rejected 不得入位纪律） |

## 4. 遗留与备注
- role 口径已定稿（architect 裁定，架构 v1.2 §7.1）：对外一律字符串 'CUSTOMER'/'ADMIN'；store setUser 为唯一归一化点，isAdmin=role==='ADMIN'。阶段一现状：数值兼容仅存在于 store getter 内部，路由/组件只消费 getter（已合规）；收敛动作按裁定在阶段二任务单内完成，不抢跑。
- 无 console.log 残留；注释简体中文；未 git commit（lead 统一提交）。