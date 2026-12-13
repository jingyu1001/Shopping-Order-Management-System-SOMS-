<script setup>
// 后台·订单管理（P13，FR-16；CR-02 裁定发货提前至阶段三）
// 筛选条（订单号精确/用户名模糊/状态）+ 表格 + 分页 size=10
// 详情抽屉右 480px：状态 + 纵向时间线 + 用户与地址快照 + 商品快照清单 + 金额，底部按状态发货
// 发货二次确认 → POST ship（仅 10→20）；409 → 拦截器 ElMessage 统一文案 + 刷新列表（任务单 §1.3）
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PageTable from '@/components/PageTable.vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import { listOrders, getOrder, shipOrder } from '@/api/admin/order'

// ---------- 列表与筛选 ----------
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10) // 后台默认 10（布局 §6）
const filters = reactive({ orderNo: '', username: '', status: null })

const STATUS_OPTIONS = [
  { value: 0, label: '待支付' },
  { value: 10, label: '已支付' },
  { value: 20, label: '已发货' },
  { value: 30, label: '已完成' },
  { value: 40, label: '已取消' }
]
const STATUS_DESC = {
  0: '等待买家支付',
  10: '买家已支付，等待发货',
  20: '已发货，等待买家确认收货',
  30: '订单已完成',
  40: '订单已取消'
}

function buildParams() {
  const p = { page: page.value, size: size.value }
  const no = filters.orderNo.trim()
  const un = filters.username.trim()
  if (no) p.orderNo = no // 精确匹配（契约 §4.1）
  if (un) p.username = un // 模糊匹配
  if (filters.status != null) p.status = filters.status
  return p
}

