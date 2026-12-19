<template>
  <main class="product-search-page">
    <nav class="breadcrumb-nav" aria-label="当前位置">
      <RouterLink class="market-brand" to="/"><span class="eshop-mark" aria-hidden="true"></span>ESHOP</RouterLink>
      <span aria-hidden="true">/</span>
      <span>商品与店铺</span>
    </nav>

    <section class="catalog-controls" aria-labelledby="catalog-title">
      <h1 id="catalog-title">{{ keyword ? `“${keyword}”的搜索结果` : categoryLabel || '发现好物' }}</h1>
      <form class="catalog-search" role="search" @submit.prevent="updateSearch({ keyword: draftKeyword.trim() || undefined })">
        <input v-model="draftKeyword" type="search" maxlength="80" aria-label="搜索商品或店铺" placeholder="搜索商品或店铺" />
        <button type="submit" class="primary-action">搜索</button>
      </form>

      <div v-if="categoryError" class="category-error" role="alert">
        分类暂时无法加载 <el-button link type="primary" @click="loadCategories">重试</el-button>
      </div>
      <div class="catalog-bar">
        <div class="result-types" role="group" aria-label="结果类型">
          <button v-for="option in types" :key="option.value" type="button"
            :aria-pressed="activeType === option.value" :disabled="option.value === 'shop' && productOnly"
            @click="updateSearch({ type: option.value === 'all' ? undefined : option.value })">
            {{ option.label }}
          </button>
        </div>
        <button type="button" class="filter-toggle" aria-controls="catalog-filters" :aria-expanded="filtersOpen"
          @click="filtersOpen = !filtersOpen">{{ filtersOpen ? '收起筛选' : '筛选与排序' }}</button>
      </div>

      <form id="catalog-filters" class="catalog-filters" :class="{ 'is-open': filtersOpen }" @submit.prevent="applyFilters">
        <label>分类
          <select v-model="draftCategoryId">
            <option value="">全部分类</option>
            <option v-if="selectedCategory && !categoryOptions.some(option => option.value === selectedCategory)" :value="selectedCategory">{{ categoryLabel }}</option>
            <option v-for="option in categoryOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
        </label>
        <label>最高价（元）
          <input v-model="draftBudget" type="number" min="0" max="99999999.99" step="0.01" placeholder="不限" />
        </label>
        <label>商品排序
          <select v-model="draftSort">
            <option value="">综合</option>
            <option value="price-asc">价格从低到高</option>
            <option value="price-desc">价格从高到低</option>
          </select>
        </label>
        <button type="submit" class="primary-action">应用</button>
      </form>

      <div v-if="categoryLabel || maxPrice || sort" class="search-constraints" aria-label="当前筛选条件">
        <button v-if="categoryLabel" type="button" :aria-label="`清除分类 ${categoryLabel}`"
          @click="updateSearch({ category: undefined, categoryId: undefined })">{{ categoryLabel }} ×</button>
        <button v-if="maxPrice" type="button" aria-label="清除最高价" @click="updateSearch({ maxPrice: undefined })">
          最高 ¥{{ maxPrice }} ×
        </button>
        <button v-if="sort" type="button" aria-label="恢复综合排序" @click="updateSearch({ sort: undefined })">
          {{ sort === 'price-asc' ? '价格从低到高' : '价格从高到低' }} ×
        </button>
      </div>
    </section>

    <div class="selection-strip">
      <span>选 2～3 件，让逛逛帮你对比</span>
      <OpenComparison />
    </div>
    <section class="catalog-results" :data-browse-location="route.fullPath" :aria-busy="loading">
      <div v-if="loading" class="catalog-skeleton" role="status" aria-label="正在加载搜索结果">
        <el-skeleton v-for="n in 4" :key="n" :rows="2" animated />
      </div>
      <el-alert v-else-if="searchError" :title="searchError" type="error" :closable="false" show-icon>
        <el-button type="primary" link @click="loadSearchResults">重试</el-button>
      </el-alert>
      <template v-else>
        <p v-if="totalCount" class="result-count" role="status">共 {{ totalCount }} 条结果</p>
        <section v-if="products.length" aria-label="商品结果" class="product-section">
          <h2 v-if="shops.length">商品</h2>
          <div class="product-grid">
            <div v-for="item in products" :key="item.id" class="comparable-product">
              <RouterLink class="product-item" :to="{ path: '/product/detail', query: { id: item.id } }">
                <article class="product-card">
                  <div class="product-image">
                    <img loading="lazy" :src="getProductImageUrl(item.mainImage)" alt="" @error="handleImageError" />
                  </div>
                  <div class="product-info">
                    <h3 class="product-name">{{ item.name }}</h3>
                    <div v-if="item.subTitle" class="product-desc">{{ item.subTitle }}</div>
                    <div class="product-price">¥{{ formatProductPrice(item.price) }}</div>
                    <div v-if="item.stock !== undefined && item.stock !== null" class="product-meta">
                      {{ item.stock > 0 ? `库存 ${item.stock} 件` : '暂无库存' }}
                    </div>
                  </div>
                </article>
              </RouterLink>
              <CompareProduct :product="item" />
            </div>
          </div>
        </section>

        <section v-if="shops.length" aria-label="店铺结果" class="shop-section">
          <h2 v-if="products.length">店铺</h2>
          <div class="shop-grid">
            <RouterLink v-for="shop in shops" :key="shop.id" class="shop-card"
              :to="{ path: '/shop', query: { id: shop.id } }">
              <img :src="getProductImageUrl(shop.shopLogo, DEFAULT_SHOP_IMAGE)" alt=""
                @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
              <div class="shop-info">
                <h3>{{ shop.shopName }}</h3>
                <p v-if="shop.description">{{ shop.description }}</p>
                <span v-if="shop.shopScore != null">评分 {{ Number(shop.shopScore).toFixed(1) }} · {{ shop.productCount || 0 }} 件商品</span>
              </div>
            </RouterLink>
          </div>
        </section>

        <el-empty v-if="!totalCount" :description="activeType === 'shop' ? '暂无匹配的店铺' : '暂无匹配的商品'">
          <el-button v-if="Object.keys(route.query).length" @click="router.push({ path: route.path, query: {} })">清空搜索条件</el-button>
        </el-empty>

        <nav v-if="pageCount > 1" class="catalog-pagination" aria-label="搜索结果分页">
          <button type="button" :disabled="currentPage <= 1" @click="updateSearch({}, currentPage - 1)">上一页</button>
          <span>第 {{ currentPage }} / {{ pageCount }} 页</span>
          <button type="button" :disabled="currentPage >= pageCount" @click="updateSearch({}, currentPage + 1)">下一页</button>
        </nav>
      </template>
    </section>
  </main>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CompareProduct from '@/components/CompareProduct.vue'
