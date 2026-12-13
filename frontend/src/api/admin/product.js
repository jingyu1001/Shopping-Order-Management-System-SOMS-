// 后台商品管理接口（阶段二接口契约 v1.0 §4，全部需 ADMIN）
import http from '../http'

// 分页列表（含下架）：GET /api/admin/products?page=&size=&categoryId=&keyword=&status=
// data{records,total,page,size}；size 默认 10（后台）；status 仅 0/1，缺省=全部
export function listProducts(params) {
  return http.get('/admin/products', { params })
}

// 详情（编辑回显专用，可查下架，含 description）：GET /api/admin/products/{id}
export function getProduct(id) {
  return http.get(`/admin/products/${id}`)
}

// 新增：POST /api/admin/products {categoryId,name,description?,price,stock,imageUrl?,status?}
// 成功 data=创建后完整详情 VO
export function createProduct(data) {
  return http.post('/admin/products', data)
}

// 修改（全量更新）：PUT /api/admin/products/{id}，请求体同新增 → data=更新后详情 VO
export function updateProduct(id, data) {
  return http.put(`/admin/products/${id}`, data)
}

// 上架/下架：PUT /api/admin/products/{id}/status {status}（仅 0/1）
// 幂等：目标状态与当前一致直接 200；失败时前端回滚 Switch UI
export function updateProductStatus(id, status) {
  return http.put(`/admin/products/${id}/status`, { status })
}

// 删除：DELETE /api/admin/products/{id}
// 400 订单引用拦截文案（原样展示）：「该商品存在历史订单，无法删除，建议改为下架」
export function deleteProduct(id) {
  return http.delete(`/admin/products/${id}`)
}