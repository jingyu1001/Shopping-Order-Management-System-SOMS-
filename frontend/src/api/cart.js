// 购物车接口（阶段三接口契约 v1.0 §2，需登录，归属校验）
import http from './http'

// 全量列表：GET /api/cart/items → data 数组（不分页，种类上限 50，updatedAt 降序）
// 元素联查实时字段：{id,productId,productName,productImage,unitPrice,quantity,stock,productStatus,valid,createdAt,updatedAt}
// valid=上架且库存>0；标灰口径：productStatus=0「已下架」/stock=0「缺货」/stock<quantity「库存不足，请调整数量」
export function getCartItems() {
  return http.get('/cart/items')
}

// 加购：POST /api/cart/items {productId,quantity?}（默认 1；已存在则数量累加，累加后≤库存）
// → data{id,productId,quantity}；400「超出库存上限（当前库存{stock}）」/「购物车商品种类已达上限（50种）」
export function addCartItem(data) {
  return http.post('/cart/items', data)
}

// 改数量：PUT /api/cart/items/{id} {quantity}（1~当前库存）→ data{id,quantity}
// 400「商品已下架，请删除该条目」/「超出库存上限（当前库存{stock}）」；404「购物车条目不存在」
export function updateCartItem(id, quantity) {
  return http.put(`/cart/items/${id}`, { quantity })
}

// 删除条目：DELETE /api/cart/items/{id}；404「购物车条目不存在」
export function deleteCartItem(id) {
  return http.delete(`/cart/items/${id}`)
}