// 后台订单管理接口（阶段三接口契约 v1.0 §4，全部需 ADMIN；CR-02 裁定发货提前至本阶段）
import http from '../http'

// 全部订单分页：GET /api/admin/orders?status=&orderNo=&username=&page=&size=
// orderNo 精确匹配（trim≤32）；username 模糊匹配（trim≤20）；status 仅 0/10/20/30/40，缺省全部
// → data{records,total,page,size}；records{id,orderNo,status,totalAmount,itemCount,createdAt,userId,username,payTime,shipTime}
export function listOrders(params) {
  return http.get('/admin/orders', { params })
}

// 订单详情（管理视角）：GET /api/admin/orders/{id} → 顾客详情全字段 + userId + username
export function getOrder(id) {
  return http.get(`/admin/orders/${id}`)
}

// 发货：POST /api/admin/orders/{id}/ship（仅 10→20，记 shipTime；不填物流单号，实训裁剪）
// 409「订单状态已变化，请刷新后重试」（未支付/已取消/重复发货）
export function shipOrder(id) {
  return http.post(`/admin/orders/${id}/ship`)
}