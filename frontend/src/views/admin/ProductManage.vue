<script setup>
// 后台·商品管理（P12，FR-15）：真实 CRUD（阶段二接口契约 v1.0 §4）
// 筛选条（关键词/分类/状态）+ 表格（缩略图48px/名/分类/价格右对齐/库存/状态Switch/创建时间/操作）+ 分页 size=10
// Switch：PUT status 幂等；UI 绑定 row.status，失败不写值即自动回滚
// 编辑回显：走 GET /api/admin/products/{id}（可查下架、含 description，契约 §4.2）
// 删除二次确认；订单引用拦截文案由拦截器原样展示，不重复弹错
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageTable from '@/components/PageTable.vue'
import { getCategories } from '@/api/product'
import {
  listProducts,
  getProduct,
  createProduct,
  updateProduct,
  updateProductStatus,
  deleteProduct
} from '@/api/admin/product'

// ---------- 列表与筛选 ----------
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10) // 后台默认 10（布局 §6）
const filters = reactive({ keyword: '', categoryId: null, status: null })
const categories = ref([])
// 缩略图加载失败回退灰占位（布局 §6：图片加载失败回退占位块）
const failedImages = ref(new Set())

async function loadCategories() {
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    /* 拦截器已提示 */
  }
}

function buildParams() {
  const p = { page: page.value, size: size.value }
  const kw = filters.keyword.trim()
  if (kw) p.keyword = kw
  if (filters.categoryId != null) p.categoryId = filters.categoryId
  if (filters.status != null) p.status = filters.status
  return p
}

async function load() {
  loading.value = true
  try {
    const res = await listProducts(buildParams())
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
  filters.categoryId = null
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
onMounted(() => {
  loadCategories()
  load()
})

// ---------- 状态 Switch（幂等；失败回滚 UI） ----------
async function onStatusChange(row, val) {
  try {
    await updateProductStatus(row.id, val)
    row.status = val // 成功才写值；失败时 row.status 不变，Switch 视觉自动回滚
    ElMessage.success(val === 1 ? '已上架' : '已下架')
  } catch {
    /* 拦截器已提示后端 msg；不写值即回滚 */
  }
}

// ---------- 新增/编辑共用对话框 ----------
const dialogVisible = ref(false)
const editingId = ref(null) // null=新增
const detailLoading = ref(false)
const submitting = ref(false)
const formRef = ref()
const emptyForm = () => ({
  name: '',
  categoryId: null,
  price: 0.01,
  stock: 0,
  imageUrl: '',
  description: '',
  status: 1
})
const form = reactive(emptyForm())
const rules = {
  name: [
    { required: true, message: '请输入商品名', trigger: 'blur' },
    { min: 1, max: 100, message: '商品名须为 1~100 字符', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  price: [
    { required: true, message: '请输入价格', trigger: 'blur' },
    { type: 'number', min: 0.01, max: 99999999.99, message: '价格须大于 0 且不超过 99999999.99', trigger: 'blur' }
  ],
  stock: [
    { required: true, message: '请输入库存', trigger: 'blur' },
    { type: 'number', min: 0, message: '库存须为 ≥0 的整数', trigger: 'blur' }
  ]
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, emptyForm())
  dialogVisible.value = true
  detailLoading.value = true
  try {
    // 编辑回显走 admin 详情接口（含下架商品与 description；列表行数据不含描述，不可直接用）
    const res = await getProduct(row.id)
    const d = res.data
    Object.assign(form, {
      name: d.name,
      categoryId: d.categoryId,
      price: d.price,
      stock: d.stock,
      imageUrl: d.imageUrl || '',
      description: d.description || '',
      status: d.status
    })
  } catch {
    dialogVisible.value = false // 404 等由拦截器提示
  } finally {
    detailLoading.value = false
  }
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return // 前端校验未过，不发请求
  }
  submitting.value = true
  // 全量更新语义（契约 §4.4）：所有字段按提交值覆盖
  const payload = {
    name: form.name.trim(),
    categoryId: form.categoryId,
    price: form.price,
    stock: form.stock,
    imageUrl: form.imageUrl.trim(),
    description: form.description,
    status: form.status
  }
  try {
    if (editingId.value == null) {
      await createProduct(payload)
      ElMessage.success('商品已新增')
    } else {
      await updateProduct(editingId.value, payload)
      ElMessage.success('商品已更新')
    }
    dialogVisible.value = false
    load()
  } catch {
    /* 400 校验/「所选分类不存在」等：拦截器展示后端 msg，对话框保持打开 */
  } finally {
    submitting.value = false
  }
}

// ---------- 删除（二次确认；订单引用拦截文案原样展示） ----------
async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除商品「${row.name}」？删除后不可恢复；存在历史订单时后端将拒绝删除。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return // 用户取消
  }
  try {
    await deleteProduct(row.id)
    ElMessage.success('商品已删除')
    load()
  } catch {
    /* 400「该商品存在历史订单，无法删除，建议改为下架」由拦截器原样展示 */
  }
}

