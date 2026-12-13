<script setup>
// P05 购物车 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P05 实现（勾选表格 + 数量步进 + 失效置灰 + 底部结算条）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">购物车</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" image="/assets/empty/cart.svg" />
    </div>
  </div>
</template>