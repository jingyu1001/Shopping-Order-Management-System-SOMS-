// ============================================================
// SOMS 阶段五 · 全系统集成测试 — 阶段二接口回归（认证/商品/分类/个人中心/改密）
// 由阶段二 API 脚本（36KB，35 项）适配动态基线后复用：基线 2→3 用户、哈希 2→3、id=284 主人账号保护（零写+前后快照）。
// 依据：阶段五集成测试任务单、阶段二接口契约 v1.0（含 CR-07/O-03）、阶段二测试计划 v0.5
// 铁律：仅在 resource-mgr-2 批准 DQ 窗口内执行；前置：8080 后端已启动（阶段五 jar）。
// 用法：node 阶段五_后端集成_阶段二接口.mjs --dq DQ-xxxxxxxx-xxxx [--base http://127.0.0.1:8080] [--out 结果.json]
// 数据纪律：SOMSTEST_ 用户名/SOMSTEST- 其他前缀；3/4 位纯边界用窗口唯一临时标记 T3/T4（阶段二 lead 已批方案，
//           阶段五 DQ 申请中已列明）；禁用账号/购物车行用 SQL 仅构造 SOMSTEST 关联行；结束全部清理+动态基线断言。
//           id=284「大鲸鱼」永不删除/禁用/修改、不纳入清理。
// ============================================================
import { execFileSync } from 'node:child_process'
import { createHmac, randomBytes } from 'node:crypto'
import { readFileSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, join } from 'node:path'

const argv = process.argv.slice(2)
const arg = (k, d) => { const i = argv.indexOf(k); return i >= 0 ? argv[i + 1] : d }
const DQ = arg('--dq', '')
if (!/^DQ-\d{8}-\d{4}$/.test(DQ)) { console.error('缺少合法 --dq 批准编号，未获批准不得执行！'); process.exit(2) }
const BASE = arg('--base', 'http://127.0.0.1:8080')
const HERE = dirname(fileURLToPath(import.meta.url))
const WS = arg('--ws', join(HERE, '..', '..', '..'))
const OUT = arg('--out', join(WS, 'docs', 'test', 'reports', `阶段五后端集成_阶段二接口结果-${DQ}.json`))
const MYSQL = 'C:\\mysql\\mysql-8.0.44\\bin\\mysql.exe'
const YML = join(WS, 'backend', 'src', 'main', 'resources', 'application.yml')

const results = []
const tempMarkers = []   // 3/4 位纯边界临时标记（lead 批准方案，日志留痕）
const created = { users: [], categories: [], products: [] }
let adminToken = '', custToken = '', custId = null
const RUN = randomBytes(2).toString('hex')  // 窗口唯一标记后缀

function record(id, name, pass, detail) {
  results.push({ id, name, pass, detail })
  console.log(`${pass ? '[PASS]' : '[FAIL]'} ${id} ${name}${pass ? '' : ' — ' + JSON.stringify(detail).slice(0, 400)}`)
}
async function check(id, name, fn) {
  try { const d = await fn(); record(id, name, true, d) } catch (e) { record(id, name, false, { error: String(e.message || e) }) }
}
function assert(c, msg) { if (!c) throw new Error(msg) }
async function api(method, path, { body, token } = {}) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const r = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  const text = await r.text()
  let j = null; try { j = JSON.parse(text) } catch {}
  return { http: r.status, code: j?.code, msg: j?.msg, data: j?.data, raw: text }
}
function sql(query) {
  return execFileSync(MYSQL, ['--host=127.0.0.1', '--user=root', '--password=123456', '--default-character-set=utf8mb4', '-N', '-B', '-e', query], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
}
// ---- JWT 自签（契约 §0.1：HS256，claims sub/username/role/iat/exp）----
const ymlText = readFileSync(YML, 'utf8')
const secretMatch = ymlText.match(/secret:\s*\$\{SOMS_JWT_SECRET:([^}]+)\}/)
const SECRET = process.env.SOMS_JWT_SECRET || (secretMatch ? secretMatch[1] : null)
const b64u = (buf) => Buffer.from(buf).toString('base64url')
function signJwt(claims, secret = SECRET) {
  const key = Buffer.from(secret, 'base64')
  const h = b64u(JSON.stringify({ alg: 'HS256', typ: 'JWT' }))
  const p = b64u(JSON.stringify(claims))
  const sig = createHmac('sha256', key).update(`${h}.${p}`).digest('base64url')
  return `${h}.${p}.${sig}`
}
const now = () => Math.floor(Date.now() / 1000)
const P = 'SOMSTEST_'
const reg = (username, password = 'test123456', extra = {}) =>
  api('POST', '/api/auth/register', { body: { username, password, confirmPassword: password, ...extra } })
const login = (username, password = 'test123456') => api('POST', '/api/auth/login', { body: { username, password } })

