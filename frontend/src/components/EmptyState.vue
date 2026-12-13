<script setup>
// 通用空态组件（布局 §6：小尺寸单色线稿 + 一句引导文案 + 可选按钮，禁止大插画铺满）
// A4 插画已入位（designer 核验 PASS）：按语义经 image prop 传入——
//   空购物车 /assets/empty/cart.svg ｜ 无订单 /assets/empty/order.svg ｜ 无搜索结果 /assets/empty/search.svg
// 未传 image 或插画加载失败时显示内置单色线稿（@error 回退，dev-2 建议采纳，阶段四打磨）
// prop 名 description 与 dev-2 契约一致
import { ref, watch } from 'vue'

const props = defineProps({
  description: {
    type: String,
    default: '该页面将在后续阶段实现'
  },
  // 可选：空态插画 URL（A4 素材，未到位/加载失败时显示内置线稿）
  image: {
    type: String,
    default: ''
  }
})

// 插画加载失败 → 切回内置线稿，不露破图；image 变化时重置
const imgFailed = ref(false)
watch(
  () => props.image,
  () => {
    imgFailed.value = false
  }
)
</script>

<template>
  <div class="empty-state">
    <img
      v-if="image && !imgFailed"
      :src="image"
      alt=""
      class="empty-state__img"
      @error="imgFailed = true"
    />
    <!-- 内置单色线稿占位（收纳盒轮廓，颜色取占位符令牌） -->
    <svg
      v-else
      class="empty-state__icon"
      viewBox="0 0 64 64"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
    >
      <path d="M14 14h36l8 24v14H6V38z" />
      <path d="M6 38h14l4 6h16l4-6h14" />
    </svg>
    <p class="empty-state__desc">{{ description }}</p>
    <div v-if="$slots.default" class="empty-state__action">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: var(--space-6) var(--space-4);
  color: var(--text-placeholder);
}
.empty-state__icon {
  width: 64px;
  height: 64px;
}
.empty-state__img {
  max-width: 120px; /* 小尺寸纪律：不铺满 */
  max-height: 120px;
}
.empty-state__desc {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-base);
  color: var(--text-secondary);
}
.empty-state__action {
  margin-top: var(--space-4);
}
</style>