// 金额两位小数（布局 §2.3：表格内金额 14px 右对齐）
function fmtPrice(v) {
  return Number(v).toFixed(2)
}
</script>

<template>
  <div>
    <h2 class="page-title">商品管理</h2>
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
          placeholder="商品名关键词"
          clearable
          maxlength="50"
          style="width: 200px"
          @keyup.enter="onQuery"
        />
        <el-select
          v-model="filters.categoryId"
          placeholder="分类"
          clearable
          style="width: 140px"
        >
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select v-model="filters.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="上架" :value="1" />
          <el-option label="下架" :value="0" />
        </el-select>
      </template>
      <template #toolbar>
        <el-button type="primary" @click="openCreate">新增商品</el-button>
      </template>

      <el-table-column label="缩略图" width="80">
        <template #default="{ row }">
          <img
            v-if="row.imageUrl && !failedImages.has(row.id)"
            :src="row.imageUrl"
            class="product-thumb"
            alt=""
            @error="failedImages.add(row.id)"
          />
          <div v-else class="img-placeholder product-thumb">暂无图片</div>
        </template>
      </el-table-column>
      <el-table-column prop="name" label="商品名" min-width="180" show-overflow-tooltip />
      <el-table-column prop="categoryName" label="分类" width="120" />
      <el-table-column label="价格" width="110" align="right">
        <template #default="{ row }">{{ fmtPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="stock" label="库存" width="90" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status"
            :active-value="1"
            :inactive-value="0"
            @change="(v) => onStatusChange(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="130" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="info" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </PageTable>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId == null ? '新增商品' : '编辑商品'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="formRef"
        v-loading="detailLoading"
        :model="form"
        :rules="rules"
        label-width="90px"
      >
        <el-form-item label="商品名" prop="name">
          <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="1~100 字符" />
        </el-form-item>
        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="价格" prop="price">
          <el-input-number
            v-model="form.price"
            :precision="2"
            :min="0.01"
            :max="99999999.99"
            :step="1"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="库存" prop="stock">
          <el-input-number
            v-model="form.stock"
            :precision="0"
            :min="0"
            :step="1"
            controls-position="right"
          />
        </el-form-item>
        <el-form-item label="图片 URL" prop="imageUrl">
          <el-input v-model="form.imageUrl" maxlength="255" placeholder="/assets/products/xxx.jpg" />
          <div class="form-tip">
            素材约定：/assets/products/&lt;文件名&gt;.jpg（与素材库文件名一致）；留空则前台显示灰色占位图
          </div>
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="2000"
            show-word-limit
            placeholder="选填，≤2000 字符"
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">上架</el-radio>
            <el-radio :value="0">下架</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.product-thumb {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-sm);
  object-fit: cover;
  display: block;
}
.form-tip {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
  line-height: 1.5;
  margin-top: var(--space-1);
}
</style>