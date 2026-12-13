<script setup>
// P04 商品详情 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P04 实现（面包屑 + 左 420px 图 + 右信息栏 + 数量步进器 + 加入购物车）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">商品详情</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" />
    </div>
  </div>
</template>