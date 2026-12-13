<script setup>
// 订单状态标签（布局 §2.2：五色低饱和，前后台统一；色值 class 在 tokens.css）
// 状态码与 schema.sql / 架构 §6.3 状态机一致：0待支付/10已支付/20已发货/30已完成/40已取消
import { computed } from 'vue'

const props = defineProps({
  status: {
    type: [Number, String],
    required: true
  },
  // 大号变体（订单详情状态头用）
  large: {
    type: Boolean,
    default: false
  }
})

const STATUS_MAP = {
  0: { label: '待支付', cls: 'status-pending' },
  10: { label: '已支付', cls: 'status-paid' },
  20: { label: '已发货', cls: 'status-shipped' },
  30: { label: '已完成', cls: 'status-done' },
  40: { label: '已取消', cls: 'status-cancelled' }
}

const info = computed(
  () => STATUS_MAP[Number(props.status)] || { label: '未知状态', cls: 'status-cancelled' }
)
</script>

<template>
  <span class="order-status-tag" :class="[info.cls, { 'order-status-tag--large': large }]">
    {{ info.label }}
  </span>
</template>

<style scoped>
/* 基础样式（12px / padding 2px 8px / 圆角4px / 无描边）由 tokens.css 的 .status-* 提供 */
.order-status-tag--large {
  font-size: var(--font-size-base);
  padding: var(--space-1) var(--space-3);
}
</style>