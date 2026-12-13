<script setup>
// P09 个人中心 —— 阶段一占位视图（任务单 §2.5：页面标题 + EmptyState，路由可跳转、外壳正常即合格）
// TODO 阶段三：按布局 §5 P09 实现（左侧 160px 子导航：资料/改密/地址；改密成功清 token 强制跳登录）
import EmptyState from '@/components/EmptyState.vue'
</script>

<template>
  <div>
    <h1 class="page-title">个人中心</h1>
    <div class="content-card">
      <EmptyState description="该页面将在后续阶段实现" />
    </div>
  </div>
</template>