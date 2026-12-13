// 用户状态：token / 用户信息（localStorage 持久化）
// 阶段一仅骨架：setLogin/logout 由阶段二登录流程接真实接口后调用
import { defineStore } from 'pinia'

const TOKEN_KEY = 'soms_token'
const USER_KEY = 'soms_user'

// 安全读取 JSON：localStorage 损坏时回退 null，不让应用崩溃
function readJson(key) {
  try {
    return JSON.parse(localStorage.getItem(key) || 'null')
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    // userInfo 结构（阶段二登录接口落地）：{ id, username, nickname, role }
    // role 与 schema.sql 一致：0=顾客，1=管理员
    userInfo: readJson(USER_KEY)
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
    // 兼容两种口径：库内 TINYINT 1=管理员；或后端映射字符串 'ADMIN'（阶段二与 architect 定稿）
    isAdmin: (state) => state.userInfo?.role === 1 || state.userInfo?.role === 'ADMIN',
    nickname: (state) => state.userInfo?.nickname || state.userInfo?.username || ''
  },
  actions: {
    // 登录成功后写入（阶段二：POST /api/auth/login 的 data）
    setLogin({ token, userInfo }) {
      this.token = token || ''
      this.userInfo = userInfo || null
      localStorage.setItem(TOKEN_KEY, this.token)
      localStorage.setItem(USER_KEY, JSON.stringify(this.userInfo))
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