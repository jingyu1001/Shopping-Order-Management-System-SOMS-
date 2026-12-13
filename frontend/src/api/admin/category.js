// 后台分类管理接口（阶段二接口契约 v1.0 §3，全部需 ADMIN）
import http from '../http'

// 全量列表：GET /api/admin/categories → data 数组 [{id,name,sortOrder,productCount,createdAt}]
export function listCategories() {
  return http.get('/admin/categories')
}

// 新增：POST /api/admin/categories {name,sortOrder?} → data{id,name,sortOrder}
// 400：名称空/超长、「分类名已存在」
export function createCategory(data) {
  return http.post('/admin/categories', data)
}

// 修改：PUT /api/admin/categories/{id} {name,sortOrder?} → data{id,name,sortOrder}
export function updateCategory(id, data) {
  return http.put(`/admin/categories/${id}`, data)
}

// 删除：DELETE /api/admin/categories/{id}
// 400 引用拦截文案（原样展示）：「该分类下存在商品，无法删除，请先移除或转移商品」
export function deleteCategory(id) {
  return http.delete(`/admin/categories/${id}`)
}