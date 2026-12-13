// 认证接口（阶段二接口契约 v1.0 §1，字段级定稿）
import http from './http'

// 注册：POST /api/auth/register {username,password,confirmPassword,nickname?}
// 成功 data{userId,username}；注册成功不发 token，前端跳登录页
export function register(data) {
  return http.post('/auth/register', data)
}

// 登录：POST /api/auth/login {username,password}
// 成功 data{token,expiresIn,user{userId,username,nickname,role}}；role 字符串 CUSTOMER/ADMIN
export function login(data) {
  return http.post('/auth/login', data)
}

// 当前登录用户：GET /api/auth/me（刷新恢复/校验 token；401 由拦截器清 token 跳登录）
// 成功 data{userId,username,nickname,phone,email,role,createdAt}
export function getMe() {
  return http.get('/auth/me')
}