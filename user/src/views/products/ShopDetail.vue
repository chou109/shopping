<template>
  <div class="shop-detail-page">
    <nav class="shop-breadcrumb" aria-label="当前位置">
      <RouterLink to="/">首页</RouterLink><span aria-hidden="true"> / </span><span>店铺</span>
    </nav>
    <!-- 店铺头部 -->
    <div class="shop-header">
      <div class="shop-banner">
        <div class="shop-info-wrapper">
          <div class="shop-logo">
            <img :src="getProductImageUrl(shopInfo.shopLogo, DEFAULT_SHOP_IMAGE)" alt=""
              @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
          </div>
          <div class="shop-meta">
            <h1 class="shop-name">{{ shopInfo.shopName || '店铺名称' }}</h1>
            <div class="shop-stats">
              <div class="stat-item">
                <span class="stat-value">{{ shopInfo.productCount || 0 }}</span>
                <span class="stat-label">全部商品</span>
              </div>
              <div class="stat-item">
                <span class="stat-value">{{ shopInfo.followerCount || 0 }}</span>
                <span class="stat-label">粉丝</span>
              </div>
              <div class="stat-item">
                <span class="stat-value">{{ formatScore(shopInfo.shopScore) }}</span>
                <span class="stat-label">店铺评分</span>
              </div>
            </div>
            <div class="shop-desc">{{ shopInfo.description || '暂无店铺简介' }}</div>
          </div>
          <div class="shop-actions">
            <el-button type="primary" @click="followShop" :icon="Star" :loading="followUpdating"
              :disabled="followUpdating">
              {{ isFollowed ? '已关注' : '关注店铺' }}
            </el-button>
            <el-button @click="contactService" :icon="Service" :disabled="!shopInfo.userId">联系客服</el-button>

          </div>

        </div>
      </div>
    </div>

    <!-- 店铺导航 -->
    <div class="shop-nav">
      <div class="nav-content">
        <form class="search-box" role="search" @submit.prevent="updateShopQuery({ q: draftKeyword.trim() || undefined })">
          <el-input v-model="draftKeyword" aria-label="搜索店内商品" placeholder="搜索店内商品" maxlength="80" clearable
            @clear="updateShopQuery({ q: undefined })">
            <template #append>
              <el-button :icon="Search" aria-label="搜索店内商品" native-type="submit" />
            </template>
          </el-input>
        </form>
        <div class="shop-list-options">
          <label class="shop-sort">排序
            <select :value="sortBy" @change="updateShopQuery({ sort: $event.target.value || undefined })">
              <option value="">综合</option>
              <option value="price-asc">价格升序</option>
              <option value="price-desc">价格降序</option>
              <option value="sales">销量排行</option>
            </select>
          </label>
          <el-button-group aria-label="浏览方式">
            <el-button :type="viewMode === 'grid' ? 'primary' : ''" :icon="Grid" aria-label="网格视图"
              :aria-pressed="viewMode === 'grid'" @click="updateShopQuery({ view: undefined })" />
            <el-button :type="viewMode === 'list' ? 'primary' : ''" :icon="List" aria-label="列表视图"
              :aria-pressed="viewMode === 'list'" @click="updateShopQuery({ view: 'list' })" />
          </el-button-group>
        </div>
      </div>
    </div>

    <!-- 商品列表 -->
    <div class="products-section" v-loading="loading" :data-browse-location="route.fullPath" :aria-busy="loading">
      <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
        <template #default>
          <el-button link type="primary" @click="retryShopData">重试</el-button>
        </template>
      </el-alert>

      <!-- 商品网格 -->
      <div v-if="viewMode === 'grid'" class="products-grid">
        <div v-for="product in filteredProducts" :key="product.id" class="product-card"
          role="button" tabindex="0" :aria-label="`查看商品：${product.name}`"
          @click="goToProduct(product.id)"
          @keydown.enter.prevent="goToProduct(product.id)" @keydown.space.prevent="goToProduct(product.id)">
          <div class="product-image">
            <img :src="getProductImageUrl(product.mainImage)" :alt="product.name" @error="handleImageError" />
            <div class="product-tags">
              <span v-if="product.activityId" class="tag hot">活动</span>
            </div>
          </div>
          <div class="product-info">
            <h3 class="product-title">{{ product.name }}</h3>
            <p class="product-desc">{{ product.subTitle || '暂无商品简介' }}</p>
            <div class="product-bottom">
              <div class="price-section">
                <span class="current-price">¥{{ formatPrice(product.price) }}</span>
              </div>
              <div class="sales-info">
                <span v-if="product.salesCount !== undefined && product.salesCount !== null">月销 {{ product.salesCount }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 商品列表视图 -->
      <div v-else class="products-list">
        <div v-for="product in filteredProducts" :key="product.id" class="product-item"
          role="button" tabindex="0" :aria-label="`查看商品：${product.name}`"
          @click="goToProduct(product.id)"
          @keydown.enter.prevent="goToProduct(product.id)" @keydown.space.prevent="goToProduct(product.id)">
          <div class="item-image">
            <img :src="getProductImageUrl(product.mainImage)" :alt="product.name" @error="handleImageError" />
          </div>
          <div class="item-content">
            <h3 class="item-title">{{ product.name }}</h3>
            <p class="item-desc">{{ product.subTitle || '暂无商品简介' }}</p>
            <div class="item-meta">
              <span class="item-price">¥{{ formatPrice(product.price) }}</span>
              <span v-if="product.salesCount !== undefined && product.salesCount !== null" class="item-sales">月销 {{ product.salesCount }}</span>
              <span class="item-stock">库存 {{ product.stock }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 空状态 -->
      <el-empty v-if="!loading && !loadError && filteredProducts.length === 0" :description="searchKeyword ? `没有匹配“${searchKeyword}”的店内商品` : '暂无商品'" />
    </div>
  </div>
</template>

<script setup>
import { DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, Service, Search, Grid, List } from '@element-plus/icons-vue'
import { getShopInfo, getShopProducts } from '@/api/system/shop'
import { recordFootprint } from '@/api/system/footprint'
import { checkFavorite, toggleFavorite } from '@/api/system/favorite'
import { filterProductsByKeyword, isBlindBoxProduct } from '@/utils/product'
import { getToken } from '@/utils/auth'
import { formatProductPrice } from '@/utils/productDetail.mjs'

const route = useRoute()
const router = useRouter()

const shopInfo = ref({})
const products = ref([])
const loading = ref(false)
const loadError = ref('')
const searchKeyword = computed(() => typeof route.query.q === 'string' ? route.query.q : '')
const draftKeyword = ref('')
const sortBy = computed(() => ['price-asc', 'price-desc', 'sales'].includes(route.query.sort) ? route.query.sort : '')
const viewMode = computed(() => route.query.view === 'list' ? 'list' : 'grid')
watch(searchKeyword, value => { draftKeyword.value = value }, { immediate: true })
const isFollowed = ref(false)
const followUpdating = ref(false)
let shopRequestId = 0

// 格式化价格
const formatPrice = formatProductPrice

// 格式化评分
const formatScore = (score) => {
  if (score === null || score === undefined || score === '') return '0.0'
  return Number(score).toFixed(1)
}

// 筛选和排序商品
const filteredProducts = computed(() => {
  let result = [...products.value]

  // 搜索筛选
  if (searchKeyword.value) {
    result = filterProductsByKeyword(result, searchKeyword.value)
  }

  // 排序
  switch (sortBy.value) {
    case 'sales':
      result.sort((a, b) => (b.salesCount || 0) - (a.salesCount || 0))
      break
    case 'price-asc':
      result.sort((a, b) => a.price - b.price)
      break
    case 'price-desc':
      result.sort((a, b) => b.price - a.price)
      break
  }

  return result
})

const updateShopQuery = (changes) => {
  router.replace({ path: route.path, query: { ...route.query, ...changes } })
}

// 跳转商品详情
const goToProduct = (id) => {
  router.push({ path: '/product/detail', query: { id } })
}

// 关注店铺
const followShop = async () => {
  if (followUpdating.value) return
  if (!getToken()) {
    ElMessage.warning('请先登录后再关注店铺')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }

  const shopId = route.query.id
  if (!shopId) return
  const requestId = shopRequestId
  followUpdating.value = true
  try {
    const res = await toggleFavorite(2, shopId) // 2表示店铺
    if (res.code === 200) {
      if (requestId === shopRequestId) {
        isFollowed.value = res.data // 后端返回 true/false
        ElMessage.success(isFollowed.value ? '关注成功' : '已取消关注')
      }
    } else {
      if (requestId === shopRequestId) ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    if (requestId === shopRequestId) ElMessage.error('操作失败')
  } finally {
    if (requestId === shopRequestId) followUpdating.value = false
  }
}

// 检查是否已关注
const checkFollowStatus = async (shopId, requestId) => {
  if (!shopId) return
  if (!getToken()) {
    if (requestId === shopRequestId) isFollowed.value = false
    return
  }
  try {
    const res = await checkFavorite(2, shopId, { silentAuthFailure: true })
    if (requestId === shopRequestId && res.code === 200 && res.data) {
      isFollowed.value = res.data.isFavorite || false
    }
  } catch (e) {
    console.error('检查关注状态失败', e)
  }
}

// 联系客服
const contactService = () => {
  router.push({
    path: '/customer-service',
    query: { receiverId: shopInfo.value.userId }
  })
}

// 加载店铺数据
const loadShopData = async (shopId, requestId) => {
  loadError.value = ''
  
  if (!shopId) {
    loadError.value = '店铺 ID 不存在，无法加载店铺信息'
    loading.value = false
    return
  }

  loading.value = true
  try {
    // 获取店铺信息
    const shopRes = await getShopInfo(shopId)
    if (requestId !== shopRequestId) return
    if (shopRes.code === 200) {
      shopInfo.value = shopRes.data || {}
      if (getToken()) {
        recordFootprint({ targetType: 2, targetId: shopId }).catch(error => {
          console.warn('记录店铺浏览足迹失败:', error)
        })
      }
    } else {
      loadError.value = shopRes.msg || '获取店铺信息失败，请重试'
      return
    }

    // 获取店铺商品
    const productRes = await getShopProducts(shopId)
    if (requestId !== shopRequestId) return
    if (productRes.code === 200) {
      products.value = (productRes.data || []).filter(product => !isBlindBoxProduct(product))
    } else {
      loadError.value = productRes.msg || '获取店铺商品失败，请重试'
    }
  } catch (error) {
    if (requestId !== shopRequestId) return
    console.error('加载店铺数据失败:', error)
    loadError.value = error.message || '加载店铺数据失败，请检查网络后重试'
  } finally {
    if (requestId === shopRequestId) loading.value = false
  }
}

function retryShopData() {
  const requestId = ++shopRequestId
  followUpdating.value = false
  loadShopData(route.query.id, requestId)
  checkFollowStatus(route.query.id, requestId)
}

watch(() => route.query.id, () => {
  if (route.name !== 'ShopDetail') return
  products.value = []
  shopInfo.value = {}
  isFollowed.value = false
  retryShopData()
}, { immediate: true })
</script>

<style scoped lang="scss">
.shop-detail-page {
  background: #f5f5f5;
  min-height: 100vh;
}

.shop-header {
  background: linear-gradient(135deg, var(--shop-accent) 0%, #ff8c42 100%);

  .shop-banner {
    max-width: 1200px;
    margin: 0 auto;
    padding: 40px 20px;
  }

  .shop-info-wrapper {
    display: flex;
    align-items: flex-start;
    gap: 30px;
  }

  .shop-logo {
    width: 120px;
    height: 120px;
    border-radius: 12px;
    overflow: hidden;
    background: #fff;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
    flex-shrink: 0;

    img {
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  .shop-meta {
    flex: 1;
    color: #fff;

    .shop-name {
      font-size: 28px;
      font-weight: 600;
      margin: 0 0 15px 0;
    }

    .shop-stats {
      display: flex;
      gap: 40px;
      margin-bottom: 15px;

      .stat-item {
        text-align: center;

        .stat-value {
          display: block;
          font-size: 24px;
          font-weight: 600;
        }

        .stat-label {
          font-size: 12px;
          opacity: 0.9;
        }
      }
    }

    .shop-desc {
      font-size: 14px;
      opacity: 0.9;
      max-width: 500px;
    }
  }

  .shop-actions {
    display: flex;
    flex-direction: column;
    gap: 10px;


    .el-button {
      width: 120px;
      margin-bottom: 10px;
    }
  }
}

@media (max-width: 768px) {
  .shop-header {
    .shop-banner {
      padding: 24px 16px;
    }

    .shop-info-wrapper {
      flex-wrap: wrap;
      gap: 16px;
    }

    .shop-logo {
      width: 72px;
      height: 72px;
    }

    .shop-meta {
      min-width: 0;
      flex: 1 1 calc(100% - 88px);

      .shop-name {
        margin-bottom: 10px;
        font-size: 22px;
        overflow-wrap: anywhere;
      }

      .shop-stats {
        flex-wrap: wrap;
        gap: 16px;
        margin-bottom: 10px;

        .stat-value {
          font-size: 20px;
        }
      }

      .shop-desc {
        max-width: none;
        overflow-wrap: anywhere;
      }
    }

    .shop-actions {
      width: 100%;
      flex-direction: row;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;

      .el-button {
        width: auto;
        flex: 1 1 120px;
        margin: 0;
      }

      .view-options {
        margin-left: auto;
      }
    }
  }
}

.shop-breadcrumb {
  width: min(calc(100% - 28px), 1160px);
  margin: 10px auto;
  color: #586577;
  font-size: 13px;
}

.shop-nav {
  background: #fff;
  border-bottom: 1px solid #e5e7eb;

  .nav-content {
    max-width: 1200px;
    margin: auto;
    padding: 10px 20px;
    display: flex;
    flex-wrap: wrap;
    justify-content: space-between;
    align-items: center;
    gap: 10px;
  }

  .search-box {
    flex: 1 1 200px;
    max-width: 400px;
  }
}

.shop-list-options, .shop-sort {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
}

.shop-sort select {
  min-height: 32px;
  padding: 4px 8px;
  border: 1px solid #d9dfe6;
  border-radius: 6px;
  color: #263445;
  background: #fff;
  font: inherit;
}

.products-section {
  max-width: 1200px;
  margin: 20px auto;
  padding: 0 20px;
}

.products-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 15px;

  @media (max-width: 1200px) {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  @media (max-width: 992px) {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  @media (max-width: 768px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.product-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: all 0.3s;

  &:hover {
    transform: translateY(-5px);
    box-shadow: 0 8px 25px rgba(0, 0, 0, 0.1);
  }

  .product-image {
    position: relative;
    aspect-ratio: 1;
    overflow: hidden;
    background: #f5f6f8;

    img {
      width: 100%;
      height: 100%;
      object-fit: contain;
      transition: transform 0.3s;
    }

    &:hover img {
      transform: scale(1.05);
    }

    .product-tags {
      position: absolute;
      top: 8px;
      left: 8px;
      display: flex;
      gap: 5px;

      .tag {
        padding: 2px 8px;
        border-radius: 3px;
        font-size: 12px;
        color: #fff;

        &.hot {
          background: var(--shop-accent);
        }
      }
    }
  }

  .product-info {
    padding: 12px;

    .product-title {
      font-size: 14px;
      color: #333;
      margin: 0 0 8px 0;
      overflow: hidden;
      text-overflow: ellipsis;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      line-height: 1.4;
      height: 2.8em;
    }

    .product-desc {
      font-size: 12px;
      color: #999;
      margin: 0 0 10px 0;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .product-bottom {
      display: flex;
      justify-content: space-between;
      align-items: flex-end;

      .current-price {
        font-size: 18px;
        font-weight: 600;
        color: var(--shop-accent);
      }

      .original-price {
        font-size: 12px;
        color: #999;
        text-decoration: line-through;
        margin-left: 5px;
      }

      .sales-info {
        font-size: 12px;
        color: #999;
      }
    }
  }
}

.products-list {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

.product-item {
  display: flex;
  padding: 20px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  transition: background 0.3s;

  &:hover {
    background: #fafafa;
  }

  &:last-child {
    border-bottom: none;
  }

  .item-image {
    width: 150px;
    height: 150px;
    border-radius: 8px;
    overflow: hidden;
    flex-shrink: 0;

    img {
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
  }

  .item-content {
    flex: 1;
    padding-left: 20px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;

    .item-title {
      font-size: 16px;
      color: #333;
      margin: 0 0 10px 0;
    }

    .item-desc {
      font-size: 14px;
      color: #666;
      margin: 0;
      flex: 1;
    }

    .item-meta {
      display: flex;
      align-items: center;
      gap: 20px;

      .item-price {
        font-size: 20px;
        font-weight: 600;
        color: var(--shop-accent);
      }

      .item-sales,
      .item-stock {
        font-size: 13px;
        color: #999;
      }
    }
  }
}
</style>
