<script setup>
// ==========================================================================
// P09 个人中心 —— 阶段二：资料 GET/PUT（部分更新）+ 改密 PUT（契约 v1.0 §5）
// 布局 §5 P09：左侧 160px 子导航（个人资料/修改密码/收货地址）+ 右侧内容卡片。
// 资料部分更新语义（§5.2）：未改字段不提交；phone/email 空串=清空；nickname 空串=不修改。
// 改密成功（§5.3）：store.logout 清 token → 跳 /login 要求重登。
// 收货地址 tab 占位「阶段三开放」（任务单 §1.5）；头像用 A5 avatar-default.svg。
// ==========================================================================
import { ref, reactive, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { getProfile, updateProfile, updatePassword } from '@/api/user'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

// 当前子导航：info=个人资料 / password=修改密码 / address=收货地址（占位）
const activeTab = ref('info')

// ---------- 个人资料 ----------
const profileLoading = ref(false)
const saving = ref(false)
const profileFormRef = ref(null)
const username = ref('')
const createdAt = ref('')
const form = reactive({ nickname: '', phone: '', email: '' })
// 原始快照：用于部分更新语义（只提交变更字段）
const original = reactive({ nickname: '', phone: '', email: '' })

// 前端校验（契约 §5.2）：昵称提交时 1~30；手机非空须 ^1[3-9]\d{9}$；邮箱非空须标准格式且 ≤50
const profileRules = {
  nickname: [
    {
      validator: (rule, value, callback) => {
        if (value && value.trim().length > 30) callback(new Error('昵称不超过 30 字'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  phone: [
    {
      validator: (rule, value, callback) => {
        if (value && !/^1[3-9]\d{9}$/.test(value)) callback(new Error('手机号格式不正确'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  email: [
    {
      validator: (rule, value, callback) => {
        if (value && (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value) || value.length > 50)) {
          callback(new Error('邮箱格式不正确或超过 50 字符'))
        } else callback()
      },
      trigger: 'blur'
    }
  ]
}

async function loadProfile() {
  profileLoading.value = true
  try {
    const res = await getProfile()
    const d = res.data || {}
    username.value = d.username || ''
    createdAt.value = d.createdAt || ''
    form.nickname = d.nickname || ''
    form.phone = d.phone || ''
    form.email = d.email || ''
    Object.assign(original, { nickname: form.nickname, phone: form.phone, email: form.email })
  } catch {
    // 拦截器已提示（401 自动清 token 跳登录）
  } finally {
    profileLoading.value = false
  }
}

// 保存：部分更新——未改字段不提交；phone/email 空串=清空；nickname 空串=不修改
async function onSaveProfile() {
  if (!profileFormRef.value) return
  try {
    await profileFormRef.value.validate()
  } catch {
    return // 校验失败：表单内联红字
  }
  const payload = {}
  const nick = form.nickname.trim()
  if (nick !== original.nickname && nick !== '') payload.nickname = nick
  if (form.phone !== original.phone) payload.phone = form.phone
  if (form.email !== original.email) payload.email = form.email
  if (!Object.keys(payload).length) {
    ElMessage.info('没有需要保存的修改')
    return
  }
  saving.value = true
  try {
    const res = await updateProfile(payload)
    const d = res.data || {}
    form.nickname = d.nickname || ''
    form.phone = d.phone || ''
    form.email = d.email || ''
    Object.assign(original, { nickname: form.nickname, phone: form.phone, email: form.email })
    // 刷新顶栏昵称：setUser 为 store 唯一归一化点（dev-3 契约：全量替换、不动 token）
    userStore.setUser(d)
    ElMessage.success('资料已更新')
  } catch {
    // 拦截器已按契约 msg 提示（400 字段校验消息原样）
  } finally {
    saving.value = false
  }
}

// ---------- 修改密码 ----------
const pwdFormRef = ref(null)
const pwdSaving = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const pwdRules = {
  oldPassword: [
    { required: true, message: '请输入旧密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6~20 位', trigger: 'blur' }
  ],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6~20 位', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value && value === pwd.oldPassword) callback(new Error('新密码不能与旧密码相同'))
        else callback()
      },
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwd.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

// 即时联动：新密码变化时重校验确认密码
watch(
  () => pwd.newPassword,
  () => {
    if (pwd.confirmPassword && pwdFormRef.value) {
      pwdFormRef.value.validateField('confirmPassword').catch(() => {})
    }
  }
)

async function onChangePassword() {
  if (!pwdFormRef.value) return
  try {
    await pwdFormRef.value.validate()
  } catch {
    return
  }
  pwdSaving.value = true
  try {
    await updatePassword({
      oldPassword: pwd.oldPassword,
      newPassword: pwd.newPassword,
      confirmPassword: pwd.confirmPassword
    })
    ElMessage.success('密码已修改，请重新登录')
    userStore.logout() // 契约 §5.3：成功清 token 跳登录（旧 token 24h 有效为已声明裁剪）
    router.push('/login')
  } catch {
    // 拦截器已按契约 msg 提示（「旧密码错误」/「新密码不能与旧密码相同」等原样）
  } finally {
    pwdSaving.value = false
  }
}

// 子导航切换（资料首次进入时加载；onMounted 已加载则不重复）
function switchTab(tab) {
  activeTab.value = tab
}
onMounted(loadProfile)
</script>

<template>
  <div class="profile-page">
    <h1 class="page-title">个人中心</h1>
    <div class="profile">
      <!-- 左侧子导航 160px：激活=主色文字+浅主色底+左 3px 主色竖条（布局 P09/线框） -->
      <ul class="p-nav">
        <li :class="{ on: activeTab === 'info' }" @click="switchTab('info')">个人资料</li>
        <li :class="{ on: activeTab === 'password' }" @click="switchTab('password')">修改密码</li>
        <li :class="{ on: activeTab === 'address' }" @click="switchTab('address')">收货地址</li>
      </ul>

      <div class="p-body">
        <!-- 个人资料：头像 + 用户名只读 + 昵称/手机/邮箱表单 + 保存 -->
        <div v-if="activeTab === 'info'" v-loading="profileLoading" class="content-card">
          <div class="user-row">
            <img src="/assets/brand/avatar-default.svg" alt="默认头像" class="avatar" />
            <div>
              <div class="uname">{{ username }}</div>
              <div class="reg-time">注册时间：{{ createdAt }}</div>
            </div>
          </div>
          <el-form
            ref="profileFormRef"
            :model="form"
            :rules="profileRules"
            label-position="top"
            class="form-narrow"
            @submit.prevent="onSaveProfile"
          >
            <el-form-item label="昵称" prop="nickname">
              <el-input v-model="form.nickname" placeholder="怎么称呼你？" maxlength="30" />
            </el-form-item>
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="选填，清空请留空" maxlength="11" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="选填，清空请留空" maxlength="50" />
            </el-form-item>
            <el-button type="primary" native-type="submit" :loading="saving">保 存</el-button>
          </el-form>
        </div>

        <!-- 修改密码：旧/新/确认 + 修改密码按钮；成功清 token 跳登录 -->
        <div v-else-if="activeTab === 'password'" class="content-card">
          <el-form
            ref="pwdFormRef"
            :model="pwd"
            :rules="pwdRules"
            label-position="top"
            class="form-narrow"
            @submit.prevent="onChangePassword"
          >
            <el-form-item label="旧密码" prop="oldPassword">
              <el-input
                v-model="pwd.oldPassword"
                type="password"
                show-password
                placeholder="请输入旧密码"
                maxlength="20"
                autocomplete="current-password"
              />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input
                v-model="pwd.newPassword"
                type="password"
                show-password
                placeholder="6~20 位，不能与旧密码相同"
                maxlength="20"
                autocomplete="new-password"
              />
            </el-form-item>
            <el-form-item label="确认新密码" prop="confirmPassword">
              <el-input
                v-model="pwd.confirmPassword"
                type="password"
                show-password
                placeholder="再次输入新密码"
                maxlength="20"
                autocomplete="new-password"
              />
            </el-form-item>
            <el-button type="primary" native-type="submit" :loading="pwdSaving">修改密码</el-button>
          </el-form>
        </div>

        <!-- 收货地址：阶段三开放（任务单占位口径） -->
        <div v-else class="content-card">
          <EmptyState description="阶段三开放" />
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* 左右分栏：左 160px 子导航 + 右内容卡片，gap 24（布局 P09/线框 profile） */
.profile {
  display: flex;
  gap: var(--space-5);
  align-items: flex-start;
}
.p-nav {
  width: 160px;
  flex: none;
  background: var(--bg-surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  overflow: hidden;
  list-style: none;
  margin: 0;
  padding: 0;
}
.p-nav li {
  padding: var(--space-3) var(--space-4);
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  border-left: 3px solid transparent;
  cursor: pointer;
  user-select: none;
}
.p-nav li.on {
  color: var(--color-primary);
  font-weight: 600;
  background: var(--color-primary-bg);
  border-left-color: var(--color-primary);
}
.p-body {
  flex: 1;
  min-width: 0;
}

/* 头像行：A5 默认头像 64px 圆形（不做上传）+ 用户名只读 + 注册时间 */
.user-row {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-bottom: var(--space-5);
}
.avatar {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  flex: none;
}
.uname {
  font-size: var(--font-size-md);
  font-weight: 600;
  color: var(--text-primary);
}
.reg-time {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-top: var(--space-1);
}

/* 窄表单（线框 form-narrow 420px） */
.form-narrow {
  max-width: 420px;
}
</style>