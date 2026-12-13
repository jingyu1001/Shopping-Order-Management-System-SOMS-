<script setup>
// ==========================================================================
// P09 个人中心 —— 阶段二：资料 GET/PUT（部分更新）+ 改密 PUT（契约 v1.0 §5）
//                  阶段三：收货地址 tab 真实化（阶段三契约 §1：列表/新增/编辑/删除/设默认）
// 布局 §5 P09：左侧 160px 子导航（个人资料/修改密码/收货地址）+ 右侧内容卡片。
// 资料部分更新语义（§5.2）：未改字段不提交；phone/email 空串=清空；nickname 空串=不修改。
// 改密成功（§5.3）：store.logout 清 token + cartStore.clearLocal → 跳 /login 要求重登。
// 地址：删除二次确认提示不影响历史订单（快照）；已是默认隐藏「设为默认」；头像 A5。
// ==========================================================================
import { ref, reactive, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import AddressFormDialog from './AddressFormDialog.vue'
import { getProfile, updateProfile, updatePassword } from '@/api/user'
import { getAddresses, createAddress, updateAddress, deleteAddress, setDefaultAddress } from '@/api/address'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

// 当前子导航：info=个人资料 / password=修改密码 / address=收货地址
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
  if (!profileFormRef.value || saving.value) return // loading 守卫：同步双击亦防重复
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
  if (!pwdFormRef.value || pwdSaving.value) return // loading 守卫：同步双击亦防重复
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
    cartStore.clearLocal() // 退出路径清本地购物车（dev-3 契约）
    router.push('/login')
  } catch {
    // 拦截器已按契约 msg 提示（「旧密码错误」/「新密码不能与旧密码相同」等原样）
  } finally {
    pwdSaving.value = false
  }
}

// ---------- 收货地址（阶段三真实化，契约 §1） ----------
const addresses = ref([])
const addrLoading = ref(false)
const addrDialogVisible = ref(false)
const addrDialogLoading = ref(false)
const editingAddress = ref(null) // null=新增；对象=编辑回显

async function loadAddresses() {
  addrLoading.value = true
  try {
    const res = await getAddresses()
    addresses.value = res.data || []
  } catch {
    // 拦截器已提示
  } finally {
    addrLoading.value = false
  }
}

function openAddAddress() {
  editingAddress.value = null
  addrDialogVisible.value = true
}
function openEditAddress(a) {
  editingAddress.value = a
  addrDialogVisible.value = true
}

// 对话框提交：新增/编辑（全量更新，isDefault=1 触发后端事务清他设己）
async function onAddressSubmit(payload) {
  addrDialogLoading.value = true
  try {
    if (editingAddress.value) {
      await updateAddress(editingAddress.value.id, payload)
      ElMessage.success('地址已更新')
    } else {
      await createAddress(payload)
      ElMessage.success('地址已新增')
    }
    addrDialogVisible.value = false
    await loadAddresses()
  } catch {
    // 拦截器已按契约 msg 提示（字段校验/上限 20 条/404）
  } finally {
    addrDialogLoading.value = false
  }
}

// 设为默认（已是默认的卡片隐藏该操作；后端幂等）
async function onSetDefault(a) {
  try {
    await setDefaultAddress(a.id)
    ElMessage.success('已设为默认地址')
    await loadAddresses()
  } catch {
    // 拦截器已提示
  }
}

// 删除：二次确认提示不影响历史订单（快照机制，契约 §1.4）
async function onDeleteAddress(a) {
  try {
    await ElMessageBox.confirm('删除后不影响历史订单（快照机制）。确定删除该地址吗？', '删除地址', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return // 用户取消
  }
  try {
    await deleteAddress(a.id)
    ElMessage.success('地址已删除')
    await loadAddresses()
  } catch {
    // 拦截器已提示
  }
}

// 子导航切换：进入地址 tab 拉取列表
function switchTab(tab) {
  activeTab.value = tab
  if (tab === 'address') loadAddresses()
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

        <!-- 收货地址：阶段三真实化（卡片列表 + 新增/编辑/删除/设默认） -->
        <div v-else v-loading="addrLoading" class="content-card">
          <div class="card-title spread">
            收货地址
            <el-button type="primary" size="small" @click="openAddAddress">新增地址</el-button>
          </div>
          <!-- 空态统一（阶段四）：EmptyState 内置线稿 + 引导文案 + 新增按钮 -->
          <EmptyState v-if="!addresses.length && !addrLoading" description="还没有收货地址">
            <el-button type="primary" size="small" @click="openAddAddress">新增地址</el-button>
          </EmptyState>
          <div class="addr-grid">
            <div v-for="a in addresses" :key="a.id" class="addr-card">
              <div class="who">
                {{ a.receiverName }}
                <span class="phone">{{ a.receiverPhone }}</span>
                <span v-if="a.isDefault === 1" class="tag-default">默认</span>
              </div>
              <div class="addr-line">{{ a.province }} {{ a.city }} {{ a.district }} {{ a.detail }}</div>
              <div class="addr-ops">
                <el-button link class="op-link" @click="openEditAddress(a)">编辑</el-button>
                <!-- 已是默认则隐藏「设为默认」（任务单 §1.5） -->
                <el-button v-if="a.isDefault !== 1" link class="op-link" @click="onSetDefault(a)">
                  设为默认
                </el-button>
                <el-button link class="op-link danger" @click="onDeleteAddress(a)">删除</el-button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 地址表单对话框（本地共享组件：新增/编辑复用，契约 §1.2/1.3 校验） -->
    <AddressFormDialog
      v-model="addrDialogVisible"
      :address="editingAddress"
      :loading="addrDialogLoading"
      @submit="onAddressSubmit"
    />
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

/* 地址 tab：标题行 + 卡片组（与结算页地址卡片同风格） */
.card-title {
  font-size: var(--font-size-md);
  font-weight: 600;
  margin-bottom: var(--space-4);
  color: var(--text-primary);
}
.spread {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.addr-empty {
  margin-bottom: var(--space-3);
}
.addr-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: var(--space-3);
}
.addr-card {
  box-sizing: border-box;
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  padding: var(--space-3) var(--space-4);
  background: var(--bg-surface);
  font-size: var(--font-size-sm);
}
.addr-card .who {
  font-size: var(--font-size-base);
  font-weight: 600;
  margin-bottom: var(--space-1);
  color: var(--text-primary);
}
.addr-card .phone {
  font-weight: 400;
  color: var(--text-secondary);
  margin-left: var(--space-2);
}
.tag-default {
  display: inline-block;
  font-size: var(--font-size-xs);
  padding: 0 var(--space-2);
  border-radius: var(--radius-sm);
  color: var(--text-secondary);
  background: var(--bg-muted);
  margin-left: var(--space-2);
  font-weight: 400;
}
.addr-line {
  color: var(--text-secondary);
  line-height: 1.5;
}
.addr-ops {
  margin-top: var(--space-2);
  display: flex;
  gap: var(--space-3);
}
.op-link {
  color: var(--color-primary);
  padding: 0;
  height: auto;
}
/* 删除：灰字文字按钮 + 二次确认（危险操作不用大红按钮，布局 §6） */
.op-link.danger {
  color: var(--text-secondary);
}
.op-link.danger:hover {
  color: var(--color-error);
}
.note {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
}
</style>