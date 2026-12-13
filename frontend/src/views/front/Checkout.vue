<script setup>
// ==========================================================================
// P06 结算页 —— 阶段三真实化（契约 v1.0 §1/§3.1，布局 §5 P06，dev-2 边界）
// 左：地址卡片组（默认标签/选中主色描边+浅主色底/新增地址对话框）+ 商品清单（数量只读）+ 备注≤200；
// 右：320px sticky 汇总（总额/免运费/应付主色 24px）+ 提交订单。
// 库存不足 400：停留本页，拦截器提示缺货商品名，刷新库存后对应行标红字；成功跳 /orders/:id。
// 勾选 id 由 Cart 经 query ?items=1,2,3 传入（dev-3 契约）；数据源 cart store.items（挂载先 fetchCart）。
// ==========================================================================
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import AddressFormDialog from './AddressFormDialog.vue'
import { getAddresses, createAddress } from '@/api/address'
import { createOrder } from '@/api/order'
import { useCartStore } from '@/stores/cart'

const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()

// 勾选的购物车项 id（Cart 页 query 传入）
const ids = computed(() =>
  String(route.query.items || '')
    .split(',')
    .map(Number)
    .filter((n) => Number.isInteger(n) && n > 0)
)

const addresses = ref([])
const selectedAddressId = ref(null)
const remark = ref('')
const loading = ref(false)
const submitting = ref(false)
const dialogVisible = ref(false)
const dialogLoading = ref(false)
const imgFailed = ref({})

const checkoutItems = computed(() => cartStore.items.filter((i) => ids.value.includes(i.id)))
const totalAmount = computed(() => checkoutItems.value.reduce((s, i) => s + i.unitPrice * i.quantity, 0))

// 行问题标注：已下架 / 库存不足（下单失败后刷新库存即显现；服务端二次校验兜底）
function rowIssue(row) {
  if (row.productStatus === 0) return '已下架'
  if (!row.valid || row.stock < row.quantity) return '库存不足'
  return ''
}

