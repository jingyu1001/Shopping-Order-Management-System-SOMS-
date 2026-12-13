// axios 统一封装（架构 §1/§7，总览共享契约）
// 约定：后端 HTTP 状态码统一 200，业务码在响应体 {code,msg,data}：
//   200 → 返回外层 Result（调用方取 .data）；
//   401 → 清 token 跳 /login?redirect=当前路径；
//   其余 → ElMessage.error(msg) 并 reject；网络错误给友好提示。
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const http = axios.create({
  baseURL: '/api', // dev 由 Vite 代理到 127.0.0.1:8080
  timeout: 10000
})

// 请求拦截器：预留 Authorization Bearer（读 user store）
http.interceptors.request.use((config) => {
  const user = useUserStore()
  if (user.token) {
    config.headers.Authorization = `Bearer ${user.token}`
  }
  return config
})

// 401 统一处理：清登录态并引导重新登录（带 redirect 回跳）
function handleUnauthorized(msg) {
  const user = useUserStore()
  user.logout()
  const current = router.currentRoute.value
  if (current.path !== '/login') {
    router.push({ path: '/login', query: { redirect: current.fullPath } })
  }
  ElMessage.error(msg || '登录已过期，请重新登录')
}

http.interceptors.response.use(
  (response) => {
    const result = response.data
    // 标准 Result 结构按业务码分流
    if (result && typeof result === 'object' && 'code' in result) {
      if (result.code === 200) {
        return result // 返回外层 Result {code,msg,data}
      }
      if (result.code === 401) {
        handleUnauthorized(result.msg)
        return Promise.reject(new Error(result.msg || '未登录或登录已过期'))
      }
      // 400/403/404/409/500 等：提示后端原文 msg
      ElMessage.error(result.msg || '请求失败')
      return Promise.reject(new Error(result.msg || `业务错误（code=${result.code}）`))
    }
    // 非 Result 结构（如文件流）原样返回
    return result
  },
  (error) => {
    // HTTP 层异常（后端未启动/网关错误等），尽量取响应体里的业务码
    const result = error.response?.data
    if (result && result.code === 401) {
      handleUnauthorized(result.msg)
      return Promise.reject(error)
    }
    const msg =
      result?.msg ||
      (error.code === 'ECONNABORTED'
        ? '请求超时，请稍后重试'
        : '网络异常，请确认后端服务已启动（8080）')
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default http