<script setup>
// ==========================================================================
// P05 购物车 —— 阶段三真实化（契约 v1.0 §2，布局 §5 P05，dev-2 边界）
// 数据源 cart store.items（fetchCart 刷新）；勾选态与合计页面本地（dev-3 契约）。
// 标灰三口径（§2.1）：productStatus=0「已下架」/ stock=0「缺货」/ stock<quantity「库存不足，请调整数量」；
// valid=false 或库存不足不可结算（勾选禁用，服务端下单二次校验）。
// 改数量 PUT（超限拦截器提示+回滚服务器态）；删除二次确认；去结算携带勾选 id 跳 /checkout?items=。
// ==========================================================================
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { updateCartItem, deleteCartItem } from '@/api/cart'
import { useCartStore } from '@/stores/cart'

const router = useRouter()
const cartStore = useCartStore()

const loading = ref(false)
const selectedIds = ref([])
const initialized = ref(false)
const imgFailed = ref({})
// 阶段四：删除提交期间行级 loading 禁用防重复
const deletingId = ref(null)

const items = computed(() => cartStore.items)
// 可结算/可勾选：valid 且库存充足（契约 §2.1）
const selectable = (row) => row.valid && row.stock >= row.quantity
const selectableRows = computed(() => items.value.filter(selectable))
const selectedRows = computed(() => items.value.filter((i) => selectedIds.value.includes(i.id)))
const selectedCount = computed(() => selectedRows.value.reduce((s, i) => s + i.quantity, 0))
const selectedTotal = computed(() => selectedRows.value.reduce((s, i) => s + i.unitPrice * i.quantity, 0))
const allSelected = computed(
  () => selectableRows.value.length > 0 && selectableRows.value.every((i) => selectedIds.value.includes(i.id))
)
const someSelected = computed(() => selectedRows.value.length > 0 && !allSelected.value)

// 标灰文案三口径
function invalidLabel(row) {
  if (row.productStatus === 0) return '已下架'
  if (row.stock === 0) return '缺货'
  if (row.stock < row.quantity) return '库存不足，请调整数量'
  return ''
}
// 失效行（valid=false）整行置灰
function rowClass({ row }) {
  return row.valid ? '' : 'row-invalid'
}

// 刷新后同步勾选：首次默认全选可结算项；之后保留仍有效的勾选
function syncSelection() {
  const okIds = selectableRows.value.map((i) => i.id)
  if (!initialized.value) {
    selectedIds.value = okIds
    initialized.value = true
  } else {
    selectedIds.value = selectedIds.value.filter((id) => okIds.includes(id))
  }
}

