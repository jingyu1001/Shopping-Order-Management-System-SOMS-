<script setup>
// P08 订单详情 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P08 实现（状态头 + 时间线 + 地址/商品快照 + 金额汇总 + 支付/取消/收货二次确认）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">订单详情</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" />
    </div>
  </div>
</template>