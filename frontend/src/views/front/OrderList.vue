<script setup>
// ==========================================================================
// P07 订单列表 —— 阶段三真实化（契约 v1.0 §3.2/3.4/3.5/3.6，布局 §5 P07）
// 阶段四打磨：三操作按钮提交期间 loading 禁用防重复（actingId 行级标记，
// 操作期间全列表操作禁用防并发混淆；服务端幂等/409 兜底不变）。
// 状态 tabs（全部/0/10/20/30/40）真实筛选分页（size=10）；订单卡片（订单号/时间/
// OrderStatusTag/首件快照+等n件/共n件合计）；状态按钮映射严格按 P07 表：
//   待支付=立即支付+取消订单；已支付=无操作；已发货=确认收货；已完成/已取消=仅查看详情。
// 三操作二次确认；409 拦截器提示后刷新列表；空态 order.svg+去下单。
// ==========================================================================
import { ref, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import { getOrders, payOrder, cancelOrder, confirmOrder } from '@/api/order'

const router = useRouter()

const TABS = [
  { label: '全部', value: null },
  { label: '待支付', value: 0 },
  { label: '已支付', value: 10 },
  { label: '已发货', value: 20 },
  { label: '已完成', value: 30 },
  { label: '已取消', value: 40 }
]
const activeStatus = ref(null)
const records = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 10 // 订单列表默认 10（契约 §3.2）
const loading = ref(false)
const imgFailed = ref({})
// 阶段四：正在执行操作的订单 id（提交期间 loading 禁用防重复）
const actingId = ref(null)

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, size: pageSize }
    if (activeStatus.value !== null) params.status = activeStatus.value
    const res = await getOrders(params)
    const data = res.data || {}
    records.value = data.records || []
    total.value = data.total || 0
    imgFailed.value = {}
  } catch {
    records.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function switchTab(value) {
  activeStatus.value = value
  page.value = 1
  load()
}
watch(page, () => load())

// ---------- 三操作（二次确认 + actingId 防重复；409 拦截器提示后刷新） ----------
async function onPay(row) {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm(`应付金额 ¥${row.totalAmount.toFixed(2)}，确认支付？`, '模拟收银台', {
      confirmButtonText: '确认支付',
      cancelButtonText: '取消',
      type: 'info'
    })
  } catch {
    return
  }
  actingId.value = row.id
  try {
    await payOrder(row.id)
    ElMessage.success('支付成功')
  } catch {
    // 409「订单状态已变化，请刷新后重试」等：拦截器已提示
  }
  await load()
  actingId.value = null
}

