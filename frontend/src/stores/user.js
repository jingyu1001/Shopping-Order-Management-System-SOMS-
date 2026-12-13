// 用户状态：token / 用户信息（localStorage 持久化）
// 阶段二收敛（架构 v1.2 §7.1，role 口径定稿）：
//   - setUser 为唯一归一化点：遗留数值 1/'1'→'ADMIN'、0/'0'→'CUSTOMER'，字符串原样透传；
//   - 归一化后 userInfo.role 恒为字符串；isAdmin getter = role==='ADMIN'（数值兼容已删除）；
//   - 组件/路由守卫只消费 store，禁止在 store 之外再做数值判断。
import { defineStore } from 'pinia'

const TOKEN_KEY = 'soms_token'
const USER_KEY = 'soms_user'

// 安全读取 JSON：localStorage 损坏时回退 null，不让应用崩溃
function readJson(key) {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

// role 归一化（唯一入口，仅 setUser 调用）：兼容遗留数值，字符串透传
function normalizeRole(role) {
  if (role === 1 || role === '1') return 'ADMIN'
  if (role === 0 || role === '0') return 'CUSTOMER'
  return role // 'ADMIN' / 'CUSTOMER' 原样
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    // userInfo 结构（契约 v1.0）：{ userId, username, nickname, role, phone?, email?, createdAt? }
    // role 恒为字符串 'CUSTOMER'/'ADMIN'（入库时经 setUser 归一化）
    userInfo: readJson(USER_KEY)
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    // 收敛后仅字符串判断（架构 v1.2 §7.1）
    isAdmin: (state) => state.userInfo?.role === 'ADMIN',
    nickname: (state) => state.userInfo?.nickname || state.userInfo?.username || ''
  },
  actions: {
    // 唯一归一化点：写入用户信息（login.user / auth.me / user.profile 响应均走此处）
    setUser(user) {
      if (!user) {
        this.userInfo = null
      } else {
        this.userInfo = { ...user, role: normalizeRole(user.role) }
      }
      localStorage.setItem(USER_KEY, JSON.stringify(this.userInfo))
    },
    // 登录成功写入：契约 v1.0 data = { token, expiresIn, user{userId,username,nickname,role} }
    // 兼容阶段一 dev-2 调用签名 setLogin({token, userInfo})（过渡期，dev-2 收敛后可删 userInfo 形参）
    setLogin({ token, user, userInfo }) {
      this.token = token || ''
      localStorage.setItem(TOKEN_KEY, this.token)
      this.setUser(user || userInfo || null)
    },
    // 退出登录 = 前端清 token（架构 §7.5）
    logout() {
      this.token = ''
      this.userInfo = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})