async function load() {
  loading.value = true
  try {
    const res = await listOrders(buildParams())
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
  filters.orderNo = ''
  filters.username = ''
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

// ---------- 详情抽屉（右 480px，布局 P13） ----------
const drawerVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
// 快照图加载失败回退灰占位（素材缺项期间兜底）
const failedImages = ref(new Set())

async function refreshDetail(id) {
  const res = await getOrder(id)
  detail.value = res.data
}

async function openDetail(row) {
  drawerVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    await refreshDetail(row.id)
  } catch {
    drawerVisible.value = false // 404 等由拦截器提示
  } finally {
    detailLoading.value = false
  }
}

// 纵向时间线：已取消订单显示「提交订单 → 已取消」两节点（布局 P08 同口径）
const timeline = computed(() => {
  if (!detail.value) return []
  const t = detail.value.timeline || {}
  if (detail.value.status === 40) {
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

// ---------- 发货（仅已支付行/抽屉底部显示；二次确认） ----------
async function ship(order) {
  try {
    await ElMessageBox.confirm(
      `确认对订单 ${order.orderNo} 发货？发货后买家可确认收货，操作不可撤销。`,
      '发货确认',
      { type: 'warning', confirmButtonText: '发货', cancelButtonText: '取消' }
    )
  } catch {
    return // 用户取消
  }
  try {
    await shipOrder(order.id)
    ElMessage.success('已发货')
    load()
    if (drawerVisible.value && detail.value?.id === order.id) {
      await refreshDetail(order.id) // 抽屉同步为已发货
    }
  } catch {
    /* 409「订单状态已变化，请刷新后重试」等由拦截器原样展示；按任务单刷新列表与抽屉 */
    load()
    if (drawerVisible.value && detail.value?.id === order.id) {
      refreshDetail(order.id).catch(() => {})
    }
  }
}

// 金额两位小数（布局 §2.3）
function fmt(v) {
  return Number(v).toFixed(2)
}
</script>

<template>
  <div>
    <h2 class="page-title">订单管理</h2>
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
          v-model="filters.orderNo"
          placeholder="订单号（精确）"
          clearable
          maxlength="32"
          style="width: 220px"
          @keyup.enter="onQuery"
        />
        <el-input
          v-model="filters.username"
          placeholder="用户名（模糊）"
          clearable
          maxlength="20"
          style="width: 160px"
          @keyup.enter="onQuery"
        />
        <el-select v-model="filters.status" placeholder="状态" clearable style="width: 130px">
          <el-option v-for="s in STATUS_OPTIONS" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </template>

      <el-table-column prop="orderNo" label="订单号" min-width="200" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column label="金额" width="110" align="right">
        <template #default="{ row }">{{ fmt(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <OrderStatusTag :status="row.status" />
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="下单时间" width="170" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看详情</el-button>
          <!-- 发货仅已支付（10）行显示（契约 §4.3 守卫 10→20） -->
          <el-button v-if="row.status === 10" link type="primary" @click="ship(row)">发货</el-button>
        </template>
      </el-table-column>
    </PageTable>

    <!-- 详情抽屉：右侧 480px（布局 P13），二级阴影为 el-drawer 默认 -->
    <el-drawer v-model="drawerVisible" direction="rtl" :size="480" title="订单详情">
      <div v-loading="detailLoading" class="order-detail">
        <template v-if="detail">
          <!-- 状态头 -->
          <div class="order-detail__status">
            <OrderStatusTag :status="detail.status" large />
            <span class="order-detail__desc">{{ STATUS_DESC[detail.status] }}</span>
          </div>

          <!-- 纵向时间线（未发生节点灰字「—」） -->
          <el-timeline class="order-detail__timeline">
            <el-timeline-item
              v-for="(n, i) in timeline"
              :key="i"
              :type="n.time ? 'primary' : ''"
              :timestamp="n.time || '—'"
              placement="top"
            >
              {{ n.label }}
            </el-timeline-item>
          </el-timeline>

          <!-- 用户与地址快照（不随地址管理变化） -->
          <div class="order-detail__section">
            <h4>用户与收货信息（快照）</h4>
            <p>下单用户：{{ detail.username }}</p>
            <p>{{ detail.addressSnapshot?.receiverName }}　{{ detail.addressSnapshot?.receiverPhone }}</p>
            <p>
              {{ detail.addressSnapshot?.province }} {{ detail.addressSnapshot?.city }}
              {{ detail.addressSnapshot?.district }} {{ detail.addressSnapshot?.detail }}
            </p>
            <p v-if="detail.remark">买家备注：{{ detail.remark }}</p>
          </div>

          <!-- 商品快照清单（快照价，不随改价变化） -->
          <div class="order-detail__section">
            <h4>商品清单（快照）</h4>
            <div v-for="it in detail.items" :key="it.id" class="order-item">
              <img
                v-if="it.productImage && !failedImages.has(it.id)"
                :src="it.productImage"
                class="order-item__img"
                alt=""
                @error="failedImages.add(it.id)"
              />
              <div v-else class="img-placeholder order-item__img">暂无图片</div>
              <div class="order-item__info">
                <div class="order-item__name">{{ it.productName }}</div>
                <div class="order-item__price">{{ fmt(it.unitPrice) }} × {{ it.quantity }}</div>
              </div>
              <div class="order-item__subtotal">{{ fmt(it.subtotal) }}</div>
            </div>
          </div>

          <!-- 金额与元信息 -->
          <div class="order-detail__total">
            实付金额 <span class="order-detail__amount">{{ fmt(detail.totalAmount) }}</span>
          </div>
          <div class="order-detail__meta">
            订单号 {{ detail.orderNo }} ｜ 下单时间 {{ detail.timeline?.createdAt }}
          </div>
        </template>
      </div>
      <template #footer>
        <!-- 抽屉底部按状态显示发货（仅已支付） -->
        <el-button v-if="detail?.status === 10" type="primary" @click="ship(detail)">发货</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.order-detail__status {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-bottom: var(--space-5);
}
.order-detail__desc {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}
.order-detail__timeline {
  padding-left: var(--space-1);
  margin-bottom: var(--space-5);
}
.order-detail__section {
  border-top: 1px solid var(--divider);
  padding: var(--space-4) 0;
}
.order-detail__section h4 {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-base);
  font-weight: 600;
  color: var(--text-primary);
}
.order-detail__section p {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  line-height: 1.6;
}
.order-item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
  border-bottom: 1px solid var(--divider);
}
.order-item:last-child {
  border-bottom: none;
}
.order-item__img {
  width: 40px;
  height: 40px;
  border-radius: var(--radius-sm);
  object-fit: cover;
  flex-shrink: 0;
}
.order-item__info {
  flex: 1;
  min-width: 0;
}
.order-item__name {
  font-size: var(--font-size-base);
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.order-item__price {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}
.order-item__subtotal {
  font-size: var(--font-size-base);
  color: var(--text-primary);
}
.order-detail__total {
  border-top: 1px solid var(--divider);
  padding-top: var(--space-4);
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  text-align: right;
}
.order-detail__amount {
  font-size: var(--font-size-lg);
  font-weight: 600;
  color: var(--color-primary);
}
.order-detail__meta {
  margin-top: var(--space-3);
  font-size: var(--font-size-sm);
  color: var(--text-placeholder);
  text-align: right;
}
</style>