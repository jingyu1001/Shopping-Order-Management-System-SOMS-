<script setup>
// ==========================================================================
// P08 订单详情 —— 阶段三真实化（契约 v1.0 §3.3~3.6，布局 §5 P08）
// 阶段四打磨：三操作按钮提交期间 loading 禁用防重复（acting 标记；
// 服务端幂等/409 兜底不变）。
// 状态头卡（大号 OrderStatusTag + 说明 + 按状态操作按钮，**已支付后隐藏取消**硬验收点）；
// 横向 steps 时间线（未发生灰字「—」；已取消改两节点）；地址快照卡 + 买家备注；
// 商品快照清单（不受改价/下架影响）；金额汇总；三操作二次确认；409 刷新详情；越权 404 跳列表。
// ==========================================================================
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import { getOrderDetail, payOrder, cancelOrder, confirmOrder } from '@/api/order'

const route = useRoute()
const router = useRouter()

const order = ref(null)
const loading = ref(false)
const loadError = ref('')
const imgFailed = ref({})
// 阶段四：操作提交期间 loading 禁用防重复
const acting = ref(false)

// 状态说明文案
const STATUS_DESC = {
  0: '订单待支付，请尽快完成支付',
  10: '已支付，等待商家发货',
  20: '商品已发货，请留意收货',
  30: '交易已完成，感谢购买',
  40: '订单已取消，库存已回补'
}
const statusDesc = computed(() => STATUS_DESC[order.value?.status] || '')

// 时间线：正常四节点；已取消改两节点（提交订单→已取消）
const steps = computed(() => {
  const o = order.value
  if (!o) return []
  const t = o.timeline || {}
  if (o.status === 40) {
    return [
      { label: '提交订单', time: t.createdAt },
      { label: '已取消', time: t.cancelTime }
    ]
  }
  return [
    { label: '提交订单', time: t.createdAt },
    { label: '支付', time: t.payTime },
    { label: '发货', time: t.shipTime },
    { label: '完成', time: t.finishTime }
  ]
})
// 当前节点 = 首个未发生时间的节点（全部发生则无 cur）
const curStep = computed(() => steps.value.findIndex((s) => !s.time))

// 商品总额 = Σ快照小计
const goodsTotal = computed(() =>
  (order.value?.items || []).reduce((s, i) => s + i.subtotal, 0)
)

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await getOrderDetail(route.params.id)
    order.value = res.data
    imgFailed.value = {}
  } catch (err) {
    order.value = null
    // 越权/不存在 404「订单不存在」：拦截器已提示，跳列表（任务单 §1.4）
    if (err?.message && err.message.includes('订单不存在')) {
      router.replace('/orders')
      return
    }
    loadError.value = err?.message || '订单加载失败'
  } finally {
    loading.value = false
  }
}

// ---------- 三操作（二次确认 + acting 防重复；成功/409 均刷新详情） ----------
async function onPay() {
  if (acting.value) return
  try {
    await ElMessageBox.confirm(
      `应付金额 ¥${order.value.totalAmount.toFixed(2)}，确认支付？`,
      '模拟收银台',
      { confirmButtonText: '确认支付', cancelButtonText: '取消', type: 'info' }
    )
  } catch {
    return
  }
  acting.value = true
  try {
    await payOrder(order.value.id)
    ElMessage.success('支付成功')
  } catch {
    // 409「订单状态已变化，请刷新后重试」：拦截器已提示
  }
  await load()
  acting.value = false
}

