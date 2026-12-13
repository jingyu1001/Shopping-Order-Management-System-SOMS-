<script setup>
// 后台·用户管理（P14，FR-17）：真实化（阶段四接口契约 v1.0 §1）
// 筛选（keyword 用户名/昵称模糊、角色 CUSTOMER/ADMIN、状态 0/1）+ 表格 + 分页 size=10
// 管理员行不显示操作按钮（自身与他人皆禁，防锁死；服务端 400「管理员账号不可禁用」兜底）
// 禁用/启用二次确认（禁用提示「禁用后该用户下次登录将被拒绝」）；400/404 文案拦截器原样展示
// 不提供删除用户（契约硬边界，dev 不得添加）
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageTable from '@/components/PageTable.vue'
import { listUsers, updateUserStatus } from '@/api/admin/user'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const filters = reactive({ keyword: '', role: null, status: null })

function buildParams() {
  const p = { page: page.value, size: size.value }
  const kw = filters.keyword.trim()
  if (kw) p.keyword = kw
  if (filters.role != null) p.role = filters.role // 字符串口径（架构 v1.2 §7.1）
  if (filters.status != null) p.status = filters.status
  return p
}

async function load() {
  loading.value = true
  try {
    const res = await listUsers(buildParams())
    rows.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}
function onQuery() {
  page.value = 1
  load()
}
function onReset() {
  filters.keyword = ''
  filters.role = null
  filters.status = null
  page.value = 1
  load()
}
function onPageChange(v) {
  page.value = v
  load()
}
function onSizeChange(v) {
  size.value = v
  page.value = 1
  load()
}
onMounted(load)

// ---------- 禁用/启用（仅顾客行；二次确认） ----------
async function toggleStatus(row) {
  const disabling = row.status === 1
  try {
    await ElMessageBox.confirm(
      disabling
        ? `确定禁用用户「${row.username}」？禁用后该用户下次登录将被拒绝。`
        : `确定启用用户「${row.username}」？启用后该用户可正常登录。`,
      disabling ? '禁用确认' : '启用确认',
      { type: 'warning', confirmButtonText: disabling ? '禁用' : '启用', cancelButtonText: '取消' }
    )
  } catch {
    return // 用户取消
  }
  try {
    await updateUserStatus(row.id, disabling ? 0 : 1)
    ElMessage.success(disabling ? '已禁用' : '已启用')
    load()
  } catch {
    /* 400「管理员账号不可禁用」/404「用户不存在」等由拦截器原样展示 */
  }
}
</script>

<template>
  <div>
    <h2 class="page-title">用户管理</h2>
    <PageTable
      :data="rows"
      :loading="loading"
      :total="total"
      :page="page"
      :size="size"
      @query="onQuery"
      @reset="onReset"
      @update:page="onPageChange"
      @update:size="onSizeChange"
    >
      <template #filter>
        <el-input
          v-model="filters.keyword"
          placeholder="用户名/昵称"
          clearable
          maxlength="20"
          style="width: 180px"
          @keyup.enter="onQuery"
        />
        <el-select v-model="filters.role" placeholder="角色" clearable style="width: 130px">
          <el-option label="顾客" value="CUSTOMER" />
          <el-option label="管理员" value="ADMIN" />
        </el-select>
        <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="正常" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
      </template>

      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" min-width="130" />
      <el-table-column prop="nickname" label="昵称" min-width="120" />
      <el-table-column label="手机号" width="130">
        <template #default="{ row }">{{ row.phone || '—' }}</template>
      </el-table-column>
      <el-table-column label="角色" width="100">
        <template #default="{ row }">
          <span class="user-tag" :class="row.role === 'ADMIN' ? 'user-tag--admin' : 'user-tag--customer'">
            {{ row.role === 'ADMIN' ? '管理员' : '顾客' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <span class="user-tag" :class="row.status === 1 ? 'user-tag--on' : 'user-tag--off'">
            {{ row.status === 1 ? '正常' : '禁用' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="注册时间" width="170" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <!-- 管理员行不显示操作按钮（自身与他人皆禁，防锁死） -->
          <template v-if="row.role !== 'ADMIN'">
            <el-button v-if="row.status === 1" link type="info" @click="toggleStatus(row)">禁用</el-button>
            <el-button v-else link type="primary" @click="toggleStatus(row)">启用</el-button>
          </template>
          <span v-else class="user-manage__no-action">—</span>
        </template>
      </el-table-column>
    </PageTable>
  </div>
</template>

<style scoped>
/* 角色/状态标签：仅取令牌值（布局 P14：顾客灰底/管理员主色浅底；状态色不扩散纪律） */
.user-tag {
  display: inline-block;
  font-size: var(--font-size-xs);
  line-height: 1.5;
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  white-space: nowrap;
}
.user-tag--admin {
  color: var(--color-primary);
  background: var(--color-primary-bg);
}
.user-tag--customer {
  color: var(--text-secondary);
  background: var(--bg-muted);
}
.user-tag--on {
  color: var(--text-secondary);
  background: var(--bg-muted);
}
.user-tag--off {
  color: var(--text-placeholder);
  background: var(--bg-muted);
}
.user-manage__no-action {
  color: var(--text-placeholder);
}
</style>