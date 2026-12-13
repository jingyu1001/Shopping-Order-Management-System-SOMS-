# 阶段二 · 前台接真实接口静态验收记录（dev-2 交付）

> 验收人：tester ｜ 日期：2026-12-13 12:20~12:35 ｜ 依据：阶段二测试计划 v0.5（含补记2）、契约 v1.0（含 CR-07）、任务单 dev-2 阶段二、布局 v1.0、架构 v1.2 §7.1
> 交付方：dev-2（自测记录终版：DQ-20261213-0007，**12:14 批准→12:17 释放受理（约 3 分钟，resource-mgr 调度时钟为准）**，20/20 PASS；交付消息中「12:22/8 分钟」系估计偏差，dev-2 已更正记录，本归档引用记录文件口径）
> 性质：**静态验收（读代码 + 纯构建 + grep + 只读基线复核，全部免申请项）**；动态抽测待联合 DQ 窗口。
> 结论先行：**静态验收通过，缺陷 0（P0/P1/P2=0）**；记录更正请求 1 项（C7 素材文件名口径）+ P3 观察 1 组（陈旧注释），均不阻塞。

## 1. 交付物完整性与边界

- 变更文件全审：Login.vue / Register.vue / Home.vue / ProductDetail.vue / Profile.vue / FrontLayout.vue / front.css；Cart/Checkout/OrderList/OrderDetail 维持阶段三占位 ✓。
- **home-seeds.js 已删除**（Test-Path=False；全 src grep 仅 Home.vue 注释提及「已删除」，代码引用零残留）✓。
- 边界零越界（未动 dev-1/dev-3 文件）；未 git commit；注释简体中文 ✓。

## 2. 契约对齐走查（逐文件）

| 文件 | 核对结论 |
|---|---|
| Login.vue | ✅ login 真实调用；**setLogin(res.data) 契约形状直传**{token,expiresIn,user}；跳转只消费 store.isAdmin（无数值判断，v1.2 §7.1）；ADMIN→/admin、CUSTOMER→redirect 回跳（防开放重定向：/ 开头且非 //）；错误拦截器原样（防枚举/禁用 403）不重复弹错不 mock；loading finally 复位 |
| Register.vue | ✅ payload 含 **confirmPassword（契约必填）**；前端校验 4~20 正则/6~20/两次一致联动/昵称≤30；成功 ElMessage→/login **不发 token**；昵称 trim 空不提交（后端缺省取 username）；后端 400 文案拦截器原样 |
| Home.vue | ✅ getCategories/getProducts 真实接口；params page/size=12/categoryId/keyword **空值不传**；URL query 唯一事实源；分类+搜索叠加；**真实 total** 分页；v-loading+最小高度防空态塌陷；空态 search.svg「换个关键词试试」；**imageUrl 空串或 @error→灰占位**（imgFailed 按 id 记录，加载成功自动显示）；query 变化重置页码 watch 逻辑避免重复请求；border-box/276px 口径保持 |
| ProductDetail.vue | ✅ getProductDetail 真实接口；面包屑 首页/分类名/商品名；左 420px 图（@error 灰占位）右信息；价格块 ¥12px+28px 主色；库存「有货（剩余 n 件）」/「缺货」灰字；步进器 1~库存、缺货禁用；**加购阶段二双分支（总监裁定）：游客→/login?redirect=/product/:id、已登录→ElMessage.info「购物车功能将在阶段三开放」**；404/400→空态（后端 msg 原样）+返回首页；路由参数变化重载 |
| Profile.vue | ✅ 160px 子导航三 tab（激活三要素）；**部分更新快照语义：original 对照只提交变更字段**（C13 抓包实证）、phone/email 空串=清空提交、nickname 空串=不提交；前端校验正则与契约一致（^1[3-9]\d{9}$、邮箱≤50）；保存成功 setUser(d) 刷新顶栏昵称；改密链（旧/新/确认+新旧相同拦截+联动）成功→**store.logout 清 token→/login**；地址 tab「阶段三开放」占位；A5 头像 64px |
| FrontLayout.vue | ✅ 分类下拉接 getCategories（失败容错空列表）；用户菜单真实化（昵称/个人中心/我的订单占位/退出清 token 跳 /；ADMIN 额外进入后台）；徽标恒 0；搜索回车→/ 带 keyword；阶段一外壳尺寸/令牌保持 |
| front.css | ✅ grep 令牌外色值/渐变/console 0 命中 |

