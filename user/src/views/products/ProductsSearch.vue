<template>
  <main class="product-search-page">
    <nav class="breadcrumb-nav" aria-label="当前位置">
      <RouterLink to="/">首页</RouterLink>
      <span aria-hidden="true">/</span>
      <span>商品与店铺</span>
    </nav>

    <section class="catalog-controls" aria-labelledby="catalog-title">
      <h1 id="catalog-title">{{ keyword ? `“${keyword}”的搜索结果` : categoryLabel || '发现好物' }}</h1>
      <form class="catalog-search" role="search" @submit.prevent="updateSearch({ keyword: draftKeyword.trim() || undefined })">
        <input v-model="draftKeyword" type="search" maxlength="80" aria-label="搜索商品或店铺" placeholder="搜索商品或店铺" />
        <button type="submit" class="primary-action">搜索</button>
      </form>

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

    <section v-loading="loading" class="catalog-results" :data-browse-location="route.fullPath" :aria-busy="loading">
      <el-alert v-if="searchError" :title="searchError" type="error" :closable="false" show-icon>
        <el-button type="primary" link @click="loadSearchResults">重试</el-button>
      </el-alert>
      <template v-else-if="!loading">
        <p v-if="totalCount" class="result-count" role="status">共 {{ totalCount }} 条结果</p>
        <section v-if="products.length" aria-label="商品结果" class="product-section">
          <h2 v-if="shops.length">商品</h2>
          <div class="product-grid">
            <RouterLink v-for="item in products" :key="item.id" class="product-item"
              :to="{ path: '/product/detail', query: { id: item.id } }">
              <article class="product-card">
                <div class="product-image">
                  <img :src="getProductImageUrl(item.mainImage)" alt="" @error="handleImageError" />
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

getFrontCategoryTree().then(response => {
  if (response.code === 200 && Array.isArray(response.data)) categoryOptions.value = categoryList(response.data)
}).catch(() => {})

function updateSearch(changes, page = 1) {
  return router.push({ path: route.path, query: { ...route.query, ...changes, page: page > 1 ? String(page) : undefined } })
}

function applyFilters() {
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
.breadcrumb-nav { display: flex; align-items: center; gap: 9px; color: var(--shop-muted, #64748b); font-size: 13px; }
.catalog-controls { display: grid; grid-template-columns: minmax(0, 1fr) minmax(240px, 460px); align-items: center; gap: 14px 20px; padding: 18px; background: #fff; border: 1px solid var(--shop-line, #e5e7eb); border-radius: 12px; }
h1 { margin: 0; font-size: clamp(19px, 2vw, 25px); overflow-wrap: anywhere; }
.catalog-search { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 8px; }
.catalog-controls :is(input, select, button), .catalog-pagination button { box-sizing: border-box; min-height: 36px; border: 1px solid #d9dfe6; border-radius: 7px; font: inherit; font-size: 13px; color: #263445; background: #fff; }
.catalog-controls :is(input, select) { width: 100%; min-width: 0; padding: 5px 8px; }
.catalog-controls button, .catalog-pagination button { padding: 5px 12px; cursor: pointer; }
.catalog-controls button:disabled, .catalog-pagination button:disabled { cursor: default; opacity: .45; }
.catalog-controls .primary-action { background: var(--shop-accent); color: #fff; border-color: var(--shop-accent); }
.catalog-bar, .catalog-filters, .search-constraints { grid-column: 1 / -1; }
.catalog-bar, .result-types, .search-constraints { display: flex; flex-wrap: wrap; gap: 8px; }
.result-types [aria-pressed="true"], .search-constraints button { background: var(--shop-accent-soft); border-color: var(--shop-accent-line); color: var(--shop-accent-strong); }
.search-constraints button { min-height: 30px; }
.catalog-filters { display: flex; gap: 10px; align-items: end; }
.catalog-filters label { display: grid; gap: 4px; flex: 1 1 0; min-width: 0; max-width: 235px; font-size: 13px; }
.catalog-bar .filter-toggle { display: none; }
.catalog-results { min-height: 220px; padding-top: 12px; }
.result-count { margin: 0 0 12px; color: #556171; font-size: 13px; }
.catalog-results h2 { margin: 0 0 8px; font-size: 16px; }
.product-item, .shop-card { color: inherit; text-decoration: none; min-width: 0; }
.product-item:focus-visible, .shop-card:focus-visible { outline: 2px solid var(--shop-accent); outline-offset: 3px; border-radius: 10px; }
.product-card { height: 100%; overflow: hidden; }
.product-image img { display: block; width: 100%; height: 100%; object-fit: contain; }
.product-name { margin-top: 0; overflow: hidden; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; overflow-wrap: anywhere; }
.product-desc, .product-meta { font-size: 12px; color: #596577; }
.product-desc { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.product-meta { margin-top: 5px; }
.shop-section { margin: 14px 0; }
.shop-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 270px), 1fr)); gap: 12px; }
.shop-card { display: flex; gap: 12px; padding: 12px; align-items: center; background: #fff; border: 1px solid #e5e7eb; border-radius: 10px; }
.shop-card img { width: 64px; aspect-ratio: 1; object-fit: contain; background: #f5f6f8; border-radius: 7px; flex: none; }
.shop-info { min-width: 0; }
.shop-info h3, .shop-info p { overflow: hidden; white-space: nowrap; text-overflow: ellipsis; margin: 0 0 5px; }
.shop-info h3 { font-size: 15px; }
.shop-info p, .shop-info span { color: #596577; font-size: 12px; }
.catalog-pagination { display: flex; justify-content: center; align-items: center; gap: 12px; margin: 18px 0 6px; font-size: 13px; }

@media (max-width: 640px) {
  .catalog-controls { grid-template-columns: minmax(0, 1fr); padding: 12px; gap: 10px; }
  .catalog-bar { justify-content: space-between; }
  .catalog-bar .filter-toggle { display: inline-block; }
  .catalog-filters { display: none; }
  .catalog-filters.is-open { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); }
  .catalog-filters label { max-width: none; }
}
</style>
