<script setup>
// ==========================================================================
// P03 首页·商品列表（布局设计 v1.0 §5 P03 / 线框 home.html，dev-2 边界）
// 阶段一：分类标签与商品均为本地种子常量（home-seeds.js，与 schema.sql 种子一致），
//        分类/关键词在本地静态过滤，分页器静态 total=8；不做 banner/轮播/促销楼层。
// TODO 阶段二：分类 GET /api/categories；商品 GET /api/products?page=&size=&categoryId=&keyword=
//             （只展示上架商品；分页与后端 {records,total,page,size} 对齐，size 默认 12）
// ==========================================================================
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'
import { SEED_CATEGORIES, SEED_PRODUCTS } from './home-seeds'

const route = useRoute()
const router = useRouter()

// 分页器：阶段一静态 total=8（种子商品数），size 默认 12（布局 §6）
// TODO 阶段二：total/page 接后端分页响应
// 注意：page 必须先于下方 immediate watch 声明（回调在 setup 内同步执行，避免 TDZ）
const page = ref(1)
const pageSize = 12
const total = ref(8)

// 分类过滤：0=全部；与路由 query.categoryId 同步（顶栏分类下拉带参跳转，URL 为唯一事实源）
const activeCategoryId = ref(0)
watch(
  () => route.query.categoryId,
  (v) => {
    const id = Number(v)
    activeCategoryId.value = Number.isInteger(id) && id > 0 ? id : 0
    page.value = 1
  },
  { immediate: true }
)

// 搜索关键词：来自路由 query.keyword（顶栏搜索框回车触发 FR-04）
const keyword = computed(() =>
  typeof route.query.keyword === 'string' ? route.query.keyword.trim() : ''
)
watch(keyword, () => {
  page.value = 1
})

// 点击分类标签：写回路由 query（保留 keyword，分类与搜索可叠加）
function selectCategory(id) {
  const query = { ...route.query }
  if (id) {
    query.categoryId = String(id)
  } else {
    delete query.categoryId
  }
  router.push({ path: '/', query })
}

// 本地静态过滤（阶段一占位行为，参数语义与 GET /api/products 一致）
const filteredProducts = computed(() =>
  SEED_PRODUCTS.filter((p) => {
    const okCategory = !activeCategoryId.value || p.categoryId === activeCategoryId.value
    const okKeyword = !keyword.value || p.name.includes(keyword.value)
    return okCategory && okKeyword
  })
)

// 结果提示行（可选，布局 P03）：搜索关键词回显 + 结果数，13px 次要色
const resultHint = computed(() =>
  keyword.value ? `关键词「${keyword.value}」 · 共 ${filteredProducts.value.length} 件结果` : ''
)
</script>

<template>
  <div class="home">
    <!-- 分类标签行：「全部」+ 4 分类（阶段一静态种子；TODO 阶段二接 GET /api/categories） -->
    <div class="cat-row">
      <span
        class="cat-tag"
        :class="{ on: activeCategoryId === 0 }"
        @click="selectCategory(0)"
      >
        全部
      </span>
      <span
        v-for="c in SEED_CATEGORIES"
        :key="c.id"
        class="cat-tag"
        :class="{ on: activeCategoryId === c.id }"
        @click="selectCategory(c.id)"
      >
        {{ c.name }}
      </span>
    </div>

    <!-- 搜索回显 + 结果数 -->
    <p v-if="resultHint" class="result-hint">{{ resultHint }}</p>

    <!-- 商品卡片栅格：4 列 gap16；整卡可点进详情；hover 一级阴影，不上浮不变色 -->
    <div v-if="filteredProducts.length" class="grid-products">
      <router-link
        v-for="p in filteredProducts"
        :key="p.id"
        :to="`/product/${p.id}`"
        class="product-card"
      >
        <!-- 方形灰色占位图（1:1）：素材 A3 到位后替换为 <img :src="p.imageUrl"> -->
        <div class="img-placeholder ph-sq">暂无图片</div>
        <div class="body">
          <div class="name">{{ p.name }}</div>
          <div class="price">
            <span class="sym">¥</span><span class="num">{{ p.price.toFixed(2) }}</span>
          </div>
        </div>
      </router-link>
    </div>

    <!-- 无结果空态：插画 A4-3 已入位（dev-3，2026-12-13）；引导文案「换个关键词试试」 -->
    <div v-else class="content-card">
      <EmptyState description="换个关键词试试" image="/assets/empty/search.svg" />
    </div>

    <!-- 分页器 UI：底部居中，阶段一静态 total=8（TODO 阶段二接后端分页） -->
    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        background
      />
    </div>
  </div>
</template>

<style scoped>
/* 盒模型统一 border-box（index.html 无全局 reset）：
   卡片宽度由栅格轨道决定：容器内容 1152px → (1152-3×16)/4 = 276px（§2.5，designer 线框修正同步） */
:where(.cat-tag, .product-card, .ph-sq) {
  box-sizing: border-box;
}

/* 分类标签行：激活态主色 + 浅主色底 + 主色浅边框，圆角 4px（布局 P03） */
.cat-row {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}
.cat-tag {
  padding: var(--space-1) var(--space-4);
  border-radius: var(--radius-sm);
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  background: var(--bg-surface);
  border: 1px solid var(--border);
  cursor: pointer;
  user-select: none;
}
.cat-tag.on {
  color: var(--color-primary);
  background: var(--color-primary-bg);
  border-color: var(--color-primary-border);
  font-weight: 600;
}

/* 结果提示行：13px 次要色 */
.result-hint {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin: 0 0 var(--space-4);
}

/* 商品栅格：4 列 gap16（1280 视口下仍 4 列，§2.5） */
.grid-products {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: var(--space-4);
}

/* 商品卡片：白底 1px 边框 6px 圆角，静态无阴影；hover 一级阴影 + 边框微深，不上浮不变色 */
.product-card {
  display: block;
  background: var(--bg-surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  overflow: hidden;
  color: var(--text-primary);
  transition:
    box-shadow 0.15s ease,
    border-color 0.15s ease;
}
.product-card:hover {
  box-shadow: var(--shadow-1);
  border-color: var(--color-primary-border);
}

/* 方形占位图（1:1）：卡片内去虚线边框，仅保留底部分隔线（线框 home.html） */
.ph-sq {
  aspect-ratio: 1 / 1;
  width: 100%;
  border: none;
  border-bottom: 1px solid var(--divider);
  border-radius: 0;
}

/* 卡片文字区：名 14px 单行省略 + 价格主色（¥12px + 数字 20px/600，§2.3） */
.product-card .body {
  padding: var(--space-3);
}
.product-card .name {
  font-size: var(--font-size-base);
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: var(--space-2);
}
.price {
  color: var(--color-primary);
  font-weight: 600;
}
.price .sym {
  font-size: var(--font-size-xs);
}
.price .num {
  font-size: var(--font-size-lg);
}

/* 分页器：底部居中（激活色由 --el-color-primary 令牌驱动） */
.pager {
  display: flex;
  justify-content: center;
  margin-top: var(--space-5);
}
</style>