import OpenComparison from '@/components/OpenComparison.vue'
import api from '@/utils/request'
import { getFrontCategoryTree } from '@/api/system/category'
import { listHotShop } from '@/api/system/shop'
import { DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { isBlindBoxProduct } from '@/utils/product'
import { formatProductPrice } from '@/utils/productDetail.mjs'

const route = useRoute()
const router = useRouter()
const types = [
  { value: 'all', label: '全部' },
  { value: 'product', label: '商品' },
  { value: 'shop', label: '店铺' }
]
const pageSize = 12
const filtersOpen = ref(false)
const draftKeyword = ref('')
const draftCategoryId = ref('')
const draftBudget = ref('')
const draftSort = ref('')
const categoryOptions = ref([])
const products = ref([])
const shops = ref([])
const totalCount = ref(0)
const loading = ref(true)
const searchError = ref('')
let searchRequestVersion = 0

const queryText = key => typeof route.query[key] === 'string' ? route.query[key] : ''
const keyword = computed(() => queryText('keyword').trim())
const categoryId = computed(() => queryText('categoryId'))
const categoryName = computed(() => queryText('category'))
const selectedCategory = computed(() => categoryName.value ? `name:${categoryName.value}` : categoryId.value)
const maxPrice = computed(() => queryText('maxPrice'))
const sort = computed(() => ['price-asc', 'price-desc'].includes(queryText('sort')) ? queryText('sort') : '')
const productOnly = computed(() => Boolean(categoryId.value || categoryName.value || maxPrice.value))
const categoryLabel = computed(() => categoryName.value || (categoryId.value
  ? categoryOptions.value.find(option => option.value === categoryId.value)?.name || '已选分类' : ''))
const activeType = computed(() => {
  const type = queryText('type')
  if (type === 'shop' && !productOnly.value) return 'shop'
  return type === 'product' ? 'product' : 'all'
})
const currentPage = computed(() => {
  const page = Number(queryText('page'))
  return Number.isSafeInteger(page) && page >= 1 && page <= 100000 ? page : 1
})
const pageCount = computed(() => Math.ceil(totalCount.value / pageSize))

function categoryList(categories, parents = []) {
  return categories.flatMap(category => {
    const names = [...parents, category.name]
    return [{ value: String(category.id), name: category.name, label: names.join(' / ') },
      ...categoryList(category.children || [], names)]
  })
}

const categoryError = ref(false)
async function loadCategories() {
  categoryError.value = false
  try {
    const { code, data } = await getFrontCategoryTree()
    if (code !== 200 || !Array.isArray(data)) throw new Error('分类加载失败')
    categoryOptions.value = categoryList(data)
  } catch {
    categoryError.value = true
  }
}
loadCategories()

function updateSearch(changes, page = 1) {
  return router.push({ path: route.path, query: { ...route.query, ...changes, page: page > 1 ? String(page) : undefined } })
}

function applyFilters() {
  filtersOpen.value = false
  updateSearch({
    categoryId: draftCategoryId.value.startsWith('name:') ? undefined : draftCategoryId.value || undefined,
    category: draftCategoryId.value.startsWith('name:') ? draftCategoryId.value.slice(5) : undefined,
    maxPrice: draftBudget.value === '' ? undefined : String(draftBudget.value),
    sort: draftSort.value || undefined,
    type: activeType.value === 'shop' && (draftCategoryId.value || draftBudget.value !== '' || draftSort.value)
      ? 'product' : route.query.type
  })
}

async function loadSearchResults() {
  const version = ++searchRequestVersion
  loading.value = true
  searchError.value = ''
  try {
    let result
    if (keyword.value || productOnly.value || (sort.value && activeType.value !== 'shop')) {
      const response = await api({
        url: '/system/product/public/search-page',
        method: 'get',
        params: {
          keyword: keyword.value || undefined,
          categoryId: categoryId.value || undefined,
          category: categoryName.value || undefined,
          maxPrice: maxPrice.value || undefined,
          sort: sort.value || undefined,
          type: activeType.value,
          pageNum: currentPage.value,
          pageSize
        },
        headers: { isToken: false }
      })
      if (response.code !== 200) throw new Error(response.msg)
      result = response.data
    } else {
      const type = activeType.value
      const offset = (currentPage.value - 1) * pageSize
      const [productResponse, shopResponse] = await Promise.all([
        type === 'shop' ? null : api({ url: '/system/product/hot', method: 'get', params: { limit: 20 }, headers: { isToken: false } }),
        type === 'product' ? null : listHotShop(10)
      ])
      if (productResponse && productResponse.code !== 200) throw new Error(productResponse.msg || '热门商品加载失败')
      if (shopResponse && shopResponse.code !== 200) throw new Error(shopResponse.msg || '热门店铺加载失败')
      const allProducts = (productResponse?.data || []).filter(item => !isBlindBoxProduct(item))
      const allShops = shopResponse?.data || []
      result = {
        products: allProducts.slice(offset, offset + pageSize),
        shops: allShops.slice(Math.max(0, offset - allProducts.length), Math.max(0, offset + pageSize - allProducts.length)),
        total: allProducts.length + allShops.length
      }
    }
    if (version !== searchRequestVersion) return
    products.value = result.products || []
    shops.value = result.shops || []
    totalCount.value = Number(result.total || 0)
    const lastPage = Math.max(1, pageCount.value)
    if (currentPage.value > lastPage) {
      await router.replace({ path: route.path, query: { ...route.query, page: lastPage > 1 ? String(lastPage) : undefined } })
    }
  } catch (error) {
    if (version === searchRequestVersion) searchError.value = error?.message || '加载搜索结果失败，请重试'
  } finally {
    if (version === searchRequestVersion) loading.value = false
  }
}

watch(() => route.fullPath, () => {
  if (route.name !== 'ProductsSearch' && route.name !== 'Search') {
    searchRequestVersion++
    return
  }
  draftKeyword.value = keyword.value
  draftCategoryId.value = selectedCategory.value
  draftBudget.value = maxPrice.value
  draftSort.value = sort.value
  loadSearchResults()
}, { immediate: true })
</script>

<style scoped>
.comparable-product { min-width: 0; position: relative; }
.comparable-product .product-item { height: 100%; }
.comparable-product .pick-compare { position: absolute; top: 12px; right: 12px; box-shadow: 0 2px 7px #1320310e; }
.selection-strip { display: flex; align-items: center; flex-wrap: wrap; gap: 4px; justify-content: space-between; position: sticky; top: 0; z-index: 3; margin-top: 12px; background: var(--shop-page); color: var(--shop-muted); font-size: 13px; padding: 6px 0; }
@media (max-width: 600px) {
  .comparable-product .pick-compare { top: 8px; right: 8px; min-height: 31px; padding: 4px 7px; }
  .selection-strip { font-size: 12px; }
}
</style>
