<script setup>
// 后台·分类管理（P11，FR-14）：真实 CRUD（阶段二接口契约 v1.0 §3）
// 表格：ID/分类名/排序值/商品数/创建时间/操作；全量列表不分页（契约 §3.1）
// 删除二次确认；400 引用拦截/重名文案由 http.js 拦截器原样 ElMessage，此处不重复弹错
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageTable from '@/components/PageTable.vue'
import {
  listCategories,
  createCategory,
  updateCategory,
  deleteCategory
} from '@/api/admin/category'

const loading = ref(false)
const rows = ref([])

async function load() {
  loading.value = true
  try {
    const res = await listCategories()
    rows.value = res.data || []
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}
onMounted(load)

// ---------- 新增/编辑共用对话框 ----------
const dialogVisible = ref(false)
const editingId = ref(null) // null=新增
const submitting = ref(false)
const formRef = ref()
const form = reactive({ name: '', sortOrder: 0 })
const rules = {
  name: [
    { required: true, message: '请输入分类名', trigger: 'blur' },
    { min: 1, max: 30, message: '分类名须为 1~30 字符', trigger: 'blur' }
  ],
  sortOrder: [
    { type: 'number', min: 0, max: 9999, message: '排序值须为 0~9999 的整数', trigger: 'blur' }
  ]
}

function openCreate() {
  editingId.value = null
  form.name = ''
  form.sortOrder = 0
  dialogVisible.value = true
}
function openEdit(row) {
  editingId.value = row.id
  form.name = row.name
  form.sortOrder = row.sortOrder
  dialogVisible.value = true
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return // 前端校验未过，不发请求
  }
  submitting.value = true
  try {
    const payload = { name: form.name.trim(), sortOrder: form.sortOrder }
    if (editingId.value == null) {
      await createCategory(payload)
      ElMessage.success('分类已新增')
    } else {
      await updateCategory(editingId.value, payload)
      ElMessage.success('分类已更新')
    }
    dialogVisible.value = false
    load()
  } catch {
    /* 400 重名等：拦截器展示后端 msg，对话框保持打开供修改 */
  } finally {
    submitting.value = false
  }
}

// ---------- 删除（二次确认；引用拦截文案原样展示） ----------
async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除分类「${row.name}」？删除后不可恢复。` +
        (row.productCount > 0 ? '该分类下现有商品，后端将拒绝删除。' : ''),
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return // 用户取消
  }
  try {
    await deleteCategory(row.id)
    ElMessage.success('分类已删除')
    load()
  } catch {
    /* 400「该分类下存在商品，无法删除，请先移除或转移商品」由拦截器原样展示 */
  }
}
</script>

<template>
  <div>
    <h2 class="page-title">分类管理</h2>
    <PageTable :data="rows" :loading="loading" :show-pagination="false">
      <template #toolbar>
        <el-button type="primary" @click="openCreate">新增分类</el-button>
      </template>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="分类名" min-width="160" />
      <el-table-column prop="sortOrder" label="排序值" width="100" />
      <el-table-column prop="productCount" label="商品数" width="100" />
      <el-table-column prop="createdAt" label="创建时间" width="180" />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="info" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </PageTable>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId == null ? '新增分类' : '编辑分类'"
      width="420px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="分类名" prop="name">
          <el-input v-model="form.name" maxlength="30" show-word-limit placeholder="1~30 字符" />
        </el-form-item>
        <el-form-item label="排序值" prop="sortOrder">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" :precision="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>