try {
  console.log(`=== SOMS 阶段二后端 API 测试 ｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // ---- ST-06 密钥静态断言（R-02 移交项）----
  await check('ST-06', 'jwt.secret 正式密钥', async () => {
    assert(secretMatch, 'yml 缺少 ${SOMS_JWT_SECRET:...} 结构')
    assert(SECRET && SECRET.length >= 32, '密钥长度 <32')
    assert(!/PLACEHOLDER/i.test(SECRET), '仍为占位密钥')
    assert(ymlText.includes('实训开发密钥，仅供本地实训；生产环境必须更换，经环境变量 SOMS_JWT_SECRET 注入，真实密钥不得入库'), '注释口径与契约不符')
    assert(/expire-seconds:\s*86400/.test(ymlText), 'expire-seconds 非 86400')
    return { len: SECRET.length, envOverride: true }
  })

  // ---- 前置：admin 登录 + 动态基线（阶段五集成：3/4/8/1/0/0/0 + 种子库存原值 + id=284 保护） ----
  const al = await login('admin', 'admin123')
  assert(al.code === 200 && al.data?.user?.role === 'ADMIN', 'admin 登录失败：' + al.raw)
  adminToken = al.data.token
  const base0 = sql("SELECT (SELECT COUNT(*) FROM soms.user),(SELECT COUNT(*) FROM soms.category),(SELECT COUNT(*) FROM soms.product),(SELECT COUNT(*) FROM soms.address),(SELECT COUNT(*) FROM soms.cart_item),(SELECT COUNT(*) FROM soms.orders),(SELECT COUNT(*) FROM soms.order_item);")
  const base0Str = base0.split('\t').join(',')
  const stocks0 = sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM soms.product WHERE id<=8;')
  const id284_0 = sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM soms.user WHERE id=284;")
  record('BASE0', '窗口初动态基线', true, { counts: base0Str, stocks: stocks0, id284: id284_0.slice(0, 40) })
  assert(base0Str === '3,4,8,1,0,0,0', '前置基线不符：' + base0Str)
  assert(stocks0 === '100,50,200,300,150,80,500,120', '前置种子库存非原值：' + stocks0)
  assert(id284_0.includes('|user|大鲸鱼|0|1|'), '主人账号 id=284 基线异常：' + id284_0.slice(0, 60))

  // ---- TC-REG 注册 ----
  await check('TC-REG-001/002', '用户名 3 位拒/4 位过（临时标记，lead 批准方案）', async () => {
    const m3 = 'T3' + RUN.slice(0, 1), m4 = 'T4' + RUN.slice(0, 2)
    tempMarkers.push(m3, m4)
    const r3 = await reg(m3); assert(r3.code === 400, '3 位未拒：' + r3.raw)
    const r4 = await reg(m4); assert(r4.code === 200 && r4.data?.userId, '4 位未过：' + r4.raw)
    created.users.push(m4)
    return { m3, r3: r3.code, m4, r4: r4.code, msg3: r3.msg }
  })
  await check('TC-REG-003/004', '用户名 20 位过/21 位拒', async () => {
    const u20 = P + 'a'.repeat(11), u21 = P + 'a'.repeat(12)
    const r20 = await reg(u20); assert(r20.code === 200, '20 位未过：' + r20.raw); created.users.push(u20)
    const r21 = await reg(u21); assert(r21.code === 400, '21 位未拒')
    return { u20: r20.code, u21: r21.code }
  })
  await check('TC-REG-005/006', '非法字符/空拒', async () => {
    const bad = [P + 'a-b', P + '中文', P + 'a b', '']
    const codes = []
    for (const u of bad) { const r = await reg(u); codes.push(r.code); assert(r.code === 400, `未拒 ${u}`) }
    return codes
  })
  await check('TC-REG-007', '重复用户名 400 定稿文案', async () => {
    const u = P + 'dup' + RUN
    const r1 = await reg(u); assert(r1.code === 200, '首注册失败'); created.users.push(u)
    const r2 = await reg(u); assert(r2.code === 400 && r2.msg === '用户名已被注册', '重复文案不符：' + r2.raw)
    const cnt = sql(`SELECT COUNT(*) FROM soms.user WHERE username='${u}';`)
    assert(cnt === '1', '产生了重复行')
    return { msg: r2.msg, cnt }
  })
  await check('TC-REG-008/009/010/011', '密码 5/6/20/21+首尾空白+confirm 不一致/缺失', async () => {
    const u = P + 'pwd' + RUN
    const r5 = await reg(u, '12345'); assert(r5.code === 400, '5 位未拒')
    const r21 = await reg(u, '1'.repeat(21)); assert(r21.code === 400, '21 位未拒')
    const rws = await reg(u, ' abc123 '); assert(rws.code === 400 && rws.msg === '密码不能包含首尾空白', '首尾空白文案不符：' + rws.raw)
    const rmis = await api('POST', '/api/auth/register', { body: { username: u, password: 'abc123456', confirmPassword: 'xyz123456' } })
    assert(rmis.code === 400 && rmis.msg === '两次输入的密码不一致', '不一致文案不符：' + rmis.raw)
    const rmiss = await api('POST', '/api/auth/register', { body: { username: u, password: 'abc123456' } })
    assert(rmiss.code === 400, 'confirmPassword 缺失未拒')
    const r6 = await reg(u, '123456'); assert(r6.code === 200, '6 位未过'); created.users.push(u)
    const u20p = P + 'p20' + RUN
    const r20 = await reg(u20p, '1'.repeat(20)); assert(r20.code === 200, '密码 20 位未过'); created.users.push(u20p)
    return { r5: r5.code, r21: r21.code, rws: rws.msg, rmis: rmis.msg, r6: r6.code, r20: r20.code }
  })
  await check('TC-REG-012', '昵称缺省取 username/30 过/31 拒', async () => {
    const u1 = P + 'nk1' + RUN, u2 = P + 'nk2' + RUN, u3 = P + 'nk3' + RUN
    const r1 = await reg(u1); assert(r1.code === 200); created.users.push(u1)
    const nick = sql(`SELECT nickname FROM soms.user WHERE username='${u1}';`)
    assert(nick === u1, '昵称缺省未取 username：' + nick)
    const r2 = await reg(u2, 'test123456', { nickname: '测'.repeat(30) }); assert(r2.code === 200, '30 字未过'); created.users.push(u2)
    const r3 = await reg(u3, 'test123456', { nickname: '测'.repeat(31) }); assert(r3.code === 400, '31 字未拒')
    return { defaultNick: nick, r2: r2.code, r3: r3.code }
  })
  await check('TC-REG-013/014', '注入串/超长安全失败', async () => {
    const r1 = await reg(P + "' OR '1'='1"); assert(r1.code === 400, '注入用户名未拒')
    const r2 = await reg(P + 'inj' + RUN, "' OR '1'='1' --"); assert(r2.code === 400 || r2.code === 200, '注入密码异常响应')
    if (r2.code === 200) created.users.push(P + 'inj' + RUN)  // 密码为合法长度字符串时注册成功属预期（BCrypt 处理），无注入效果
    const r3 = await reg(P + 'x'.repeat(1000)); assert(r3.code === 400, '超长未拒')
    const tbl = sql("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='soms';")
    assert(tbl === '7', '库结构被注入改变')
    return { r1: r1.code, r2: r2.code, r3: r3.code, tables: tbl }
  })

  // ---- TC-LOGIN 登录 ----
  const mainUser = P + 'main' + RUN
  await check('TC-REG-015+TC-LOGIN-001', '注册→登录闭环+claims/expiresIn', async () => {
    const r = await reg(mainUser, 'test123456', { nickname: '测试同学' }); assert(r.code === 200 && !r.data?.token, '注册发了 token'); created.users.push(mainUser)
    custId = r.data.userId
    const l = await login(mainUser); assert(l.code === 200, '登录失败：' + l.raw)
    custToken = l.data.token
    assert(l.data.expiresIn === 86400, 'expiresIn 非 86400')
    assert(l.data.user.role === 'CUSTOMER' && l.data.user.nickname === '测试同学', 'user 字段不符')
    const [h, p] = custToken.split('.')
    const claims = JSON.parse(Buffer.from(p, 'base64url').toString())
    assert(claims.sub === String(custId) && claims.username === mainUser && claims.role === 'CUSTOMER', 'claims 不符')
    assert(claims.exp - claims.iat === 86400, 'exp-iat 非 86400')
    return { expiresIn: l.data.expiresIn, claims: { sub: claims.sub, role: claims.role, ttl: claims.exp - claims.iat } }
  })
  await check('TC-LOGIN-002/003', '防枚举统一文案', async () => {
    const r1 = await login(mainUser, 'wrongpass1')
    const r2 = await login(P + 'nouser' + RUN)
    assert(r1.code === 400 && r1.msg === '用户名或密码错误', '错密码文案不符：' + r1.raw)
    assert(r2.code === 400 && r2.msg === '用户名或密码错误', '不存在用户文案不符：' + r2.raw)
    return { wrong: r1.msg, nouser: r2.msg }
  })
  await check('TC-LOGIN-004', '格式非法 400', async () => {
    const r1 = await login('ab', 'test123456'); assert(r1.code === 400, '3 位用户名未拒')
    const r2 = await login(mainUser, '123'); assert(r2.code === 400, '短密码未拒')
    return [r1.code, r2.code]
  })
  await check('TC-LOGIN-005/006', '禁用账号：正确密码 403/错误密码 400（SQL 构造 SOMSTEST_ 行）', async () => {
    const u = P + 'dis' + RUN
    const r = await reg(u); assert(r.code === 200); created.users.push(u)
    sql(`UPDATE soms.user SET status=0 WHERE username='${u}';`)
    const r1 = await login(u); assert(r1.code === 403 && r1.msg === '账号已被禁用，请联系管理员', '禁用文案不符：' + r1.raw)
    const r2 = await login(u, 'wrongpass1'); assert(r2.code === 400 && r2.msg === '用户名或密码错误', '禁用+错密码应 400 不泄露禁用：' + r2.raw)
    sql(`UPDATE soms.user SET status=1 WHERE username='${u}';`)
    return { disabled: r1.msg, disabledWrongPwd: r2.code }
  })
  await check('TC-LOGIN-008/009/010', 'token 缺失/伪造/提权/过期 401', async () => {
    const r0 = await api('GET', '/api/auth/me'); assert(r0.code === 401 && r0.msg === '登录已失效，请重新登录', '缺失文案不符')
    const r1 = await api('GET', '/api/auth/me', { token: 'garbage.token.here' }); assert(r1.code === 401, '乱串未 401')
    const [h, p, s] = custToken.split('.')
    const claims = JSON.parse(Buffer.from(p, 'base64url').toString())
    const escalated = `${h}.${b64u(JSON.stringify({ ...claims, role: 'ADMIN' }))}.${s}`
    const r2 = await api('GET', '/api/auth/me', { token: escalated }); assert(r2.code === 401, '改 claims 未 401')
    const wrongKey = signJwt({ ...claims, role: 'ADMIN' }, randomBytes(32).toString('base64'))
    const r3 = await api('GET', '/api/auth/me', { token: wrongKey }); assert(r3.code === 401, '错密钥签名未 401')
    const expired = signJwt({ sub: String(custId), username: mainUser, role: 'CUSTOMER', iat: now() - 7200, exp: now() - 3600 })
    const r4 = await api('GET', '/api/auth/me', { token: expired }); assert(r4.code === 401 && r4.msg === '登录已失效，请重新登录', '过期未 401')
    const r5 = await api('GET', '/api/admin/categories', { token: expired }); assert(r5.code === 401, '过期访问 admin 未 401')
    return { missing: r0.code, garbage: r1.code, escalated: r2.code, wrongKey: r3.code, expired: r4.code }
  })
  await check('TC-LOGIN-014/015/016', 'ADMIN 登录/me 字段/白名单/用户已删 401', async () => {
    assert(al.data.user.role === 'ADMIN', 'admin role 非字符串 ADMIN')
    const me = await api('GET', '/api/auth/me', { token: custToken })
    assert(me.code === 200 && me.data.username === mainUser && 'phone' in me.data && 'email' in me.data && me.data.createdAt, 'me 字段不全')
    assert(!JSON.stringify(me.data).includes('passwordHash') && !JSON.stringify(me.data).includes('$2a$'), 'me 泄露哈希')
    const wl = ['/api/health', '/api/db-check', '/api/categories', '/api/products']
    for (const p of wl) { const r = await api('GET', p); assert(r.code === 200, `白名单 ${p} 不通`) }
    const u = P + 'del' + RUN
    const r = await reg(u); created.users.push(u)
    const l = await login(u)
    sql(`DELETE FROM soms.user WHERE username='${u}';`)
    created.users = created.users.filter((x) => x !== u)
    const me2 = await api('GET', '/api/auth/me', { token: l.data.token })
    assert(me2.code === 401 && me2.msg === '登录已失效，请重新登录', '已删用户 me 未 401')
    return { adminRole: al.data.user.role, meFields: Object.keys(me.data), whitelist: wl.length, deletedMe: me2.code }
  })

  // ---- TC-PROD 商品公开 ----
  await check('TC-PROD-001/002', '分页边界与正确性', async () => {
    for (const q of ['page=0', 'page=-1', 'size=0', 'size=51', 'size=-1']) {
      const r = await api('GET', `/api/products?${q}`); assert(r.code === 400, `${q} 未 400：` + r.raw)
    }
    const r = await api('GET', '/api/products?page=1&size=4')
    assert(r.code === 200 && r.data.records.length === 4 && r.data.total === 8 && r.data.page === 1 && r.data.size === 4, '分页结构不符')
    const r2 = await api('GET', '/api/products?page=99&size=12')
    assert(r2.code === 200 && r2.data.records.length === 0 && r2.data.total === 8, '超总页应空 records')
    const ids = r.data.records.map((x) => x.id)
    const sorted = [...ids].sort((a, b) => b - a)
    assert(JSON.stringify(ids) === JSON.stringify(sorted), 'id 降序不符（createdAt 同秒时 id 降序）')
    return { bounds400: 5, page1: r.data.total, overPage: r2.data.records.length }
  })
  await check('TC-PROD-004/005', 'keyword 边界/分类不存在容错', async () => {
    const r50 = await api('GET', '/api/products?keyword=' + encodeURIComponent('测'.repeat(50))); assert(r50.code === 200, '50 字未过')
    const r51 = await api('GET', '/api/products?keyword=' + encodeURIComponent('测'.repeat(51))); assert(r51.code === 400 && r51.msg === '搜索关键词不能超过50个字符', '51 字文案不符')
    const rEmpty = await api('GET', '/api/products?keyword=' + encodeURIComponent('   ')); assert(rEmpty.code === 200 && rEmpty.data.total === 8, '空串应不筛选')
    const rCat = await api('GET', '/api/products?categoryId=99999'); assert(rCat.code === 200 && rCat.data.records.length === 0, '不存在分类应空 records 不报错')
    return { r50: r50.code, r51: r51.msg, empty: rEmpty.data.total, badCat: rCat.code }
  })
  // CR-07 转义专用商品（名字含字面 %/_）
  const pctName = `SOMSTEST-折扣50%${RUN}`, undName = `SOMSTEST-下划线_${RUN}`
  await check('TC-PROD-003（CR-07）', '通配符字面转义', async () => {
    const c1 = await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: 1, name: pctName, price: 9.9, stock: 1 } })
    const c2 = await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: 1, name: undName, price: 9.9, stock: 1 } })
    assert(c1.code === 200 && c2.code === 200, '构造商品失败')
    created.products.push(c1.data.id, c2.data.id)
    const rp = await api('GET', '/api/products?keyword=' + encodeURIComponent('%'))
    assert(rp.code === 200 && rp.data.total === 1 && rp.data.records[0].name === pctName, '搜 % 应仅字面命中 1 条：' + JSON.stringify(rp.data))
    const ru = await api('GET', '/api/products?keyword=' + encodeURIComponent('_'))
    assert(ru.code === 200 && ru.data.total === 1 && ru.data.records[0].name === undName, '搜 _ 应仅字面命中 1 条')
    const rc = await api('GET', '/api/products?keyword=' + encodeURIComponent('50%'))
    assert(rc.code === 200 && rc.data.total === 1, '组合 50% 字面匹配不符')
    const ra = await api('GET', '/api/admin/products?keyword=' + encodeURIComponent('%'), { token: adminToken })
    assert(ra.code === 200 && ra.data.records.every((x) => x.name.includes('%')), '后台转义不符')
    return { pct: rp.data.total, und: ru.data.total, combo: rc.data.total, admin: ra.data.records.length }
  })
  await check('TC-PROD-006/007+TC-ADM-007', '下架公开 404/管理员可查/id 非法', async () => {
    const id = created.products[0]
    const down = await api('PUT', `/api/admin/products/${id}/status`, { token: adminToken, body: { status: 0 } })
    assert(down.code === 200, '下架失败')
    const pub = await api('GET', `/api/products/${id}`)
    assert(pub.code === 404 && pub.msg === '商品不存在或已下架', '下架公开详情文案不符：' + pub.raw)
    const adm = await api('GET', `/api/admin/products/${id}`, { token: adminToken })
    assert(adm.code === 200 && adm.data.status === 0 && 'description' in adm.data, '管理员详情应可查下架含 description')
    const bad = await api('GET', '/api/products/abc'); assert(bad.code === 400 && bad.msg === '商品ID非法', '非法 id 文案不符')
    const zero = await api('GET', '/api/products/0'); assert(zero.code === 400, 'id=0 未 400')
    const nf = await api('GET', '/api/products/999999'); assert(nf.code === 404 && nf.msg === '商品不存在或已下架', '不存在 404 文案不符')
    const up = await api('PUT', `/api/admin/products/${id}/status`, { token: adminToken, body: { status: 1 } })
    assert(up.code === 200, '上架恢复失败')
    return { publicDown: pub.msg, adminDown: adm.code, badId: bad.msg, notFound: nf.code }
  })
  await check('TC-PROD-010/011', '种子一致性（CR-04）与字段契约', async () => {
    const r = await api('GET', '/api/products?size=50')
    const seeds = r.data.records.filter((x) => x.id <= 8)
    assert(seeds.length === 8, '种子商品数不符')
    const p4 = seeds.find((x) => x.id === 4)
    assert(p4.name === '简约运动水壶 750ml' && Number(p4.price) === 59.9, 'CR-04 文案/价格不符')
    const el = seeds[0]
    for (const k of ['id', 'name', 'price', 'stock', 'imageUrl', 'categoryId', 'categoryName', 'createdAt']) assert(k in el, '列表缺字段 ' + k)
    assert(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(el.createdAt), '时间格式不符')
    const det = await api('GET', '/api/products/1')
    assert(det.data.status === 1 && 'description' in det.data && 'updatedAt' in det.data, '详情字段不符')
    const cats = await api('GET', '/api/categories')
    assert(cats.data.length === 4 && cats.data[0].name === '数码电子', '分类排序不符')
    return { seeds: seeds.length, p4: p4.name, catOrder: cats.data.map((c) => c.name) }
  })

  // ---- TC-ADM 后台 ----
  await check('TC-ADM-009', '越权 403/401 定稿文案', async () => {
    const r1 = await api('GET', '/api/admin/categories', { token: custToken })
    assert(r1.code === 403 && r1.msg === '无管理员权限', '顾客 403 文案不符：' + r1.raw)
    const r2 = await api('GET', '/api/admin/products'); assert(r2.code === 401, '无 token 未 401')
    const r3 = await api('POST', '/api/admin/categories', { token: custToken, body: { name: P + 'x' } }); assert(r3.code === 403, '顾客写未 403')
    return { customer: r1.msg, noToken: r2.code, customerWrite: r3.code }
  })
  await check('TC-ADM-002', '分类 CRUD/重名/边界/404', async () => {
    const name = `SOMSTEST-分类${RUN}`
    const c = await api('POST', '/api/admin/categories', { token: adminToken, body: { name, sortOrder: 99 } })
    assert(c.code === 200 && c.data.id, '新增失败'); created.categories.push(c.data.id)
    const dup = await api('POST', '/api/admin/categories', { token: adminToken, body: { name } })
    assert(dup.code === 400 && dup.msg === '分类名已存在', '重名文案不符')
    const long = await api('POST', '/api/admin/categories', { token: adminToken, body: { name: '测'.repeat(31) } })
    assert(long.code === 400, '31 字未拒')
    const sort = await api('POST', '/api/admin/categories', { token: adminToken, body: { name: name + 'B', sortOrder: 10000 } })
    assert(sort.code === 400, 'sortOrder 10000 未拒')
    const upd = await api('PUT', `/api/admin/categories/${c.data.id}`, { token: adminToken, body: { name: name + '改', sortOrder: 5 } })
    assert(upd.code === 200 && upd.data.name === name + '改', '编辑失败')
    const self = await api('PUT', `/api/admin/categories/${c.data.id}`, { token: adminToken, body: { name: name + '改' } })
    assert(self.code === 200, '重名查重未排除自身')
    const nf = await api('PUT', '/api/admin/categories/999999', { token: adminToken, body: { name: name + 'X' } })
    assert(nf.code === 404 && nf.msg === '分类不存在', '404 文案不符')
    return { crud: true, dup: dup.msg, selfRename: self.code }
  })
  await check('TC-ADM-001', '分类删除引用拦截（含下架商品）', async () => {
    const catId = created.categories[0]
    const pid = created.products[0]
    await api('PUT', `/api/admin/products/${pid}`, { token: adminToken, body: { categoryId: catId, name: pctName, price: 9.9, stock: 1, status: 0 } })
    const del = await api('DELETE', `/api/admin/categories/${catId}`, { token: adminToken })
    assert(del.code === 400 && del.msg === '该分类下存在商品，无法删除，请先移除或转移商品', '引用拦截文案不符：' + del.raw)
    const list = await api('GET', '/api/admin/categories', { token: adminToken })
    const row = list.data.find((x) => x.id === catId)
    assert(row.productCount >= 1, 'productCount 应含下架商品')
    await api('PUT', `/api/admin/products/${pid}`, { token: adminToken, body: { categoryId: 1, name: pctName, price: 9.9, stock: 1, status: 1 } })
    return { blocked: del.msg, productCount: row.productCount }
  })
  await check('TC-ADM-003/004/010', '价格/库存/字段边界', async () => {
    const mk = (extra) => api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: 1, name: `SOMSTEST-边界${RUN}`, price: 9.9, stock: 1, ...extra } })
    const p0 = await mk({ price: 0 }); assert(p0.code === 400 && p0.msg === '价格必须大于0', 'price=0 应 400：' + p0.raw)
    const pn = await mk({ price: -1 }); assert(pn.code === 400, '负价未拒')
    const pm = await mk({ price: 100000000 }); assert(pm.code === 400, '超上界未拒')
    const pd = await mk({ price: 9.999 }); assert(pd.code === 400, '3 位小数未拒')
    const sn = await mk({ stock: -1 }); assert(sn.code === 400 && sn.msg === '库存不能为负数', '负库存文案不符')
    const s0 = await mk({ stock: 0 }); assert(s0.code === 200, 'stock=0 应允许'); created.products.push(s0.data.id)
    const nm = await mk({ name: '测'.repeat(101) }); assert(nm.code === 400, '名 101 未拒')
    const ds = await mk({ description: '测'.repeat(2001) }); assert(ds.code === 400, '描述 2001 未拒')
    const im = await mk({ imageUrl: 'x'.repeat(256) }); assert(im.code === 400, 'imageUrl 256 未拒')
    const nc = await mk({ categoryId: 999999 }); assert(nc.code === 400 && nc.msg === '所选分类不存在', '分类不存在文案不符')
    const ok = await mk({ price: 99999999.99 }); assert(ok.code === 200, '上界内应过'); created.products.push(ok.data.id)
    return { p0: p0.msg, sn: sn.msg, nc: nc.msg, maxPrice: ok.code }
  })
  await check('TC-ADM-006', 'status 幂等/非法值', async () => {
    const id = created.products[0]
    const cur = await api('GET', `/api/admin/products/${id}`, { token: adminToken })
    const same = await api('PUT', `/api/admin/products/${id}/status`, { token: adminToken, body: { status: cur.data.status } })
    assert(same.code === 200, '同状态应幂等 200 不报 409：' + same.raw)
    const bad = await api('PUT', `/api/admin/products/${id}/status`, { token: adminToken, body: { status: 2 } })
    assert(bad.code === 400 && bad.msg === '状态值非法', '非法状态文案不符')
    const nf = await api('PUT', '/api/admin/products/999999/status', { token: adminToken, body: { status: 1 } })
    assert(nf.code === 404 && nf.msg === '商品不存在', 'status 404 文案不符')
    return { idempotent: same.code, invalid: bad.msg, nf: nf.code }
  })
  await check('TC-ADM-012', 'PUT 全量更新缺省语义', async () => {
    const c = await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: 1, name: `SOMSTEST-全量${RUN}`, price: 5.5, stock: 2, description: '原描述', imageUrl: '/assets/products/cup.jpg', status: 0 } })
    assert(c.code === 200); created.products.push(c.data.id)
    const upd = await api('PUT', `/api/admin/products/${c.data.id}`, { token: adminToken, body: { categoryId: 1, name: `SOMSTEST-全量${RUN}改`, price: 6.6, stock: 3 } })
    assert(upd.code === 200, 'PUT 失败')
    assert(upd.data.description === null, 'description 未置 null：' + JSON.stringify(upd.data.description))
    assert(upd.data.imageUrl === '', 'imageUrl 未置空串')
    assert(upd.data.status === 1, 'status 未置缺省 1（下架商品经 PUT 回 1 的契约语义）')
    return { desc: upd.data.description, img: upd.data.imageUrl, status: upd.data.status }
  })
  await check('TC-ADM-011', '删除商品同步清理 cart_item（SQL 构造 SOMSTEST 行）', async () => {
    const pid = created.products[created.products.length - 1]
    sql(`INSERT INTO soms.cart_item (user_id, product_id, quantity) VALUES (${custId}, ${pid}, 2);`)
    const before = sql(`SELECT COUNT(*) FROM soms.cart_item WHERE product_id=${pid};`)
    assert(before === '1', '购物车行构造失败')
    const del = await api('DELETE', `/api/admin/products/${pid}`, { token: adminToken })
    assert(del.code === 200, '删除失败：' + del.raw)
    const after = sql(`SELECT COUNT(*) FROM soms.cart_item WHERE product_id=${pid};`)
    assert(after === '0', 'cart_item 引用未同步清理')
    created.products = created.products.filter((x) => x !== pid)
    return { before, after }
  })
  await check('TC-ADM-013', '后台列表参数/含下架', async () => {
    const r = await api('GET', '/api/admin/products', { token: adminToken })
    assert(r.code === 200 && r.data.size === 10, '后台 size 默认非 10')
    const bad = await api('GET', '/api/admin/products?status=2', { token: adminToken })
    assert(bad.code === 400 && bad.msg === '状态值非法', 'status 筛选非法未拒')
    const down = await api('GET', '/api/admin/products?status=0', { token: adminToken })
    assert(down.code === 200 && down.data.records.every((x) => x.status === 0), 'status=0 筛选不符')
    return { defaultSize: r.data.size, badStatus: bad.code, downFilter: down.data.records.length }
  })

  // ---- TC-USER 个人中心 ----
  await check('TC-USER-001/002/003/004', 'profile 查/部分更新四分支/格式/不可改字段', async () => {
    const g = await api('GET', '/api/user/profile', { token: custToken })
    assert(g.code === 200 && !JSON.stringify(g.data).includes('$2a$'), 'profile 泄露哈希')
    const u1 = await api('PUT', '/api/user/profile', { token: custToken, body: { nickname: '新昵称' } })
    assert(u1.code === 200 && u1.data.nickname === '新昵称' && u1.data.phone === g.data.phone, '只改 nickname 分支不符')
    const u2 = await api('PUT', '/api/user/profile', { token: custToken, body: { phone: '13800001111' } })
    assert(u2.code === 200 && u2.data.phone === '13800001111' && u2.data.nickname === '新昵称', 'phone 单改分支不符')
    const u3 = await api('PUT', '/api/user/profile', { token: custToken, body: { phone: '', email: '' } })
    assert(u3.code === 200 && u3.data.phone === null && u3.data.email === null, '空串清空分支不符')
    const u4 = await api('PUT', '/api/user/profile', { token: custToken, body: { nickname: '' } })
    assert(u4.code === 200 && u4.data.nickname === '新昵称', 'nickname 空串应不修改')
    const bad1 = await api('PUT', '/api/user/profile', { token: custToken, body: { phone: '12345' } })
    assert(bad1.code === 400 && bad1.msg === '手机号格式不正确', '手机格式文案不符')
    const bad2 = await api('PUT', '/api/user/profile', { token: custToken, body: { email: 'not-an-email' } })
    assert(bad2.code === 400, '邮箱格式未拒')
    const hack = await api('PUT', '/api/user/profile', { token: custToken, body: { username: 'hacked', role: 'ADMIN', status: 0, userId: 1 } })
    const after = await api('GET', '/api/user/profile', { token: custToken })
    assert(after.data.username === mainUser && after.data.role === 'CUSTOMER', '不可改字段被改了')
    return { partial: true, clear: u3.data.phone, nickEmpty: u4.data.nickname, hackBlocked: hack.code }
  })
  await check('TC-USER-005/006/007', '改密校验链+成功闭环', async () => {
    const u = P + 'pwd' + RUN
    const same = await api('PUT', '/api/user/password', { token: custToken, body: { oldPassword: 'test123456', newPassword: 'test123456', confirmPassword: 'test123456' } })
    assert(same.code === 400 && same.msg === '新密码不能与旧密码相同', '新旧相同文案不符')
    const wrong = await api('PUT', '/api/user/password', { token: custToken, body: { oldPassword: 'wrongold1', newPassword: 'newpass123', confirmPassword: 'newpass123' } })
    assert(wrong.code === 400 && wrong.msg === '旧密码错误', '旧密码错误文案不符')
    const mis = await api('PUT', '/api/user/password', { token: custToken, body: { oldPassword: 'test123456', newPassword: 'newpass123', confirmPassword: 'other12345' } })
    assert(mis.code === 400 && mis.msg === '两次输入的密码不一致', 'confirm 文案不符')
    const short = await api('PUT', '/api/user/password', { token: custToken, body: { oldPassword: 'test123456', newPassword: '12345', confirmPassword: '12345' } })
    assert(short.code === 400, '新密码 5 位未拒')
    const ok = await api('PUT', '/api/user/password', { token: custToken, body: { oldPassword: 'test123456', newPassword: 'newpass123', confirmPassword: 'newpass123' } })
    assert(ok.code === 200, '改密失败：' + ok.raw)
    const oldL = await login(mainUser, 'test123456'); assert(oldL.code === 400, '旧密码仍可登录')
    const newL = await login(mainUser, 'newpass123'); assert(newL.code === 200, '新密码登录失败')
    custToken = newL.data.token
    const oldTokMe = await api('GET', '/api/auth/me', { token: custToken })
    assert(oldTokMe.code === 200, '新 token me 失败')
    return { same: same.msg, wrong: wrong.msg, ok: ok.code, oldLogin: oldL.code, newLogin: newL.code }
  })

  // ---- 清理 + 基线恢复断言 ----
  await check('CLEANUP', 'SOMSTEST/临时标记全清理+基线恢复', async () => {
    for (const pid of [...created.products]) { await api('DELETE', `/api/admin/products/${pid}`, { token: adminToken }) }
    for (const cid of [...created.categories]) { await api('DELETE', `/api/admin/categories/${cid}`, { token: adminToken }) }
    const markerList = tempMarkers.map((m) => `'${m}'`).join(',')
    sql(`DELETE FROM soms.cart_item WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList}));`)
    sql(`DELETE FROM soms.address WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList}));`)
    sql(`DELETE FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList});`)
    sql(`DELETE FROM soms.product WHERE name LIKE 'SOMSTEST-%';`)
    sql(`DELETE FROM soms.category WHERE name LIKE 'SOMSTEST-%';`)
    const counts = sql("SELECT (SELECT COUNT(*) FROM soms.user),(SELECT COUNT(*) FROM soms.category),(SELECT COUNT(*) FROM soms.product),(SELECT COUNT(*) FROM soms.address),(SELECT COUNT(*) FROM soms.cart_item),(SELECT COUNT(*) FROM soms.orders),(SELECT COUNT(*) FROM soms.order_item);").split('\t').join(',')
    assert(counts === '3,4,8,1,0,0,0', '基线未恢复：' + counts)
    const hash = sql("SELECT COUNT(*) FROM soms.user WHERE password_hash LIKE '$2a$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';")
    assert(hash === '3', '合法哈希数异常（应 3/3）：' + hash)
    const stocks = sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM soms.product WHERE id<=8;')
    assert(stocks === '100,50,200,300,150,80,500,120', '种子库存非原值：' + stocks)
    const id284_1 = sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM soms.user WHERE id=284;")
    assert(id284_1 === id284_0, '主人账号 id=284 窗口内发生变化（TC-UM-011 保护失败）')
    const residue = sql("SELECT (SELECT COUNT(*) FROM soms.user WHERE username LIKE 'SOMSTEST%' OR username LIKE 'T3%' OR username LIKE 'T4%')+(SELECT COUNT(*) FROM soms.product WHERE name LIKE 'SOMSTEST%')+(SELECT COUNT(*) FROM soms.category WHERE name LIKE 'SOMSTEST%');")
    assert(residue === '0', '测试数据残留：' + residue)
    const name4 = sql('SELECT name FROM soms.product WHERE id=4;')
    assert(name4 === '简约运动水壶 750ml', 'CR-04 文案不符')
    return { counts, hash, residue, tempMarkers, name4, stocks, id284Intact: true }
  })
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  // 兜底清理（即使中途失败也不留数据）
  try {
    const markerList = tempMarkers.length ? tempMarkers.map((m) => `'${m}'`).join(',') : "''"
    sql(`DELETE FROM soms.cart_item WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList}));`)
    sql(`DELETE FROM soms.address WHERE user_id IN (SELECT id FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList}));`)
    sql(`DELETE FROM soms.user WHERE username LIKE 'SOMSTEST\\_%' OR username IN (${markerList});`)
    sql(`DELETE FROM soms.product WHERE name LIKE 'SOMSTEST-%';`)
    sql(`DELETE FROM soms.category WHERE name LIKE 'SOMSTEST-%';`)
  } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = { dq: DQ, phase: '阶段五集成-阶段二接口', base: BASE, time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass, tempMarkers, results }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ JSON：${OUT} ===`)
  process.exit(summary.fail === 0 ? 0 : 1)
}
