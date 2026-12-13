<script setup>
// 后台通用表格壳（布局 §5 P11~P14 / §6）：筛选条 + 表格 + 分页，阶段一最小实现
// 用法：filter 插槽放筛选控件（自带 查询/重置 按钮，emit query/reset），
//       toolbar 插槽放右侧主按钮，默认插槽放 el-table-column，
//       v-model:page / v-model:size 双向绑定，分页结构对齐后端 {records,total,page,size}
import EmptyState from './EmptyState.vue'

defineProps({
  data: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  total: { type: Number, default: 0 },
  page: { type: Number, default: 1 },
  size: { type: Number, default: 10 }, // 后台默认 10（布局 §6）
  pageSizes: { type: Array, default: () => [10, 20, 50] },
  showPagination: { type: Boolean, default: true },
  // 有 filter 插槽时是否显示内置「查询/重置」按钮
  showQueryActions: { type: Boolean, default: true }
})

defineEmits(['update:page', 'update:size', 'query', 'reset'])
</script>

<template>
  <div class="page-table content-card">
    <div v-if="$slots.filter || $slots.toolbar" class="page-table__bar">
      <div class="page-table__filter">
        <slot name="filter" />
        <template v-if="$slots.filter && showQueryActions">
          <el-button type="primary" @click="$emit('query')">查询</el-button>
          <el-button @click="$emit('reset')">重置</el-button>
        </template>
      </div>
      <div class="page-table__toolbar">
        <slot name="toolbar" />
      </div>
    </div>

    <el-table :data="data" v-loading="loading" class="page-table__table">
      <slot />
      <template #empty>
        <EmptyState description="暂无数据" />
      </template>
    </el-table>

    <div v-if="showPagination" class="page-table__pager">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next, jumper"
        :total="total"
        :current-page="page"
        :page-size="size"
        :page-sizes="pageSizes"
        @current-change="(v) => $emit('update:page', v)"
        @size-change="(v) => $emit('update:size', v)"
      />
    </div>
  </div>
</template>

<style scoped>
.page-table__bar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-4);
  flex-wrap: wrap;
}
.page-table__filter {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}
.page-table__table {
  width: 100%;
}
/* 表头 13px 次要色（令牌已设底色/文字色，此处补字号） */
.page-table__table :deep(th .cell) {
  font-size: var(--font-size-sm);
  font-weight: 600;
}
.page-table__pager {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-4);
}
</style>