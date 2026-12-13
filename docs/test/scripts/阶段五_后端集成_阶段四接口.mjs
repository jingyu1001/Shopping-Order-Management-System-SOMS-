// ============================================================
// SOMS 阶段五 · 全系统集成测试 — 阶段四接口回归（后台用户管理/统计仪表盘）
// 由阶段四 API 脚本（22 项）复用：守卫全矩阵/禁用启用登录联动/stats 七字段三段对账/TC-UM-011 主人账号保护。
// 依据：阶段五集成测试任务单、阶段四接口契约 v1.0、阶段四测试计划 v1.0
// 铁律：仅在 resource-mgr-2 批准 DQ 窗口内执行；前置：8080 后端已启动（阶段五 jar）。
// 用法：node 阶段五_后端集成_阶段四接口.mjs --dq DQ-xxxxxxxx-xxxx [--base http://127.0.0.1:8080] [--out 结果.json]
// 数据纪律：
//   - 写入仅 soms 库，SOMSTEST_ 用户 / SOMSTEST- 分类商品 + SQL 造数统计订单（order_no 前缀 SOMSTEST-STAT）+
//     SQL 置 role=1 管理员样本；不动种子（admin/demo 只读登录）、不改种子库存；
//   - 清理只匹配 SOMSTEST 前缀（用户 REGEXP '^SOMSTEST[_-]'、商品/分类 LIKE 'SOMSTEST-%'、订单 order_no 前缀）；
//   - 主人账号 id=284「大鲸鱼」永不删除/禁用/修改：全程零写操作 + 窗口前后快照一致性断言；
//   - 基线动态：窗口初 SELECT COUNT 取数，用户相关断言一律动态基线，不硬编码；
//   - 统计三段对账：窗口初基线 → 造数同时点 SQL/API 全等 → 清理后复对照。
// ============================================================
import { execFileSync } from 'node:child_process'
import { writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'
import { randomBytes } from 'node:crypto'

const argv = process.argv.slice(2)
const arg = (k, d) => { const i = argv.indexOf(k); return i >= 0 ? argv[i + 1] : d }
const DQ = arg('--dq', '')
if (!/^DQ-\d{8}-\d{4}$/.test(DQ)) { console.error('缺少合法 --dq 批准编号，未获批准不得执行！'); process.exit(2) }
const BASE = arg('--base', 'http://127.0.0.1:8080')
const HERE = dirname(fileURLToPath(import.meta.url))
const WS = arg('--ws', join(HERE, '..', '..', '..'))
const OUT = arg('--out', join(WS, 'docs', 'test', 'reports', `阶段五后端集成_阶段四接口结果-${DQ}.json`))
const MYSQL = 'C:\\mysql\\mysql-8.0.44\\bin\\mysql.exe'
const RUN = randomBytes(2).toString('hex') // 4 位窗口唯一标记
const U1 = `SOMSTEST_um${RUN}` // 被禁用/启用联动的顾客
const UADM = `SOMSTEST_adm${RUN}` // SQL 构造的其他管理员样本
const PNAME = `SOMSTEST-下架统计${RUN}` // 下架商品（productCount 含下架实证）
const ORDER_PREFIX = `SOMSTEST-STAT${RUN}-` // SQL 造数订单号前缀
const SEED_STOCKS = '100,50,200,300,150,80,500,120'
const PWD = 'test123456'

const results = []
function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail).slice(0, 500)}`)
}
async function check(id, name, fn) {
  try { const d = await fn(); record(id, name, true, d) } catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(c, msg) { if (!c) throw new Error(msg) }
function eq(actual, expected, label) {
  const a = JSON.stringify(actual), b = JSON.stringify(expected)
  if (a !== b) throw new Error(`${label} 不符：实际=${a} 期望=${b}`)
}

// ---------- 后端 HTTP ----------
async function api(method, path, { body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const r = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await r.text()
  let j = null; try { j = JSON.parse(text) } catch {}
  return { http: r.status, code: j?.code, msg: j?.msg, data: j?.data, raw: text }
}
const q = (obj) => Object.entries(obj).filter(([, v]) => v !== undefined && v !== null)
  .map(([k, v]) => `${k}=${encodeURIComponent(String(v))}`).join('&')

// ---------- MySQL（只读核对 + 受控造数/清理，仅 soms 库） ----------
function sql(query) {
  return execFileSync(MYSQL, ['--host=127.0.0.1', '--user=root', '--password=123456',
    '--default-character-set=utf8mb4', '--database=soms', '-N', '-B', '-e', query],
  { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
}
function sqlRows(query) { const t = sql(query); return t ? t.split('\n').map((l) => l.split('\t')) : [] }
const int = (v) => parseInt(String(v || '0').trim(), 10)
const num = (v) => Number(String(v || '0').trim())
const S = {
  users: () => int(sql('SELECT COUNT(*) FROM user;')),
  customers: () => int(sql('SELECT COUNT(*) FROM user WHERE role=0;')),
  categories: () => int(sql('SELECT COUNT(*) FROM category;')),
  products: () => int(sql('SELECT COUNT(*) FROM product;')),
  addresses: () => int(sql('SELECT COUNT(*) FROM address;')),
  orders: () => int(sql('SELECT COUNT(*) FROM orders;')),
  orderItems: () => int(sql('SELECT COUNT(*) FROM order_item;')),
  cartItems: () => int(sql('SELECT COUNT(*) FROM cart_item;')),
  validHash: () => int(sql(`SELECT COUNT(*) FROM user WHERE password_hash LIKE '$2a$%';`)),
  stocks: () => sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM product WHERE id<=8;'),
  id284: () => sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM user WHERE id=284;"),
  somstestUsers: () => int(sql("SELECT COUNT(*) FROM user WHERE username REGEXP '^SOMSTEST[_-]';")),
  somstestProducts: () => int(sql("SELECT COUNT(*) FROM product WHERE name LIKE 'SOMSTEST-%';")),
  somstestCategories: () => int(sql("SELECT COUNT(*) FROM category WHERE name LIKE 'SOMSTEST-%';")),
  somstestOrders: () => int(sql(`SELECT COUNT(*) FROM orders WHERE order_no LIKE '${ORDER_PREFIX}%';`))
}
function stocksOfSeed() { return sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM product WHERE id<=8;') }
function snapshot() {
  return {
    users: S.users(), customers: S.customers(), categories: S.categories(), products: S.products(),
    addresses: S.addresses(), orders: S.orders(), orderItems: S.orderItems(), cartItems: S.cartItems(),
    validHash: S.validHash(), stocks: stocksOfSeed(), id284: S.id284(),
    somstestUsers: S.somstestUsers(), somstestProducts: S.somstestProducts(),
    somstestCategories: S.somstestCategories(), somstestOrders: S.somstestOrders()
  }
}
// 统计口径独立 SQL（契约 §2.1 定稿口径）
function statsSql() {
  const dist = new Map(sqlRows('SELECT status, COUNT(*) FROM orders GROUP BY status;').map((r) => [int(r[0]), int(r[1])]))
  return {
    todayOrderCount: int(sql('SELECT COUNT(*) FROM orders WHERE created_at >= CURDATE();')),
    todaySales: num(sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= CURDATE() AND status IN (10,20,30);')),
    totalOrderCount: int(sql('SELECT COUNT(*) FROM orders;')),
    totalSales: num(sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE status IN (10,20,30);')),
    productCount: int(sql('SELECT COUNT(*) FROM product;')),
    userCount: int(sql('SELECT COUNT(*) FROM user WHERE role=0;')),
    statusDistribution: [0, 10, 20, 30, 40].map((s) => ({ status: s, count: dist.get(s) || 0 }))
  }
}
function statsApi(data) {
  const d = data || {}
  return {
    todayOrderCount: Number(d.todayOrderCount),
    todaySales: Number(d.todaySales),
    totalOrderCount: Number(d.totalOrderCount),
    totalSales: Number(d.totalSales),
    productCount: Number(d.productCount),
    userCount: Number(d.userCount),
    statusDistribution: (d.statusDistribution || []).map((x) => ({ status: Number(x.status), count: Number(x.count) }))
  }
}
function eqStats(apiData, sqlData, label) {
  for (const k of ['todayOrderCount', 'totalOrderCount', 'productCount', 'userCount']) {
    if (!(k in apiData)) throw new Error(`${label} 缺字段 ${k}`)
    assert(apiData[k] === sqlData[k], `${label} ${k} 不符：API=${apiData[k]} SQL=${sqlData[k]}`)
  }
  for (const k of ['todaySales', 'totalSales']) {
    if (!(k in apiData)) throw new Error(`${label} 缺字段 ${k}`)
    assert(Math.abs(apiData[k] - sqlData[k]) < 0.001, `${label} ${k} 不符：API=${apiData[k]} SQL=${sqlData[k]}`)
  }
  const a = JSON.stringify(apiData.statusDistribution)
  const b = JSON.stringify(sqlData.statusDistribution)
  assert(a === b, `${label} statusDistribution 不符：API=${a} SQL=${b}`)
}

// ---------- 逻辑 ----------
let adminToken = '', adminId = null, demoToken = ''
let custId = null, custToken = '', adminSampleId = null
let b0 = null, insertedOrderNos = [], insertedProductId = null
let orderIds284NeverTouched = true // 全程零写操作标记（本脚本从不构造 id=284 写请求）

async function login(username, password) { return api('POST', '/api/auth/login', { body: { username, password } }) }

async function cleanup() {
  // 受控清理：只匹配 SOMSTEST 双前缀 + 本窗口 order_no 前缀；绝不扩大匹配、绝不动 id=284
  const c = []
  try {
    c.push(['stat_orders_item', sql(`DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE order_no LIKE '${ORDER_PREFIX}%');`)])
    c.push(['stat_orders', sql(`DELETE FROM orders WHERE order_no LIKE '${ORDER_PREFIX}%';`)])
    c.push(['stat_product', sql("DELETE FROM product WHERE name LIKE 'SOMSTEST-%';")])
    c.push(['stat_category', sql("DELETE FROM category WHERE name LIKE 'SOMSTEST-%';")])
    c.push(['test_cart', sql("DELETE FROM cart_item WHERE user_id IN (SELECT id FROM user WHERE username REGEXP '^SOMSTEST[_-]');")])
    c.push(['test_addr', sql("DELETE FROM address WHERE user_id IN (SELECT id FROM user WHERE username REGEXP '^SOMSTEST[_-]');")])
    c.push(['test_user', sql("DELETE FROM user WHERE username REGEXP '^SOMSTEST[_-]';")])
  } catch (e) { c.push(['cleanup_error', String(e.message || e)]) }
  return c
}

try {
  console.log(`=== SOMS 阶段四后端 API 黑盒测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)
  b0 = snapshot()
  record('BASE0', '窗口初动态基线快照', true, b0)
  assert(b0.users >= 3, `窗口初用户基线应 ≥3（含主人账号）：${b0.users}`)
  assert(b0.id284 && b0.id284.includes('|user|大鲸鱼|0|1|'), `主人账号 id=284 基线异常：${b0.id284}`)
  assert(b0.somstestUsers === 0 && b0.somstestProducts === 0 && b0.orders === 0,
    `窗口初应无 SOMSTEST 残留/订单（dev-3 清理前提）：users=${b0.somstestUsers} products=${b0.somstestProducts} orders=${b0.orders}`)

  // 登录态
  const al = await login('admin', 'admin123')
  adminToken = al.data?.token
  adminId = al.data?.user?.userId
  assert(adminToken && adminId, 'admin 登录失败')
  demoToken = (await login('demo', 'demo123')).data?.token
  assert(demoToken, 'demo 登录失败')

  // ---------- S1 统计基线（空库边界 + 动态基线） ----------
  await check('S1', '统计基线/空库边界（API↔独立 SQL，动态基线）', async () => {
    const r = await api('GET', '/api/admin/stats/overview', { token: adminToken })
    assert(r.code === 200, '统计接口失败：' + r.raw.slice(0, 200))
    const ssql = statsSql()
    eqStats(statsApi(r.data), ssql, '基线')
    const a = statsApi(r.data)
    assert(a.todayOrderCount === 0 && a.todaySales === 0 && a.totalOrderCount === 0 && a.totalSales === 0,
      '空库边界订单项应全 0：' + JSON.stringify(a))
    assert(a.statusDistribution.length === 5 && a.statusDistribution.every((x) => x.count === 0),
      '空库边分布应 5 项全 0：' + JSON.stringify(a.statusDistribution))
    assert(a.productCount === b0.products, `productCount 基线动态不符：${a.productCount}/${b0.products}`)
    assert(a.userCount === b0.customers, `userCount 基线动态不符：${a.userCount}/${b0.customers}`)
    return { api: a, sql: ssql }
  })

  // ---------- 造数：SOMSTEST 顾客 + SQL 管理员样本 + 下架商品 ----------
  const reg = await api('POST', '/api/auth/register', { body: { username: U1, password: PWD, confirmPassword: PWD } })
  assert(reg.code === 200, '注册 SOMSTEST 顾客失败：' + reg.raw.slice(0, 200))
  const cl = await login(U1, PWD)
  custToken = cl.data?.token; custId = cl.data?.user?.userId
  assert(custToken && custId, 'SOMSTEST 顾客登录失败')
  // SQL 构造其他管理员样本（复制 admin 的合法 BCrypt 哈希，登录密码同 admin123）
  sql(`INSERT INTO user (username,password_hash,nickname,role,status) SELECT '${UADM}', password_hash, 'SOMSTEST-管理员样本', 1, 1 FROM user WHERE id=1;`)
  adminSampleId = int(sql(`SELECT id FROM user WHERE username='${UADM}';`))
  assert(adminSampleId > 0, 'SQL 管理员样本构造失败')
  record('SETUP', 'SQL 管理员样本构造（role=1）', true, { adminSampleId })
  // SQL 构造下架商品（productCount 含下架实证；不碰种子）
  sql(`INSERT INTO product (category_id,name,description,price,stock,image_url,status) VALUES (1,'${PNAME}','阶段四统计样本',9.99,10,'',0);`)
  insertedProductId = int(sql(`SELECT id FROM product WHERE name='${PNAME}';`))
  assert(insertedProductId > 0, '下架商品样本构造失败')
  record('SETUP', 'SQL 下架商品样本构造（status=0）', true, { insertedProductId })

  // ---------- A 用户管理 ----------
  await check('A01', '权限：无 token 401 / 顾客 403（契约 §0）', async () => {
    const no = await api('GET', '/api/admin/users')
    assert(no.code === 401 && no.msg === '登录已失效，请重新登录', '无 token 不符：' + no.raw.slice(0, 120))
    const cu = await api('GET', '/api/admin/users', { token: custToken })
    assert(cu.code === 403 && cu.msg === '无管理员权限', '顾客 403 不符：' + cu.raw.slice(0, 120))
    const cu2 = await api('GET', '/api/admin/stats/overview', { token: custToken })
    assert(cu2.code === 403 && cu2.msg === '无管理员权限', '顾客统计 403 不符：' + cu2.raw.slice(0, 120))
    const no2 = await api('GET', '/api/admin/stats/overview')
    assert(no2.code === 401, '统计无 token 应 401')
    return { noToken: no.code, customer: cu.code }
  })

  await check('A02', '列表九字段/零哈希/排序/动态 total（契约 §1.1）', async () => {
    const res = await api('GET', '/api/admin/users?' + q({ page: 1, size: 50 }), { token: adminToken })
    assert(res.code === 200, '列表失败：' + res.raw.slice(0, 200))
    const d = res.data
    assert(Array.isArray(d.records) && Number.isInteger(d.total) && d.page === 1 && d.size === 50, '分页结构不符')
    const sqlUsers = S.users()
    assert(d.total === sqlUsers, `total 应等于动态用户数：${d.total}/${sqlUsers}`)
    assert(d.total >= 3, 'total 应 ≥3（新基线含主人账号）')
    const wantKeys = ['createdAt', 'email', 'id', 'nickname', 'phone', 'role', 'status', 'updatedAt', 'username'].sort()
    for (const rec of d.records) {
      eq(Object.keys(rec).sort(), wantKeys, 'records 九字段')
      assert(rec.role === 'CUSTOMER' || rec.role === 'ADMIN', 'role 应字符串口径：' + rec.role)
      assert(rec.status === 0 || rec.status === 1, 'status 应 0/1：' + rec.status)
      assert(rec.createdAt && rec.updatedAt, '时间字段缺失')
    }
    assert(!/passwordHash|password_hash/.test(res.raw), '**列表回传密码哈希**')
    // createdAt 降序、id 降序
    for (let i = 1; i < d.records.length; i++) {
      const p = d.records[i - 1], c = d.records[i]
      assert(p.createdAt > c.createdAt || (p.createdAt === c.createdAt && p.id > c.id), `排序非 createdAt/id 降序 @${i}`)
    }
    return { total: d.total, records: d.records.length, sqlUsers }
  })

  await check('A03', 'keyword：trim≤20 / username OR nickname 模糊（含主人账号 TC-UM-011 搜索段）', async () => {
    // trim 后为空串 = 不筛选
    const all = await api('GET', '/api/admin/users?' + q({ keyword: '   ' }), { token: adminToken })
    assert(all.code === 200 && all.data.total === S.users(), '空串 keyword 应不筛选')
    // nickname 大鲸鱼 → id=284
    const r1 = await api('GET', '/api/admin/users?' + q({ keyword: '大鲸鱼', size: 50 }), { token: adminToken })
    assert(r1.code === 200, '大鲸鱼搜索失败')
    assert(r1.data.records.some((x) => x.id === 284 && x.nickname === '大鲸鱼'), 'keyword=大鲸鱼 未命中 id=284')
    // 单字「鲸」→ id=284（nickname 模糊实证）
    const r2 = await api('GET', '/api/admin/users?' + q({ keyword: '鲸', size: 50 }), { token: adminToken })
    assert(r2.data.records.some((x) => x.id === 284), 'keyword=鲸 未命中 id=284')
    // 前后空格 trim
    const r3 = await api('GET', '/api/admin/users?' + q({ keyword: '  大鲸鱼  ', size: 50 }), { token: adminToken })
    assert(r3.data.records.some((x) => x.id === 284), 'keyword 前后空格未 trim')
    // username 模糊命中 SOMSTEST_ 顾客
    const r4 = await api('GET', '/api/admin/users?' + q({ keyword: U1, size: 50 }), { token: adminToken })
    assert(r4.data.records.some((x) => x.id === custId), 'keyword 未命中 username')
    // 超长 21 字 → 400
    const r5 = await api('GET', '/api/admin/users?' + q({ keyword: 'A'.repeat(21) }), { token: adminToken })
    assert(r5.code === 400 && /20/.test(r5.msg || ''), 'keyword 21 字应 400 且提示 20 字符：' + r5.raw.slice(0, 160))
    // CR-07 回归：% 字面匹配不应全表
    const r6 = await api('GET', '/api/admin/users?' + q({ keyword: '%', size: 50 }), { token: adminToken })
    assert(r6.code === 200 && r6.data.total === 0, '% 应字面匹配 0 条（转义回归）：' + JSON.stringify(r6.data?.total))
    return { id284Hits: true, keyword21: r5.code, percentLiteral: r6.data.total }
  })

  await check('A04', 'role/status 筛选与非法值 400（契约 §1.1）', async () => {
    const cust = await api('GET', '/api/admin/users?' + q({ role: 'CUSTOMER', size: 50 }), { token: adminToken })
    assert(cust.code === 200 && cust.data.records.every((x) => x.role === 'CUSTOMER'), 'role=CUSTOMER 筛选不符')
    assert(cust.data.total === S.customers(), 'role=CUSTOMER total 应等于动态 CUSTOMER 数')
    const adm = await api('GET', '/api/admin/users?' + q({ role: 'ADMIN', size: 50 }), { token: adminToken })
    assert(adm.data.records.every((x) => x.role === 'ADMIN') && adm.data.total >= 2, 'role=ADMIN 筛选不符（应含 admin+样本）')
    const badRole = await api('GET', '/api/admin/users?' + q({ role: 'bad' }), { token: adminToken })
    assert(badRole.code === 400 && (badRole.msg || '').includes('角色值非法'), 'role 非法应 400「角色值非法」：' + badRole.raw.slice(0, 160))
    const emptyRole = await api('GET', '/api/admin/users?' + q({ role: '' }), { token: adminToken })
    assert(emptyRole.code === 200 && emptyRole.data.total === S.users(), 'role 空串应不筛选')
    const st1 = await api('GET', '/api/admin/users?' + q({ status: 1, size: 50 }), { token: adminToken })
    assert(st1.code === 200 && st1.data.records.every((x) => x.status === 1), 'status=1 筛选不符')
    const st0 = await api('GET', '/api/admin/users?' + q({ status: 0 }), { token: adminToken })
    assert(st0.code === 200 && st0.data.records.every((x) => x.status === 0), 'status=0 筛选不符')
    const badSt = await api('GET', '/api/admin/users?' + q({ status: 2 }), { token: adminToken })
    assert(badSt.code === 400 && (badSt.msg || '').includes('状态值非法'), 'status 非法应 400「状态值非法」：' + badSt.raw.slice(0, 160))
    return { customer: cust.data.total, admin: adm.data.total, badRole: badRole.msg, badStatus: badSt.msg }
  })

  await check('A05', '分页边界 page≥1 / size 1~50（契约 §1.1）', async () => {
    const p0 = await api('GET', '/api/admin/users?' + q({ page: 0 }), { token: adminToken })
    assert(p0.code === 400, 'page=0 应 400：' + p0.raw.slice(0, 120))
    const s0 = await api('GET', '/api/admin/users?' + q({ size: 0 }), { token: adminToken })
    assert(s0.code === 400, 'size=0 应 400')
    const s51 = await api('GET', '/api/admin/users?' + q({ size: 51 }), { token: adminToken })
    assert(s51.code === 400, 'size=51 应 400')
    const s50 = await api('GET', '/api/admin/users?' + q({ page: 1, size: 50 }), { token: adminToken })
    assert(s50.code === 200 && s50.data.size === 50, 'size=50 应合法')
    const p2 = await api('GET', '/api/admin/users?' + q({ page: 2, size: 2 }), { token: adminToken })
    assert(p2.code === 200 && p2.data.page === 2 && p2.data.size === 2 && p2.data.records.length <= 2, 'page=2/size=2 回显不符')
    return { page0: p0.code, size0: s0.code, size51: s51.code, page2: p2.data.page }
  })

  await check('A06', '禁用→登录 403→列表反映（TC-UM-002）', async () => {
    const oldToken = custToken
    const r = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 0 } })
    assert(r.code === 200, '禁用应 200：' + r.raw.slice(0, 160))
    const li = await login(U1, PWD)
    assert(li.code === 403 && li.msg === '账号已被禁用，请联系管理员', '禁用后登录应 403 定稿文案：' + li.raw.slice(0, 160))
    const list = await api('GET', '/api/admin/users?' + q({ keyword: U1, size: 10 }), { token: adminToken })
    const me = list.data.records.find((x) => x.id === custId)
    assert(me && me.status === 0, '列表未反映禁用状态')
    // TC-UM-009 旧 token 24h 内仍有效（契约声明裁剪，如实记录不判缺陷）
    const me2 = await api('GET', '/api/auth/me', { token: oldToken })
    return { login403: li.msg, listStatus: me.status, oldTokenStillValid: me2.code === 200 }
  })

  await check('A07', '启用恢复→登录 200（TC-UM-003）', async () => {
    const r = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 1 } })
    assert(r.code === 200, '启用应 200：' + r.raw.slice(0, 160))
    const li = await login(U1, PWD)
    assert(li.code === 200 && li.data?.token, '启用后登录应恢复 200：' + li.raw.slice(0, 160))
    custToken = li.data.token
    const list = await api('GET', '/api/admin/users?' + q({ keyword: U1, size: 10 }), { token: adminToken })
    assert(list.data.records.find((x) => x.id === custId)?.status === 1, '列表未反映启用状态')
    return { login: 200 }
  })

  await check('A08', '守卫链按序：id 非法/404/管理员目标/幂等（TC-UM-004/005）', async () => {
    // ① id 非数字 / ≤0 → 400「用户ID非法」
    for (const bad of ['abc', '0', '-1']) {
      const r = await api('PUT', `/api/admin/users/${bad}/status`, { token: adminToken, body: { status: 0 } })
      assert(r.code === 400 && r.msg === '用户ID非法', `id=${bad} 应 400「用户ID非法」：` + r.raw.slice(0, 160))
    }
    // ② 不存在 → 404「用户不存在」
    const nf = await api('PUT', '/api/admin/users/999999/status', { token: adminToken, body: { status: 0 } })
    assert(nf.code === 404 && nf.msg === '用户不存在', '不存在应 404「用户不存在」：' + nf.raw.slice(0, 160))
    // ③ 管理员目标（他人 admin=1）禁用与启用均拒
    const ad1 = await api('PUT', '/api/admin/users/1/status', { token: adminToken, body: { status: 0 } })
    assert(ad1.code === 400 && ad1.msg === '管理员账号不可禁用', '禁用 admin 应 400：' + ad1.raw.slice(0, 160))
    const ad2 = await api('PUT', '/api/admin/users/1/status', { token: adminToken, body: { status: 1 } })
    assert(ad2.code === 400 && ad2.msg === '管理员账号不可禁用', '启用 admin 亦应 400：' + ad2.raw.slice(0, 160))
    // ③ 自身
    const self1 = await api('PUT', `/api/admin/users/${adminId}/status`, { token: adminToken, body: { status: 0 } })
    assert(self1.code === 400 && self1.msg === '管理员账号不可禁用', '自身禁用应 400：' + self1.raw.slice(0, 160))
    const self2 = await api('PUT', `/api/admin/users/${adminId}/status`, { token: adminToken, body: { status: 1 } })
    assert(self2.code === 400 && self2.msg === '管理员账号不可禁用', '自身启用亦应 400：' + self2.raw.slice(0, 160))
    // 管理员状态恒 1 + 仍可登录
    const admStatus = int(sql(`SELECT status FROM user WHERE id=1;`))
    assert(admStatus === 1, 'admin 状态应恒 1（实际 ' + admStatus + '）')
    assert((await login('admin', 'admin123')).code === 200, 'admin 被误禁后无法登录（P0）')
    // status 非法 400「状态值非法」（body 校验）
    for (const body of [{ status: 2 }, { status: -1 }, {}]) {
      const r = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body })
      assert(r.code === 400 && (r.msg || '').includes('状态值非法'), 'status 非法应 400：' + JSON.stringify(body) + ' → ' + r.raw.slice(0, 140))
    }
    // 非数字 status 属反序列化失败，仅断言 400（文案由框架兜底，契约未定稿）
    const rBadType = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 'x' } })
    assert(rBadType.code === 400, "status='x' 应 400：实际 " + rBadType.raw.slice(0, 140))
    // ④ 同状态幂等 200
    const idem1 = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 1 } })
    assert(idem1.code === 200, '顾客 status=1 再 PUT 1 应幂等 200')
    const dis = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 0 } })
    assert(dis.code === 200, '禁用应 200')
    const idem0 = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 0 } })
    assert(idem0.code === 200, 'status=0 再 PUT 0 应幂等 200')
    const en = await api('PUT', `/api/admin/users/${custId}/status`, { token: adminToken, body: { status: 1 } })
    assert(en.code === 200, '恢复启用应 200')
    return { invalidId: 400, notFound: 404, adminTarget: 400, self: 400, idempotent: true, adminStatus: admStatus }
  })

  await check('A09', '其他管理员样本禁用/启用均拒+登录仍可用（TC-UM-006）', async () => {
    const li = await login(UADM, 'admin123')
    assert(li.code === 200 && li.data?.token, 'SQL 管理员样本应可登录（密码同 admin123）')
    const d0 = await api('PUT', `/api/admin/users/${adminSampleId}/status`, { token: adminToken, body: { status: 0 } })
    assert(d0.code === 400 && d0.msg === '管理员账号不可禁用', '其他管理员禁用应 400：' + d0.raw.slice(0, 160))
    const d1 = await api('PUT', `/api/admin/users/${adminSampleId}/status`, { token: adminToken, body: { status: 1 } })
    assert(d1.code === 400 && d1.msg === '管理员账号不可禁用', '其他管理员启用应 400：' + d1.raw.slice(0, 160))
    assert(int(sql(`SELECT status FROM user WHERE id=${adminSampleId};`)) === 1, '管理员样本状态应恒 1')
    assert((await login(UADM, 'admin123')).code === 200, '管理员样本仍应可登录')
    // 样本不计入 userCount（口径实证）
    assert(S.customers() === S.users() - int(sql('SELECT COUNT(*) FROM user WHERE role=1;')), 'CUSTOMER 口径自检失败')
    return { login: 'ok', disabled: 400, enabled: 400 }
  })

  await check('A10', 'DELETE 不提供：探针仅记录+用户仍在（契约硬边界）', async () => {
    const probe = await api('DELETE', `/api/admin/users/${custId}`, { token: adminToken })
    const still = int(sql(`SELECT COUNT(*) FROM user WHERE id=${custId};`))
    assert(still === 1, 'DELETE 探针后用户不应被删（硬边界）')
    return { probeHttp: probe.http, probeCode: probe.code, probeMsg: probe.msg, stillExists: still }
  })

  await check('A11', 'id=284 主人账号：列表/筛选可见且零写操作（TC-UM-011 搜索段）', async () => {
    // 本脚本从未对 id=284 发任何 PUT/DELETE（代码级：所有写请求目标为 custId/adminSampleId/admin 自身）
    const r = await api('GET', '/api/admin/users?' + q({ keyword: 'user', size: 50 }), { token: adminToken })
    const rec = r.data.records.find((x) => x.id === 284)
    assert(rec && rec.username === 'user' && rec.nickname === '大鲸鱼', 'keyword=user 未命中主人账号')
    assert(rec.role === 'CUSTOMER' && rec.status === 1, '主人账号 role/status 异常')
    assert(orderIds284NeverTouched, '主人账号零写标记异常')
    const snap = S.id284()
    eq(snap, b0.id284, 'id=284 快照（窗口内）')
    return { found: true, role: rec.role, status: rec.status, snapshot: '一致' }
  })

  // ---------- S2/S3/S4 造数与统计对账 ----------
  await check('S2', 'SQL 造数订单（0/10/20/30/40 + 昨下单今支付反例）', async () => {
    const ADDR = JSON.stringify({
      receiverName: 'SOMSTEST-统计', receiverPhone: '13800138000', province: '广东省',
      city: '广州市', district: '天河区', detail: '统计路 1 号'
    })
    const rows = [
      [`${ORDER_PREFIX}00`, custId, 0, '11.11', 'NULL', 'NOW()'],   // 今日 待支付（不计销售额、计今日订单）
      [`${ORDER_PREFIX}10`, custId, 10, '22.22', 'NOW()', 'NOW()'], // 今日 已支付
      [`${ORDER_PREFIX}20`, custId, 20, '33.33', 'NOW()', 'NOW()'], // 今日 已发货
      [`${ORDER_PREFIX}30`, custId, 30, '44.44', 'NULL', 'NOW()'],  // 今日 已完成
      [`${ORDER_PREFIX}40`, custId, 40, '55.55', 'NULL', 'NOW()'],  // 今日 已取消（不计销售额、计今日订单）
      [`${ORDER_PREFIX}yx`, custId, 20, '66.66', 'NOW()', 'DATE_SUB(NOW(), INTERVAL 1 DAY)'] // 昨下单今支付：今日销售额不计、累计销售额计
    ]
    for (const [no, uid, st, amt, pay, created] of rows) {
      sql(`INSERT INTO orders (order_no,user_id,status,total_amount,address_snapshot,remark,pay_time,created_at) VALUES ('${no}',${uid},${st},${amt},'${ADDR}','SOMSTEST-STAT',${pay},${created});`)
      insertedOrderNos.push(no)
    }
    const c = int(sql(`SELECT COUNT(*) FROM orders WHERE order_no LIKE '${ORDER_PREFIX}%';`))
    assert(c === 6, '造数订单数量不符：' + c)
    return { inserted: 6, orderNos: insertedOrderNos }
  })

  await check('S3', '统计七字段造数同时点对账（API↔SQL 全等，TC-STAT-008）', async () => {
    const sqlData = statsSql()
    const r = await api('GET', '/api/admin/stats/overview', { token: adminToken })
    assert(r.code === 200, '统计接口失败：' + r.raw.slice(0, 200))
    eqStats(statsApi(r.data), sqlData, '造数对账')
    // 口径实证：今日销售额只计 {10,20,30}；待支付/已取消不计
    const todayAll = num(sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= CURDATE();'))
    const excluded = num(sql('SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at >= CURDATE() AND status IN (0,40);'))
    assert(Math.abs(sqlData.todaySales - (todayAll - excluded)) < 0.001, '今日销售额状态集口径不符')
    // statusDistribution 固定 5 项按码升序 + 中文名逐字（契约 §2.1）
    const distArr = r.data.statusDistribution
    eq(distArr.map((x) => Number(x.status)), [0, 10, 20, 30, 40], '分布码升序')
    eq(distArr.map((x) => x.statusName), ['待支付', '已支付', '已发货', '已完成', '已取消'], '分布中文名')
    return { api: statsApi(r.data), sql: sqlData, todayAll, excluded }
  })

  await check('S4', '时间轴反例：昨下单今支付不计今日销售额、计累计（契约 §2.1 定稿）', async () => {
    const r = await api('GET', '/api/admin/stats/overview', { token: adminToken })
    const a = statsApi(r.data)
    const ys = num(sql(`SELECT total_amount FROM orders WHERE order_no='${ORDER_PREFIX}yx';`))
    const past = num(sql(`SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE status IN (10,20,30) AND created_at < CURDATE();`))
    assert(Math.abs(past - ys) < 0.001, `跨日反例 SQL 自检失败：past=${past} ys=${ys}`)
    assert(Math.abs(a.totalSales - a.todaySales - past) < 0.001, 'totalSales 应含跨日反例（total-today=past）：' +
      JSON.stringify({ total: a.totalSales, today: a.todaySales, past }))
    assert(Math.abs(a.todaySales - (num(sql(`SELECT COALESCE(SUM(total_amount),0) FROM orders WHERE created_at>=CURDATE() AND status IN (10,20,30);`)))) < 0.001, '今日销售额不符')
    return { todaySales: a.todaySales, totalSales: a.totalSales, crossDayPaid: ys, pastSales: past }
  })

  await check('S5', 'userCount 仅 CUSTOMER（不含管理员）/productCount 含下架（契约 §2.1）', async () => {
    const r = await api('GET', '/api/admin/stats/overview', { token: adminToken })
    const a = statsApi(r.data)
    assert(a.userCount === S.customers(), `userCount 应=SQL role=0 动态值：${a.userCount}/${S.customers()}`)
    const role1 = int(sql('SELECT COUNT(*) FROM user WHERE role=1;'))
    assert(a.userCount !== S.users(), 'userCount 不应等于总用户数（管理员样本/种子 admin 不计入）')
    assert(S.users() === a.userCount + role1, '总用户数口径自检失败')
    assert(a.productCount === S.products(), `productCount 应=全部商品（含下架）：${a.productCount}/${S.products()}`)
    assert(int(sql(`SELECT COUNT(*) FROM product WHERE status=0;`)) >= 1, '下架商品样本应在位（productCount 含下架实证）')
    return { userCount: a.userCount, role1, totalUsers: S.users(), productCount: a.productCount }
  })

  // ---------- 清理 + 清理后复对照 ----------
  let cleanupRows = []
  await check('C1', '级联清理（仅 SOMSTEST 双前缀+本窗口订单前缀）', async () => {
    cleanupRows = await cleanup()
    const residue = { users: S.somstestUsers(), products: S.somstestProducts(), categories: S.somstestCategories(), orders: S.somstestOrders() }
    eq(residue, { users: 0, products: 0, categories: 0, orders: 0 }, 'SOMSTEST 残留')
    return { cleanupRows: cleanupRows.map(([k]) => k), residue }
  })

  await check('S6', '清理后统计复归动态基线（TC-STAT-010）', async () => {
    const r = await api('GET', '/api/admin/stats/overview', { token: adminToken })
    const a = statsApi(r.data)
    const sqlNow = statsSql()
    eqStats(a, sqlNow, '清理后复对照')
    eq(a.todayOrderCount, 0, 'todayOrderCount 复归 0')
    eq(a.todaySales, 0, 'todaySales 复归 0')
    eq(a.totalOrderCount, 0, 'totalOrderCount 复归 0')
    eq(a.totalSales, 0, 'totalSales 复归 0')
    eq(a.statusDistribution.map((x) => x.count), [0, 0, 0, 0, 0], '分布复归全 0')
    eq(a.productCount, b0.products, 'productCount 复归基线')
    eq(a.userCount, b0.customers, 'userCount 复归动态基线')
    return { api: a, sql: sqlNow }
  })

  await check('C2', '窗口末基线三重复核 + id=284 完整性（SM4-D01/TC-UM-011 收尾）', async () => {
    const b1 = snapshot()
    // 动态基线：非 SOMSTEST 数据零变化（窗口初 b0 对比；窗口内用户/商品/地址等应完全一致）
    for (const k of ['users', 'customers', 'categories', 'products', 'addresses', 'orders', 'orderItems', 'cartItems', 'validHash']) {
      assert(b1[k] === b0[k], `基线 ${k} 未复原：窗口初=${b0[k]} 窗口末=${b1[k]}`)
    }
    assert(b1.stocks === SEED_STOCKS, `种子库存原值不符：${b1.stocks}`)
    eq(b1.id284, b0.id284, '主人账号 id=284 完整性（username/nickname/role/status/哈希）')
    assert(b1.id284.includes('|user|大鲸鱼|0|1|'), '主人账号 id=284 内容异常')
    assert(b1.somstestUsers === 0 && b1.somstestProducts === 0 && b1.somstestOrders === 0, '清理后仍有 SOMSTEST 残留')
    return { b0, b1 }
  })

  const pass = results.filter((r) => r.pass).length
  const fail = results.length - pass
  const summary = {
    dq: DQ, kind: '阶段五集成-阶段四接口', base: BASE, run: RUN, user: U1, custId, adminSampleId, insertedProductId,
    time: new Date().toISOString(), total: results.length, pass, fail, b0, results, cleanupRows
  }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ JSON：${OUT} ===`)
  setTimeout(() => process.exit(fail === 0 ? 0 : 1), 800)
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.stack || e.message || e) })
  try { await cleanup() } catch {}
  const pass = results.filter((r) => r.pass).length
  writeFileSync(OUT, JSON.stringify({ dq: DQ, kind: '阶段五集成-阶段四接口', fatal: true, total: results.length, pass, fail: results.length - pass, results }, null, 2), 'utf8')
  setTimeout(() => process.exit(1), 500)
}
