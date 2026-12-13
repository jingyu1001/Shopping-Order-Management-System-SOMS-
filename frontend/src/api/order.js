// 订单接口（阶段三接口契约 v1.0 §3，需登录，归属校验；状态机 0→10/0→40/10→20/20→30）
import http from './http'

// 下单结算：POST /api/orders {addressId,cartItemIds[],remark?}
// 七步事务（地址归属→上架→库存→当前价总额→订单号→双快照→条件扣库存→删购物车项）
// → data{orderId,orderNo,totalAmount,status:0,createdAt}
// 400 库存不足「库存不足：{productName}（当前库存{stock}）」等，文案见契约 §3.1
export function createOrder(data) {
  return http.post('/orders', data)
}

// 我的订单分页：GET /api/orders?status=&page=&size=（size 默认 10；只查本人，createdAt 降序）
// → data{records,total,page,size}；records{id,orderNo,status,totalAmount,itemCount,itemKinds,firstItemName,firstItemImage,createdAt}
export function getOrders(params) {
  return http.get('/orders', { params })
}

// 订单详情：GET /api/orders/{id}（全快照，不受改价/下架/删地址影响）
// → data{id,orderNo,status,totalAmount,remark,addressSnapshot,items[],timeline{createdAt,payTime,shipTime,finishTime,cancelTime}}
// 404「订单不存在」（含他人订单）
export function getOrderDetail(id) {
  return http.get(`/orders/${id}`)
}

// 模拟支付：POST /api/orders/{id}/pay（仅 0→10，记 payTime）；409「订单状态已变化，请刷新后重试」
export function payOrder(id) {
  return http.post(`/orders/${id}/pay`)
}

// 取消订单：POST /api/orders/{id}/cancel（仅 0→40，事务回补库存）；已支付后不可取消（前端隐藏按钮+服务端 409 兜底）
export function cancelOrder(id) {
  return http.post(`/orders/${id}/cancel`)
}

// 确认收货：POST /api/orders/{id}/confirm（仅 20→30，记 finishTime）；前端二次确认
export function confirmOrder(id) {
  return http.post(`/orders/${id}/confirm`)
}