async function onCancel(row) {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm('取消后库存回补，不可恢复。确定取消该订单吗？', '取消订单', {
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch {
    return
  }
  actingId.value = row.id
  try {
    await cancelOrder(row.id)
    ElMessage.success('订单已取消，库存已回补')
  } catch {
    // 拦截器已提示
  }
  await load()
  actingId.value = null
}

async function onConfirm(row) {
  if (actingId.value !== null) return
  try {
    await ElMessageBox.confirm('请确认已收到商品，确认收货后订单完成。', '确认收货', {
      confirmButtonText: '确认收货',
      cancelButtonText: '取消',
      type: 'info'
    })
  } catch {
    return
  }
  actingId.value = row.id
  try {
    await confirmOrder(row.id)
    ElMessage.success('已确认收货')
  } catch {
    // 拦截器已提示
  }
  await load()
  actingId.value = null
}

function goDetail(row) {
  router.push(`/orders/${row.id}`)
}

onMounted(load)
</script>

<template>
  <div>
    <h1 class="page-title">我的订单</h1>

    <!-- 状态标签页：下划线式，激活主色（线框 tabs） -->
    <div class="tabs">
      <span
        v-for="t in TABS"
        :key="String(t.value)"
        :class="{ on: activeStatus === t.value }"
        @click="switchTab(t.value)"
      >
        {{ t.label }}
      </span>
    </div>

    <div v-loading="loading" class="list-wrap">
      <template v-if="records.length">
        <!-- 订单卡片：每单一卡，整卡可点进详情 -->
        <div v-for="o in records" :key="o.id" class="order-card" @click="goDetail(o)">
          <div class="head">
            <span class="order-no">{{ o.orderNo }}</span>
            <span class="time">{{ o.createdAt }}</span>
            <OrderStatusTag :status="o.status" />
          </div>
          <div class="items">
            <div class="order-item">
              <img
                v-if="o.firstItemImage && !imgFailed[o.id]"
                :src="o.firstItemImage"
                :alt="o.firstItemName"
                class="thumb"
                @error="imgFailed[o.id] = true"
              />
              <div v-else class="img-placeholder thumb">暂无图片</div>
              <span class="name">{{ o.firstItemName }}</span>
              <span v-if="o.itemCount > 1" class="more">等 {{ o.itemCount }} 件</span>
            </div>
          </div>
          <div class="foot">
            <div class="amount">
              共 {{ o.itemCount }} 件 合计
              <span class="price">¥{{ o.totalAmount.toFixed(2) }}</span>
            </div>
            <!-- 状态按钮映射（P07 表，硬验收点：已支付后无取消按钮）；
                 阶段四：提交期间 loading 禁用防重复 -->
            <div class="ops" @click.stop>
              <template v-if="o.status === 0">
                <el-button
                  type="primary"
                  size="small"
                  :loading="actingId === o.id"
                  :disabled="actingId !== null"
                  @click="onPay(o)"
                >
                  立即支付
                </el-button>
                <el-button
                  size="small"
                  :loading="actingId === o.id"
                  :disabled="actingId !== null"
                  @click="onCancel(o)"
                >
                  取消订单
                </el-button>
              </template>
              <span v-else-if="o.status === 10" class="wait-text">等待发货</span>
              <el-button
                v-else-if="o.status === 20"
                type="primary"
                size="small"
                :loading="actingId === o.id"
                :disabled="actingId !== null"
                @click="onConfirm(o)"
              >
                确认收货
              </el-button>
              <el-button v-else size="small" @click="goDetail(o)">查看详情</el-button>
            </div>
          </div>
        </div>

        <!-- 分页：底部居中 -->
        <div v-if="total > pageSize" class="pager">
          <el-pagination
            v-model:current-page="page"
            :page-size="pageSize"
            :total="total"
            layout="prev, pager, next"
            background
          />
        </div>
      </template>

      <!-- 空态：A4-2 插画 + 去下单 -->
      <div v-else-if="!loading" class="content-card">
        <EmptyState description="还没有相关订单" image="/assets/empty/order.svg">
          <el-button type="primary" @click="router.push('/')">去下单</el-button>
        </EmptyState>
      </div>
    </div>
  </div>
</template>

<style scoped>
/* 下划线式 tabs：激活主色 600 + 2px 主色下划线（线框 tabs） */
.tabs {
  display: flex;
  gap: var(--space-6);
  border-bottom: 1px solid var(--border);
  margin-bottom: var(--space-4);
}
.tabs span {
  padding: var(--space-3) 2px;
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  cursor: pointer;
  user-select: none;
}
.tabs span.on {
  color: var(--color-primary);
  font-weight: 600;
  border-bottom-color: var(--color-primary);
}

.list-wrap {
  min-height: 200px;
}

/* 订单卡片：白底 1px 边框 6px 圆角，静态无阴影 */
.order-card {
  background: var(--bg-surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  margin-bottom: var(--space-4);
  cursor: pointer;
}
.order-card:hover {
  box-shadow: var(--shadow-1);
}
.head {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  padding: var(--space-3) var(--space-5);
  border-bottom: 1px solid var(--divider);
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}
.head .order-no {
  font-variant-numeric: tabular-nums;
}
.head :deep(.order-status-tag) {
  margin-left: auto;
}
.items {
  padding: var(--space-3) var(--space-5);
}
.order-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-1) 0;
}
.thumb {
  width: 56px;
  height: 56px;
  flex: none;
  border-radius: var(--radius-sm);
  object-fit: cover;
  display: block;
}
.order-item .name {
  flex: 1;
  min-width: 0;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.order-item .more {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  flex: none;
}
.foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-3) var(--space-5);
  border-top: 1px solid var(--divider);
}
.amount {
  font-size: var(--font-size-base);
  color: var(--text-secondary);
}
/* 合计金额：主色 16px/600（布局 P07） */
.price {
  color: var(--color-primary);
  font-size: var(--font-size-md);
  font-weight: 600;
}
.wait-text {
  font-size: var(--font-size-sm);
  color: var(--text-placeholder);
}
.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-5);
}
</style>