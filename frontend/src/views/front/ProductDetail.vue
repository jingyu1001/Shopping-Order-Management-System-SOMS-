<script setup>
// ==========================================================================
// P04 商品详情 —— 阶段二：接 GET /api/products/{id}（契约 v1.0 §2.3，dev-2 边界）
// 布局 §5 P04：面包屑 + 左 420px 图 + 右信息（价格块/分类/库存/描述/步进器/加购）。
// 加购阶段三真实化（契约 §2.2）：已登录 → POST /api/cart/items 成功提示+徽标刷新；
// 游客 → 跳 /login?redirect=/product/:id（引导登录回跳沿用）；缺货禁用。
// 404「商品不存在或已下架」/400「商品ID非法」→ 空态 + 返回首页链接。
// ==========================================================================
import { ref, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import EmptyState from '@/components/EmptyState.vue'
import { getProductDetail } from '@/api/product'
import { addCartItem } from '@/api/cart'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const cartStore = useCartStore()

const product = ref(null)
const loading = ref(false)
const loadError = ref('') // 加载失败文案（后端 msg 原样，空态持久展示）
const qty = ref(1)
const imgFailed = ref(false)
// 阶段四：加购提交期间 loading 禁用防重复
const adding = ref(false)

async function load() {
  loading.value = true
  loadError.value = ''
  product.value = null
  imgFailed.value = false
  qty.value = 1
  try {
    const res = await getProductDetail(route.params.id)
    product.value = res.data
  } catch (err) {
    // 拦截器已 ElMessage 展示后端 msg；此处持久空态（404/400 语义统一，防探测）
    loadError.value = err?.message || '商品不存在或已下架'
  } finally {
    loading.value = false
  }
}

// 加入购物车（阶段三真实化，契约 §2.2）：
// 已登录 → POST /api/cart/items（数量累加/超库存拦截器提示）→ 成功 ElMessage + cartStore.fetchCart 徽标刷新；
// 游客 → 引导登录并带 redirect 回跳（验收锚点沿用）。
async function onAddToCart() {
  if (!userStore.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: `/product/${route.params.id}` } })
    return
  }
  if (adding.value) return
  adding.value = true
  try {
    await addCartItem({ productId: product.value.id, quantity: qty.value })
    ElMessage.success('已加入购物车')
    await cartStore.fetchCart() // 徽标 +数量（dev-3 契约调用点）
  } catch {
    // 超库存/已下架/种类上限等：拦截器已按契约 msg 提示
  } finally {
    adding.value = false
  }
}

// 路由参数变化（详情页间跳转）重新加载
watch(
  () => route.params.id,
  (v) => {
    if (v) load()
  }
)
onMounted(load)
</script>

<template>
  <div v-loading="loading" class="detail-page">
    <template v-if="product">
      <!-- 面包屑：首页 / 分类名 / 商品名（13px 次要色） -->
      <div class="breadcrumb">
        <router-link to="/">首页</router-link>
        <span class="sep">/</span>
        <span>{{ product.categoryName }}</span>
        <span class="sep">/</span>
        <b>{{ product.name }}</b>
      </div>

      <div class="detail">
        <!-- 左 420px：方形大图白底卡片（1:1）；空串/加载失败 → 灰占位 -->
        <div class="gallery content-card">
          <img
            v-if="product.imageUrl && !imgFailed"
            :src="product.imageUrl"
            :alt="product.name"
            class="big-img"
            @error="imgFailed = true"
          />
          <div v-else class="img-placeholder big-img">暂无图片</div>
        </div>

        <!-- 右自适应：名 → 价格块 → 信息行 → 描述 → 步进器 + 加购 -->
        <div class="info">
          <h1>{{ product.name }}</h1>
          <div class="price-block">
            <span class="sym">¥</span><span class="num">{{ product.price.toFixed(2) }}</span>
          </div>
          <div class="meta-row">
            <span>分类：{{ product.categoryName }}</span>
            <span v-if="product.stock > 0">有货（剩余 {{ product.stock }} 件）</span>
            <span v-else class="muted">缺货</span>
          </div>
          <p class="desc">{{ product.description || '暂无描述' }}</p>
          <div class="buy-row">
            <!-- 数量步进器 1~库存（缺货禁用） -->
            <el-input-number
              v-model="qty"
              :min="1"
              :max="Math.max(product.stock, 1)"
              :disabled="product.stock === 0"
              size="large"
            />
            <el-button
              type="primary"
              size="large"
              class="add-btn"
              :disabled="product.stock === 0 || adding"
              :loading="adding"
              @click="onAddToCart"
            >
              加入购物车
            </el-button>
          </div>
          <p v-if="product.stock === 0" class="note">该商品暂时缺货，补货后可购买</p>
        </div>
      </div>
    </template>

    <!-- 404/400/加载失败：空态（后端 msg 原样）+ 返回首页链接 -->
    <div v-else-if="!loading" class="content-card">
      <EmptyState :description="loadError || '商品不存在或已下架'">
        <el-button @click="router.push('/')">返回首页</el-button>
      </EmptyState>
    </div>
  </div>
</template>

<style scoped>
/* 加载区最小高度，v-loading 有展示空间 */
.detail-page {
  min-height: 240px;
}

/* 面包屑：13px 次要色，当前页深灰（布局 P04） */
.breadcrumb {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin-bottom: var(--space-4);
}
.breadcrumb b {
  color: var(--text-primary);
  font-weight: 400;
}
.breadcrumb .sep {
  margin: 0 var(--space-2);
  color: var(--text-placeholder);
}

/* 两栏：左 420px 固定 + 右自适应，gap 32px（§2.5） */
.detail {
  display: flex;
  gap: var(--space-6);
  align-items: flex-start;
}
.gallery {
  width: 420px;
  flex: none;
}
.big-img {
  width: 100%;
  aspect-ratio: 1 / 1;
  display: block;
  object-fit: cover;
  border-radius: var(--radius-sm);
}
.info {
  flex: 1;
  min-width: 0;
}
.info h1 {
  font-size: var(--font-size-lg);
  font-weight: 600;
  line-height: 1.3;
  margin: 0 0 var(--space-4);
  color: var(--text-primary);
}

/* 价格块：浅灰底横条，¥12px + 28px 主色数字（布局 P04） */
.price-block {
  background: var(--bg-muted);
  border-radius: var(--radius-sm);
  padding: var(--space-3) var(--space-4);
  margin-bottom: var(--space-4);
  color: var(--color-primary);
  font-weight: 600;
}
.price-block .sym {
  font-size: var(--font-size-xs);
}
.price-block .num {
  font-size: var(--font-size-xxl);
}

/* 信息行：分类 / 库存（缺货灰字） */
.meta-row {
  display: flex;
  gap: var(--space-6);
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  margin-bottom: var(--space-3);
}
.meta-row .muted {
  color: var(--text-placeholder);
}

/* 描述：14px 次要色 1.7 行高 */
.desc {
  color: var(--text-secondary);
  line-height: 1.7;
  margin: var(--space-4) 0 var(--space-5);
}

/* 购买行：步进器 + 主按钮（高 40px，size=large） */
.buy-row {
  display: flex;
  align-items: center;
  gap: var(--space-4);
}
.add-btn {
  padding: 0 var(--space-5);
}
.note {
  font-size: var(--font-size-xs);
  color: var(--text-placeholder);
  margin-top: var(--space-2);
}
</style>