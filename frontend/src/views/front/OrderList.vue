<script setup>
// P07 订单列表 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P07 实现（状态 tabs + 订单卡片列表 + 状态→按钮映射，已支付后隐藏取消）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">我的订单</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" image="/assets/empty/order.svg" />
    </div>
  </div>
</template>