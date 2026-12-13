// ============================================================
// SOMS 阶段五 · 全系统集成测试 — 阶段三接口回归（地址/购物车/订单全流程/后台订单）
// 由阶段三 API 脚本（42KB，22 项）适配动态基线后复用：基线 2→3 用户、哈希 2→3、id=284 主人账号保护（零写+前后快照）。
// 依据：阶段五集成测试任务单、阶段三接口契约 v1.0/v1.1、阶段三测试计划 v0.7（含补记）
// 铁律：仅在 resource-mgr-2 批准 DQ 窗口内执行；前置：8080 后端已启动（阶段五 jar）。
// 用法：node 阶段五_后端集成_阶段三接口.mjs --dq DQ-xxxxxxxx-xxxx [--base http://127.0.0.1:8080] [--out 结果.json]
// 数据纪律：SOMSTEST_ 用户 / SOMSTEST- 商品分类；订单按 SOMSTEST_ 用户归属清理（lead 已批）；
//           库存断言只读 SELECT 前后对照；并发 ≥3 轮；结束级联清理+动态基线断言（含种子库存原值）。
//           id=284「大鲸鱼」永不删除/禁用/修改、不纳入清理。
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
const OUT = arg('--out', join(WS, 'docs', 'test', 'reports', `阶段五后端集成_阶段三接口结果-${DQ}.json`))
const MYSQL = 'C:\\mysql\\mysql-8.0.44\\bin\\mysql.exe'
const RUN = randomBytes(2).toString('hex')
const P = 'SOMSTEST_', D = 'SOMSTEST-'
const SEED_STOCKS = '100,50,200,300,150,80,500,120'

const results = []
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
  return execFileSync(MYSQL, ['--host=127.0.0.1', '--user=root', '--password=123456', '--default-character-set=utf8mb4', '--database=soms', '-N', '-B', '-e', query], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim()
}
const reg = (u, pw = 'test123456') => api('POST', '/api/auth/register', { body: { username: u, password: pw, confirmPassword: pw } })
const login = (u, pw = 'test123456') => api('POST', '/api/auth/login', { body: { username: u, password: pw } })
const stockOf = (pid) => parseInt(sql(`SELECT stock FROM product WHERE id=${pid};`), 10)
const statusOf = (oid) => parseInt(sql(`SELECT status FROM orders WHERE id=${oid};`), 10)

// 全局构造态
let adminToken = '', u1 = '', u2 = '', t1 = '', t2 = '', id1 = null, id2 = null
let addr1 = null, addr2 = null, catId = null
let p1 = null, p2 = null, pRace = null   // p1 库存10价19.90 / p2 库存5价9.90 / pRace 库存1价5.00
let extraProducts = []                   // 50 种上限构造
let orderIds = []                        // 全部测试订单（清理用）
let addrIds = []

async function addCart(token, productId, quantity = 1) {
  const r = await api('POST', '/api/cart/items', { token, body: { productId, quantity } })
  assert(r.code === 200, `加购失败 p${productId} q${quantity}: ${r.raw}`)
  return r.data.id
}
async function mkOrder(token, addressId, cartItemIds, remark) {
  const r = await api('POST', '/api/orders', { token, body: { addressId, cartItemIds, ...(remark ? { remark } : {}) } })
  if (r.code === 200) orderIds.push(r.data.orderId)
  return r
}
// 新建购物车项并下单（每单新鲜购物车，避免消费后复用——dev-1 测试设计教训②）
async function freshOrder(token, addressId, items, remark) {
  const ids = []
  for (const [pid, q] of items) ids.push(await addCart(token, pid, q))
  return mkOrder(token, addressId, ids, remark)
}
async function toState(token, addressId, state) {
  const r = await freshOrder(token, addressId, [[p1, 1]])
  assert(r.code === 200, '构造订单失败：' + r.raw)
  const oid = r.data.orderId
  if (state >= 10) assert((await api('POST', `/api/orders/${oid}/pay`, { token })).code === 200, 'pay 构造失败')
  if (state >= 20) assert((await api('POST', `/api/admin/orders/${oid}/ship`, { token: adminToken })).code === 200, 'ship 构造失败')
  if (state >= 30) assert((await api('POST', `/api/orders/${oid}/confirm`, { token })).code === 200, 'confirm 构造失败')
  if (state === 40) {
    const r2 = await freshOrder(token, addressId, [[p1, 1]])
    assert(r2.code === 200)
    assert((await api('POST', `/api/orders/${r2.data.orderId}/cancel`, { token })).code === 200, 'cancel 构造失败')
    return r2.data.orderId
  }
  return oid
}

