// ============================================================
// SOMS 阶段一 · 前端集成测试（tester）— Edge headless + CDP，零新依赖
// 依据：测试计划 v0.3 §3.1/§3.3、总览 §4 锚点 4/5、CR-04（schema v1.1 新文案）
// 铁律：仅在 resource-mgr 批准 DQ 窗口内执行；前置：5173 dev server 与 8080 后端已启动。
// 用法：node 阶段一_前端集成测试.mjs --dq DQ-xxxxxxxx-xxxx [--base http://127.0.0.1:5173] [--out 结果.json]
// 数据纪律：输入数据用 SOMSTEST- 前缀（纯前端，无写库）；结束清除临时 localStorage。
// 退出码：0=全过；1=有失败。结果 JSON 落 --out 路径。
// ============================================================
import { spawn } from 'node:child_process'
import { writeFileSync, mkdtempSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const argv = process.argv.slice(2)
const arg = (k, d) => { const i = argv.indexOf(k); return i >= 0 ? argv[i + 1] : d }
const DQ = arg('--dq', '')
if (!/^DQ-\d{8}-\d{4}$/.test(DQ)) { console.error('缺少合法 --dq 批准编号，未获批准不得执行！'); process.exit(2) }
const BASE = arg('--base', 'http://127.0.0.1:5173')
const OUT = arg('--out', join(tmpdir(), `soms-frontend-results-${DQ}.json`))
const EDGE = arg('--edge', 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe')
const CDP_PORT = Number(arg('--cdp-port', '9222'))

const results = []
const consoleErrors = []
const netErrors = []
let loginReqCount = 0
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

// ---------- CDP 客户端 ----------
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
    const h = (m) => { if (m.method === 'Page.loadEventFired') { resolve(); off(h) } }
    const off = (fn) => { const i = eventHandlers.indexOf(fn); if (i >= 0) eventHandlers.splice(i, 1) }
    onEvent(h)
    setTimeout(resolve, 15000)
  })
  await send('Page.navigate', { url: BASE + path })
  await loaded
  await sleep(800) // SPA 挂载 + 懒加载 chunk + 守卫重定向 settles
}
function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail)}`)
}
async function check(id, name, fn) {
  try { const detail = await fn(); record(id, name, true, detail) }
  catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(cond, msg) { if (!cond) throw new Error(msg) }

// ---------- 页内助手（字符串注入） ----------
const HELPERS = `
window.__setVal = (sel, v) => { const el = document.querySelector(sel); const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, v); el.dispatchEvent(new Event('input', { bubbles: true })); };
window.__blur = (sel) => { document.querySelector(sel).dispatchEvent(new FocusEvent('blur')); };
window.__errs = () => [...document.querySelectorAll('.el-form-item__error')].map(e => e.textContent.trim());
window.__msg = () => [...document.querySelectorAll('.el-message')].map(e => e.textContent.trim());
window.__cards = () => [...document.querySelectorAll('.product-card')];
`
async function injectHelpers() { await evaluate(HELPERS) }
async function setVal(sel, v) { await evaluate(`__setVal(${JSON.stringify(sel)}, ${JSON.stringify(v)})`) }
async function blur(sel) { await evaluate(`__blur(${JSON.stringify(sel)})`) }
const errs = () => evaluate('__errs()')
const msgs = () => evaluate('__msg()')
const loc = () => evaluate('location.pathname + location.search')

// ---------- 主流程 ----------
const profile = mkdtempSync(join(tmpdir(), 'soms-tester-edge-'))
const edge = spawn(EDGE, [
  '--headless=new', `--remote-debugging-port=${CDP_PORT}`, '--no-first-run', '--no-default-browser-check',
  '--disable-gpu', '--window-size=1440,900', `--user-data-dir=${profile}`, 'about:blank'
], { stdio: 'ignore' })

async function waitCdp() {
  for (let i = 0; i < 60; i++) {
    try {
      const r = await fetch(`http://127.0.0.1:${CDP_PORT}/json/list`)
      const list = await r.json()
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
      if (m.method === 'Network.requestWillBeSent' && m.params.request.url.includes('/api/auth/login')) loginReqCount++
      if (m.method === 'Log.entryAdded' && m.params.entry.level === 'error') {
        const u = m.params.entry.url || ''
        if (!u.includes('/api/auth/')) netErrors.push({ src: 'log', text: m.params.entry.text, url: u })
      }
      if (m.method === 'Runtime.exceptionThrown') consoleErrors.push(JSON.stringify(m.params.exceptionDetails).slice(0, 300))
      if (m.method === 'Runtime.consoleAPICalled' && m.params.type === 'error') consoleErrors.push((m.params.args || []).map((a) => a.value || a.description || '').join(' ').slice(0, 300))
      for (const h of [...eventHandlers]) h(m)
    }
  }
  await send('Page.enable'); await send('Runtime.enable'); await send('Log.enable'); await send('Network.enable')
  console.log(`=== SOMS 阶段一前端集成测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // F1 登录页渲染（SM-F04）
  await check('F1', '/login 渲染与令牌', async () => {
    await navigate('/login'); await injectHelpers()
    const d = await evaluate(`(() => {
      const card = document.querySelector('.auth-card'); const cs = getComputedStyle(card);
      const btn = document.querySelector('.auth-submit'); const bs = getComputedStyle(btn);
      const logo = document.querySelector('.auth-brand img');
      return { w: card.getBoundingClientRect().width, radius: cs.borderRadius, border: cs.borderWidth + ' ' + cs.borderStyle,
        cardBg: cs.backgroundColor, pageBg: getComputedStyle(document.body).backgroundColor,
        btnBg: bs.backgroundColor, btnText: btn.textContent.trim(), title: document.querySelector('.auth-title').textContent.trim(),
        logoOk: !!logo && logo.complete && logo.naturalWidth > 0 }; })()`)
    assert(Math.abs(d.w - 400) < 1, '卡片宽非 400：' + d.w)
    assert(d.radius === '8px' && d.border === '1px solid', '边框/圆角不符：' + JSON.stringify(d))
    assert(d.cardBg === 'rgb(255, 255, 255)' && d.pageBg === 'rgb(245, 246, 248)', '底色不符令牌')
    assert(d.btnBg === 'rgb(61, 107, 153)' && d.btnText === '登 录', '主按钮不符：' + d.btnBg)
    assert(d.title === '登录 SOMS' && d.logoOk, '标题/Logo 异常')
    return d
  })

  // F2 空提交校验（不发请求）
  await check('F2', '/login 空提交内联校验', async () => {
    loginReqCount = 0
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(400)
    const e = await errs()
    assert(e.includes('请输入用户名') && e.includes('请输入密码'), '校验文案不符：' + JSON.stringify(e))
    assert(loginReqCount === 0, '空提交发出了登录请求')
    return { errs: e, loginReqs: loginReqCount }
  })

  // F3 登录失败友好提示（后端已启动但阶段一无 auth 接口 → 404 → 拦截器友好提示；不 mock 成功）
  await check('F3', '/login 提交失败友好提示', async () => {
    await setVal('.auth-card input[autocomplete="username"]', 'SOMSTEST_u1')
    await setVal('.auth-card input[autocomplete="current-password"]', 'test123456')
    await evaluate(`document.querySelector('.auth-submit').click()`)
    await sleep(1500)
    const m = await msgs(); const path = await loc()
    const token = await evaluate(`localStorage.getItem('soms_token') || ''`)
    const loading = await evaluate(`!!document.querySelector('.auth-submit.is-loading')`)
    assert(m.some((t) => t.length > 0), '无错误提示')
    assert(path.startsWith('/login'), '失败后离开了登录页：' + path)
    assert(token === '' && !loading, 'mock 成功或 loading 未复位')
    return { msgs: m, path, tokenEmpty: token === '', loading }
  })

  // F4 注册即时校验（s1~s5，dev-2 B4 口径：修好项清除、未修项保留）
  await check('F4', '/register 即时校验链', async () => {
    await navigate('/register'); await injectHelpers()
    const inputs = `.auth-card input`
    const nth = (i) => `${inputs}:nth-of-type(1)` // 占位不用
    const sel = (i) => evaluate(`(() => { const els = document.querySelectorAll('.auth-card input'); return els[${i}] ? true : false })()`)
    assert(await sel(3), '注册页输入框不足 4 个')
    const setNth = async (i, v) => evaluate(`(() => { const el = document.querySelectorAll('.auth-card input')[${i}]; const d = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), 'value'); d.set.call(el, ${JSON.stringify(v)}); el.dispatchEvent(new Event('input', { bubbles: true })); el.dispatchEvent(new FocusEvent('blur')); })()`)
    await setNth(0, 'ab'); await sleep(350)
    const s1 = await errs(); assert(s1.some((t) => t.includes('4~20')), 's1 用户名格式错未提示')
    await setNth(1, '123'); await sleep(350)
    const s2 = await errs(); assert(s2.some((t) => t.includes('6~20')), 's2 密码长度错未提示')
    await setNth(2, '456'); await sleep(350)
    const s3 = await errs(); assert(s3.some((t) => t.includes('不一致')), 's3 两次不一致未提示')
    await setNth(1, '123456'); await sleep(550)   // 等 watch 联动异步校验落定，再改确认密码，避免竞态
    await setNth(2, '123456'); await sleep(650)
    const s4 = await errs(); assert(!s4.some((t) => t.includes('不一致')) && !s4.some((t) => t.includes('6~20')), 's4 修好后错误未清除：' + JSON.stringify(s4))
    await setNth(0, 'SOMSTEST_u1'); await sleep(650)
    const s5 = await errs(); assert(s5.length === 0, 's5 全修好后仍有错误：' + JSON.stringify(s5))
    return { s1, s2, s3, s4, s5 }
  })

  // F5 首页外壳 + 栅格 + CR-04 新文案（SM-F03/F05）
  await check('F5', '/ 首页外壳与商品栅格', async () => {
    await navigate('/'); await injectHelpers()
    const d = await evaluate(`(() => {
      const h = document.querySelector('.front-header'); const hs = getComputedStyle(h);
      const c = document.querySelector('.front-main'); const cs = getComputedStyle(c);
      const g = document.querySelector('.grid-products'); const gs = getComputedStyle(g);
      const cards = __cards(); const r0 = cards[0].getBoundingClientRect();
      const names = cards.map(x => x.querySelector('.name').textContent.trim());
      const num = cards[0].querySelector('.price .num'); const ns = getComputedStyle(num);
      return { headerH: h.getBoundingClientRect().height, headerPos: hs.position, containerMax: cs.maxWidth,
        cols: gs.gridTemplateColumns.split(' ').length, gap: gs.gap, cardW: r0.width, count: cards.length,
        tags: [...document.querySelectorAll('.cat-tag')].map(x => x.textContent.trim()),
        pager: !!document.querySelector('.pager .el-pagination'), names,
        priceText: num.textContent.trim(), priceSize: ns.fontSize, priceWeight: ns.fontWeight, priceColor: ns.color,
        firstHref: cards[0].getAttribute('href'), footer: !!document.querySelector('.front-footer') }; })()`)
    assert(d.headerH === 64 && d.headerPos === 'sticky', '顶栏不符：' + JSON.stringify(d))
    assert(d.containerMax === '1200px' && d.cols === 4 && d.gap === '16px', '容器/栅格不符')
    assert(Math.abs(d.cardW - 276) <= 1 && d.count === 8, '卡片宽/数量不符：' + d.cardW + '/' + d.count)
    assert(d.tags.length === 5 && d.tags[0] === '全部', '分类标签不符')
    assert(d.names.includes('简约运动水壶 750ml'), 'CR-04 新文案缺失：' + JSON.stringify(d.names))
    assert(!d.names.includes('简约保温杯 500ml'), 'CR-04 旧文案残留')
    assert(d.pager && d.footer && d.firstHref === '/product/1', '分页/底栏/首卡链接异常')
    assert(d.priceText === '199.00' && d.priceSize === '20px' && d.priceWeight === '600' && d.priceColor === 'rgb(61, 107, 153)', '价格样式不符')
    return d
  })

  // F6 分类过滤 / 搜索 / 叠加 / 空态 / 顶栏搜索
  await check('F6', '分类过滤与搜索链路', async () => {
    await evaluate(`[...document.querySelectorAll('.cat-tag')].find(x => x.textContent.trim() === '数码电子').click()`)
    await sleep(600)
    const u1 = await loc(); const n1 = await evaluate('__cards().length')
    assert(u1.includes('categoryId=1') && n1 === 3, '分类过滤不符：' + u1 + '/' + n1)
    await navigate('/?keyword=' + encodeURIComponent('耳机')); await injectHelpers()
    const n2 = await evaluate('__cards().length'); const hint = await evaluate(`document.querySelector('.result-hint')?.textContent || ''`)
    assert(n2 === 1 && hint.includes('耳机') && hint.includes('共 1 件'), '搜索不符：' + n2 + '/' + hint)
    await navigate('/?categoryId=2&keyword=' + encodeURIComponent('耳机')); await injectHelpers()
    const n3 = await evaluate('__cards().length'); const empty = await evaluate(`document.querySelector('.empty-state__desc')?.textContent || ''`)
    assert(n3 === 0 && empty.includes('换个关键词试试'), '叠加空态不符：' + n3 + '/' + empty)
    await navigate('/'); await injectHelpers()
    await setVal('.front-search input', '键盘')
    await evaluate(`document.querySelector('.front-search input').dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', bubbles: true }))`)
    await sleep(700)
    const u4 = await loc(); const n4 = await evaluate('__cards().length')
    assert(u4.includes('keyword=') && n4 === 1, '顶栏搜索不符：' + u4 + '/' + n4)
    return { cat: [u1, n1], kw: [n2, hint], empty: [n3, empty], topbar: [u4, n4] }
  })

  // F7 未登录守卫（SM-F06 部分）
  await check('F7', '未登录守卫 redirect', async () => {
    await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`)
    const out = []
    for (const p of ['/cart', '/checkout', '/orders', '/orders/1', '/profile', '/admin']) {
      await navigate(p)
      const u = await loc()
      assert(u.startsWith('/login') && decodeURIComponent(u).includes('redirect=' + p), `守卫未拦截 ${p}：${u}`)
      out.push([p, u])
    }
    return out
  })

  // F8 占位视图 + 已登录外壳 + 顾客 403 + 管理员后台（临时 SOMSTEST- token，纯前端）
  await check('F8', '占位视图与双外壳', async () => {
    await evaluate(`localStorage.setItem('soms_token', 'SOMSTEST-token'); localStorage.setItem('soms_user', JSON.stringify({ id: 999, username: 'SOMSTEST_u1', nickname: '演示顾客', role: 0 }))`)
    const titles = { '/product/1': '商品详情', '/cart': '购物车', '/checkout': '确认订单', '/orders': '我的订单', '/orders/1': '订单详情', '/profile': '个人中心' }
    const out = []
    for (const [p, t] of Object.entries(titles)) {
      await navigate(p); await injectHelpers()
      const t2 = await evaluate(`document.querySelector('.page-title')?.textContent || ''`)
      const e2 = await evaluate(`document.querySelector('.empty-state__desc')?.textContent || ''`)
      const shell = await evaluate(`!!document.querySelector('.front-header')`)
      assert(t2 === t && e2.includes('该页面将在后续阶段实现') && shell, `占位页不符 ${p}：${t2}/${e2}`)
      out.push([p, t2])
    }
    await navigate('/admin'); await injectHelpers(); await sleep(600)
    const u = await loc(); const m = await msgs()
    assert(u === '/' && m.some((t) => t.includes('403')), '顾客访问 /admin 未 403 跳首页：' + u)
    await evaluate(`localStorage.setItem('soms_user', JSON.stringify({ id: 999, username: 'SOMSTEST_u1', nickname: '演示顾客', role: 1 }))`)
    await navigate('/admin'); await injectHelpers()
    const admin = await evaluate(`(() => ({ sidebar: !!document.querySelector('.admin-sidebar'), menus: document.querySelectorAll('.admin-menu__item').length, sidebarW: getComputedStyle(document.querySelector('.admin-sidebar')).width, sidebarOuter: document.querySelector('.admin-sidebar').getBoundingClientRect().width, logoH: document.querySelector('.admin-logo').getBoundingClientRect().height, headerH: document.querySelector('.admin-header').getBoundingClientRect().height, crumb: document.querySelector('.el-breadcrumb')?.textContent || '' }))()`)
    assert(admin.sidebar && admin.menus === 5 && admin.sidebarW === '208px' && admin.sidebarOuter === 208 && admin.logoH === 56 && admin.headerH === 56, '后台外壳不符（BUG-S1-001 复测口径：headerH=56/侧栏外宽=208/logo=56）：' + JSON.stringify(admin))
    return { pages: out, customer403: [u, m], admin }
  })

  // F9 兜底路由（SM-F06：契约=redirect /）
  await check('F9', '未匹配路由兜底 redirect /', async () => {
    await navigate('/no-such-page-xyz')
    const u = await loc()
    assert(u === '/', '兜底未回首页：' + u)
    return { final: u }
  })

  // F10 颜色纪律（计算样式审计：无渐变 + 色值 ∈ 令牌/EP 映射或近中性）
  await check('F10', '运行时颜色纪律', async () => {
    const out = []
    for (const p of ['/', '/login', '/register']) {
      await navigate(p)
      const d = await evaluate(`(() => {
        const rs = getComputedStyle(document.documentElement);
        const norm = (v) => { const d = document.createElement('div'); d.style.color = v; document.body.appendChild(d); const c = getComputedStyle(d).color; d.remove(); return c; };
        const allow = new Set(['rgba(0, 0, 0, 0)', 'transparent']);
        for (const sheet of document.styleSheets) { try { for (const rule of sheet.cssRules) { if (rule.selectorText === ':root') { for (let i = 0; i < rule.style.length; i++) { const name = rule.style[i]; if (/^--(color|bg|text|border|divider|el-)/.test(name)) { const v = rs.getPropertyValue(name).trim(); if (/^#|^rgb/.test(v)) allow.add(norm(v)); } } } } } catch (e) {} }
        const nearNeutral = (c) => { const m = c.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/); if (!m) return false; const a = [+m[1], +m[2], +m[3]]; return Math.max(...a) - Math.min(...a) <= 12; };
        const violations = []; let gradients = 0;
        for (const el of document.querySelectorAll('*')) {
          const cs = getComputedStyle(el);
          if (/gradient/.test(cs.backgroundImage)) gradients++;
          for (const prop of ['color', 'backgroundColor', 'borderTopColor', 'borderBottomColor', 'borderLeftColor', 'borderRightColor']) {
            const v = cs[prop];
            if (v && v !== 'rgba(0, 0, 0, 0)' && !allow.has(v) && !nearNeutral(v)) violations.push({ tag: el.tagName, cls: String(el.className).slice(0, 40), prop, v });
          }
        }
        return { gradients, violations: violations.slice(0, 10), violationCount: violations.length }; })()`)
      assert(d.gradients === 0 && d.violationCount === 0, `${p} 颜色违规：` + JSON.stringify(d))
      out.push([p, d])
    }
    return out
  })

  // F11 console/页面错误（排除预期的 auth 404 网络日志）
  await check('F11', 'console 无意外错误', async () => {
    assert(consoleErrors.length === 0 && netErrors.length === 0, JSON.stringify({ consoleErrors, netErrors }).slice(0, 500))
    return { consoleErrors: consoleErrors.length, netErrors: netErrors.length }
  })

  // F12 前后端集成：Vite 代理 → 后端锚点（总览锚点 2/4 集成）
  await check('F12', '5173 代理 → 8080 锚点', async () => {
    await navigate('/')
    const h = await evaluate(`fetch('/api/health').then(r => r.json())`)
    const d = await evaluate(`fetch('/api/db-check').then(r => r.json())`)
    assert(h.code === 200 && h.data && h.data.status === 'up', '代理 health 不符：' + JSON.stringify(h))
    assert(d.code === 200 && d.data && d.data.db === 'up' && d.data.version === '8.0.44', '代理 db-check 不符：' + JSON.stringify(d))
    return { health: h, dbCheck: d }
  })

  // 清理临时登录态（SOMSTEST- 纪律）
  await evaluate(`localStorage.removeItem('soms_token'); localStorage.removeItem('soms_user')`).catch(() => {})
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  try { await send('Browser.close') } catch {}
  try { spawn('taskkill', ['/PID', String(edge.pid), '/T', '/F'], { stdio: 'ignore' }) } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = { dq: DQ, base: BASE, time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass, results, consoleErrors, netErrors }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ JSON：${OUT} ===`)
  setTimeout(() => process.exit(summary.fail === 0 ? 0 : 1), 1500)
}
