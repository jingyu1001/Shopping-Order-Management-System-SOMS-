// 认证接口（架构 §8.2 草案；后端阶段二实现，此处为真实调用占位）
import http from './http'

// 登录：POST /api/auth/login {username,password} → data{token,userInfo{id,username,nickname,role}}
// 字段口径与 stores/user.js setLogin 契约一致（userInfo）；阶段二接口定稿时与 architect 对齐
export function login(data) {
  return http.post('/auth/login', data)
}

// 注册：POST /api/auth/register {username,password,nickname?}
export function register(data) {
  return http.post('/auth/register', data)
}