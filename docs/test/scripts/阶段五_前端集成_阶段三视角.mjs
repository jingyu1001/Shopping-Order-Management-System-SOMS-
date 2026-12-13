// ============================================================
// SOMS 阶段三 · 前端集成测试（tester）— Edge headless + CDP，零新依赖
// 依据：阶段三测试计划 v0.7（含补记2）、契约 v1.0/v1.1、布局 P05~P09/P13
// 铁律：仅在批准 DQ 窗口内执行；前置：5173 + 8080（dev-1 jar 14:04:31 版）已启动。
// 用法：node 阶段三_前端集成测试.mjs --dq DQ-xxxxxxxx-xxxx [--out 结果.json]
// 数据纪律：SOMSTEST_ 用户/SOMSTEST- 商品（API 构造）；订单按用户归属由编排脚本级联清理。
// 重点：购物闭环 UI/已支付隐藏取消（硬验收点）/失效三口径/徽标/抽屉480/发货UI/409刷新/
//       EP 派生色复核（dev-3 DQ 后修复项）/守卫/console/代理。
// ============================================================
import { spawn } from 'node:child_process'
import { writeFileSync, mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { randomBytes } from 'node:crypto'

const argv = process.argv.slice(2)
const arg = (k, d) => { const i = argv.indexOf(k); return i >= 0 ? argv[i + 1] : d }
const DQ = arg('--dq', '')
if (!/^DQ-\d{8}-\d{4}$/.test(DQ)) { console.error('缺少合法 --dq 批准编号，未获批准不得执行！'); process.exit(2) }
const FE = arg('--base', 'http://127.0.0.1:5173')
const API = arg('--api', 'http://127.0.0.1:8080')
const OUT = arg('--out', join(tmpdir(), `soms-s3-fe-${DQ}.json`))
const EDGE = arg('--edge', 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe')
const CDP_PORT = Number(arg('--cdp-port', '9222'))
const RUN = randomBytes(2).toString('hex')
const USER = `SOMSTEST_cdp${RUN}`
const PWD = 'test123456'

const results = []
const consoleErrors = []
const netErrors = []
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail).slice(0, 400)}`)
}
async function check(id, name, fn) {
  try { const d = await fn(); record(id, name, true, d) } catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(c, msg) { if (!c) throw new Error(msg) }

// ---------- node 侧 API 构造 ----------
async function api(method, path, { body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const r = await fetch(API + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const j = await r.json().catch(() => null)
  return { code: j?.code, msg: j?.msg, data: j?.data }
}
let adminToken = '', userToken = '', userId = null, catId = null
let PA = null, PB = null, PC = null, PD = null, PE = null, addrId = null
const orderIds = []

// ---------- CDP ----------
let ws, msgId = 0
const pending = new Map()
const eventHandlers = []
function send(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++msgId
    pending.set(id, { resolve, reject })
    ws.send(JSON.stringify({ id, method, params }))
    setTimeout(() => { if (pending.has(id)) { pending.delete(id); reject(new Error(`CDP 超时：${method}`)) } }, 20000)
  })
}
async function evaluate(expression) {
  const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  if (r.exceptionDetails) throw new Error('页内求值异常：' + JSON.stringify(r.exceptionDetails.exception?.description || r.exceptionDetails.text))
  return r.result.value
}
// 阶段五集成适配：页面内容就绪轮询（Vite dev 冷启动首访 chunk 编译可能 >1.2s，避免误判空白页）
async function waitFor(expr, ms = 10000) {
  const deadline = Date.now() + ms
  while (Date.now() < deadline) {
    try { const v = await evaluate(expr); if (v) return v } catch {}
    await sleep(250)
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
  await waitFor(`(() => { const a = document.querySelector('#app'); return !!(a && a.textContent.trim().length > 30) })()`, 12000)
  await sleep(400)
}
const HELPERS = `
window.__setVal = (sel, v) => { const el = document.querySelector(sel); const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, v); el.dispatchEvent(new Event('input', { bubbles: true })); };
window.__msg = () => [...document.querySelectorAll('.el-message')].map(e => ({ text: e.textContent.trim(), bg: getComputedStyle(e).backgroundColor, cls: e.className }));
window.__confirmBox = () => { const b = document.querySelector('.el-message-box__btns .el-button--primary'); if (b) { b.click(); return true } return false };
`
const inject = () => evaluate(HELPERS)
const msgs = () => evaluate('__msg()')
const loc = () => evaluate('location.pathname + location.search')
async function uiLogin(username, password) {
  await navigate('/login'); await inject()
  await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(username)})`)
  await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(password)})`)
  await evaluate(`document.querySelector('.auth-submit').click()`)
  await sleep(2000)
}

const profile = mkdtempSync(join(tmpdir(), 'soms-s3-tester-edge-'))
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
  // ---- API 构造态 ----
  adminToken = (await api('POST', '/api/auth/login', { body: { username: 'admin', password: 'admin123' } })).data.token
  assert(adminToken, 'admin 登录失败')
  assert((await api('POST', '/api/auth/register', { body: { username: USER, password: PWD, confirmPassword: PWD } })).code === 200, '注册失败')
  const ul = await api('POST', '/api/auth/login', { body: { username: USER, password: PWD } })
  userToken = ul.data.token; userId = ul.data.user.userId
  catId = (await api('POST', '/api/admin/categories', { token: adminToken, body: { name: `SOMSTEST-闭环${RUN}`, sortOrder: 95 } })).data.id
  const mkP = async (suffix, price, stock) => (await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: catId, name: `SOMSTEST-${suffix}${RUN}`, price, stock } })).data.id
  PA = await mkP('主商品', 100.00, 50); PB = await mkP('删除演示', 20.00, 5)
  PC = await mkP('下架样本', 30.00, 5); PD = await mkP('缺货样本', 30.00, 3); PE = await mkP('紧张样本', 30.00, 3)
  addrId = (await api('POST', '/api/addresses', { token: userToken, body: { receiverName: 'SOMSTEST-收货', receiverPhone: '13800138000', province: '广东省', city: '广州市', district: '天河区', detail: '闭环路 1 号', isDefault: 1 } })).data.id
  await api('POST', '/api/cart/items', { token: userToken, body: { productId: PA, quantity: 2 } })
  record('SETUP', 'API 构造态就绪', true, { USER, PA, PB, PC, PD, PE, catId, addrId })

  const wsUrl = await waitCdp()
  ws = new WebSocket(wsUrl)
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j })
  ws.onmessage = (ev) => {
    const m = JSON.parse(ev.data)
    if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.reject(new Error(m.error.message)) : p.resolve(m.result) }
    else if (m.method) {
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
  console.log(`=== SOMS 阶段三前端集成测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // H1 登录+徽标（fetchCart 调用点）
  await check('H1', 'UI 登录+徽标 Σquantity', async () => {
    await uiLogin(USER, PWD)
    const u = await loc()
    const badge = await evaluate(`(() => { const b = document.querySelector('.front-cart .badge'); return b ? b.textContent.trim() : null })()`)
    assert(u === '/' || u.startsWith('/?'), '登录未跳首页：' + u)
    assert(badge === '2', '徽标应 2（PA×2）：' + badge)
    return { url: u, badge }
  })
  // H2 购物车页：行/改数量/删除
  await check('H2', '购物车改数量/删除/合计', async () => {
    await navigate('/cart'); await inject()
    const rows0 = await evaluate(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length`)
    assert(rows0 === 1, '购物车行数不符：' + rows0)
    // 改数量 2→3（el-input-number：设值+change）
    await evaluate(`(() => { const inp = document.querySelector('.el-input-number input'); const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(inp), 'value'); d.set.call(inp, '3'); inp.dispatchEvent(new Event('input', { bubbles: true })); inp.dispatchEvent(new Event('change', { bubbles: true })); })()`)
    await sleep(1500)
    const badge3 = await evaluate(`(() => { const b = document.querySelector('.front-cart .badge'); return b ? b.textContent.trim() : null })()`)
    assert(badge3 === '3', '改数量后徽标应 3：' + badge3)
    // 删除（二次确认）
    await evaluate(`[...document.querySelectorAll('.el-table__body-wrapper tbody tr button')].find(b => b.textContent.includes('删除'))?.click()`)
    await sleep(500)
    assert(await evaluate('__confirmBox()'), '删除确认框未出现')
    await sleep(1500)
    const rows1 = await evaluate(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length`)
    const badge0 = await evaluate(`(() => { const b = document.querySelector('.front-cart .badge'); return b ? b.textContent.trim() : null })()`)
    assert(rows1 === 0 && badge0 === null, '删除后应空态+徽标 0 不显示：' + rows1 + '/' + badge0)
    return { rows0, badge3, rows1, badge0 }
  })
  // H3 失效三口径（先加购后构造失效；PA 重新加购供 H4 结算）
  await check('H3', '失效三口径标灰/勾选禁用', async () => {
    await api('POST', '/api/cart/items', { token: userToken, body: { productId: PA, quantity: 2 } })
    // PC：上架加购→下架（valid=false 已下架）
    await api('POST', '/api/cart/items', { token: userToken, body: { productId: PC, quantity: 1 } })
    await api('PUT', `/api/admin/products/${PC}/status`, { token: adminToken, body: { status: 0 } })
    // PE：库存3 加购2→降库存1（stock<qty，valid 仍 true 红字不置灰）
    await api('POST', '/api/cart/items', { token: userToken, body: { productId: PE, quantity: 2 } })
    await api('PUT', `/api/admin/products/${PE}`, { token: adminToken, body: { categoryId: catId, name: `SOMSTEST-紧张样本${RUN}`, price: 30.00, stock: 1 } })
    // PD：库存3 加购1→置0（valid=false 缺货）
    await api('POST', '/api/cart/items', { token: userToken, body: { productId: PD, quantity: 1 } })
    await api('PUT', `/api/admin/products/${PD}`, { token: adminToken, body: { categoryId: catId, name: `SOMSTEST-缺货样本${RUN}`, price: 30.00, stock: 0 } })
    await navigate('/cart'); await inject()
    const d = await evaluate(`(() => {
      const rows = [...document.querySelectorAll('.el-table__body-wrapper tbody tr')];
      return rows.map(r => ({ text: r.textContent, gray: r.className.includes('row-invalid'), disabled: !!r.querySelector('.el-checkbox.is-disabled') }));
    })()`)
    const pc = d.find((r) => r.text.includes('下架样本')), pd = d.find((r) => r.text.includes('缺货样本')), pe = d.find((r) => r.text.includes('紧张样本')), pa = d.find((r) => r.text.includes('主商品'))
    assert(pc && pc.text.includes('已下架') && pc.gray && pc.disabled, '下架行口径不符：' + JSON.stringify(pc))
    assert(pd && pd.text.includes('缺货') && pd.gray && pd.disabled, '缺货行口径不符：' + JSON.stringify(pd))
    assert(pe && pe.text.includes('库存不足，请调整数量') && !pe.gray && pe.disabled, '紧张行应红字不置灰+禁用：' + JSON.stringify(pe))
    assert(pa && !pa.gray && !pa.disabled, '正常行应可勾选')
    return { rows: d.length, pc: pc.gray, pd: pd.gray, peGray: pe.gray }
  })
  // H4 结算→下单（勾选正常行）
  let order1 = null
  await check('H4', '结算页下单闭环', async () => {
    // 购物车首载自动全选可结算行——仅在未选中时点击，避免反选
    await evaluate(`(() => { const rows = [...document.querySelectorAll('.el-table__body-wrapper tbody tr')]; const pa = rows.find(r => r.textContent.includes('主商品')); const cb = pa.querySelector('.el-checkbox'); if (!cb.className.includes('is-checked')) cb.click(); })()`)
    await sleep(400)
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('去结算'))?.click()`)
    await sleep(1500)
    const u = await loc()
    assert(u.startsWith('/checkout'), '未跳结算页：' + u)
    const addr = await evaluate(`document.body.textContent.includes('SOMSTEST-收货')`)
    assert(addr, '地址卡片未显示')
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('提交订单'))?.click()`)
    await sleep(2500)
    const u2 = await loc()
    assert(/^\/orders\/\d+/.test(u2), '下单未跳订单详情：' + u2)
    order1 = Number(u2.split('/')[2])
    orderIds.push(order1)
    const badge = await evaluate(`(() => { const b = document.querySelector('.front-cart .badge'); return b ? b.textContent.trim() : null })()`)
    const body = await evaluate(`document.body.textContent`)
    assert(body.includes('待支付') && body.includes('SOMSTEST-收货'), '订单详情快照/状态不符')
    return { url: u2, order1, badgeAfter: badge }
  })
  // H5 支付+已支付隐藏取消（硬验收点）
  await check('H5', 'UI 支付+已支付隐藏取消（硬验收点）', async () => {
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('立即支付'))?.click()`)
    await sleep(600)
    assert(await evaluate('__confirmBox()'), '支付确认框未出现')
    await sleep(2000)
    const body = await evaluate(`document.body.textContent`)
    assert(body.includes('已支付'), '支付后状态不符')
    const hasCancel = await evaluate(`[...document.querySelectorAll('button')].some(b => b.textContent.includes('取消订单'))`)
    assert(!hasCancel, '**已支付仍显示取消按钮（硬验收点失败）**')
    const ops = await evaluate(`[...document.querySelectorAll('.ops button, .status-card button')].map(b => b.textContent.trim())`)
    return { paid: true, cancelHidden: !hasCancel, ops }
  })
  // H6 订单列表按钮映射+取消回补（第二单）
  await check('H6', '列表按钮映射+UI 取消', async () => {
    const c = await api('POST', '/api/cart/items', { token: userToken, body: { productId: PA, quantity: 1 } })
    const r = await api('POST', '/api/orders', { token: userToken, body: { addressId: addrId, cartItemIds: [c.data.id] } })
    assert(r.code === 200); orderIds.push(r.data.orderId)
    await navigate('/orders'); await inject()
    const map = await evaluate(`(() => {
      const cards = [...document.querySelectorAll('.order-card, .content-card')];
      return cards.map(c => ({ text: c.textContent.slice(0, 200), btns: [...c.querySelectorAll('button')].map(b => b.textContent.trim()) }));
    })()`)
    const paid = map.find((c) => c.text.includes('已支付')), pending = map.find((c) => c.text.includes('待支付'))
    assert(paid && !paid.btns.some((b) => b.includes('取消')), '已支付列表卡仍有取消')
    assert(paid && paid.text.includes('等待发货'), '已支付应等待发货灰字')
    assert(pending && pending.btns.some((b) => b.includes('立即支付')) && pending.btns.some((b) => b.includes('取消订单')), '待支付按钮映射不符')
    // UI 取消待支付单
    await evaluate(`(() => { const cards = [...document.querySelectorAll('.order-card, .content-card')]; const p = cards.find(c => c.textContent.includes('待支付')); [...p.querySelectorAll('button')].find(b => b.textContent.includes('取消订单')).click(); })()`)
    await sleep(600)
    assert(await evaluate('__confirmBox()'), '取消确认框未出现')
    await sleep(2000)
    const st = await api('GET', `/api/orders/${r.data.orderId}`, { token: userToken })
    assert(st.data.status === 40, 'UI 取消后状态应 40：' + st.data.status)
    return { paidBtns: paid.btns, pendingBtns: pending.btns, cancelled: st.data.status }
  })
  // H7 后台 OrderManage：列表/筛选/抽屉480/UI 发货
  await check('H7', 'OrderManage 列表/抽屉480/UI 发货', async () => {
    await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`)
    await uiLogin('admin', 'admin123')
    await navigate('/admin/orders'); await inject()
    const rowsReady = await waitFor(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length >= 2`, 12000)
    assert(rowsReady, '后台订单列表数据未就绪（12s 内无 ≥2 行）')
    const rows = await evaluate(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length`)
    assert(rows >= 2, '后台订单列表行数不符：' + rows)
    // 用户名模糊筛选
    await evaluate(`(() => { const inputs = [...document.querySelectorAll('.page-table__filter input')]; const u = inputs.find(i => (i.placeholder||'').includes('用户名')); if (u) { const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(u), 'value'); d.set.call(u, ${JSON.stringify(USER)}); u.dispatchEvent(new Event('input', { bubbles: true })); } })()`)
    await evaluate(`[...document.querySelectorAll('.page-table__filter button')].find(b => b.textContent.includes('查询'))?.click()`)
    await sleep(1500)
    const filtered = await evaluate(`document.querySelectorAll('.el-table__body-wrapper tbody tr').length`)
    assert(filtered >= 2, '筛选后行数不符：' + filtered)
    // 抽屉定位已支付行（order1；列表 createdAt 降序首行可能是已取消单）
    await evaluate(`(() => { const rows=[...document.querySelectorAll('.el-table__body-wrapper tbody tr')]; const r=rows.find(x=>x.textContent.includes('已支付')); [...r.querySelectorAll('button')].find(b=>b.textContent.includes('详情')).click(); })()`)
    await sleep(1500)
    const drawer = await evaluate(`(() => { const d = document.querySelector('.el-drawer'); return d ? { w: d.offsetWidth, text: d.textContent.slice(0, 300) } : null })()`)
    assert(drawer && drawer.w === 480, '抽屉宽度非 480：' + JSON.stringify(drawer))
    assert(drawer.text.includes('SOMSTEST-收货'), '抽屉地址快照不符')
    // UI 发货（已支付单 order1）
    const shipBtn = await evaluate(`(() => { const d = document.querySelector('.el-drawer'); const b = [...d.querySelectorAll('button')].find(b => b.textContent.includes('发货')); if (b) { b.click(); return true } return false })()`)
    assert(shipBtn, '抽屉底部无发货按钮（order1 已支付应有）')
    await sleep(600)
    assert(await evaluate('__confirmBox()'), '发货确认框未出现')
    await sleep(2000)
    const st = await api('GET', `/api/admin/orders/${order1}`, { token: adminToken })
    assert(st.data.status === 20 && st.data.timeline.shipTime, 'UI 发货后应 20+shipTime：' + JSON.stringify(st.data))
    return { rows, filtered, drawerW: drawer.w, shipped: st.data.status }
  })
  // H8 顾客 403 + 守卫回归
  await check('H8', '顾客 403/守卫回归', async () => {
    await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`)
    await navigate('/cart')
    const u0 = await loc()
    assert(u0.startsWith('/login') && u0.includes('redirect'), '未登录购物车未拦截：' + u0)
    await uiLogin(USER, PWD)
    await navigate('/admin'); await inject(); await sleep(800)
    const u = await loc(); const m = await msgs()
    assert(u === '/' && m.some((x) => x.text.includes('403')), '顾客入后台未 403 跳首页：' + u)
    return { guest: u0, customer403: u }
  })
  // H9 颜色纪律+EP 派生色复核（dev-3 修复项）
  await check('H9', '颜色纪律+EP 派生色复核', async () => {
    const audit = async () => evaluate(`(() => {
      const rs = getComputedStyle(document.documentElement);
      const norm = (v) => { const d = document.createElement('div'); d.style.color = v; document.body.appendChild(d); const c = getComputedStyle(d).color; d.remove(); return c; };
      const allow = new Set(['rgba(0, 0, 0, 0)', 'transparent']);
      for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (rule.selectorText === ':root' || rule.selectorText === ':root:root') { for (let i = 0; i < rule.style.length; i++) { const name = rule.style[i]; if (/^--(color|bg|text|border|divider|el-)/.test(name)) { const v = rs.getPropertyValue(name).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
      // 设计师五色状态类（tokens.css .status-*，布局 §2.2）纳入 allowlist
      for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (/\\.status-/.test(rule.selectorText || '')) { for (let i = 0; i < rule.style.length; i++) { const p = rule.style[i]; if (p === 'color' || p === 'background-color' || p === 'background') { const v = rule.style.getPropertyValue(p).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
      const nearNeutral = (c) => { const m = c.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/); if (!m) return false; const a = [+m[1], +m[2], +m[3]]; return Math.max(...a) - Math.min(...a) <= 12; };
      const violations = []; let gradients = 0;
      for (const el of document.querySelectorAll('*')) { const cs = getComputedStyle(el);
        if (/gradient/.test(cs.backgroundImage)) gradients++;
        for (const prop of ['color', 'backgroundColor', 'borderTopColor', 'borderBottomColor', 'borderLeftColor', 'borderRightColor']) { const v = cs[prop]; if (v && v !== 'rgba(0, 0, 0, 0)' && !allow.has(v) && !nearNeutral(v)) violations.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), prop, v }); } }
      return { gradients, violationCount: violations.length, violations: violations.slice(0, 8) }; })()`)
    const out = []
    for (const p of ['/', '/login', '/cart', '/orders']) {
      await navigate(p)
      const d = await audit()
      assert(d.gradients === 0 && d.violationCount === 0, `${p} 颜色违规：` + JSON.stringify(d))
      out.push([p, d.violationCount])
    }
    // EP 派生色专项：触发 success 消息（加购）验证底色非默认绿
    await navigate('/product/' + PA); await inject()
    await evaluate(`[...document.querySelectorAll('button')].find(b => b.textContent.includes('加入购物车'))?.click()`)
    await sleep(1200)
    const m = await msgs()
    const success = m.find((x) => x.cls.includes('success'))
    assert(success, '加购成功消息未出现：' + JSON.stringify(m))
    assert(success.bg !== 'rgb(240, 249, 235)', '**success 消息底仍为 EP 默认绿 #F0F9EB（派生色修复未生效）**：' + success.bg)
    // 表格内边框（后台列表）
    await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`)
    await uiLogin('admin', 'admin123')
    await navigate('/admin/orders')
    const border = await evaluate(`(() => { const td = document.querySelector('.el-table td'); return td ? getComputedStyle(td).borderBottomColor : null })()`)
    assert(border !== 'rgb(235, 238, 245)', '**表格内边框仍为 EP 默认 #EBEEF5**：' + border)
    const d2 = await audit()
    assert(d2.gradients === 0 && d2.violationCount === 0, '后台页颜色违规：' + JSON.stringify(d2))
    return { pages: out, successBg: success.bg, tableBorder: border }
  })
  // H10 console + H11 代理
  await check('H10', 'console 无意外错误', async () => {
    assert(consoleErrors.length === 0 && netErrors.length === 0, JSON.stringify({ consoleErrors, netErrors }).slice(0, 500))
    return { consoleErrors: consoleErrors.length, netErrors: netErrors.length }
  })
  await check('H11', '5173 代理→8080 锚点', async () => {
    await navigate('/')
    const h = await evaluate(`fetch('/api/health').then(r => r.json())`)
    const d = await evaluate(`fetch('/api/db-check').then(r => r.json())`)
    assert(h.code === 200 && d.code === 200 && d.data.db === 'up', '代理不符')
    return { health: h.code, db: d.code }
  })
  await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`).catch(() => {})
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  try { await send('Browser.close') } catch {}
  try { spawn('taskkill', ['/PID', String(edge.pid), '/T', '/F'], { stdio: 'ignore' }) } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = { dq: DQ, fe: FE, user: USER, orderIds, products: { PA, PB, PC, PD, PE }, catId, time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass, results, consoleErrors, netErrors }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ 用户：${USER} ｜ JSON：${OUT} ===`)
  setTimeout(() => process.exit(summary.fail === 0 ? 0 : 1), 1500)
}
