<template>
  <div class="favorite-products">
    <!-- 页面头部 -->
    <div class="collection-summary">
      <span v-if="!loading && !loadError" class="count" role="status">共 {{ favoriteList.length }} 件商品</span>
    </div>

    <!-- 商品列表 -->
    <div class="products-container" v-loading="loading">
      <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
        <template #default><el-button link type="primary" :disabled="loading" @click="loadFavorites">重试</el-button></template>
      </el-alert>
      <div v-if="!loading && !loadError && favoriteList.length === 0" class="empty-state">
        <el-empty description="暂无收藏商品">
          <el-button type="primary" @click="goShopping">去逛逛</el-button>
        </el-empty>
      </div>

      <div v-if="favoriteList.length > 0" class="product-grid">
        <article v-for="item in favoriteList" :key="item.favoriteId" class="product-card">
          <button type="button" class="product-card-open" :aria-label="`查看商品：${item.productName}`"
            @click="goProductDetail(item.targetId)">
            <div class="product-image">
              <img loading="lazy" :src="getProductImageUrl(item.productMainImage)" :alt="item.productName" @error="handleImageError" />
            </div>
            <div class="product-info">
              <div class="product-name">{{ item.productName }}</div>
              <div class="product-subtitle" v-if="item.productSubtitle">{{ item.productSubtitle }}</div>
              <div class="product-price">
                <span class="price">{{ formatPrice(item.productPrice) }}</span>
              </div>
              <div class="favorite-time">
                收藏于 {{ formatTime(item.createTime) }}
              </div>
            </div>
          </button>
          <button type="button" class="favorite-btn" title="取消收藏" :aria-label="`取消收藏：${item.productName}`"
            :disabled="removingFavoriteIds.has(item.favoriteId)"
            :aria-busy="removingFavoriteIds.has(item.favoriteId)"
            @click="handleRemoveFavorite(item)">
              <el-icon>
                <StarFilled />
              </el-icon>
          </button>
        </article>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useListReturn } from '@/composables/useListReturn.mjs'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { StarFilled } from '@element-plus/icons-vue'
import { getMyProductFavorites, removeFavorite } from '@/api/system/favorite'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { formatProductPrice } from '@/utils/productDetail.mjs'

const router = useRouter()
const { restoreScroll } = useListReturn()

// 响应式数据
const loading = ref(false)
const loadError = ref('')
const favoriteList = ref([])
const removingFavoriteIds = ref(new Set())
let favoritesRequestId = 0

// 加载收藏列表
const loadFavorites = async () => {
  const requestId = ++favoritesRequestId
  loading.value = true
  loadError.value = ''
  try {
    const res = await getMyProductFavorites()
    if (requestId !== favoritesRequestId) return
    if (res.code !== 200 || !Array.isArray(res.data)) throw new Error(res.msg || '收藏数据格式异常')
    favoriteList.value = res.data
  } catch (e) {
    if (requestId === favoritesRequestId) {
      console.error('加载收藏列表失败', e)
      loadError.value = '收藏列表加载失败，请重试'
    }
  } finally {
    if (requestId === favoritesRequestId) loading.value = false
  }
}

// 取消收藏
const handleRemoveFavorite = async (item) => {
  if (removingFavoriteIds.value.has(item.favoriteId)) return
  removingFavoriteIds.value.add(item.favoriteId)
  try {
    await ElMessageBox.confirm('确定要取消收藏该商品吗？', '取消收藏', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const res = await removeFavorite(1, item.targetId) // 1表示商品
    if (res.code === 200) {
      ElMessage.success('已取消收藏')
      // 从列表中移除
      favoriteList.value = favoriteList.value.filter(f => f.favoriteId !== item.favoriteId)
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') console.error('取消收藏失败', e)
  } finally {
    removingFavoriteIds.value.delete(item.favoriteId)
  }
}

// 格式化价格
const formatPrice = (value) => {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '价格未知'
  return `¥${formatProductPrice(value)}`
}

// 格式化时间
const formatTime = (time) => {
  if (!time) return ''
  const date = new Date(time)
  return Number.isFinite(date.getTime()) ? date.toLocaleDateString('zh-CN') : '时间未知'
}

// 跳转商品详情
const goProductDetail = (productId) => {
  router.push({
    path: '/product/detail',
    query: { id: productId }
  })
}

// 去购物
const goShopping = () => {
  router.push('/index')
}

onMounted(async () => {
  await loadFavorites()
  await restoreScroll()
})

onBeforeUnmount(() => {
  favoritesRequestId++
})
</script>

<style scoped>
.product-grid { display: grid; gap: var(--market-gap); grid-template-columns: repeat(4,minmax(0,1fr)); }
.product-card {
  position: relative; overflow: hidden; border: 1px solid var(--shop-line); border-radius: var(--shop-radius);
  background: white; transition: box-shadow .2s, border-color .2s, transform .2s var(--shop-ease);
}
.product-card button { font: inherit; border: 0; cursor: pointer; }
.product-card-open { display: flex; flex-direction: column; height: 100%; width: 100%; background: transparent; text-align: left; color: inherit; padding: 8px; }
.product-card-open:focus-visible { outline-offset: -3px; }
.product-image { overflow: hidden; width: 100%; aspect-ratio: 1; border-radius: 10px; background: var(--shop-page); }
.product-image img { width: 100%; height: 100%; object-fit: contain; mix-blend-mode: multiply; padding: 8px; transition: transform .32s var(--shop-ease); }
.product-info { display: flex; flex: 1; flex-direction: column; gap: 5px; width: 100%; padding: 12px 6px 6px; }
.product-name { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; font-weight: 600; overflow-wrap: anywhere; }
.product-subtitle, .favorite-time { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--shop-muted); font-size: 12px; }
.product-price { margin-top: auto; font-size: 20px; color: var(--shop-accent); font-weight: 700; overflow-wrap: anywhere; }
.product-card .favorite-btn {
  position: absolute; top: 12px; right: 12px; display: grid; place-items: center; width: 36px; height: 36px;
  font-size: 21px; background: white; color: var(--shop-accent); border-radius: 50%; box-shadow: var(--shop-shadow);
}
.favorite-btn:disabled { opacity: .5; }
@media (hover:hover) {
  .product-card:hover { border-color: var(--shop-accent-line); box-shadow: var(--shop-shadow); transform: translateY(-2px); }
  .product-card-open:hover img { transform: scale(1.05); }
  .favorite-btn:hover { color: var(--shop-muted); }
}
@container (max-width: 820px) { .product-grid { grid-template-columns: repeat(3,minmax(0,1fr)); } }
@container (max-width: 590px) {
  .product-grid { grid-template-columns: repeat(2,minmax(0,1fr)); }
  .product-card-open { padding: 5px; }
  .product-info { padding: 10px 5px 5px; }
  .product-price { font-size: 18px; }
  .product-card .favorite-btn { right: 8px; top: 8px; }
}
</style>