## 3. tester 独立复核（免申请项）

| 项 | 结果 |
|---|---|
| 纪律 grep（front 视图+FrontLayout+front.css：console/gradient/debugger/hex/rgb/hsl） | ✅ **0 命中** |
| 独立 npm run build | ✅ **6.96s**（npm-build-tester-s2.log；>500kB 警告为 EP 固有，O-01 跟踪） |
| home-seeds 删除+引用零残留 | ✅ |
| **基线独立复核（DQ-0007 释放后）** | ✅ **counts=2,4,8,1,0,0,0 / 合法哈希 2/2 / id4=简约运动水壶 750ml / SOMSTEST 残留 0 / 8080、5173 FREE**——dev-2 C20 清理结论独立证实；**dev-1 静态验收顺延的基线复核项就此关闭** |

## 4. 自测证据采信（C1~C20）

- 20/20 PASS 采信：注册/重复/防枚举/禁用 403/双角色跳转/真实数据+CR-04/过滤搜索空态/详情结构/加购双分支/404 400 文案/部分更新抓包/手机校验清空/改密全路径/菜单退出/守卫/颜色纪律/清理基线——与代码走查逐一吻合，错误文案与 dev-1 §5 清单逐字一致。
- **C9 首跑 FAIL 说明采信**：脚本正则双反斜杠转义 bug（匹配字面反斜杠永不命中），证据 JSON 字段值本就正确，定向 includes 复测 PASS——测试脚本问题非实现缺陷（与阶段一 B4 同族，处理口径一致）。
- 前缀纪律：SOMSTEST_ 下划线系契约正则技术必然（lead 已批口径），清理 DELETE 双前缀，基线零残留（我独立复核证实）✓。
- 时间口径：归档以记录文件/resource-mgr 调度时钟为准（12:14→12:17，约 3 分钟，无违规）。

## 5. 记录更正请求与观察项（非缺陷，不阻塞）

| 编号 | 内容 | 处置 |
|---|---|---|
| **C7-更正** | 自测记录 C7/§4 原写「素材仅 earphone.jpg 入位」，tester 实测 products/ 仅 cup.jpg | ✅ **已关闭**：dev-2 按文件系统实况更正 C7/§4（cup.jpg id=4，earphone 等尚在 vision-2 r4 核验），tester grep 复核更正在位；20/20 与 @error 回退实证不变 |
| O-04（P3） | FrontLayout 陈旧注释×3（role 双兼容描述/分类 TODO/徽标「阶段一静态 0」） | ✅ **已关闭**：dev-2 顺手清理（L49 setUser 归一化恒字符串/L62 已接 GET /api/categories/L123 阶段二恒 0），tester grep 复核陈旧表述零残留；compiler-sfc 复验 10/10（dev-2 报告，中途瞬时 Win32 1175 IO 错误已重试并验证最终文件，tester 读回完整性正常） |

## 6. 结论与下一步

1. **dev-2 阶段二前台静态验收通过**：契约对齐全过、独立构建/grep/基线复核全过、缺陷 0；C7 记录更正请求与 O-04 注释清理不阻塞。
2. 动态抽测待联合 DQ 窗口（dev-3 DQ-0008 进行中、dev-1 CR-07 验证窗口排队）：真实 API 全链路抽测（TC-REG/LOGIN/PROD/USER 前端侧）+ 加购双分支 + 素材分层（TC-PROD-012 按当时入位状态）+ 颜色纪律。
3. TC-PROD-009 已按加购阶段二双分支口径更新（计划 v0.5 补记2）；TC-PROD-003 转义断言待 dev-1 CR-07 动态验证后执行。

---
*tester（鲸鱼娘）· 2026-12-13 · 本记录全部为免申请项；未启动服务、未写库、未触碰 dev-3 DQ-0008 窗口。*
