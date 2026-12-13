<script setup>
// ==========================================================================
// P03 首页·商品列表 —— 阶段二：接真实接口（契约 v1.0 §2.1/§2.2，dev-2 边界）
// 分类 GET /api/categories；商品 GET /api/products?page&size=12&categoryId&keyword
// （只返回上架商品由后端保证；分类不存在返回空 records，前端导航容错）
// 分类与搜索可叠加；URL query 为唯一事实源；分页器真实 total；home-seeds.js 已删除。
// ==========================================================================
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'
import { getCategories, getProducts } from '@/api/product'

const route = useRoute()
const router = useRouter()

const categories = ref([])
const products = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 12 // 前台默认 12（布局 §6）
const loading = ref(false)
// 图片加载失败回退灰占位（布局 §6），按商品 id 记录
const imgFailed = ref({})

// 激活分类 / 关键词：取自路由 query（顶栏分类下拉与搜索框带参跳转）
const activeCategoryId = computed(() => {
  const id = Number(route.query.categoryId)
  return Number.isInteger(id) && id > 0 ? id : 0
})
const keyword = computed(() =>
  typeof route.query.keyword === 'string' ? route.query.keyword.trim() : ''
)

// 结果提示行：搜索关键词回显 + 真实结果数（13px 次要色）
const resultHint = computed(() =>
  keyword.value ? `关键词「${keyword.value}」 · 共 ${total.value} 件结果` : ''
)

async function loadCategories() {
  try {
    const res = await getCategories()
    categories.value = res.data || []
  } catch {
    // 拦截器已提示；分类行容错仅显示「全部」，不阻塞商品浏览
  }
}

async function loadProducts() {
  loading.value = true
  try {
    const params = { page: page.value, size: pageSize }
    if (activeCategoryId.value) params.categoryId = activeCategoryId.value
    if (keyword.value) params.keyword = keyword.value
    const res = await getProducts(params)
    const data = res.data || {}
    products.value = data.records || []
    total.value = data.total || 0
    imgFailed.value = {}
  } catch {
    // 拦截器已按契约 msg 提示；列表置空展示空态
    products.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// 分类标签点击：写回路由 query（保留 keyword，分类与搜索可叠加）
function selectCategory(id) {
  const query = { ...route.query }
  if (id) {
    query.categoryId = String(id)
  } else {
    delete query.categoryId
  }
  router.push({ path: '/', query })
}

// query 变化：重置页码并加载（page>1 时由 page watch 触发加载，避免重复请求）
watch([activeCategoryId, keyword], () => {
  if (page.value !== 1) {
    page.value = 1
  } else {
    loadProducts()
  }
})
watch(page, () => loadProducts())

onMounted(() => {
  loadCategories()
  loadProducts()
})
</script>

<template>
  <div class="home">
    <!-- 分类标签行：「全部」+ 真实分类（GET /api/categories，sortOrder 升序由后端保证） -->
    <div class="cat-row">
      <span
        class="cat-tag"
        :class="{ on: activeCategoryId === 0 }"
        @click="selectCategory(0)"
      >
        全部
      </span>
      <span
        v-for="c in categories"
        :key="c.id"
        class="cat-tag"
        :class="{ on: activeCategoryId === c.id }"
        @click="selectCategory(c.id)"
      >
        {{ c.name }}
      </span>
    </div>

    <!-- 搜索回显 + 真实结果数 -->
    <p v-if="resultHint" class="result-hint">{{ resultHint }}</p>

    <!-- 商品栅格：4 列 gap16；整卡可点进详情；hover 一级阴影不上浮；加载 v-loading -->
    <div v-loading="loading" class="grid-wrap">
      <div v-if="products.length" class="grid-products">
        <router-link
          v-for="p in products"
          :key="p.id"
          :to="`/product/${p.id}`"
          class="product-card"
        >
          <!-- 商品图：imageUrl 空串或加载失败 → 灰色占位块（布局 §6） -->
          <img
            v-if="p.imageUrl && !imgFailed[p.id]"
            :src="p.imageUrl"
            :alt="p.name"
            class="ph-sq card-img"
            @error="imgFailed[p.id] = true"
          />
          <div v-else class="img-placeholder ph-sq">暂无图片</div>
          <div class="body">
            <div class="name">{{ p.name }}</div>
            <div class="price">
              <span class="sym">¥</span><span class="num">{{ p.price.toFixed(2) }}</span>
            </div>
          </div>
        </router-link>
      </div>

      <!-- 无结果空态：A4-3 插画 +「换个关键词试试」 -->
      <div v-else-if="!loading" class="content-card">
        <EmptyState description="换个关键词试试" image="/assets/empty/search.svg" />
      </div>
    </div>

    <!-- 分页器：真实 total（后端 {records,total,page,size}），底部居中 -->
    <div v-if="total > 0" class="pager">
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
/* 盒模型统一 border-box：容器内容 1152px → (1152-3×16)/4 = 276px 卡片（§2.5） */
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

/* 加载区最小高度：v-loading 有展示空间，空态不塌陷 */
.grid-wrap {
  min-height: 200px;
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

/* 方形图区（1:1）：真实图 object-fit cover；占位块去虚线边框仅留底部分隔线 */
.ph-sq {
  aspect-ratio: 1 / 1;
  width: 100%;
  border: none;
  border-bottom: 1px solid var(--divider);
  border-radius: 0;
}
.card-img {
  display: block;
  object-fit: cover;
  background: var(--bg-surface);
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