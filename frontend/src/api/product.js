// 商品公开接口（阶段二接口契约 v1.0 §2，游客可访问）
import http from './http'

// 分类列表：GET /api/categories → data 数组 [{id,name,sortOrder}]（sortOrder 升序，全量不分页）
export function getCategories() {
  return http.get('/categories')
}

// 商品分页列表：GET /api/products?page=&size=&categoryId=&keyword=
// 只返回上架商品；data{records,total,page,size}；size 默认 12（前台）
export function getProducts(params) {
  return http.get('/products', { params })
}

// 商品详情：GET /api/products/{id}（不存在或已下架统一 404「商品不存在或已下架」）
export function getProductDetail(id) {
  return http.get(`/products/${id}`)
}