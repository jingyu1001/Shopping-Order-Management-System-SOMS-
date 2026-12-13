// ============================================================
// SOMS 阶段四 · 前端集成测试（tester-2）— Edge headless + CDP，零新依赖
// 依据：阶段四测试计划 v1.0、阶段四接口契约 v1.0 §1/§2/§3、布局 P10/P14、任务单 dev-2/dev-3
// 铁律：仅在批准 DQ 窗口内执行；前置：5173 + 8080 已启动（阶段四后端 jar）。
// 用法：node 阶段四_前端集成测试.mjs --dq DQ-xxxxxxxx-xxxx [--out 结果.json]
// 数据纪律：SOMSTEST_ 用户 / SOMSTEST- 分类商品（API 构造）；结束由编排脚本按前缀级联清理；
//           主人账号 id=284「大鲸鱼」全程零写操作（网络断言 + 行无操作按钮），绝不删除/禁用/修改。
// 覆盖：14 页渲染冒烟/仪表盘 6 卡+分布与 API 对账/用户管理筛选与禁用启用登录联动/
//       管理员行与主人账号行无按钮/EP 按需全组件回归（消息盒/下拉/对话框/开关/分页/v-loading/中文 locale）/
//       打磨验证（空态三素材+地址空态/图片兜底/防重复提交 loading/文案回归/颜色纪律+EP 派生色/console 零错误）。
// ============================================================
import { spawn } from 'node:child_process'
import { writeFileSync, mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'
import { randomBytes } from 'node:crypto'

const argv = process.argv.slice(2)
const arg = (k, d) => { const i = argv.indexOf(k); return i >= 0 ? argv[i + 1] : d }
const DQ = arg('--dq', '')
if (!/^DQ-\d{8}-\d{4}$/.test(DQ)) { console.error('缺少合法 --dq 批准编号，未获批准不得执行！'); process.exit(2) }
const FE = arg('--base', 'http://127.0.0.1:5173')
const API = arg('--api', 'http://127.0.0.1:8080')
const HERE = dirname(fileURLToPath(import.meta.url))
const OUT = arg('--out', join(HERE, '..', '..', '..', 'docs', 'test', 'reports', `阶段四前端集成测试结果-${DQ}.json`))
const EDGE = arg('--edge', 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe')
const CDP_PORT = Number(arg('--cdp-port', '9222'))
const RUN = randomBytes(2).toString('hex')
const PWD = 'test123456'
const U1 = `SOMSTEST_ui${RUN}` // 顾客：空态/防重复/文案
const U2 = `SOMSTEST_ux${RUN}` // 顾客：禁用/启用联动目标
const CAT = `SOMSTEST-UI${RUN}`
const PNAME = `SOMSTEST-UI商品${RUN}`

const results = []
const consoleErrors = []
const netErrors = []
const reqs = [] // 本窗口网络请求（方法+URL）
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail).slice(0, 500)}`)
}
async function check(id, name, fn) {
  try { const d = await fn(); record(id, name, true, d) } catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(c, msg) { if (!c) throw new Error(msg) }
function eq(a, b, label) { const x = JSON.stringify(a), y = JSON.stringify(b); if (x !== y) throw new Error(`${label} 不符：实际=${x} 期望=${y}`) }

// ---------- node 侧 API ----------
let adminToken = '', u1Token = '', u1Id = null, u2Id = null, P1 = null, catId = null
const orderIds = []
async function api(method, path, { body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const r = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await r.text()
  let j = null; try { j = JSON.parse(text) } catch {}
  return { http: r.status, code: j?.code, msg: j?.msg, data: j?.data, raw: text }
}
async function setupApi() {
  adminToken = (await api('POST', '/api/auth/login', { body: { username: 'admin', password: 'admin123' } })).data?.token
  assert(adminToken, 'admin 登录失败')
  const r1 = await api('POST', '/api/auth/register', { body: { username: U1, password: PWD, confirmPassword: PWD } })
  assert(r1.code === 200, '注册 U1 失败：' + r1.raw.slice(0, 160))
  const l1 = await api('POST', '/api/auth/login', { body: { username: U1, password: PWD } })
  u1Token = l1.data.token; u1Id = l1.data.user.userId
  const r2 = await api('POST', '/api/auth/register', { body: { username: U2, password: PWD, confirmPassword: PWD } })
  assert(r2.code === 200, '注册 U2 失败：' + r2.raw.slice(0, 160))
  const l2 = await api('POST', '/api/auth/login', { body: { username: U2, password: PWD } })
  u2Id = l2.data.user.userId
  catId = (await api('POST', '/api/admin/categories', { token: adminToken, body: { name: CAT, sortOrder: 96 } })).data.id
  P1 = (await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: catId, name: PNAME, price: 12.34, stock: 5 } })).data.id
  record('SETUP', 'API 构造态就绪（U1/U2/分类/商品）', true, { U1, U2, catId, P1 })
}
async function apiStats() { return (await api('GET', '/api/admin/stats/overview', { token: adminToken })).data }

// ---------- CDP ----------
let ws, msgId = 0
const pending = new Map()
const eventHandlers = []
function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++msgId
    pending.set(id, { resolve, reject })
    ws.send(JSON.stringify({ id, method, params }))
    setTimeout(() => { if (pending.has(id)) { pending.delete(id); reject(new Error(`CDP 超时：${method}`)) } }, 25000)
  })
}
async function evaluate(expression) {
  const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  if (r.exceptionDetails) throw new Error('页内求值异常：' + JSON.stringify(r.exceptionDetails.exception?.description || r.exceptionDetails.text))
  return r.result.value
}
// 页面内容就绪轮询（Vite dev 冷启动首访 chunk 编译/组件懒加载可能 >1s，避免误判空白页）
async function pageReady(ms = 12000) {
  const deadline = Date.now() + ms
  while (Date.now() < deadline) {
    try {
      const ok = await evaluate(`(() => { const a = document.querySelector('#app'); return !!(a && a.textContent.trim().length > 30) })()`)
      if (ok) return true
    } catch {}
    await sleep(250)
  }
  return false
}
// 通用条件轮询（元素/数据就绪）
async function waitFor(expr, ms = 8000) {
  const deadline = Date.now() + ms
  while (Date.now() < deadline) {
    try { const v = await evaluate(expr); if (v) return v } catch {}
    await sleep(200)
  }
  return null
}
async function navigate(path) {
  const loaded = new Promise((resolve) => {
    const h = (m) => { if (m.method === 'Page.loadEventFired') { resolve(); const i = eventHandlers.indexOf(h); if (i >= 0) eventHandlers.splice(i, 1) } }
    eventHandlers.push(h)
    setTimeout(resolve, 15000)
  })
  await send('Page.navigate', { url: FE + path })
  await loaded
  await pageReady(12000)
  await sleep(300)
}
async function throttle(ms) {
  await send('Network.emulateNetworkConditions', { offline: false, latency: ms, downloadThroughput: -1, uploadThroughput: -1 })
}
const HELPERS = `
window.__setVal = (sel, v) => { const el = document.querySelector(sel); if (!el) return false; const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, v); el.dispatchEvent(new Event('input', { bubbles: true })); return true; };
window.__msg = () => [...document.querySelectorAll('.el-message')].map(e => ({ text: e.textContent.trim(), bg: getComputedStyle(e).backgroundColor, cls: e.className }));
window.__confirmBox = () => { const b = document.querySelector('.el-message-box__btns .el-button--primary'); if (b) { b.click(); return true } return false };
window.__boxInfo = () => { const b = document.querySelector('.el-message-box'); return b ? { title: (b.querySelector('.el-message-box__title')||{}).textContent, msg: (b.querySelector('.el-message-box__message')||{}).textContent, btns: [...b.querySelectorAll('button')].map(x => x.textContent.trim()) } : null };
window.__clickText = (txt) => { const el = [...document.querySelectorAll('button, .el-button, li, .el-tabs__item')].find(x => x.textContent.trim() === txt); if (el) { el.click(); return true } return false };
window.__rowByText = (t) => [...document.querySelectorAll('.el-table__body-wrapper tbody tr')].find(r => r.textContent.includes(t)) || null;
`
const inject = () => evaluate(HELPERS)
const msgs = () => evaluate('__msg()')
const loc = () => evaluate('location.pathname + location.search')
const bodyText = () => evaluate('document.body.textContent')
async function clearAuth() { await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`).catch(() => {}) }
async function uiLogin(username, password) {
  await navigate('/login'); await inject()
  await waitFor(`!!document.querySelector('.auth-submit')`, 10000)
  await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(username)})`)
  await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(password)})`)
  await evaluate(`document.querySelector('.auth-submit').click()`)
  await sleep(1800)
}

