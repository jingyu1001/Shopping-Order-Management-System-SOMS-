<script setup>
// P06 结算页 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P06 实现（地址卡片组 + 商品清单只读 + 右侧 320px 汇总 sticky + 提交订单）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">确认订单</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" />
    </div>
  </div>
</template>