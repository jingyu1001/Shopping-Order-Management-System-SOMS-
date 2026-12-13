// 后台用户管理接口（阶段四接口契约 v1.0 §1，全部需 ADMIN；不提供 DELETE——订单外键保护，dev 不得添加）
import http from '../http'

// 用户分页列表：GET /api/admin/users?page=&size=&keyword=&role=&status=
// keyword trim≤20 对 username/nickname 模糊 OR；role 仅字符串 CUSTOMER/ADMIN；status 仅 0/1
// → data{records,total,page,size}；records{id,username,nickname,phone,email,role,status,createdAt,updatedAt}
// 不含 passwordHash；400「角色值非法」/「状态值非法」等
export function listUsers(params) {
  return http.get('/admin/users', { params })
}

// 禁用/启用：PUT /api/admin/users/{id}/status {status}（仅 0/1）
// 守卫顺序：id 非法 400「用户ID非法」→ 404「用户不存在」→ 目标 ADMIN（含自身）400「管理员账号不可禁用」→ 同状态幂等 200
// 生效口径：禁用即时生效于下次登录（旧 token 24h 内仍有效为已声明裁剪）；前端操作后刷新列表即可
export function updateUserStatus(id, status) {
  return http.put(`/admin/users/${id}/status`, { status })
}