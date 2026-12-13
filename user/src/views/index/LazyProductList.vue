<template>
  <div class="lazy-product-list-container">
    <!-- 商品列表 - 网格布局 -->
    <div class="products-container">
      <div class="products-grid">
        <div v-for="product in products" :key="product.id" class="product-item" role="button" tabindex="0"
          :aria-label="`查看商品：${product.name}`" @click="handleProductClick(product.id)"
          @keydown.enter.prevent="handleProductClick(product.id)" @keydown.space.prevent="handleProductClick(product.id)">
          <div class="product-card">
            <div class="product-image-wrapper">
              <img loading="lazy" :src="getProductImageUrl(product.mainImage)" :alt="product.name" class="product-image"
                @error="handleImageError" />
            </div>
            <div class="product-info">
              <h3 class="product-name">{{ product.name }}</h3>
              <div class="product-subtitle">{{ product.subTitle }}</div>
              <div class="product-price-section">
                <span class="current-price">¥{{ formatPrice(product.price) }}</span>
                <span class="original-price" v-if="product.originalPrice">
                  ¥{{ formatPrice(product.originalPrice) }}
                </span>
              </div>
              <div class="product-meta">
                <span class="product-category" v-if="product.categoryName">
                  {{ product.categoryName }}
                </span>
                <span class="product-sales" v-if="product.salesCount !== undefined">
                  已售 {{ formatSalesCount(product.salesCount) }}
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 加载状态 -->
      <div v-if="loading" class="loading-container">
        <div class="loading-spinner">
          <el-icon class="loading-icon" :size="24">
            <Loading />
          </el-icon>
          <span class="loading-text">正在加载更多商品...</span>
        </div>
      </div>

      <!-- 没有更多数据 -->
      <div v-if="loadError && !loading" class="load-error-container">
        <span>{{ loadError }}</span>
        <el-button link type="primary" @click="retryLoadProducts">重试</el-button>
      </div>

      <div v-if="!loading && !loadError && hasMore === false && products.length > 0" class="no-more-container">
        <div class="no-more-content">
          <el-icon class="no-more-icon">
            <CircleCheck />
          </el-icon>
          <span class="no-more-text">已经到底了，没有更多商品了</span>
        </div>
      </div>

      <div v-if="!loading && !loadError && products.length === 0 && hasMore" class="empty-container">
        <el-empty description="当前页暂无可展示商品">
          <el-button type="primary" @click="loadProducts">继续加载</el-button>
        </el-empty>
      </div>

      <!-- 空状态 -->
      <div v-if="!loading && !loadError && hasMore === false && products.length === 0" class="empty-container">
        <el-empty description="暂无商品数据">
          <template #image>
            <el-icon :size="80">
              <Goods />
            </el-icon>
          </template>
          <el-button type="primary" @click="resetAndLoadProducts">重新加载</el-button>
        </el-empty>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, onActivated, onDeactivated } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Loading,
  CircleCheck,
  Goods
} from '@element-plus/icons-vue'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { isBlindBoxProduct } from '@/utils/product'
import { formatProductPrice } from '@/utils/productDetail.mjs'
import { hasNextProductPage, ProductListResponseError, readProductPage } from '@/utils/productList.mjs'
import api from "@/utils/request.js"

const router = useRouter()

// 商品数据
const products = ref([])
const loading = ref(false)
const loadError = ref('')
const hasMore = ref(true)
const currentPage = ref(1)
const pageSize = ref(20)
let loadRequestId = 0

// 格式化价格
const formatPrice = formatProductPrice

// 格式化销量
const formatSalesCount = (salesCount) => {
  if (salesCount >= 10000) {
    return (salesCount / 10000).toFixed(1) + '万件'
  } else if (salesCount >= 1000) {
    return (salesCount / 1000).toFixed(1) + '千件'
  }
  return salesCount + '件'
}

// 加载商品数据
const loadProducts = async (reset = false) => {
  if (loading.value && !reset) return

  if (reset) {
    // A reset supersedes any page request already in flight.
    loadRequestId += 1
    currentPage.value = 1
    products.value = []
    hasMore.value = true
    loadError.value = ''
  }

  if (!hasMore.value) return

  const requestId = ++loadRequestId
  loading.value = true
  loadError.value = ''

  try {
    const response = await api({
      url: '/system/product/public/random',
      method: 'get',
      params: {
        pageNum: currentPage.value,
        pageSize: pageSize.value,
        needSalesCount: 1,
        status: 1 // 只查询上架商品
      }
    })

    if (requestId !== loadRequestId) return

    const { rows: rawProducts, total } = readProductPage(response)
    const newProducts = rawProducts.filter(product => !isBlindBoxProduct(product))

    if (reset) {
      products.value = newProducts
    } else {
      products.value = [...products.value, ...newProducts]
    }

    if (hasNextProductPage({
      page: currentPage.value,
      pageSize: pageSize.value,
      total,
      rowCount: rawProducts.length
    })) {
      currentPage.value++
      hasMore.value = true
    } else {
      hasMore.value = false
    }
  } catch (error) {
    if (requestId !== loadRequestId) return
    console.error('加载商品失败:', error)
    loadError.value = error instanceof ProductListResponseError
      ? error.message
      : '加载商品失败，请检查网络后重试'
    ElMessage.error(loadError.value)
    hasMore.value = false
  } finally {
    if (requestId === loadRequestId) {
      loading.value = false
    }
  }
}

// 监听滚动，实现懒加载
let scrollListener = null
const setupScrollListener = () => {
  scrollListener = () => {
    if (loading.value || !hasMore.value) return

    const scrollTop = document.documentElement.scrollTop || document.body.scrollTop
    const windowHeight = window.innerHeight
    const scrollHeight = document.documentElement.scrollHeight

    // 当滚动到底部 200px 内时加载更多
    if (scrollTop + windowHeight >= scrollHeight - 200) {
      loadProducts()
    }
  }

  window.addEventListener('scroll', scrollListener)
}

// 移除滚动监听
const removeScrollListener = () => {
  if (scrollListener) {
    window.removeEventListener('scroll', scrollListener)
  }
}

// 商品点击事件
const handleProductClick = (productId) => {
  router.push({
    path: '/product/detail',
    query: { id: productId }
  })
}

// 重置并重新加载商品
const resetAndLoadProducts = () => {
  loadProducts(true)
}

const retryLoadProducts = () => {
  hasMore.value = true
  loadProducts()
}

// 初始加载
onMounted(() => {
  loadProducts(true)
})

onActivated(setupScrollListener)
onDeactivated(removeScrollListener)

onUnmounted(() => {
  loadRequestId += 1
})

// 暴露给父组件的方法
defineExpose({
  resetAndLoadProducts
})
</script>