async function load() {
  loading.value = true
  try {
    await cartStore.fetchCart()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
  syncSelection()
}

function toggle(row, checked) {
  if (checked) {
    if (!selectedIds.value.includes(row.id)) selectedIds.value.push(row.id)
  } else {
    selectedIds.value = selectedIds.value.filter((id) => id !== row.id)
  }
}
function toggleAll(checked) {
  selectedIds.value = checked ? selectableRows.value.map((i) => i.id) : []
}

// 改数量：PUT 成功刷新；失败（超库存/已下架）拦截器提示并回滚服务器态
async function onQty(row, val) {
  if (!val || val === row.quantity) return
  try {
    await updateCartItem(row.id, val)
  } catch {
    // 超限等：拦截器已按契约 msg 提示
  }
  await cartStore.fetchCart().catch(() => {})
  syncSelection()
}

// 删除：二次确认（布局 §6 危险操作）+ 行级 loading 防重复（阶段四）
async function onDelete(row) {
  if (deletingId.value !== null) return
  try {
    await ElMessageBox.confirm(`确定从购物车删除「${row.productName}」吗？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return // 用户取消
  }
  deletingId.value = row.id
  try {
    await deleteCartItem(row.id)
    ElMessage.success('已删除')
  } catch {
    // 拦截器已提示
  }
  await cartStore.fetchCart().catch(() => {})
  syncSelection()
  deletingId.value = null
}

// 去结算：携带勾选 cartItemIds（dev-3 约定 query 传递）
function goCheckout() {
  const ids = selectedRows.value.map((i) => i.id)
  router.push({ path: '/checkout', query: { items: ids.join(',') } })
}

onMounted(load)
</script>

<template>
  <div>
    <h1 class="page-title">购物车</h1>

    <div v-loading="loading" class="cart-wrap">
      <template v-if="items.length">
        <!-- 白卡片表格：表头浅灰底（tokens 已映射）；失效行置灰 -->
        <div class="content-card table-card">
          <el-table :data="items" :row-class-name="rowClass">
            <!-- 勾选（失效/库存不足禁用） -->
            <el-table-column width="48">
              <template #header>
                <el-checkbox
                  :model-value="allSelected"
                  :indeterminate="someSelected"
                  @change="toggleAll"
                />
              </template>
              <template #default="{ row }">
                <el-checkbox
                  :model-value="selectedIds.includes(row.id)"
                  :disabled="!selectable(row)"
                  @change="(v) => toggle(row, v)"
                />
              </template>
            </el-table-column>
            <!-- 商品：56px 图 + 名（点击进详情）+ 失效文案 -->
            <el-table-column label="商品" min-width="280">
              <template #default="{ row }">
                <div class="prod-cell">
                  <img
                    v-if="row.productImage && !imgFailed[row.id]"
                    :src="row.productImage"
                    :alt="row.productName"
                    class="thumb"
                    @error="imgFailed[row.id] = true"
                  />
                  <div v-else class="img-placeholder thumb">暂无图片</div>
                  <div class="prod-info">
                    <router-link :to="`/product/${row.productId}`" class="prod-name">
                      {{ row.productName }}
                    </router-link>
                    <span v-if="invalidLabel(row)" class="invalid-text" :class="{ warn: row.valid }">
                      {{ invalidLabel(row) }}
                    </span>
                  </div>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="单价" width="110" align="right">
              <template #default="{ row }">¥{{ row.unitPrice.toFixed(2) }}</template>
            </el-table-column>
            <!-- 数量步进器：1~库存；失效禁用 -->
            <el-table-column label="数量" width="150" align="center">
              <template #default="{ row }">
                <el-input-number
                  :model-value="row.quantity"
                  :min="1"
                  :max="Math.max(row.stock, 1)"
                  :disabled="!row.valid"
                  size="small"
                  @change="(v) => onQty(row, v)"
                />
              </template>
            </el-table-column>
            <el-table-column label="小计" width="120" align="right">
              <template #default="{ row }">
                <span class="subtotal">¥{{ (row.unitPrice * row.quantity).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <!-- 操作：灰字文字按钮 + 二次确认（布局 §6） -->
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button
                  link
                  class="del-btn"
                  :loading="deletingId === row.id"
                  :disabled="deletingId !== null"
                  @click="onDelete(row)"
                >
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 底部结算条：已选 n 件 + 合计主色 + 去结算（未勾选禁用） -->
        <div class="checkout-bar">
          <div class="bar-left">
            已选 <b>{{ selectedCount }}</b> 件
            <span class="bar-total">
              合计 <span class="price"><span class="sym">¥</span><span class="num">{{ selectedTotal.toFixed(2) }}</span></span>
            </span>
          </div>
          <el-button type="primary" size="large" :disabled="selectedCount === 0" @click="goCheckout">
            去结算
          </el-button>
        </div>
      </template>

      <!-- 空购物车：A4-1 插画 + 去逛逛 -->
      <div v-else-if="!loading" class="content-card">
        <EmptyState description="购物车还是空的" image="/assets/empty/cart.svg">
          <el-button type="primary" @click="router.push('/')">去逛逛</el-button>
        </EmptyState>
      </div>
    </div>
  </div>
</template>

<style scoped>
.cart-wrap {
  min-height: 200px;
}
.table-card {
  padding: var(--space-4);
}

/* 商品单元格：56px 图 + 名 + 失效文案 */
.prod-cell {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}
.thumb {
  width: 56px;
  height: 56px;
  flex: none;
  border-radius: var(--radius-sm);
  object-fit: cover;
  display: block;
}
.prod-info {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}
.prod-name {
  color: var(--text-primary);
  font-size: var(--font-size-base);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.prod-name:hover {
  color: var(--color-primary);
}
/* 失效文案：已下架/缺货灰字；库存不足为功能性提示（--color-error） */
.invalid-text {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
}
.invalid-text.warn {
  color: var(--color-error);
}

/* 失效行整行置灰（背景取 --bg-subtle 令牌，线框 invalid 行口径；dev-3 已补令牌） */
:deep(.row-invalid td) {
  color: var(--text-placeholder);
  background: var(--bg-subtle);
}
:deep(.row-invalid .prod-name) {
  color: var(--text-placeholder);
}

/* 小计金额：14px 右对齐（表格金额口径 §2.3） */
.subtotal {
  font-variant-numeric: tabular-nums;
}

/* 删除：灰字文字按钮（危险操作不用大红按钮，布局 §6） */
.del-btn {
  color: var(--text-secondary);
}
.del-btn:hover {
  color: var(--color-error);
}

/* 底部结算条：sticky bottom（线框 checkout-bar） */
.checkout-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-4) var(--space-5);
  background: var(--bg-surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  margin-top: var(--space-4);
  position: sticky;
  bottom: var(--space-4);
}
.bar-left {
  font-size: var(--font-size-base);
  color: var(--text-secondary);
}
.bar-left b {
  color: var(--text-primary);
}
.bar-total {
  margin-left: var(--space-5);
}
.price {
  color: var(--color-primary);
  font-weight: 600;
}
.price .sym {
  font-size: var(--font-size-xs);
}
.price .num {
  font-size: var(--font-size-lg);
}
</style>