async function onCancel() {
  if (acting.value) return
  try {
    await ElMessageBox.confirm('取消后库存回补，不可恢复。确定取消该订单吗？', '取消订单', {
      confirmButtonText: '取消订单',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch {
    return
  }
  acting.value = true
  try {
    await cancelOrder(order.value.id)
    ElMessage.success('订单已取消，库存已回补')
  } catch {
    // 拦截器已提示
  }
  await load()
  acting.value = false
}

async function onConfirm() {
  if (acting.value) return
  try {
    await ElMessageBox.confirm('请确认已收到商品，确认收货后订单完成。', '确认收货', {
      confirmButtonText: '确认收货',
      cancelButtonText: '取消',
      type: 'info'
    })
  } catch {
    return
  }
  acting.value = true
  try {
    await confirmOrder(order.value.id)
    ElMessage.success('已确认收货')
  } catch {
    // 拦截器已提示
  }
  await load()
  acting.value = false
}

watch(
  () => route.params.id,
  (v) => {
    if (v) load()
  }
)
onMounted(load)
</script>

<template>
  <div v-loading="loading" class="detail-wrap">
    <template v-if="order">
      <!-- 面包屑：我的订单 / 订单详情 -->
      <div class="breadcrumb">
        <router-link to="/orders">我的订单</router-link>
        <span class="sep">/</span>
        <b>订单详情</b>
      </div>

      <!-- ① 状态头卡：大号标签 + 说明 + 按状态操作（已支付后隐藏取消，硬验收点）；
           阶段四：提交期间 loading 禁用防重复 -->
      <div class="content-card">
        <div class="status-head">
          <OrderStatusTag :status="order.status" large />
          <span class="status-desc">{{ statusDesc }}</span>
          <div class="ops">
            <template v-if="order.status === 0">
              <el-button type="primary" :loading="acting" :disabled="acting" @click="onPay">
                立即支付
              </el-button>
              <el-button :loading="acting" :disabled="acting" @click="onCancel">取消订单</el-button>
            </template>
            <el-button
              v-else-if="order.status === 20"
              type="primary"
              :loading="acting"
              :disabled="acting"
              @click="onConfirm"
            >
              确认收货
            </el-button>
          </div>
        </div>

        <!-- ② 状态时间线（横向 steps；未发生灰字「—」；已取消两节点） -->
        <div class="steps">
          <div
            v-for="(s, idx) in steps"
            :key="s.label"
            class="step"
            :class="{ done: !!s.time, cur: idx === curStep }"
          >
            <div class="dot"></div>
            <div class="label">{{ s.label }}</div>
            <div class="t">{{ s.time || '—' }}</div>
          </div>
        </div>
      </div>

      <!-- ③ 收货信息卡：地址快照（不随地址管理变化）+ 买家备注 -->
      <div class="content-card">
        <div class="card-title">收货信息</div>
        <div class="addr-line">
          <b>{{ order.addressSnapshot?.receiverName }}</b>
          <span class="phone">{{ order.addressSnapshot?.receiverPhone }}</span>
        </div>
        <div class="addr-detail">
          {{ order.addressSnapshot?.province }} {{ order.addressSnapshot?.city }}
          {{ order.addressSnapshot?.district }} {{ order.addressSnapshot?.detail }}
        </div>
        <div class="remark">买家备注：{{ order.remark || '无' }}</div>
      </div>

      <!-- ④ 商品快照清单（快照价，不随改价变化） -->
      <div class="content-card">
        <div class="card-title">商品清单</div>
        <el-table :data="order.items">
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
                <span class="prod-name">{{ row.productName }}</span>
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
            <template #default="{ row }">¥{{ row.subtotal.toFixed(2) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <!-- ⑤ 金额汇总 + 元信息 -->
      <div class="content-card">
        <div class="summary-line">
          <span>商品总额</span><span>¥{{ goodsTotal.toFixed(2) }}</span>
        </div>
        <div class="summary-line">
          <span>运费</span><span class="muted">免运费</span>
        </div>
        <div class="summary-total">
          <span>实付金额</span>
          <span class="price"><span class="sym">¥</span><span class="num">{{ order.totalAmount.toFixed(2) }}</span></span>
        </div>
        <div class="meta">
          <span>订单号：{{ order.orderNo }}</span>
          <span>下单时间：{{ order.timeline?.createdAt }}</span>
        </div>
      </div>
    </template>

    <!-- 加载失败（非 404）：空态 + 返回订单列表 -->
    <div v-else-if="!loading" class="content-card">
      <EmptyState :description="loadError || '订单加载失败'">
        <el-button @click="router.push('/orders')">返回订单列表</el-button>
      </EmptyState>
    </div>
  </div>
</template>

<style scoped>
.detail-wrap {
  min-height: 240px;
}
.breadcrumb {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-bottom: var(--space-4);
}
.breadcrumb b {
  color: var(--text-primary);
  font-weight: 400;
}
.breadcrumb .sep {
  margin: 0 var(--space-2);
  color: var(--text-placeholder);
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

/* 状态头：大号标签 + 说明 + 右侧操作 */
.status-head {
  display: flex;
  align-items: center;
  gap: var(--space-4);
}
.status-desc {
  font-size: var(--font-size-base);
  color: var(--text-secondary);
}
.status-head .ops {
  margin-left: auto;
  display: flex;
  gap: var(--space-3);
}

/* 横向时间线（线框 steps）：点 12px + 连线 2px；done/cur 主色，未发生灰字 */
.steps {
  display: flex;
  margin-top: var(--space-5);
}
.step {
  flex: 1;
  text-align: center;
  position: relative;
  font-size: var(--font-size-sm);
  color: var(--text-placeholder);
}
.step .dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: var(--border);
  margin: 0 auto var(--space-2);
  position: relative;
  z-index: 1;
}
.step::before {
  content: '';
  position: absolute;
  top: 5px;
  left: -50%;
  width: 100%;
  height: 2px;
  background: var(--divider);
}
.step:first-child::before {
  display: none;
}
.step.done {
  color: var(--text-primary);
}
.step.done .dot {
  background: var(--color-primary);
}
.step.done::before {
  background: var(--color-primary-border);
}
.step.cur {
  color: var(--color-primary);
  font-weight: 600;
}
.step.cur .dot {
  background: var(--color-primary);
  box-shadow: 0 0 0 4px var(--color-primary-bg);
}
.step.cur::before {
  background: var(--color-primary-border);
}
.step .t {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
  margin-top: 2px;
}

/* 收货信息（快照） */
.addr-line {
  font-size: var(--font-size-base);
  color: var(--text-primary);
}
.addr-line .phone {
  color: var(--text-secondary);
  margin-left: var(--space-3);
}
.addr-detail {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-top: var(--space-1);
}
.remark {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-top: var(--space-3);
}

/* 商品快照单元格 */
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
.prod-name {
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 金额汇总：实付主色 20px（布局 P08） */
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
  margin-top: var(--space-3);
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
  font-size: var(--font-size-lg);
}
.meta {
  display: flex;
  gap: var(--space-6);
  font-size: var(--font-size-sm);
  color: var(--text-placeholder);
  margin-top: var(--space-4);
}
</style>