async function loadAddresses() {
  try {
    const res = await getAddresses()
    addresses.value = res.data || []
    // 默认选中：优先默认地址；已选失效则重选
    if (!selectedAddressId.value || !addresses.value.some((a) => a.id === selectedAddressId.value)) {
      const def = addresses.value.find((a) => a.isDefault === 1)
      selectedAddressId.value = def ? def.id : addresses.value[0]?.id ?? null
    }
  } catch {
    // 拦截器已提示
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
  await loadAddresses()
}

// 新增地址（对话框表单校验通过后）
async function onAddAddress(payload) {
  dialogLoading.value = true
  try {
    const res = await createAddress(payload)
    ElMessage.success('地址已新增')
    dialogVisible.value = false
    await loadAddresses()
    selectedAddressId.value = res.data?.id ?? selectedAddressId.value
  } catch {
    // 拦截器已按契约 msg 提示（字段校验/上限 20 条）
  } finally {
    dialogLoading.value = false
  }
}

// 提交订单：七步事务由后端保证；失败整体回滚、停留本页
async function onSubmit() {
  if (submitting.value) return // loading 守卫：同步双击亦防重复
  if (!checkoutItems.value.length) {
    ElMessage.warning('没有可结算的商品')
    return
  }
  if (!selectedAddressId.value) {
    ElMessage.warning('请先选择或新增收货地址')
    return
  }
  submitting.value = true
  try {
    const res = await createOrder({
      addressId: selectedAddressId.value,
      cartItemIds: ids.value,
      remark: remark.value.trim() || undefined
    })
    ElMessage.success('订单提交成功')
    await cartStore.fetchCart().catch(() => {}) // 已下单项被服务端删除，刷新徽标
    router.push(`/orders/${res.data.orderId}`)
  } catch {
    // 400 库存不足/已下架等：拦截器已提示商品名；停留本页，刷新实时库存标红问题行
    try {
      await cartStore.fetchCart()
    } catch {
      // 刷新失败不阻塞停留
    }
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <h1 class="page-title">确认订单</h1>

    <div v-loading="loading" class="checkout-wrap">
      <template v-if="checkoutItems.length">
        <div class="split">
          <!-- 左主区 -->
          <div class="main">
            <!-- ① 收货地址卡片组 -->
            <div class="content-card">
              <div class="card-title">收货地址</div>
              <p v-if="!addresses.length" class="note addr-hint">还没有收货地址，请先新增</p>
              <div class="addr-grid">
                <div
                  v-for="a in addresses"
                  :key="a.id"
                  class="addr-card"
                  :class="{ sel: selectedAddressId === a.id }"
                  @click="selectedAddressId = a.id"
                >
                  <div class="who">
                    {{ a.receiverName }}
                    <span class="phone">{{ a.receiverPhone }}</span>
                    <span v-if="a.isDefault === 1" class="tag-default">默认</span>
                  </div>
                  <div class="addr-line">{{ a.province }} {{ a.city }} {{ a.district }} {{ a.detail }}</div>
                </div>
                <!-- 新增地址：虚线卡片 → 对话框表单 -->
                <div class="addr-card add" @click="dialogVisible = true">+ 新增地址</div>
              </div>
            </div>

            <!-- ② 商品清单（数量只读，改数量回购物车） -->
            <div class="content-card">
              <div class="card-title spread">
                商品清单
                <router-link to="/cart" class="back-link">修改数量请回购物车</router-link>
              </div>
              <el-table :data="checkoutItems">
                <el-table-column label="商品" min-width="260">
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
                        <span class="prod-name">{{ row.productName }}</span>
                        <span v-if="rowIssue(row)" class="issue-text">{{ rowIssue(row) }}</span>
                      </div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="单价" width="110" align="right">
                  <template #default="{ row }">¥{{ row.unitPrice.toFixed(2) }}</template>
                </el-table-column>
                <el-table-column label="数量" width="80" align="center">
                  <template #default="{ row }">{{ row.quantity }}</template>
                </el-table-column>
                <el-table-column label="小计" width="120" align="right">
                  <template #default="{ row }">¥{{ (row.unitPrice * row.quantity).toFixed(2) }}</template>
                </el-table-column>
              </el-table>
            </div>

            <!-- ③ 买家备注（可选，200 字内） -->
            <div class="content-card">
              <div class="card-title">买家备注</div>
              <el-input
                v-model="remark"
                type="textarea"
                :rows="2"
                maxlength="200"
                show-word-limit
                placeholder="选填，200 字以内"
              />
            </div>
          </div>

          <!-- 右汇总 320px sticky -->
          <div class="side">
            <div class="content-card">
              <div class="summary-line">
                <span>商品总额</span><span>¥{{ totalAmount.toFixed(2) }}</span>
              </div>
              <div class="summary-line">
                <span>运费</span><span class="muted">免运费</span>
              </div>
              <div class="summary-total">
                <span>应付总额</span>
                <span class="price"><span class="sym">¥</span><span class="num">{{ totalAmount.toFixed(2) }}</span></span>
              </div>
              <el-button
                type="primary"
                size="large"
                class="submit-btn"
                :loading="submitting"
                @click="onSubmit"
              >
                提交订单
              </el-button>
              <p class="note">提交后生成待支付订单</p>
            </div>
          </div>
        </div>
      </template>

      <!-- 无结算项（query 缺失/购物车已空）：空态 + 返回购物车 -->
      <div v-else-if="!loading" class="content-card">
        <EmptyState description="没有可结算的商品" image="/assets/empty/cart.svg">
          <el-button type="primary" @click="router.push('/cart')">返回购物车</el-button>
        </EmptyState>
      </div>
    </div>

    <!-- 新增地址对话框（本地共享组件，契约 §1.2 校验） -->
    <AddressFormDialog v-model="dialogVisible" :loading="dialogLoading" @submit="onAddAddress" />
  </div>
</template>

<style scoped>
.checkout-wrap {
  min-height: 240px;
}

/* 左右分栏：左自适应 + 右 320px sticky，gap 24（§2.5） */
.split {
  display: flex;
  gap: var(--space-5);
  align-items: flex-start;
}
.main {
  flex: 1;
  min-width: 0;
}
.side {
  width: 320px;
  flex: none;
  position: sticky;
  top: 88px; /* 顶栏 64 + 间距 24 */
}
.content-card + .content-card {
  margin-top: var(--space-4);
}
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
.back-link {
  font-size: var(--font-size-sm);
  font-weight: 400;
}
.addr-hint {
  margin-bottom: var(--space-3);
}

/* 地址卡片组：2 列 gap12（线框 addr-grid） */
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
  cursor: pointer;
}
/* 选中：主色描边 + 浅主色底（布局 P06） */
.addr-card.sel {
  border-color: var(--color-primary);
  background: var(--color-primary-bg);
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
/* 新增地址：虚线卡片 */
.addr-card.add {
  border-style: dashed;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);
  min-height: 88px;
}

/* 商品单元格 */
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
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* 库存不足/已下架：功能性红字（布局 P06 行标红） */
.issue-text {
  font-size: var(--font-size-xs);
  color: var(--color-error);
}

/* 金额汇总 */
.summary-line {
  display: flex;
  justify-content: space-between;
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  margin-bottom: var(--space-3);
}
.summary-line .muted {
  color: var(--text-placeholder);
}
.summary-total {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  border-top: 1px solid var(--divider);
  padding-top: var(--space-3);
  margin: var(--space-3) 0 var(--space-4);
  color: var(--text-primary);
}
.price {
  color: var(--color-primary);
  font-weight: 600;
}
.price .sym {
  font-size: var(--font-size-xs);
}
.price .num {
  font-size: var(--font-size-xl); /* 应付总额 24px（布局 P06） */
}
.submit-btn {
  width: 100%;
}
.note {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
  margin-top: var(--space-2);
}
</style>