// 收货地址接口（阶段三接口契约 v1.0 §1，需登录；userId 取自 JWT，不传 userId）
import http from './http'

// 全量列表：GET /api/addresses → data 数组（不分页，每人上限 20；isDefault 降序、updatedAt 降序）
// 元素：{id,receiverName,receiverPhone,province,city,district,detail,isDefault,createdAt,updatedAt}
export function getAddresses() {
  return http.get('/addresses')
}

// 新增：POST /api/addresses {receiverName,receiverPhone,province,city,district,detail,isDefault?}
// isDefault=1 时后端事务内先清本人其他默认；400「收货地址数量已达上限（20条）」
export function createAddress(data) {
  return http.post('/addresses', data)
}

// 修改（全量更新）：PUT /api/addresses/{id}，请求体同新增 → data=更新后地址
// 404「收货地址不存在」（含他人地址，防探测）
export function updateAddress(id, data) {
  return http.put(`/addresses/${id}`, data)
}

// 删除：DELETE /api/addresses/{id}；不影响历史订单（快照）；删默认不自动补设
export function deleteAddress(id) {
  return http.delete(`/addresses/${id}`)
}

// 设为默认：PUT /api/addresses/{id}/default（事务两步，至多一个默认；幂等）
export function setDefaultAddress(id) {
  return http.put(`/addresses/${id}/default`)
}