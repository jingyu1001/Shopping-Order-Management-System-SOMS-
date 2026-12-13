// 个人中心基础接口（阶段二接口契约 v1.0 §5，需登录；userId 取自 JWT，不传 userId）
import http from './http'

// 查看资料：GET /api/user/profile → data{userId,username,nickname,phone,email,role,createdAt}
export function getProfile() {
  return http.get('/user/profile')
}

// 修改资料（部分更新）：PUT /api/user/profile {nickname?,phone?,email?}
// null/未提交=不修改；空串=清空 phone/email（nickname 空串视为不修改）→ data=更新后结构
export function updateProfile(data) {
  return http.put('/user/profile', data)
}

// 修改密码：PUT /api/user/password {oldPassword,newPassword,confirmPassword}
// 成功 data=null；前端收到 200 后必须清 token 跳登录页重登（契约 §5.3）
export function updatePassword(data) {
  return http.put('/user/password', data)
}