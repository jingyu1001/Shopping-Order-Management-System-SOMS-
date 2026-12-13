// ============================================================
// SOMS 阶段二 · 前端集成测试（tester）— Edge headless + CDP，零新依赖
// 依据：阶段二测试计划 v0.5（含补记2）、契约 v1.0（CR-07/O-03）、布局 v1.0
// 铁律：仅在批准 DQ 窗口内执行；前置：5173 dev server + 8080 后端（新 jar）已启动。
// 用法：node 阶段二_前端集成测试.mjs --dq DQ-xxxxxxxx-xxxx [--base http://127.0.0.1:5173] [--out 结果.json]
// 数据纪律：UI 注册 SOMSTEST_ 用户（测后由编排脚本 SQL 清理）；临时 token 仅 localStorage。
// 素材口径：仅 cup.jpg 入位（lead 分层裁定），其余商品图 404→灰占位属预期，console 网络错误按此排除。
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
const BASE = arg('--base', 'http://127.0.0.1:5173')
const OUT = arg('--out', join(tmpdir(), `soms-s2-fe-${DQ}.json`))
const EDGE = arg('--edge', 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe')
const CDP_PORT = Number(arg('--cdp-port', '9222'))
const RUN = randomBytes(2).toString('hex')
const TEST_USER = `SOMSTEST_cdp${RUN}`   // 16 字符 ≤20 ✓
const TEST_PWD = 'test123456'

const results = []
const consoleErrors = []
const netErrors = []
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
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
function onEvent(fn) { eventHandlers.push(fn) }
async function evaluate(expression) {
  const r = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  if (r.exceptionDetails) throw new Error('页内求值异常：' + JSON.stringify(r.exceptionDetails.exception?.description || r.exceptionDetails.text))
  return r.result.value
}
async function navigate(path) {
  const loaded = new Promise((resolve) => {
    const h = (m) => { if (m.method === 'Page.loadEventFired') { resolve(); const i = eventHandlers.indexOf(h); if (i >= 0) eventHandlers.splice(i, 1) } }
    onEvent(h)
    setTimeout(resolve, 15000)
  })
  await send('Page.navigate', { url: BASE + path })
  await loaded
  await sleep(1000)  // SPA 挂载 + API 请求 + /me 恢复 settles
}
function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail).slice(0, 400)}`)
}
async function check(id, name, fn) {
  try { const d = await fn(); record(id, name, true, d) } catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(c, msg) { if (!c) throw new Error(msg) }
const HELPERS = `
window.__setVal = (sel, v) => { const el = document.querySelector(sel); const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, v); el.dispatchEvent(new Event('input', { bubbles: true })); };
window.__setNth = (i, v) => { const el = document.querySelectorAll('.auth-card input')[i]; const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, v); el.dispatchEvent(new Event('input', { bubbles: true })); el.dispatchEvent(new FocusEvent('blur')); };
window.__errs = () => [...document.querySelectorAll('.el-form-item__error')].map(e => e.textContent.trim());
window.__msg = () => [...document.querySelectorAll('.el-message')].map(e => e.textContent.trim());
window.__cards = () => [...document.querySelectorAll('.product-card')];
window.__clearAuth = () => { localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user'); };
`
const inject = () => evaluate(HELPERS)
const errs = () => evaluate('__errs()')
const msgs = () => evaluate('__msg()')
const loc = () => evaluate('location.pathname + location.search')

const profile = mkdtempSync(join(tmpdir(), 'soms-s2-tester-edge-'))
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
  const wsUrl = await waitCdp()
  ws = new WebSocket(wsUrl)
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j })
  ws.onmessage = (ev) => {
    const m = JSON.parse(ev.data)
    if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.reject(new Error(m.error.message)) : p.resolve(m.result) }
    else if (m.method) {
      if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') {
        const u = m.params.entry.url || ''
        // 素材分层口径：未入位商品图 404 属预期（lead 裁定），排除
        if (!u.includes('/assets/products/')) netErrors.push({ text: m.params.entry.text, url: u })
      }
      if (m.method === 'Runtime.exceptionThrown') consoleErrors.push(JSON.stringify(m.params.exceptionDetails).slice(0, 300))
      if (m.method === 'Runtime.consoleAPICalled' && m.params.type === 'error') consoleErrors.push((m.params.args || []).map((a) => a.value || a.description || '').join(' ').slice(0, 300))
      for (const h of [...eventHandlers]) h(m)
    }
  }
  await send('Page.enable'); await send('Runtime.enable'); await send('Log.enable'); await send('Network.enable')
  console.log(`=== SOMS 阶段二前端集成测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // G1 登录页渲染（阶段一回归）
  await check('G1', '/login 渲染与令牌', async () => {
    await navigate('/login'); await inject()
    const d = await evaluate(`(() => { const c = document.querySelector('.auth-card'); const cs = getComputedStyle(c); const b = document.querySelector('.auth-submit'); return { w: c.getBoundingClientRect().width, radius: cs.borderRadius, btnBg: getComputedStyle(b).backgroundColor, title: document.querySelector('.auth-title').textContent.trim(), pageBg: getComputedStyle(document.body).backgroundColor }; })()`)
    assert(Math.abs(d.w - 400) < 1 && d.radius === '8px' && d.btnBg === 'rgb(61, 107, 153)' && d.title === '登录 SOMS' && d.pageBg === 'rgb(245, 246, 248)', '渲染不符：' + JSON.stringify(d))
    return d
  })
  // G2 空提交校验
  await check('G2', '/login 空提交内联校验', async () => {
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(400)
    const e = await errs()
    assert(e.includes('请输入用户名') && e.includes('请输入密码'), '校验文案不符：' + JSON.stringify(e))
    return e
  })
  // G4 注册真实流程（先注册供 G3/G5 使用）
  await check('G4', '/register 真实注册闭环（不发 token）', async () => {
    await navigate('/register'); await inject()
    await evaluate(`__setNth(0, ${JSON.stringify(TEST_USER)})`); await sleep(200)
    await evaluate(`__setNth(1, ${JSON.stringify(TEST_PWD)})`); await sleep(200)
    await evaluate(`__setNth(2, ${JSON.stringify(TEST_PWD)})`); await sleep(200)
    await evaluate(`__setNth(3, 'CDP测试同学')`); await sleep(300)
    const e0 = await errs(); assert(e0.length === 0, '注册前置校验有错：' + JSON.stringify(e0))
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(1800)
    const u = await loc(); const m = await msgs()
    const token = await evaluate(`localStorage.getItem('soms_token') || ''`)
    assert(u.startsWith('/login'), '注册成功未跳登录：' + u)
    assert(token === '', '注册发了 token')
    assert(m.some((t) => t.includes('注册成功')), '无成功提示：' + JSON.stringify(m))
    return { user: TEST_USER, url: u, tokenEmpty: true }
  })
  // G3 登录失败防枚举文案（真实后端）
  await check('G3', '/login 错密码防枚举文案', async () => {
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(TEST_USER)})`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', 'wrongpass1')`)
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(1500)
    const m = await msgs(); const u = await loc()
    const token = await evaluate(`localStorage.getItem('soms_token') || ''`)
    assert(m.some((t) => t.includes('用户名或密码错误')), '防枚举文案未展示：' + JSON.stringify(m))
    assert(u.startsWith('/login') && token === '', '失败后状态异常')
    return { msgs: m }
  })
  // G5 登录成功真实闭环
  await check('G5', '/login 成功闭环（token/昵称/跳转）', async () => {
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(TEST_PWD)})`)
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(1800)
    const u = await loc()
    const st = await evaluate(`(() => ({ token: !!localStorage.getItem('soms_token'), user: JSON.parse(localStorage.getItem('soms_user') || 'null'), nick: document.querySelector('.front-user .nav-drop')?.textContent?.trim() || '' }))()`)
    assert(u === '/' || u.startsWith('/?'), 'CUSTOMER 未跳首页：' + u)
    assert(st.token && st.user?.role === 'CUSTOMER', 'token/role 字符串不符：' + JSON.stringify(st))
    assert(st.nick.includes('CDP测试同学'), '顶栏昵称未显示：' + st.nick)
    return { url: u, role: st.user.role, nick: st.nick }
  })
  // G6 首页真实数据（CR-04 + 素材分层）
  await check('G6', '/ 首页真实 API 数据', async () => {
    await navigate('/'); await inject()
    const d = await evaluate(`(() => { const cards = __cards(); const names = cards.map(x => x.querySelector('.name').textContent.trim()); const imgs = cards.filter(x => x.querySelector('img.card-img')).length; const ph = cards.filter(x => x.querySelector('.img-placeholder')).length; return { count: cards.length, names, tags: [...document.querySelectorAll('.cat-tag')].map(x => x.textContent.trim()), pager: !!document.querySelector('.pager .el-pagination'), imgs, ph, hint: document.querySelector('.result-hint')?.textContent || '' }; })()`)
    assert(d.count === 8 && d.tags.length === 5, '真实数据不符：' + JSON.stringify(d))
    assert(d.names.includes('简约运动水壶 750ml'), 'CR-04 文案缺失')
    assert(d.pager, '分页器缺失')
    assert(d.imgs >= 1 && d.ph === 8 - d.imgs, '素材分层渲染不符（cup 应显示，其余灰占位）：' + JSON.stringify(d))
    return d
  })
  // G7 过滤/搜索/空态（真实 API）
  await check('G7', '分类过滤/搜索/空态', async () => {
    await evaluate(`[...document.querySelectorAll('.cat-tag')].find(x => x.textContent.trim() === '数码电子').click()`); await sleep(1200)
    const u1 = await loc(); const n1 = await evaluate('__cards().length')
    assert(u1.includes('categoryId=1') && n1 === 3, '分类过滤不符：' + u1 + '/' + n1)
    await navigate('/?keyword=' + encodeURIComponent('耳机')); await inject()
    const n2 = await evaluate('__cards().length'); const hint = await evaluate(`document.querySelector('.result-hint')?.textContent || ''`)
    assert(n2 === 1 && hint.includes('共 1 件'), '搜索不符：' + n2 + '/' + hint)
    await navigate('/?categoryId=2&keyword=' + encodeURIComponent('耳机')); await inject()
    const n3 = await evaluate('__cards().length'); const empty = await evaluate(`document.querySelector('.empty-state__desc')?.textContent || ''`)
    assert(n3 === 0 && empty.includes('换个关键词试试'), '叠加空态不符')
    return { cat: [u1, n1], kw: [n2, hint], empty: [n3, empty] }
  })
  // G8 守卫 + 顾客 403 + admin 真实登录
  await check('G8', '守卫/顾客 403/ADMIN 登录', async () => {
    await evaluate(`__clearAuth()`)
    const out = []
    for (const p of ['/cart', '/checkout', '/orders', '/orders/1', '/profile', '/admin']) {
      await navigate(p)
      const u = await loc()
      assert(u.startsWith('/login') && decodeURIComponent(u).includes('redirect=' + p), `守卫未拦截 ${p}：${u}`)
      out.push(p)
    }
    // 顾客登录 → /admin 403 跳 /
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(TEST_USER)})`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(TEST_PWD)})`)
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(1800)
    await navigate('/admin'); await inject(); await sleep(800)
    const u2 = await loc(); const m2 = await msgs()
    assert(u2 === '/' && m2.some((t) => t.includes('403')), '顾客 403 不符：' + u2)
    // admin 登录 → /admin
    await evaluate(`__clearAuth()`)
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', 'admin')`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', 'admin123')`)
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(2000)
    const u3 = await loc()
    assert(u3.startsWith('/admin'), 'ADMIN 未跳后台：' + u3)
    return { guarded: out, customer403: u2, adminUrl: u3 }
  })
  // G9 后台两页真实数据
  await check('G9', '后台分类/商品页真实数据', async () => {
    await navigate('/admin/categories'); await inject()
    const cat = await evaluate(`(() => ({ rows: document.querySelectorAll('.el-table__body-wrapper tbody tr').length, title: document.querySelector('.page-title')?.textContent || '', crumb: document.querySelector('.el-breadcrumb')?.textContent || '' }))()`)
    assert(cat.rows === 4 && cat.title === '分类管理', '分类页不符：' + JSON.stringify(cat))
    await navigate('/admin/products'); await inject()
    const prod = await evaluate(`(() => ({ rows: document.querySelectorAll('.el-table__body-wrapper tbody tr').length, switches: document.querySelectorAll('.el-switch').length, total: document.querySelector('.el-pagination__total')?.textContent || '' }))()`)
    assert(prod.rows === 8 && prod.switches === 8 && prod.total.includes('8'), '商品页不符：' + JSON.stringify(prod))
    return { cat, prod }
  })
  // G10 个人中心渲染 + 退出
  await check('G10', '个人中心渲染/退出清 token', async () => {
    await evaluate(`__clearAuth()`)
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', ${JSON.stringify(TEST_USER)})`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', ${JSON.stringify(TEST_PWD)})`)
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(1800)
    await navigate('/profile'); await inject()
    const d = await evaluate(`(() => ({ title: document.querySelector('.page-title')?.textContent || '', uname: document.querySelector('.uname')?.textContent || '', tabs: document.querySelectorAll('.p-nav li').length }))()`)
    assert(d.title === '个人中心' && d.uname === TEST_USER && d.tabs === 3, '个人中心不符：' + JSON.stringify(d))
    return d
  })
  // G11 兜底路由
  await check('G11', '未匹配路由兜底 /', async () => {
    await navigate('/no-such-page-xyz')
    const u = await loc(); assert(u === '/', '兜底不符：' + u)
    return u
  })
  // G12 颜色纪律（游客三页 + ADMIN 会话下的后台页；审计函数复用）
  async function colorAudit() {
    return evaluate(`(() => {
        const rs = getComputedStyle(document.documentElement);
        const norm = (v) => { const d = document.createElement('div'); d.style.color = v; document.body.appendChild(d); const c = getComputedStyle(d).color; d.remove(); return c; };
        const allow = new Set(['rgba(0, 0, 0, 0)', 'transparent']);
        for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (rule.selectorText === ':root' || rule.selectorText === ':root:root') { for (let i = 0; i < rule.style.length; i++) { const name = rule.style[i]; if (/^--(color|bg|text|border|divider|el-)/.test(name)) { const v = rs.getPropertyValue(name).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
        const nearNeutral = (c) => { const m = c.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/); if (!m) return false; const a = [+m[1], +m[2], +m[3]]; return Math.max(...a) - Math.min(...a) <= 12; };
        const violations = []; let gradients = 0;
        for (const el of document.querySelectorAll('*')) { const cs = getComputedStyle(el);
          if (/gradient/.test(cs.backgroundImage)) gradients++;
          for (const prop of ['color', 'backgroundColor', 'borderTopColor', 'borderBottomColor', 'borderLeftColor', 'borderRightColor']) { const v = cs[prop]; if (v && v !== 'rgba(0, 0, 0, 0)' && !allow.has(v) && !nearNeutral(v)) violations.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), prop, v }); } }
        return { gradients, violationCount: violations.length, violations: violations.slice(0, 8) }; })()`)
  }
  await check('G12', '运行时颜色纪律', async () => {
    const out = []
    for (const p of ['/', '/login', '/register']) {
      await navigate(p)
      const d = await colorAudit()
      assert(d.gradients === 0 && d.violationCount === 0, `${p} 颜色违规：` + JSON.stringify(d))
      out.push([p, d])
    }
    // 后台页须 ADMIN 会话（避免顾客 403 跳首页导致审计对象错位）
    await navigate('/login'); await inject()
    await evaluate(`__clearAuth()`)
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', 'admin')`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', 'admin123')`)
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(2000)
    await navigate('/admin/products')
    const onAdmin = await loc()
    assert(onAdmin.startsWith('/admin/products'), 'ADMIN 会话未到位，审计对象错位：' + onAdmin)
    const d = await colorAudit()
    assert(d.gradients === 0 && d.violationCount === 0, '/admin/products 颜色违规：' + JSON.stringify(d))
    out.push(['/admin/products', d])
    return out
  })
  // G13 console 无意外错误（素材 404 已按 lead 分层口径排除）
  await check('G13', 'console 无意外错误', async () => {
    assert(consoleErrors.length === 0 && netErrors.length === 0, JSON.stringify({ consoleErrors, netErrors }).slice(0, 500))
    return { consoleErrors: consoleErrors.length, netErrors: netErrors.length }
  })
  // G14 代理集成
  await check('G14', '5173 代理 → 8080 锚点', async () => {
    await navigate('/')
    const h = await evaluate(`fetch('/api/health').then(r => r.json())`)
    const d = await evaluate(`fetch('/api/db-check').then(r => r.json())`)
    assert(h.code === 200 && h.data.status === 'up' && d.code === 200 && d.data.db === 'up', '代理不符：' + JSON.stringify({ h, d }))
    return { health: h.code, db: d.code }
  })
  // G15 O-05 遗留数值 role → /me 归一化收敛（观察项实证）
  await check('G15', '遗留数值 role 刷新恢复收敛（O-05）', async () => {
    // 取 admin 有效 token 后写入阶段一遗留格式快照（role 数值 1）
    await inject()
    await evaluate(`__clearAuth()`)
    await navigate('/login'); await inject()
    await evaluate(`__setVal('.auth-card input[autocomplete="username"]', 'admin')`)
    await evaluate(`__setVal('.auth-card input[autocomplete="current-password"]', 'admin123')`)
    await evaluate(`document.querySelector('.auth-submit').click()`); await sleep(2000)
    const token = await evaluate(`localStorage.getItem('soms_token')`)
    await evaluate(`localStorage.setItem('soms_user', JSON.stringify({ userId: 1, username: 'admin', nickname: '系统管理员', role: 1 }))`)
    await navigate('/')   // 刷新：main.js /me → setUser 归一化
    await sleep(1500)
    const st = await evaluate(`(() => ({ role: JSON.parse(localStorage.getItem('soms_user') || '{}').role, nick: document.querySelector('.front-user .nav-drop')?.textContent?.trim() || '' }))()`)
    assert(st.role === 'ADMIN', '/me 后 role 未归一化为 ADMIN：' + JSON.stringify(st))
    await navigate('/admin')
    const u = await loc()
    assert(u.startsWith('/admin'), '归一化后 admin 访问失败：' + u)
    return { legacyRole: 1, afterMe: st.role, adminAccess: u, note: '初始快照数值 role 在 /me 前的首跳守卫行为属过渡期边缘（O-05），收敛后正常' }
  })

  await evaluate(`__clearAuth()`).catch(() => {})
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  try { await send('Browser.close') } catch {}
  try { spawn('taskkill', ['/PID', String(edge.pid), '/T', '/F'], { stdio: 'ignore' }) } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = { dq: DQ, base: BASE, testUser: TEST_USER, time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass, results, consoleErrors, netErrors }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ 测试用户：${TEST_USER}（编排脚本负责清理）｜ JSON：${OUT} ===`)
  setTimeout(() => process.exit(summary.fail === 0 ? 0 : 1), 1500)
}
