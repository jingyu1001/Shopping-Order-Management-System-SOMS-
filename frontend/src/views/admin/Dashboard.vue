<script setup>
// 后台·仪表盘（P10，FR-18）：真实化（阶段四接口契约 v1.0 §2）
// 6 数字卡（销售额主色、其余深灰 24px/600，标签 13px 灰）+ 订单状态分布纯 CSS 横向条形图
// （5 行：左 OrderStatusTag 状态色、条形统一主色、数量右对齐）；空库全 0 正常渲染；不引重型图表库
import { ref, computed, onMounted } from 'vue'
import OrderStatusTag from '@/components/OrderStatusTag.vue'
import { getOverview } from '@/api/admin/stats'

const loading = ref(false)
const stats = ref(null)

async function load() {
  loading.value = true
  try {
    const res = await getOverview()
    stats.value = res.data
  } catch {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}
onMounted(load)

// 6 数字卡（顺序按布局 P10；销售额数字主色，其余深灰）
const cards = computed(() => {
  const s = stats.value || {}
  return [
    { label: '今日订单', value: s.todayOrderCount ?? 0, money: false },
    { label: '今日销售额', value: fmtMoney(s.todaySales), money: true },
    { label: '累计订单', value: s.totalOrderCount ?? 0, money: false },
    { label: '累计销售额', value: fmtMoney(s.totalSales), money: true },
    { label: '商品总数', value: s.productCount ?? 0, money: false },
    { label: '用户总数', value: s.userCount ?? 0, money: false }
  ]
})

// 状态分布（契约固定 5 项零值补齐；条形宽度按最大值归一，全 0 时宽度 0 正常渲染）
const distribution = computed(() => stats.value?.statusDistribution || [])
const maxCount = computed(() => Math.max(0, ...distribution.value.map((d) => d.count || 0)))
function barWidth(count) {
  if (!maxCount.value) return '0%'
  return `${Math.round(((count || 0) / maxCount.value) * 100)}%`
}

// 金额两位小数（无则 0.00）
function fmtMoney(v) {
  return Number(v || 0).toFixed(2)
}
</script>

<template>
  <div v-loading="loading">
    <h2 class="page-title">仪表盘</h2>

    <!-- 数字卡片行：6 张等宽白卡 -->
    <div class="stat-cards">
      <div v-for="c in cards" :key="c.label" class="stat-card content-card">
        <div class="stat-card__label">{{ c.label }}</div>
        <div class="stat-card__value" :class="{ 'stat-card__value--money': c.money }">
          <template v-if="c.money"><span class="stat-card__yen">¥</span>{{ c.value }}</template>
          <template v-else>{{ c.value }}</template>
        </div>
      </div>
    </div>

    <!-- 订单状态分布：纯 CSS 横向条形图（不引重型图表库） -->
    <div class="content-card dist-card">
      <h3 class="dist-card__title">订单状态分布</h3>
      <div v-for="d in distribution" :key="d.status" class="dist-row">
        <OrderStatusTag :status="d.status" class="dist-row__tag" />
        <div class="dist-row__track">
          <div class="dist-row__bar" :style="{ width: barWidth(d.count) }"></div>
        </div>
        <span class="dist-row__count">{{ d.count }}</span>
      </div>
      <div v-if="!distribution.length && !loading" class="dist-card__empty">暂无数据</div>
    </div>
  </div>
</template>

<style scoped>
.stat-cards {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: var(--space-4);
  margin-bottom: var(--space-5);
}
.stat-card {
  padding: var(--space-4);
}
.stat-card__label {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-bottom: var(--space-2);
}
.stat-card__value {
  font-size: var(--font-size-xl);
  font-weight: 600;
  line-height: 1.3;
  color: var(--text-primary);
}
.stat-card__value--money {
  color: var(--color-primary); /* 销售额数字主色（布局 P10 单色纪律） */
}
.stat-card__yen {
  font-size: var(--font-size-xs);
  margin-right: 2px;
}
.dist-card__title {
  margin: 0 0 var(--space-4);
  font-size: var(--font-size-md);
  font-weight: 600;
  color: var(--text-primary);
}
.dist-row {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) 0;
}
.dist-row__tag {
  width: 64px;
  text-align: center;
  flex-shrink: 0;
}
.dist-row__track {
  flex: 1;
  height: 12px;
  background: var(--bg-muted);
  border-radius: var(--radius-sm);
  overflow: hidden;
}
.dist-row__bar {
  height: 100%;
  background: var(--color-primary); /* 条形统一主色（布局 P10） */
  border-radius: var(--radius-sm);
}
.dist-row__count {
  width: 48px;
  text-align: right;
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  flex-shrink: 0;
}
.dist-card__empty {
  color: var(--text-placeholder);
  font-size: var(--font-size-sm);
  text-align: center;
  padding: var(--space-4) 0;
}
</style>