try {
  console.log(`=== SOMS 阶段五后端集成（阶段三接口）｜ ${DQ} ｜ ${new Date().toISOString()} ===`)

  // ----  setup：用户/商品/地址 ----
  const al = await login('admin', 'admin123')
  assert(al.code === 200, 'admin 登录失败')
  adminToken = al.data.token
  // 前置基线必须在构造任何测试数据之前核验（阶段五动态基线：3/4/8/1/0/0/0 + 库存原值 + id=284 在位）
  const base0 = sql("SELECT (SELECT COUNT(*) FROM user),(SELECT COUNT(*) FROM category),(SELECT COUNT(*) FROM product),(SELECT COUNT(*) FROM address),(SELECT COUNT(*) FROM cart_item),(SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_item);").split('\t').join(',')
  const stocks0 = sql('SELECT GROUP_CONCAT(stock ORDER BY id) FROM product WHERE id<=8;')
  const id284_0 = sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM user WHERE id=284;")
  record('BASE0', '窗口初动态基线', true, { counts: base0, stocks: stocks0, id284: id284_0.slice(0, 40) })
  assert(base0 === '3,4,8,1,0,0,0', '前置基线不符：' + base0)
  assert(stocks0 === '100,50,200,300,150,80,500,120', '前置种子库存非原值：' + stocks0)
  assert(id284_0.includes('|user|大鲸鱼|0|1|'), '主人账号 id=284 基线异常：' + id284_0.slice(0, 60))
  u1 = P + 'o1' + RUN; u2 = P + 'o2' + RUN
  assert((await reg(u1)).code === 200 && (await reg(u2)).code === 200, '注册失败')
  id1 = (await login(u1)).data.user.userId; id2 = (await login(u2)).data.user.userId
  t1 = (await login(u1)).data.token; t2 = (await login(u2)).data.token
  const cat = await api('POST', '/api/admin/categories', { token: adminToken, body: { name: D + '订单分类' + RUN, sortOrder: 90 } })
  assert(cat.code === 200); catId = cat.data.id
  const mkP = async (name, price, stock) => {
    const r = await api('POST', '/api/admin/products', { token: adminToken, body: { categoryId: catId, name, price, stock } })
    assert(r.code === 200, '商品构造失败：' + r.raw); return r.data.id
  }
  p1 = await mkP(D + '商品A' + RUN, 19.90, 10)
  p2 = await mkP(D + '商品B' + RUN, 9.90, 5)
  pRace = await mkP(D + '抢购' + RUN, 5.00, 1)
  const mkAddr = async (token, receiver) => {
    const r = await api('POST', '/api/addresses', { token, body: { receiverName: receiver, receiverPhone: '13800001111', province: '广东省', city: '广州市', district: '天河区', detail: '测试路 1 号', isDefault: 1 } })
    assert(r.code === 200, '地址构造失败：' + r.raw); addrIds.push(r.data.id); return r.data.id
  }
  addr1 = await mkAddr(t1, '测试一号'); addr2 = await mkAddr(t2, '测试二号')
  record('SETUP', '构造态就绪（2 用户/1 分类/3 商品/2 地址）', true, { u1, u2, p1, p2, pRace, catId })

  // ---- TC-ADDR 地址 ----
  await check('TC-ADDR-001/005', '地址 CRUD 校验/归属 404/全量更新', async () => {
    const bad = await api('POST', '/api/addresses', { token: t1, body: { receiverName: '', receiverPhone: '123', province: '省', city: '市', district: '区', detail: 'd' } })
    assert(bad.code === 400, '非法字段未拒')
    const ok = await api('POST', '/api/addresses', { token: t1, body: { receiverName: '二号地址', receiverPhone: '13900002222', province: '广东省', city: '深圳市', district: '南山区', detail: '科技路 2 号', isDefault: 0 } })
    assert(ok.code === 200); addrIds.push(ok.data.id)
    const upd = await api('PUT', `/api/addresses/${ok.data.id}`, { token: t1, body: { receiverName: '改名字', receiverPhone: '13900002222', province: '广东省', city: '深圳市', district: '南山区', detail: '新路 3 号', isDefault: 0 } })
    assert(upd.code === 200 && upd.data.receiverName === '改名字', '全量更新失败')
    const own1 = await api('PUT', `/api/addresses/${addr1}`, { token: t2, body: { receiverName: 'hack', receiverPhone: '13800001111', province: 'x', city: 'x', district: 'x', detail: 'x' } })
    assert(own1.code === 404 && own1.msg === '收货地址不存在', '他人地址 PUT 应 404：' + own1.raw)
    const own2 = await api('DELETE', `/api/addresses/${addr1}`, { token: t2 })
    assert(own2.code === 404, '他人地址 DELETE 应 404')
    const own3 = await api('PUT', `/api/addresses/${addr1}/default`, { token: t2 })
    assert(own3.code === 404, '他人地址设默认应 404')
    const list = await api('GET', '/api/addresses', { token: t1 })
    assert(list.data.every((a) => a.id !== addr2), '列表含他人地址')
    assert(list.data[0].isDefault === 1, '默认未优先排序')
    return { bad: bad.code, own: [own1.code, own2.code, own3.code] }
  })
  await check('TC-ADDR-003', '默认唯一事务三入口/幂等/并发设默认', async () => {
    const a = await api('POST', '/api/addresses', { token: t1, body: { receiverName: '默认B', receiverPhone: '13800003333', province: 'p', city: 'c', district: 'd', detail: 'x', isDefault: 1 } })
    assert(a.code === 200); addrIds.push(a.data.id)
    const cnt1 = sql(`SELECT COUNT(*) FROM address WHERE user_id=${id1} AND is_default=1;`)
    assert(cnt1 === '1', 'POST isDefault=1 后默认数≠1：' + cnt1)
    const b = await api('POST', '/api/addresses', { token: t1, body: { receiverName: '默认C', receiverPhone: '13800004444', province: 'p', city: 'c', district: 'd', detail: 'x', isDefault: 0 } })
    assert(b.code === 200); addrIds.push(b.data.id)
    const up = await api('PUT', `/api/addresses/${b.data.id}`, { token: t1, body: { receiverName: '默认C', receiverPhone: '13800004444', province: 'p', city: 'c', district: 'd', detail: 'x', isDefault: 1 } })
    assert(up.code === 200)
    assert(sql(`SELECT COUNT(*) FROM address WHERE user_id=${id1} AND is_default=1;`) === '1', 'PUT isDefault=1 后默认数≠1')
    const set = await api('PUT', `/api/addresses/${a.data.id}/default`, { token: t1 })
    assert(set.code === 200)
    const again = await api('PUT', `/api/addresses/${a.data.id}/default`, { token: t1 })
    assert(again.code === 200, '设默认幂等失败')
    // 并发设默认（两个不同地址同时 setDefault）
    const race = await Promise.all([
      api('PUT', `/api/addresses/${a.data.id}/default`, { token: t1 }),
      api('PUT', `/api/addresses/${b.data.id}/default`, { token: t1 })
    ])
    assert(race.every((r) => r.code === 200), '并发设默认响应异常')
    const cnt2 = sql(`SELECT COUNT(*) FROM address WHERE user_id=${id1} AND is_default=1;`)
    assert(cnt2 === '1', '并发设默认后默认数≠1：' + cnt2)
    return { afterPost: cnt1, afterConcurrent: cnt2 }
  })
  await check('TC-ADDR-002', '地址上限 20 定稿文案', async () => {
    // u2 现有 1 条，补到 20
    for (let i = 0; i < 19; i++) {
      const r = await api('POST', '/api/addresses', { token: t2, body: { receiverName: '批量' + i, receiverPhone: '13800005555', province: 'p', city: 'c', district: 'd', detail: 'x' + i } })
      assert(r.code === 200, '批量地址失败'); addrIds.push(r.data.id)
    }
    const r21 = await api('POST', '/api/addresses', { token: t2, body: { receiverName: '第21', receiverPhone: '13800005555', province: 'p', city: 'c', district: 'd', detail: 'x' } })
    assert(r21.code === 400 && r21.msg === '收货地址数量已达上限（20条）', '上限文案不符：' + r21.raw)
    return { count: sql(`SELECT COUNT(*) FROM address WHERE user_id=${id2};`), msg: r21.msg }
  })
  await check('TC-ADDR-004', '删默认不补设', async () => {
    const def = sql(`SELECT id FROM address WHERE user_id=${id1} AND is_default=1;`)
    const del = await api('DELETE', `/api/addresses/${def}`, { token: t1 })
    assert(del.code === 200)
    addrIds = addrIds.filter((x) => String(x) !== def)
    const cnt = sql(`SELECT COUNT(*) FROM address WHERE user_id=${id1} AND is_default=1;`)
    assert(cnt === '0', '删默认后自动补设了：' + cnt)
    addr1 = (await api('GET', '/api/addresses', { token: t1 })).data[0].id  // 换用剩余地址
    return { deleted: def, defaultsAfter: cnt }
  })

  // ---- TC-CART 购物车 ----
  await check('TC-CART-001', '加购/累加/库存上限文案', async () => {
    const a1 = await api('POST', '/api/cart/items', { token: t1, body: { productId: p1, quantity: 2 } })
    assert(a1.code === 200 && a1.data.quantity === 2, '首次加购失败')
    const a2 = await api('POST', '/api/cart/items', { token: t1, body: { productId: p1, quantity: 1 } })
    assert(a2.code === 200 && a2.data.quantity === 3 && a2.data.id === a1.data.id, '累加未合并单行')
    const over = await api('POST', '/api/cart/items', { token: t1, body: { productId: p1, quantity: 8 } })
    assert(over.code === 400 && over.msg === `超出库存上限（当前库存10）`, '累加超库存文案不符：' + over.raw)
    const q0 = await api('POST', '/api/cart/items', { token: t1, body: { productId: p2, quantity: 0 } })
    assert(q0.code === 400, 'quantity=0 未拒')
    const badP = await api('POST', '/api/cart/items', { token: t1, body: { productId: 999999 } })
    assert(badP.code === 400 && badP.msg === '商品不存在或已下架', '不存在商品文案不符')
    await api('DELETE', `/api/cart/items/${a1.data.id}`, { token: t1 })
    return { merged: a2.data.quantity, over: over.msg }
  })
  await check('TC-CART-003/004/005', 'valid 三口径/下架拒绝/改数量/归属 404', async () => {
    const cid = await addCart(t1, p2, 2)
    // 库存降到 1：stock<quantity → valid 仍 true
    await api('PUT', `/api/admin/products/${p2}`, { token: adminToken, body: { categoryId: catId, name: D + '商品B' + RUN, price: 9.90, stock: 1 } })
    let list = (await api('GET', '/api/cart/items', { token: t1 })).data
    let item = list.find((x) => x.id === cid)
    assert(item.valid === true && item.stock === 1 && item.quantity === 2, 'stock<qty 应 valid=true：' + JSON.stringify(item))
    assert(item.unitPrice === 9.9, '联查现价不符')
    // 库存不足结算被拒（服务端二次校验）
    const ord = await mkOrder(t1, addr1, [cid])
    assert(ord.code === 400 && ord.msg.includes('库存不足') && ord.msg.includes(D + '商品B' + RUN), '库存不足结算文案不符：' + ord.raw)
    // 下架 → valid=false + PUT 拒绝
    await api('PUT', `/api/admin/products/${p2}/status`, { token: adminToken, body: { status: 0 } })
    list = (await api('GET', '/api/cart/items', { token: t1 })).data
    item = list.find((x) => x.id === cid)
    assert(item.valid === false && item.productStatus === 0, '下架应 valid=false')
    const putDown = await api('PUT', `/api/cart/items/${cid}`, { token: t1, body: { quantity: 1 } })
    assert(putDown.code === 400 && putDown.msg === '商品已下架，请删除该条目', '下架改量文案不符：' + putDown.raw)
    const ordDown = await mkOrder(t1, addr1, [cid])
    assert(ordDown.code === 400 && ordDown.msg.startsWith('商品已下架：'), '下架结算文案不符：' + ordDown.raw)
    // 恢复上架+库存，改数量边界
    await api('PUT', `/api/admin/products/${p2}/status`, { token: adminToken, body: { status: 1 } })
    await api('PUT', `/api/admin/products/${p2}`, { token: adminToken, body: { categoryId: catId, name: D + '商品B' + RUN, price: 9.90, stock: 5 } })
    const putOk = await api('PUT', `/api/cart/items/${cid}`, { token: t1, body: { quantity: 5 } })
    assert(putOk.code === 200 && putOk.data.quantity === 5, '界内改量失败')
    const putOver = await api('PUT', `/api/cart/items/${cid}`, { token: t1, body: { quantity: 6 } })
    assert(putOver.code === 400 && putOver.msg === '超出库存上限（当前库存5）', '改量超库存文案不符')
    // 归属 404
    const o1 = await api('PUT', `/api/cart/items/${cid}`, { token: t2, body: { quantity: 1 } })
    const o2 = await api('DELETE', `/api/cart/items/${cid}`, { token: t2 })
    assert(o1.code === 404 && o1.msg === '购物车条目不存在' && o2.code === 404, '他人条目应 404')
    const list2 = (await api('GET', '/api/cart/items', { token: t2 })).data
    assert(list2.every((x) => x.id !== cid), '他人列表见本人项')
    await api('DELETE', `/api/cart/items/${cid}`, { token: t1 })
    return { validLowStock: true, delistedMsg: putDown.msg, own: [o1.code, o2.code] }
  })
  await check('TC-CART-002', '种类上限 50（已有品累加放行）', async () => {
    for (let i = 0; i < 50; i++) {
      const pid = await mkP(D + '种类' + i + '-' + RUN, 1.00, 10)
      extraProducts.push(pid)
      const r = await api('POST', '/api/cart/items', { token: t2, body: { productId: pid } })
      assert(r.code === 200, `第 ${i + 1} 种加购失败`)
    }
    const pid51 = await mkP(D + '种类51-' + RUN, 1.00, 10)
    extraProducts.push(pid51)
    const r51 = await api('POST', '/api/cart/items', { token: t2, body: { productId: pid51 } })
    assert(r51.code === 400 && r51.msg === '购物车商品种类已达上限（50种）', '51 种文案不符：' + r51.raw)
    const again = await api('POST', '/api/cart/items', { token: t2, body: { productId: extraProducts[0], quantity: 2 } })
    assert(again.code === 200 && again.data.quantity === 3, '达上限后已有品累加应放行')
    // 清空 u2 购物车（50 种构造数据），避免后续加购撞种类上限
    sql(`DELETE FROM cart_item WHERE user_id=${id2};`)
    return { kinds: 50, r51: r51.msg, accumulateAtCap: again.data.quantity }
  })

  // ---- TC-ORD 正链+结构 ----
  let mainOrder = null
  await check('TC-ORD-001', '下单七步后置断言（总额/订单号/双快照/扣库存/删购物车）', async () => {
    const c1 = await addCart(t1, p1, 3), c2 = await addCart(t1, p2, 2)
    const s1Before = stockOf(p1), s2Before = stockOf(p2)
    const r = await mkOrder(t1, addr1, [c1, c2], '测试备注')
    assert(r.code === 200, '下单失败：' + r.raw)
    mainOrder = r.data.orderId
    assert(/^\d{20}$/.test(r.data.orderNo), 'orderNo 非 20 位数字：' + r.data.orderNo)
    assert(r.data.status === 0 && Math.abs(r.data.totalAmount - (19.90 * 3 + 9.90 * 2)) < 0.001, '总额/状态不符：' + r.raw)
    assert(stockOf(p1) === s1Before - 3 && stockOf(p2) === s2Before - 2, '库存扣减不符')
    assert(sql(`SELECT COUNT(*) FROM cart_item WHERE id IN (${c1},${c2});`) === '0', '已下单购物车项未删除')
    const snap = JSON.parse(sql(`SELECT address_snapshot FROM orders WHERE id=${mainOrder};`))
    assert(snap.receiverName && snap.province === '广东省', '地址快照不符：' + JSON.stringify(snap))
    const items = sql(`SELECT product_name, unit_price, quantity, subtotal FROM order_item WHERE order_id=${mainOrder} ORDER BY id;`).split('\n')
    assert(items.length === 2 && items[0].includes('19.90') && items[0].includes('59.70'), '明细快照不符：' + items)
    return { orderNo: r.data.orderNo, total: r.data.totalAmount, stockAfter: [stockOf(p1), stockOf(p2)] }
  })
  await check('TC-ORD-002/003/004+009', '正链 pay→ship→confirm+时间线+详情结构', async () => {
    const pay = await api('POST', `/api/orders/${mainOrder}/pay`, { token: t1 })
    assert(pay.code === 200 && statusOf(mainOrder) === 10, 'pay 失败')
    let det = (await api('GET', `/api/orders/${mainOrder}`, { token: t1 })).data
    assert(det.timeline.payTime && !det.timeline.shipTime && !det.timeline.finishTime && !det.timeline.cancelTime, 'pay 后时间线不符')
    const ship = await api('POST', `/api/admin/orders/${mainOrder}/ship`, { token: adminToken })
    assert(ship.code === 200 && statusOf(mainOrder) === 20, 'ship 失败')
    const conf = await api('POST', `/api/orders/${mainOrder}/confirm`, { token: t1 })
    assert(conf.code === 200 && statusOf(mainOrder) === 30, 'confirm 失败')
    det = (await api('GET', `/api/orders/${mainOrder}`, { token: t1 })).data
    assert(det.timeline.payTime && det.timeline.shipTime && det.timeline.finishTime && !det.timeline.cancelTime, '终态时间线不符')
    assert(det.addressSnapshot && det.items.length === 2 && det.items[0].subtotal !== undefined, '详情结构不符')
    assert(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(det.timeline.payTime), '时间格式不符')
    const badId = await api('GET', '/api/orders/abc', { token: t1 })
    assert(badId.code === 400 && badId.msg === '订单ID非法', '非法 id 文案不符：' + badId.raw)
    return { chain: [10, 20, 30], timeline: det.timeline }
  })
  await check('TC-ORD-005', '取消回补库存逐项实证（多商品单）', async () => {
    const s1 = stockOf(p1), s2 = stockOf(p2)
    const r = await freshOrder(t1, addr1, [[p1, 2], [p2, 1]])
    assert(r.code === 200)
    const oid = r.data.orderId
    assert(stockOf(p1) === s1 - 2 && stockOf(p2) === s2 - 1, '下单扣减不符')
    const cancel = await api('POST', `/api/orders/${oid}/cancel`, { token: t1 })
    assert(cancel.code === 200 && statusOf(oid) === 40, '取消失败')
    assert(stockOf(p1) === s1 && stockOf(p2) === s2, '回补不逐项：' + [stockOf(p1), stockOf(p2)])
    const det = (await api('GET', `/api/orders/${oid}`, { token: t1 })).data
    assert(det.timeline.cancelTime && !det.timeline.payTime, '取消时间线不符')
    const again = await api('POST', `/api/orders/${oid}/cancel`, { token: t1 })
    assert(again.code === 409, '重复取消应 409')
    assert(stockOf(p1) === s1, '409 不应回补')
    return { before: [s1, s2], restored: [stockOf(p1), stockOf(p2)] }
  })
  await check('TC-ORD-008/010', '列表筛选/装配字段/下单参数校验', async () => {
    const list = await api('GET', '/api/orders?status=30', { token: t1 })
    assert(list.code === 200 && list.data.records.every((o) => o.status === 30), 'status 筛选不符')
    const rec = list.data.records[0]
    assert(rec.itemCount !== undefined && rec.itemKinds !== undefined && rec.firstItemName, '装配字段缺失')
    const bad = await api('GET', '/api/orders?status=99', { token: t1 })
    assert(bad.code === 400 && bad.msg === '状态值非法', '非法 status 文案不符')
    const page0 = await api('GET', '/api/orders?page=0', { token: t1 })
    assert(page0.code === 400, 'page=0 未拒')
    const empty = await api('POST', '/api/orders', { token: t1, body: { addressId: addr1, cartItemIds: [] } })
    assert(empty.code === 400 && empty.msg === '请至少选择一件商品', '空购物车文案不符')
    const badAddrCart = await addCart(t1, p1, 1)
    const badAddr = await api('POST', '/api/orders', { token: t1, body: { addressId: addr2, cartItemIds: [badAddrCart] } })
    assert(badAddr.code === 400 && badAddr.msg === '收货地址不存在', '他人地址下单应 400：' + badAddr.raw)
    await api('DELETE', `/api/cart/items/${badAddrCart}`, { token: t1 })  // 清残留，避免与后续加购累加干扰断言
    const cOwn = await addCart(t1, p1, 1)
    const badCart = await api('POST', '/api/orders', { token: t2, body: { addressId: addr2, cartItemIds: [cOwn] } })
    assert(badCart.code === 400 && badCart.msg === '购物车条目不存在或已失效', '他人购物车项文案不符：' + badCart.raw)
    // 去重语义：重复 id 只扣一次（按该项实际数量）
    const sBefore = stockOf(p1)
    const dup = await mkOrder(t1, addr1, [cOwn, cOwn])
    assert(dup.code === 200 && stockOf(p1) === sBefore - 1, '去重后应只扣一次：' + (sBefore - stockOf(p1)))
    const remarkCart = await addCart(t1, p1, 1)
    const longRemark = await api('POST', '/api/orders', { token: t1, body: { addressId: addr1, cartItemIds: [remarkCart], remark: '测'.repeat(201) } })
    assert(longRemark.code === 400, 'remark 201 未拒')
    await api('DELETE', `/api/cart/items/${remarkCart}`, { token: t1 })
    return { filter: list.data.records.length, dupDeduct: sBefore - stockOf(p1) }
  })
  await check('TC-ORD-006/007', '归属 404 防探测/顾客 admin 403', async () => {
    const det = await api('GET', `/api/orders/${mainOrder}`, { token: t2 })
    assert(det.code === 404 && det.msg === '订单不存在', '他人订单详情应 404：' + det.raw)
    const pay = await api('POST', `/api/orders/${mainOrder}/pay`, { token: t2 })
    assert(pay.code === 404, '他人订单 pay 应 404')
    const list2 = (await api('GET', '/api/orders', { token: t2 })).data
    assert(list2.records.every((o) => o.id !== mainOrder), '他人列表见本人订单')
    const adm = await api('GET', '/api/admin/orders', { token: t1 })
    assert(adm.code === 403 && adm.msg === '无管理员权限', '顾客 admin 应 403')
    const noTok = await api('GET', '/api/orders')
    assert(noTok.code === 401, '无 token 应 401')
    return { detail: det.code, pay: pay.code, admin: adm.code }
  })
  await check('TC-ORD-011（契约 v1.1 §0）', '订单路径 ID 非法统一 400 先于归属/状态（全 6 路径×非数字/≤0）', async () => {
    const paths = [
      ['GET', '/api/orders/ID'], ['POST', '/api/orders/ID/pay'], ['POST', '/api/orders/ID/cancel'], ['POST', '/api/orders/ID/confirm'],
      ['GET', '/api/admin/orders/ID'], ['POST', '/api/admin/orders/ID/ship']
    ]
    const out = []
    for (const [m, p] of paths) {
      for (const bad of ['abc', '0', '-1']) {
        const token = p.includes('/admin/') ? adminToken : t1
        const r = await api(m, p.replace('ID', bad), { token })
        assert(r.code === 400 && r.msg === '订单ID非法', `${m} ${p.replace('ID', bad)} 应 400 订单ID非法：` + r.raw)
        out.push(`${m} ${bad}=400`)
      }
    }
    return { checked: out.length }
  })

  // ---- 非法流转全矩阵 16 条 ----
  await check('TC-ORD-M01~M16', '非法流转全矩阵 409 统一文案+状态不变', async () => {
    //  replenish：前面用例已消耗 p1 库存，矩阵构造 5 单前补回
    await api('PUT', `/api/admin/products/${p1}`, { token: adminToken, body: { categoryId: catId, name: D + '商品A' + RUN, price: 19.90, stock: 50 } })
    const o0 = await toState(t1, addr1, 0)
    const o10 = await toState(t1, addr1, 10)
    const o20 = await toState(t1, addr1, 20)
    const o30 = await toState(t1, addr1, 30)
    const o40 = await toState(t1, addr1, 40)
    const ops = {
      pay: (oid) => api('POST', `/api/orders/${oid}/pay`, { token: t1 }),
      cancel: (oid) => api('POST', `/api/orders/${oid}/cancel`, { token: t1 }),
      confirm: (oid) => api('POST', `/api/orders/${oid}/confirm`, { token: t1 }),
      ship: (oid) => api('POST', `/api/admin/orders/${oid}/ship`, { token: adminToken })
    }
    const illegal = [
      [o0, 'ship'], [o0, 'confirm'],
      [o10, 'pay'], [o10, 'cancel'], [o10, 'confirm'],
      [o20, 'pay'], [o20, 'cancel'], [o20, 'ship'],
      [o30, 'pay'], [o30, 'cancel'], [o30, 'ship'], [o30, 'confirm'],
      [o40, 'pay'], [o40, 'cancel'], [o40, 'ship'], [o40, 'confirm']
    ]
    const out = []
    for (const [oid, op] of illegal) {
      const before = statusOf(oid)
      const r = await ops[op](oid)
      assert(r.code === 409 && r.msg === '订单状态已变化，请刷新后重试', `矩阵 ${op}@${before} 应 409 统一文案：` + r.raw)
      assert(statusOf(oid) === before, `矩阵 ${op}@${before} 后状态变了`)
      out.push(`${op}@${before}=409`)
    }
    const nf = await api('POST', '/api/orders/999999/pay', { token: t1 })
    assert(nf.code === 404 && nf.msg === '订单不存在', '不存在订单应 404：' + nf.raw)
    return { matrix16: out.length, notFound: nf.code }
  })

  // ---- TC-RACE 并发（lead 修复点①②，≥3 轮） ----
  await check('TC-RACE-001×3轮', '并发抢最后一件（修复点①实时库存断言）', async () => {
    const rounds = []
    for (let round = 1; round <= 3; round++) {
      sql(`DELETE FROM cart_item WHERE product_id=${pRace};`)
      await api('PUT', `/api/admin/products/${pRace}`, { token: adminToken, body: { categoryId: catId, name: D + '抢购' + RUN, price: 5.00, stock: 1 } })
      const ca = await addCart(t1, pRace, 1), cb = await addCart(t2, pRace, 1)
      const [ra, rb] = await Promise.all([
        mkOrder(t1, addr1, [ca]),
        mkOrder(t2, addr2, [cb])
      ])
      const ok = ra.code === 200 ? ra : rb, fail = ra.code === 200 ? rb : ra
      const okUser = ra.code === 200 ? t1 : t2
      assert(ok.code === 200 && fail.code === 400, `轮${round} 应一成一败：${ra.code}/${rb.code}`)
      assert(fail.msg.includes('库存不足') && fail.msg.includes('当前库存0'), `轮${round} 失败文案须实时库存0（FOR UPDATE 修复点）：` + fail.msg)
      assert(stockOf(pRace) === 0, `轮${round} 库存应 0 不为负`)
      assert(sql(`SELECT COUNT(*) FROM order_item WHERE product_id=${pRace};`) === String(round), `轮${round} 明细应恰 ${round} 条`)
      // 失败方购物车保留、成功方删除
      const failCart = ra.code === 200 ? cb : ca, okCart = ra.code === 200 ? ca : cb
      assert(sql(`SELECT COUNT(*) FROM cart_item WHERE id=${failCart};`) === '1', `轮${round} 失败方购物车应保留`)
      assert(sql(`SELECT COUNT(*) FROM cart_item WHERE id=${okCart};`) === '0', `轮${round} 成功方购物车应删除`)
      rounds.push({ round, failMsg: fail.msg, stock: stockOf(pRace) })
    }
    return rounds
  })
  await check('TC-RACE-002', '库存不足整体失败+缺货商品名+无部分下单', async () => {
    await api('PUT', `/api/admin/products/${p1}`, { token: adminToken, body: { categoryId: catId, name: D + '商品A' + RUN, price: 19.90, stock: 10 } })
    // 先充足库存加购，再降库存构造不足（加购校验会拦超库存加购——契约正确行为，E6 同族教训）
    await api('PUT', `/api/admin/products/${p2}`, { token: adminToken, body: { categoryId: catId, name: D + '商品B' + RUN, price: 9.90, stock: 5 } })
    const ca = await addCart(t1, p1, 1), cb = await addCart(t1, p2, 2)
    await api('PUT', `/api/admin/products/${p2}`, { token: adminToken, body: { categoryId: catId, name: D + '商品B' + RUN, price: 9.90, stock: 1 } })
    const s1 = stockOf(p1)
    const ordersBefore = sql('SELECT COUNT(*) FROM orders;')
    const r = await mkOrder(t1, addr1, [ca, cb])
    assert(r.code === 400 && r.msg.includes('库存不足') && r.msg.includes(D + '商品B' + RUN), '缺货文案须含商品名：' + r.raw)
    assert(stockOf(p1) === s1, '充足商品库存不应被扣')
    assert(sql('SELECT COUNT(*) FROM orders;') === ordersBefore, '产生了部分订单')
    assert(sql(`SELECT COUNT(*) FROM cart_item WHERE id IN (${ca},${cb});`) === '2', '失败方购物车应整体保留')
    await api('PUT', `/api/admin/products/${p2}`, { token: adminToken, body: { categoryId: catId, name: D + '商品B' + RUN, price: 9.90, stock: 5 } })
    sql(`DELETE FROM cart_item WHERE id IN (${ca},${cb});`)
    return { msg: r.msg, noPartial: true }
  })
  await check('TC-RACE-005×3轮', '并发守卫回查区分（修复点②）', async () => {
    await api('PUT', `/api/admin/products/${p1}`, { token: adminToken, body: { categoryId: catId, name: D + '商品A' + RUN, price: 19.90, stock: 20 } })
    const rounds = []
    for (let round = 1; round <= 3; round++) {
      const r = await freshOrder(t1, addr1, [[p1, 1]])
      assert(r.code === 200)
      const oid = r.data.orderId
      const [rp, rc] = await Promise.all([
        api('POST', `/api/orders/${oid}/pay`, { token: t1 }),
        api('POST', `/api/orders/${oid}/cancel`, { token: t1 })
      ])
      const codes = [rp.code, rc.code].sort()
      assert(JSON.stringify(codes) === JSON.stringify([200, 409]), `轮${round} 应恰一 200 一 409：${rp.code}/${rc.code}`)
      const conflict = rp.code === 409 ? rp : rc
      assert(conflict.msg === '订单状态已变化，请刷新后重试', `轮${round} 409 文案不符（不得误 404）：` + conflict.raw)
      const st = statusOf(oid)
      assert(st === 10 || st === 40, `轮${round} 终态应 10 或 40：${st}`)
      rounds.push({ round, codes: [rp.code, rc.code], final: st })
    }
    // 已删订单并发操作 → 404
    const r2 = await freshOrder(t1, addr1, [[p1, 1]])
    const oid2 = r2.data.orderId
    sql(`DELETE FROM order_item WHERE order_id=${oid2}; DELETE FROM orders WHERE id=${oid2};`)
    orderIds = orderIds.filter((x) => x !== oid2)
    const [d1, d2] = await Promise.all([
      api('POST', `/api/orders/${oid2}/pay`, { token: t1 }),
      api('POST', `/api/orders/${oid2}/cancel`, { token: t1 })
    ])
    assert(d1.code === 404 && d2.code === 404, '已删订单应 404：' + d1.code + '/' + d2.code)
    return { rounds, deleted: [d1.code, d2.code] }
  })

  // ---- TC-SNAP 快照 ----
  await check('TC-SNAP-001~004', '改价/改名/下架/删地址后历史订单不变', async () => {
    await api('PUT', `/api/admin/products/${p1}`, { token: adminToken, body: { categoryId: catId, name: D + '商品A' + RUN, price: 19.90, stock: 10 } })
    const r = await freshOrder(t1, addr1, [[p1, 1]])
    assert(r.code === 200)
    const oid = r.data.orderId
    const before = (await api('GET', `/api/orders/${oid}`, { token: t1 })).data
    // 改价+改名
    await api('PUT', `/api/admin/products/${p1}`, { token: adminToken, body: { categoryId: catId, name: D + '商品A改' + RUN, price: 999.00, stock: 10 } })
    // 下架
    await api('PUT', `/api/admin/products/${p1}/status`, { token: adminToken, body: { status: 0 } })
    // 删地址
    await api('DELETE', `/api/addresses/${addr1}`, { token: t1 })
    addrIds = addrIds.filter((x) => x !== addr1)
    const after = (await api('GET', `/api/orders/${oid}`, { token: t1 })).data
    assert(JSON.stringify(after.items) === JSON.stringify(before.items), '改价/改名/下架后明细快照变了')
    assert(JSON.stringify(after.addressSnapshot) === JSON.stringify(before.addressSnapshot), '删地址后地址快照变了')
    assert(after.totalAmount === before.totalAmount, '总额变了')
    // 新单用新价（p1 恢复上架）
    await api('PUT', `/api/admin/products/${p1}/status`, { token: adminToken, body: { status: 1 } })
    addr1 = (await api('GET', '/api/addresses', { token: t1 })).data[0].id
    const r2 = await freshOrder(t1, addr1, [[p1, 1]])
    assert(r2.code === 200 && Math.abs(r2.data.totalAmount - 999.00) < 0.001, '新单应按新价 999：' + r2.raw)
    // 列表首件快照也不变
    const list = (await api('GET', '/api/orders', { token: t1 })).data
    const old = list.records.find((o) => o.id === oid)
    assert(old.firstItemName === before.items[0].productName, '列表首件快照变了')
    return { oldPrice: before.items[0].unitPrice, newOrderTotal: r2.data.totalAmount }
  })
  await check('TC-ADM-008a/b', '删除被订单引用商品 400/仅购物车引用清理', async () => {
    const del = await api('DELETE', `/api/admin/products/${p1}`, { token: adminToken })
    assert(del.code === 400 && del.msg === '该商品存在历史订单，无法删除，建议改为下架', '引用拦截文案不符：' + del.raw)
    assert(sql(`SELECT COUNT(*) FROM product WHERE id=${p1};`) === '1', '被引用商品被删了')
    // 仅购物车引用（p2 无订单引用？p2 有订单——用 pRace 构造：pRace 有订单。用 extraProducts[0]（仅购物车））
    const pid = extraProducts[1]
    const del2 = await api('DELETE', `/api/admin/products/${pid}`, { token: adminToken })
    assert(del2.code === 200, '仅购物车引用应可删：' + del2.raw)
    assert(sql(`SELECT COUNT(*) FROM cart_item WHERE product_id=${pid};`) === '0', 'cart_item 未同步清理')
    extraProducts = extraProducts.filter((x) => x !== pid)
    return { blocked: del.msg, cartCleanup: true }
  })

  // ---- TC-AORD 后台订单 ----
  await check('TC-AORD-001/002/003', '后台筛选/详情/发货守卫', async () => {
    const all = await api('GET', '/api/admin/orders', { token: adminToken })
    assert(all.code === 200 && all.data.size === 10, '后台默认 size 非 10')
    const rec = all.data.records[0]
    assert(rec.username !== undefined && rec.userId !== undefined, '后台列表缺联查字段')
    // mainOrder 可能被后续订单挤出首页——经顾客详情取 orderNo 精确定位
    const mine = await api('GET', `/api/orders/${mainOrder}`, { token: t1 })
    const targetNo = mine.data.orderNo
    const byNo = await api('GET', `/api/admin/orders?orderNo=${targetNo}`, { token: adminToken })
    assert(byNo.data.total === 1 && byNo.data.records[0].id === mainOrder, 'orderNo 精确筛选不符')
    const partial = await api('GET', `/api/admin/orders?orderNo=${targetNo.slice(0, 10)}`, { token: adminToken })
    assert(partial.data.total === 0, 'orderNo 部分串不应命中（精确匹配）')
    const byUser = await api('GET', `/api/admin/orders?username=${u1.slice(0, 11)}&size=50`, { token: adminToken })
    assert(byUser.data.records.length > 0 && byUser.data.records.every((o) => o.username === u1), 'username 模糊筛选不符（前缀须唯一命中 u1）')
    const noUser = await api('GET', '/api/admin/orders?username=zzz不存在zzz', { token: adminToken })
    assert(noUser.data.total === 0, '无匹配用户应空 records')
    const det = await api('GET', `/api/admin/orders/${mainOrder}`, { token: adminToken })
    assert(det.code === 200 && det.data.userId === id1 && det.data.username === u1 && det.data.items, '管理详情不符')
    const longNo = await api('GET', '/api/admin/orders?orderNo=' + 'x'.repeat(33), { token: adminToken })
    assert(longNo.code === 400, 'orderNo 33 未拒')
    const shipDone = await api('POST', `/api/admin/orders/${mainOrder}/ship`, { token: adminToken })
    assert(shipDone.code === 409, '已完成订单发货应 409')
    return { exact: byNo.data.total, partial: partial.data.total, fuzzy: byUser.data.records.length, detail: det.data.username }
  })

  // ---- 清理 + 基线 ----
  await check('CLEANUP', '级联清理+基线断言（含种子库存原值）', async () => {
    sql(`DELETE oi FROM order_item oi JOIN orders o ON oi.order_id=o.id JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE o FROM orders o JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE c FROM cart_item c JOIN user u ON c.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE a FROM address a JOIN user u ON a.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE FROM user WHERE username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE FROM product WHERE name LIKE 'SOMSTEST-%';`)
    sql(`DELETE FROM category WHERE name LIKE 'SOMSTEST-%';`)
    const counts = sql("SELECT (SELECT COUNT(*) FROM user),(SELECT COUNT(*) FROM category),(SELECT COUNT(*) FROM product),(SELECT COUNT(*) FROM address),(SELECT COUNT(*) FROM cart_item),(SELECT COUNT(*) FROM orders),(SELECT COUNT(*) FROM order_item);").split('\t').join(',')
    assert(counts === '3,4,8,1,0,0,0', '基线未恢复：' + counts)
    const stocks = sql('SELECT stock FROM product ORDER BY id;').trim().split(/\r?\n/).join(',')
    assert(stocks === SEED_STOCKS, '种子库存非原值：' + stocks)
    const hash = sql("SELECT COUNT(*) FROM user WHERE password_hash LIKE '$2a$%' AND CHAR_LENGTH(password_hash)=60 AND password_hash NOT LIKE '%PLACEHOLDER%';")
    assert(hash === '3', '合法哈希数异常（应 3/3）：' + hash)
    const id284_1 = sql("SELECT CONCAT_WS('|',id,username,nickname,role,status,password_hash) FROM user WHERE id=284;")
    assert(id284_1 === id284_0, '主人账号 id=284 窗口内发生变化（TC-UM-011 保护失败）')
    const residue = sql("SELECT (SELECT COUNT(*) FROM user WHERE username LIKE 'SOMSTEST%' OR username LIKE 'T3%' OR username LIKE 'T4%')+(SELECT COUNT(*) FROM product WHERE name LIKE 'SOMSTEST%')+(SELECT COUNT(*) FROM category WHERE name LIKE 'SOMSTEST%');")
    assert(residue === '0', '残留：' + residue)
    const name4 = sql('SELECT name FROM product WHERE id=4;')
    assert(name4 === '简约运动水壶 750ml', 'CR-04 文案不符')
    return { counts, stocks, residue, hash, id284Intact: true }
  })
} catch (e) {
  record('FATAL', '执行异常', false, { error: String(e.message || e) })
} finally {
  // 兜底级联清理（失败也不留数据）
  try {
    sql(`DELETE oi FROM order_item oi JOIN orders o ON oi.order_id=o.id JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE o FROM orders o JOIN user u ON o.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE c FROM cart_item c JOIN user u ON c.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE a FROM address a JOIN user u ON a.user_id=u.id WHERE u.username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE FROM user WHERE username LIKE 'SOMSTEST\\_%';`)
    sql(`DELETE FROM product WHERE name LIKE 'SOMSTEST-%';`)
    sql(`DELETE FROM category WHERE name LIKE 'SOMSTEST-%';`)
  } catch {}
  const pass = results.filter((r) => r.pass).length
  const summary = { dq: DQ, phase: '阶段五集成-阶段三接口', base: BASE, time: new Date().toISOString(), total: results.length, pass, fail: results.length - pass, results }
  writeFileSync(OUT, JSON.stringify(summary, null, 2), 'utf8')
  console.log(`=== 结果：${pass}/${results.length} 通过 ｜ JSON：${OUT} ===`)
  process.exit(summary.fail === 0 ? 0 : 1)
}