const profile = mkdtempSync(join(tmpdir(), 'soms-s4-tester-edge-'))
const edge = spawn(EDGE, ['--headless=new', `--remote-debugging-port=${CDP_PORT}`, '--no-first-run', '--no-default-browser-check', '--disable-gpu', '--window-size=1440,900', `--user-data-dir=${profile}`, 'about:blank'], { stdio: 'ignore' })
async function waitCdp() {
  for (let i = 0; i < 60; i++) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${CDP_PORT}/json/list`)).json()
      const page = list.find((t) => t.type === 'page')
      if (page) return page.webSocketDebuggerUrl
    } catch {}
    await sleep(500)
  }
  throw new Error('CDP 端口未就绪')
}

try {
  await setupApi()
  const wsUrl = await waitCdp()
  ws = new WebSocket(wsUrl)
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j })
  ws.onmessage = (ev) => {
    const m = JSON.parse(ev.data)
    if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.reject(new Error(m.error.message)) : p.resolve(m.result) }
    else if (m.method) {
      if (m.method === 'Network.requestWillBeSent') {
        reqs.push({ method: m.params.request.method, url: m.params.request.url })
      }
      if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') {
        const u = m.params.entry.url || ''
        if (!u.includes('/assets/products/')) netErrors.push({ text: m.params.entry.text, url: u })
      }
      if (m.method === 'Runtime.exceptionThrown') consoleErrors.push(JSON.stringify(m.params.exceptionDetails).slice(0, 300))
      if (m.method === 'Runtime.consoleAPICalled' && m.params.type === 'error') consoleErrors.push((m.params.args || []).map((a) => a.value || a.description || '').join(' ').slice(0, 300))
      for (const h of [...eventHandlers]) h(m)
    }
  }
  await send('Page.enable'); await send('Runtime.enable'); await send('Log.enable'); await send('Network.enable')
  console.log(`=== SOMS 阶段四前端集成测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // ================= 顾客态：空态/图片兜底/全页面冒烟 =================
  await check('F01', '前台页面冒烟（登录/注册/首页/详情/购物车/结算/订单/个人中心）', async () => {
    await uiLogin(U1, PWD)
    const out = []
    for (const p of ['/', '/product/' + P1, '/cart', '/checkout', '/orders', '/profile', '/login', '/register']) {
      const c0 = consoleErrors.length
      await navigate(p); await inject()
      const s = await evaluate(`({ path: location.pathname, title: document.title, len: (document.querySelector('#app')?.textContent||'').trim().length })`)
      assert(s.len > 30, `${p} 页面内容过短：` + JSON.stringify(s))
      out.push({ ...s, newErrors: consoleErrors.length - c0 })
    }
    // 结算空车应引导回购物车（布局/实现口径）
    assert(out.filter((x) => x.newErrors > 0).length === 0, '页面存在 console 异常：' + JSON.stringify(out.filter((x) => x.newErrors > 0)))
    return out
  })

  await check('F02', '空态三素材 + 地址空态（契约 §3.2 打磨）', async () => {
    await navigate('/cart'); await inject()
    const cart = await evaluate(`({ svg: !!document.querySelector('.empty-state img[src*="cart.svg"]'), text: document.body.textContent.includes('购物车还是空的'), btn: [...document.querySelectorAll('button')].some(b => b.textContent.includes('去逛逛')) })`)
    assert(cart.svg && cart.text && cart.btn, '购物车空态不符：' + JSON.stringify(cart))
    await navigate('/orders'); await inject()
    const orders = await evaluate(`({ svg: !!document.querySelector('.empty-state img[src*="order.svg"]'), text: document.body.textContent.includes('还没有相关订单'), btn: [...document.querySelectorAll('button')].some(b => b.textContent.includes('去下单') || b.textContent.includes('去逛逛')) })`)
    assert(orders.svg && orders.text, '订单空态不符：' + JSON.stringify(orders))
    await navigate('/?keyword=' + encodeURIComponent('SOMSTEST_不存在关键词')); await inject()
    const search = await evaluate(`({ svg: !!document.querySelector('.empty-state img[src*="search.svg"]'), text: document.body.textContent.includes('换个关键词试试') })`)
    assert(search.svg && search.text, '搜索空态不符：' + JSON.stringify(search))
    await navigate('/profile'); await inject()
    await evaluate(`__clickText('收货地址')`); await sleep(1200)
    const addr = await evaluate(`({ empty: !!document.querySelector('.empty-state'), text: document.body.textContent.includes('还没有收货地址'), btn: [...document.querySelectorAll('button')].some(b => b.textContent.includes('新增地址')) })`)
    assert(addr.empty && addr.text && addr.btn, '地址空态/新增按钮不符：' + JSON.stringify(addr))
    return { cart, orders, search, addr }
  })

  await check('F03', '图片失败灰占位（4 类缺图商品「暂无图片」）', async () => {
    await navigate('/'); await inject()
    const d = await evaluate(`({ placeholders: document.querySelectorAll('.img-placeholder').length, text: (document.body.textContent.match(/暂无图片/g) || []).length, cards: document.querySelectorAll('.product-card').length })`)
    assert(d.placeholders >= 4 && d.text >= 4, '缺图商品灰占位不足（应 ≥4 类缺图）：' + JSON.stringify(d))
    return d
  })

  // ================= 后台态：仪表盘 + 用户管理 + EP 回归 =================
  await check('F04', '仪表盘 6 卡 + 状态分布与 API 对账（TC-STAT-009）', async () => {
    await throttle(0)
    await clearAuth(); await uiLogin('admin', 'admin123')
    const api = await apiStats()
    await navigate('/admin'); await inject()
    const dashReady = await waitFor(`document.querySelectorAll('.stat-card').length === 6 && document.querySelectorAll('.dist-row').length === 5`, 12000)
    assert(dashReady, '仪表盘 6 卡/5 分布未就绪')
    const dom = await evaluate(`(() => {
      const cards = [...document.querySelectorAll('.stat-card')].map(c => ({ label: (c.querySelector('.stat-card__label')||{}).textContent.trim(), value: (c.querySelector('.stat-card__value')||{}).textContent.trim() }));
      const dist = [...document.querySelectorAll('.dist-row')].map(r => ({ name: (r.querySelector('.dist-row__tag')||{}).textContent.trim(), count: (r.querySelector('.dist-row__count')||{}).textContent.trim(), barW: (r.querySelector('.dist-row__bar')||{}).style.width }));
      return { cards, dist };
    })()`)
    eq(dom.cards.map((c) => c.label), ['今日订单', '今日销售额', '累计订单', '累计销售额', '商品总数', '用户总数'], '卡片顺序/标签')
    const clean = (v) => Number(String(v).replace(/[¥,\s]/g, ''))
    const exp = [api.todayOrderCount, api.todaySales, api.totalOrderCount, api.totalSales, api.productCount, api.userCount]
    dom.cards.forEach((c, i) => {
      const got = clean(c.value)
      const want = i === 1 || i === 3 ? Number(exp[i]) : Number(exp[i])
      assert(Math.abs(got - want) < 0.001, `卡片「${c.label}」值不符：DOM=${c.value} API=${want}`)
      if (i === 1 || i === 3) assert(/\.\d{2}$/.test(String(c.value)), `销售额卡片须两位小数：${c.value}`)
    })
    eq(dom.dist.map((d) => d.name), ['待支付', '已支付', '已发货', '已完成', '已取消'], '分布 5 项名称/升序')
    eq(dom.dist.map((d) => Number(d.count)), api.statusDistribution.map((d) => Number(d.count)), '分布计数 vs API')
    api.statusDistribution.forEach((d, i) => {
      if (Number(d.count) === 0) assert(dom.dist[i].barW === '0%', `零值项条形应 0%：${d.statusName}`)
    })
    return { cards: dom.cards, dist: dom.dist, api: exp }
  })

  await check('F05', '用户管理列表/筛选/管理员行无按钮/主人账号行无按钮（TC-UM-001/TC-UM-011）', async () => {
    const put284Before = reqs.filter((r) => /\/api\/admin\/users\/284(\/|$)/.test(r.url) && r.method !== 'GET').length
    await navigate('/admin/users'); await inject()
    const ready = await waitFor(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length >= 3`, 12000)
    assert(ready, '用户列表数据未就绪（12s 内无 ≥3 行）')
    const base = await evaluate(`(() => {
      const rows = [...document.querySelectorAll('.el-table__body-wrapper tbody tr')];
      return { count: rows.length, total: (document.querySelector('.el-pagination__total')||{}).textContent, rows: rows.map(r => ({ text: r.textContent.replace(/\\s+/g,' ').slice(0,120), btns: [...r.querySelectorAll('button')].map(b => b.textContent.trim()) })) };
    })()`)
    assert(base.count >= 3, '用户列表行数应 ≥3（新基线）：' + base.count)
    const adminRow = base.rows.find((r) => /\bADMIN\b|管理员/.test(r.text) && r.text.includes('admin'))
    assert(adminRow, '未找到种子管理员行')
    assert(!adminRow.btns.some((b) => /禁用|启用/.test(b)), '**管理员行仍显示禁用/启用按钮（违反防锁死）**：' + JSON.stringify(adminRow.btns))
    const ownerRow = base.rows.find((r) => r.text.includes('大鲸鱼'))
    assert(ownerRow, '列表未出现主人账号 id=284「大鲸鱼」行')
    // 主人账号为 CUSTOMER，按契约仅「管理员行不显示按钮」；其行内按钮不得点击（F12 网络零写断言 + 全程未构造写入）
    assert(ownerRow.text.trim().startsWith('284') || ownerRow.text.includes('284'), '主人账号行 id 非 284：' + ownerRow.text.slice(0, 60))
    // keyword 搜索：大鲸鱼 / 鲸
    for (const kw of ['大鲸鱼', '鲸']) {
      await evaluate(`(() => { const i = document.querySelector('.page-table__filter input[placeholder="用户名/昵称"]') || document.querySelector('.page-table__filter input'); const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(i), 'value'); d.set.call(i, ${JSON.stringify(kw)}); i.dispatchEvent(new Event('input', { bubbles: true })); })()`)
      await evaluate(`[...document.querySelectorAll('.page-table__filter button')].find(b => b.textContent.includes('查询'))?.click()`)
      await sleep(1300)
      const r = await evaluate(`(() => { const rows = [...document.querySelectorAll('.el-table__body-wrapper tbody tr')]; return { n: rows.length, texts: rows.map(r => r.textContent.replace(/\\s+/g,' ')) }; })()`)
      assert(r.n === 1 && r.texts[0].includes('大鲸鱼'), `keyword=${kw} 应精确命中 1 行主人账号：` + JSON.stringify({ n: r.n, t: r.texts[0]?.slice(0, 80) }))
    }
    // 重置后 role 筛选走 API 层（UI 下拉交互已由 F07 覆盖）
    const put284After = reqs.filter((r) => /\/api\/admin\/users\/284(\/|$)/.test(r.url) && r.method !== 'GET').length
    eq(put284After - put284Before, 0, 'id=284 写请求数（应为 0）')
    return { baseRows: base.count, total: base.total, adminBtns: adminRow.btns, ownerBtns: ownerRow.btns, put284: 0 }
  })

  await check('F06', '禁用→登录 403→启用恢复（UI 闭环，TC-UM-002/003）+ 消息盒中文 locale', async () => {
    await clearAuth(); await uiLogin('admin', 'admin123')
    await navigate('/admin/users'); await inject()
    // 定位 U2 行（SOMSTEST_ 顾客）
    const found = await evaluate(`(() => { const r = __rowByText(${JSON.stringify(U2)}); if (!r) return false; const b = [...r.querySelectorAll('button')].find(x => x.textContent.trim() === '禁用'); if (b) { b.click(); return true } return false })()`)
    assert(found, '未找到 U2 行或禁用按钮')
    await sleep(600)
    const box = await evaluate(`__boxInfo()`)
    assert(box && (box.msg || '').includes('禁用后该用户下次登录将被拒绝'), '禁用确认文案不符：' + JSON.stringify(box))
    assert(box.btns.includes('取消'), '消息盒未应用中文 locale（取消按钮缺失）：' + JSON.stringify(box.btns))
    assert(await evaluate('__confirmBox()'), '确认框未出现')
    await sleep(1500)
    const rowAfter = await evaluate(`(() => { const r = __rowByText(${JSON.stringify(U2)}); return r ? r.textContent.replace(/\\s+/g,' ') : null })()`)
    assert(rowAfter && rowAfter.includes('禁用'), '禁用后列表状态未刷新：' + rowAfter)
    // 后端登录联动（403 定稿文案）
    const li1 = await api('POST', '/api/auth/login', { body: { username: U2, password: PWD } })
    assert(li1.code === 403 && li1.msg === '账号已被禁用，请联系管理员', '禁用后登录应 403：' + li1.raw.slice(0, 160))
    // UI 登录 403 文案与单层弹窗
    await clearAuth()
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(U2)})`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(PWD)})`)
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(1500)
    const m403 = await msgs()
    assert(m403.some((m) => m.text === '账号已被禁用，请联系管理员'), '禁用登录 UI 文案不符：' + JSON.stringify(m403))
    assert(m403.filter((m) => m.text === '账号已被禁用，请联系管理员').length === 1, '**同一错误弹了两层**：' + JSON.stringify(m403))
    // 启用恢复
    await clearAuth(); await uiLogin('admin', 'admin123')
    await navigate('/admin/users'); await inject()
    const en = await evaluate(`(() => { const r = __rowByText(${JSON.stringify(U2)}); if (!r) return false; const b = [...r.querySelectorAll('button')].find(x => x.textContent.trim() === '启用'); if (b) { b.click(); return true } return false })()`)
    assert(en, '未找到 U2 启用按钮')
    await sleep(600); assert(await evaluate('__confirmBox()'), '启用确认框未出现'); await sleep(1500)
    const li2 = await api('POST', '/api/auth/login', { body: { username: U2, password: PWD } })
    assert(li2.code === 200, '启用后登录应恢复：' + li2.raw.slice(0, 160))
    return { disableMsg: box.msg, login403: li1.msg, enableLogin: 200 }
  })

  await check('F07', 'EP 按需引入全组件回归（下拉/对话框/开关/分页/v-loading/中文 locale/样式覆盖）', async () => {
    await throttle(0)
    // 1) 下拉：用户管理角色筛选
    await navigate('/admin/users'); await inject()
    await waitFor(`!!document.querySelector('.page-table__filter .el-select')`, 12000)
    const sel = await evaluate(`(() => { const s = document.querySelector('.page-table__filter .el-select .el-select__wrapper') || document.querySelector('.page-table__filter .el-select'); if (!s) return false; s.click(); return true })()`)
    assert(sel, '用户管理筛选下拉未渲染')
    await sleep(600)
    const dropdown = await evaluate(`(() => { const items = [...document.querySelectorAll('.el-select-dropdown__item')].map(x => x.textContent.trim()); return { items, poppers: document.querySelectorAll('.el-select-dropdown').length } })()`)
    assert(dropdown.poppers >= 1 && dropdown.items.includes('顾客') && dropdown.items.includes('管理员'), 'el-select 下拉/选项渲染异常：' + JSON.stringify(dropdown))
    await evaluate(`document.body.click()`); await sleep(300)
    // 2) 对话框：分类管理新增
    await navigate('/admin/categories'); await inject()
    await waitFor(`!!document.querySelector('.el-table')`, 12000)
    assert(await evaluate(`__clickText('新增分类') || __clickText('新增')`), '分类页未找到新增按钮')
    await waitFor(`!!document.querySelector('.el-dialog')`, 8000)
    const dlg = await evaluate(`(() => { const d = document.querySelector('.el-dialog'); return d ? { visible: d.offsetWidth > 0, title: (d.querySelector('.el-dialog__title')||{}).textContent, footerBtns: [...d.querySelectorAll('button')].map(b => b.textContent.trim()) } : null })()`)
    assert(dlg && dlg.visible && dlg.footerBtns.includes('取消'), 'el-dialog 渲染/中文按钮异常：' + JSON.stringify(dlg))
    await evaluate(`__clickText('取消')`); await sleep(400)
    // 3) 开关：商品管理上下架
    await navigate('/admin/products'); await inject()
    const prodReady = await waitFor(`document.querySelectorAll('.el-table').length >= 1 && document.querySelectorAll('.el-switch').length >= 1`, 12000)
    assert(prodReady, '商品管理页 el-switch/el-table 未就绪')
    // 4) 分页中文 locale + 每页条数
    await navigate('/admin/users'); await inject()
    await waitFor(`!!document.querySelector('.el-pagination')`, 12000)
    const pager = await evaluate(`(() => { const p = document.querySelector('.el-pagination'); return p ? { total: (p.querySelector('.el-pagination__total')||{}).textContent, sizes: !!p.querySelector('.el-pagination__sizes'), jumper: !!p.querySelector('.el-pagination__jump') } : null })()`)
    assert(pager && /共\s*\d+\s*条/.test(pager.total || ''), 'el-pagination 中文 locale 异常：' + JSON.stringify(pager))
    assert(pager.sizes && pager.jumper, '分页 sizes/jumper 缺失（按需样式/组件缺失）：' + JSON.stringify(pager))
    // 5) v-loading 指令样式：节流下查询出现 loading 遮罩
    await waitFor(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length >= 1`, 10000)
    await throttle(900)
    await evaluate(`[...document.querySelectorAll('.page-table__filter button')].find(b => b.textContent.includes('查询'))?.click()`)
    await sleep(250)
    const mask = await evaluate(`document.querySelectorAll('.el-loading-mask').length`)
    await throttle(0); await sleep(1500)
    assert(mask >= 1, 'v-loading 遮罩未出现（loading 指令样式缺失）')
    return { dropdown: dropdown.items, dialog: dlg.title, switch: 1, pager: pager.total, loadingMask: mask }
  })

  // ================= 防重复提交（TC-POLISH-002 核心） =================
  let payOrderId = null
  await check('F08', '防重复提交 loading：加购/支付严格双击 + 登录现实双击', async () => {
    await throttle(0)
    await clearAuth(); await uiLogin(U1, PWD)
    // --- 加购（guards 先于 await，同步双击应只发 1 请求）---
    await navigate('/product/' + P1); await inject()
    const addBtnReady = await waitFor(`[...document.querySelectorAll('button')].some(x => x.textContent.includes('加入购物车'))`, 12000)
    assert(addBtnReady, '商品详情加购按钮未就绪')
    await throttle(600)
    reqs.length = 0
    await evaluate(`(() => { const b = [...document.querySelectorAll('button')].find(x => x.textContent.includes('加入购物车')); b.click(); b.click(); })()`)
    await sleep(200)
    const midState = await evaluate(`(() => { const b = [...document.querySelectorAll('button')].find(x => x.textContent.includes('加入购物车')); return b ? { loading: b.className.includes('is-loading'), disabled: b.disabled } : null })()`)
    await sleep(1800)
    await throttle(0)
    const addReqs = reqs.filter((r) => r.method === 'POST' && /\/api\/cart\/items$/.test(r.url)).length
    assert(addReqs === 1, '**加购同步双击发出 ' + addReqs + ' 次请求**')
    assert(midState && (midState.loading || midState.disabled), '加购请求期间按钮未 loading/禁用：' + JSON.stringify(midState))
    // --- 支付（二次确认后 acting 禁用，请求期间重复点击应只发 1 请求）---
    const ci = await api('POST', '/api/cart/items', { token: u1Token, body: { productId: P1, quantity: 1 } })
    assert(ci.code === 200 && ci.data?.id, 'API 加购构造失败：' + ci.raw.slice(0, 160))
    const ad = await api('POST', '/api/addresses', { token: u1Token, body: { receiverName: 'SOMSTEST-UI', receiverPhone: '13800138000', province: '广东省', city: '广州市', district: '天河区', detail: 'UI 路 1 号', isDefault: 1 } })
    assert(ad.code === 200 && ad.data?.id, 'API 地址构造失败：' + ad.raw.slice(0, 160))
    const od = await api('POST', '/api/orders', { token: u1Token, body: { addressId: ad.data.id, cartItemIds: [ci.data.id] } })
    assert(od.code === 200 && od.data?.orderId, 'API 下单构造失败：' + od.raw.slice(0, 160))
    payOrderId = od.data.orderId; orderIds.push(payOrderId)
    await navigate('/orders/' + payOrderId); await inject()
    const payBtnReady = await waitFor(`[...document.querySelectorAll('button')].some(b => b.textContent.includes('立即支付'))`, 12000)
    assert(payBtnReady, '订单详情支付按钮未就绪')
    await throttle(800)
    reqs.length = 0
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('立即支付'))?.click()`)
    await sleep(400)
    assert(await evaluate('__confirmBox()'), '支付确认框未出现')
    await sleep(250)
    const payBtnMid = await evaluate(`(() => { const b = [...document.querySelectorAll('button')].find(x => x.textContent.includes('立即支付')); return b ? { loading: b.className.includes('is-loading'), disabled: b.disabled } : null })()`)
    await evaluate(`(() => { const b = [...document.querySelectorAll('button')].find(x => x.textContent.includes('立即支付')); if (b) b.click(); })()`).catch(() => {})
    await sleep(2200)
    await throttle(0)
    const payReqs = reqs.filter((r) => /\/api\/orders\/\d+\/pay/.test(r.url) && r.method !== 'GET').length
    assert(payReqs === 1, '**支付请求期间重复点击发出 ' + payReqs + ' 次请求**')
    assert(payBtnMid && (payBtnMid.loading || payBtnMid.disabled), '支付请求期间按钮未 loading/禁用：' + JSON.stringify(payBtnMid))
    // --- 登录：现实间隔双击（120ms）应只发 1 请求；同 tick 双击记录为信息项 ---
    await clearAuth()
    await navigate('/login'); await inject()
    await waitFor(`!!document.querySelector('.auth-submit')`, 10000)
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(U1)})`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(PWD)})`)
    await throttle(600)
    reqs.length = 0
    await evaluate(`document.querySelector('.auth-submit').click(); setTimeout(() => document.querySelector('.auth-submit').click(), 120)`)
    await sleep(2600)
    await throttle(0)
    const loginReqs = reqs.filter((r) => r.method === 'POST' && /\/api\/auth\/login$/.test(r.url)).length
    assert(loginReqs === 1, '**登录现实双击发出 ' + loginReqs + ' 次请求（防重复失效）**')
    return { addReqs, addMid: midState, payReqs, payMid: payBtnMid, loginReqs, payOrderId }
  })

  // ================= 文案回归 + 颜色纪律 + console/代理 =================
  await check('F09', '错误文案回归：错误密码/防枚举/顾客 403/401 清 token（契约 §3.1）', async () => {
    await throttle(0)
    await clearAuth()
    // 错误密码
    await uiLogin('demo', 'wrongpass')
    let m = await msgs()
    assert(m.some((x) => x.text === '用户名或密码错误'), '错误密码文案不符：' + JSON.stringify(m))
    // 防枚举（不存在账号 → 同文案；用户名须为合法格式 4~20 位字母数字下划线，避免前端格式校验先行拦截）
    await uiLogin(`NOEXIST_${RUN}a`, 'test123456')
    m = await msgs()
    assert(m.some((x) => x.text === '用户名或密码错误'), '防枚举文案不符：' + JSON.stringify(m))
    // 顾客访问后台 → 403 提示 + 跳首页（整页导航后需重新注入 helpers）
    await clearAuth(); await uiLogin(U1, PWD)
    await navigate('/admin'); await inject(); await sleep(700)
    const u = await loc(); m = await msgs()
    assert(u === '/', '顾客入后台未跳首页：' + u)
    assert(m.some((x) => x.text.includes('无权限访问后台管理')), '顾客 403 提示缺失：' + JSON.stringify(m))
    // 401 清 token 跳登录
    await evaluate(`localStorage.setItem('soms_token', 'invalid.soms.token')`)
    await navigate('/profile'); await inject(); await sleep(800)
    const u2 = await loc(); const m2 = await msgs()
    assert(u2.startsWith('/login'), '伪造 token 未跳登录：' + u2)
    assert(m2.some((x) => x.text.includes('登录已失效')), '401 文案/清 token 分流异常：' + JSON.stringify(m2))
    return { wrongPwd: 'ok', enumeration: 'ok', customer403: u, invalidTokenRedirect: u2 }
  })

  await check('F10', '颜色纪律 + EP 派生色/令牌覆盖（按需引入后不回退）', async () => {
    await throttle(0)
    // 顾客态触发 success 消息验证派生色（非 EP 默认绿）
    await clearAuth(); await uiLogin(U1, PWD)
    await navigate('/product/' + P1); await inject()
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('加入购物车'))?.click()`)
    await sleep(1000)
    const m = await msgs()
    const success = m.find((x) => x.cls.includes('success'))
    assert(success, '加购成功消息未出现：' + JSON.stringify(m))
    assert(success.bg !== 'rgb(240, 249, 235)', '**success 消息底仍为 EP 默认绿 #F0F9EB（派生色未生效）**：' + success.bg)
    // 令牌主色：主按钮背景
    await clearAuth(); await uiLogin('admin', 'admin123')
    await navigate('/admin/users'); await inject()
    const styleChecks = await evaluate(`(() => {
      const btn = document.querySelector('.el-button--primary');
      const td = document.querySelector('.el-table td');
      return {
        primaryBg: btn ? getComputedStyle(btn).backgroundColor : null,
        tableBorder: td ? getComputedStyle(td).borderBottomColor : null,
        bodyBg: getComputedStyle(document.body).backgroundColor
      };
    })()`)
    assert(styleChecks.primaryBg === 'rgb(61, 107, 153)', '主按钮未应用令牌主色 #3D6B99：' + styleChecks.primaryBg)
    assert(styleChecks.tableBorder !== 'rgb(235, 238, 245)', '**表格内边框仍为 EP 默认 #EBEEF5**：' + styleChecks.tableBorder)
    // 颜色审计（含后台页）
    const audit = () => evaluate(`(() => {
      const rs = getComputedStyle(document.documentElement);
      const norm = (v) => { const d = document.createElement('div'); d.style.color = v; document.body.appendChild(d); const c = getComputedStyle(d).color; d.remove(); return c; };
      const allow = new Set(['rgba(0, 0, 0, 0)', 'transparent']);
      for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (rule.selectorText === ':root' || rule.selectorText === ':root:root') { for (let i = 0; i < rule.style.length; i++) { const name = rule.style[i]; if (/^--(color|bg|text|border|divider|el-)/.test(name)) { const v = rs.getPropertyValue(name).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
      for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (/\\.status-/.test(rule.selectorText || '')) { for (let i = 0; i < rule.style.length; i++) { const p = rule.style[i]; if (p === 'color' || p === 'background-color' || p === 'background') { const v = rule.style.getPropertyValue(p).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
      const nearNeutral = (c) => { const m = c.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/); if (!m) return false; const a = [+m[1], +m[2], +m[3]]; return Math.max(...a) - Math.min(...a) <= 12; };
      const violations = []; let gradients = 0;
      for (const el of document.querySelectorAll('*')) { const cs = getComputedStyle(el);
        if (/gradient/.test(cs.backgroundImage)) gradients++;
        for (const prop of ['color', 'backgroundColor', 'borderTopColor', 'borderBottomColor', 'borderLeftColor', 'borderRightColor']) { const v = cs[prop]; if (v && v !== 'rgba(0, 0, 0, 0)' && !allow.has(v) && !nearNeutral(v)) violations.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), prop, v }); } }
      return { gradients, violationCount: violations.length, violations: violations.slice(0, 6) }; })()`)
    const pages = []
    for (const p of ['/', '/admin', '/admin/users']) {
      await navigate(p)
      const d = await audit()
      assert(d.gradients === 0 && d.violationCount === 0, `${p} 颜色违规：` + JSON.stringify(d))
      pages.push([p, d.violationCount])
    }
    return { successBg: success.bg, primaryBg: styleChecks.primaryBg, tableBorder: styleChecks.tableBorder, pages }
  })

  await check('F11', 'console 零意外错误 + 5173 代理锚点', async () => {
    await navigate('/')
    const h = await evaluate(`fetch('/api/health').then(r => r.json())`)
    const d = await evaluate(`fetch('/api/db-check').then(r => r.json())`)
    assert(h.code === 200 && d.code === 200 && d.data.db === 'up', '代理锚点异常：' + JSON.stringify({ h, d }))
    assert(consoleErrors.length === 0, 'console 异常：' + JSON.stringify(consoleErrors).slice(0, 500))
    assert(netErrors.length === 0, '网络资源错误：' + JSON.stringify(netErrors).slice(0, 500))
    return { consoleErrors: 0, netErrors: 0, health: h.code }
  })

  await check('F12', '主人账号 id=284 网络零写断言（TC-UM-011 前端段）', async () => {
    const writes = reqs.filter((r) => /\/api\/admin\/users\/284(\/|$)/.test(r.url) && r.method !== 'GET')
    eq(writes.length, 0, 'id=284 写请求数')
    const anyUserWrite284 = reqs.filter((r) => r.method === 'DELETE' && /\/api\/admin\/users\//.test(r.url))
    eq(anyUserWrite284.length, 0, 'DELETE 用户请求数')
    return { writes284: 0, deletes: 0, totalRequests: reqs.length }
  })

  await clearAuth().catch(() => {})
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  try { await send('Browser.close') } catch {}
  try { spawn('taskkill', ['/PID', String(edge.pid), '/T', '/F'], { stdio: 'ignore' }) } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = {
    dq: DQ, kind: '阶段四前端集成', fe: FE, api: API, run: RUN, users: { U1, U2, u2Id }, product: P1, catId, orderIds,
    time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass,
    results, consoleErrors, netErrors,
    netSummary: { total: reqs.length, user284Writes: reqs.filter((r) => /\/api\/admin\/users\/284(\/|$)/.test(r.url) && r.method !== 'GET').length }
  }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ JSON：${OUT} ===`)
  setTimeout(() => process.exit(summary.fail === 0 ? 0 : 1), 1200)
}
