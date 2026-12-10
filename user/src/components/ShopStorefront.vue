<template>
  <div class="shop-storefront">
    <header class="store-cover">
      <img v-if="shop.shopBanner" class="store-banner" :src="getProductImageUrl(shop.shopBanner)" alt=""
        @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
      <div class="store-identity">
        <img class="store-avatar" :src="getProductImageUrl(shop.shopLogo, DEFAULT_SHOP_IMAGE)" alt=""
          @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
        <div class="store-heading">
          <h1>{{ shop.shopName }}</h1>
          <p v-if="shop.description">{{ shop.description }}</p>
          <dl class="store-stats">
            <div><dt>在售商品</dt><dd>{{ products.length }}</dd></div>
            <div><dt>关注</dt><dd>{{ shop.followerCount || 0 }}</dd></div>
            <div v-if="shop.shopScore != null"><dt>店铺评分</dt><dd>{{ Number(shop.shopScore).toFixed(1) }}</dd></div>
          </dl>
        </div>
        <div v-if="$slots.actions" class="store-actions"><slot name="actions" /></div>
      </div>
    </header>

    <nav class="store-tabs" aria-label="店铺页面">
      <button v-for="page in pages" :key="page.id" type="button" :aria-current="tab === page.id ? 'page' : undefined"
        @click="emit('tab', page.id)">{{ page.label }}</button>
    </nav>

    <section v-if="tab === 'home'" class="store-section" aria-label="店铺主页">
      <div v-if="settings.homeNotice" class="store-notice"><strong>店铺公告</strong><p>{{ settings.homeNotice }}</p></div>
      <div class="store-section-heading">
        <h2>{{ settings.homeTitle || '店铺精选' }}</h2>
        <el-button link type="primary" @click="emit('tab', 'categories')">查看全部商品</el-button>
      </div>
      <ShopProductGrid v-if="homeProducts.length" :products="homeProducts" @product="emit('product', $event)" />
      <el-empty v-else description="暂无首页精选商品" />
    </section>

    <section v-else-if="tab === 'categories'" class="store-section" aria-label="店内分类">
      <div class="store-section-heading"><h2>店内分类</h2><span>{{ matchedCount }} 件商品</span></div>
      <form class="store-filters" @submit.prevent="changeFilters({ q: keyword.trim() })">
        <div class="store-search">
          <el-input v-model="keyword" maxlength="80" placeholder="搜索店内商品" aria-label="搜索店内商品" clearable
            @clear="changeFilters({ q: '' })" />
          <el-button native-type="submit">搜索</el-button>
        </div>
        <label>分类
          <select aria-label="按店内分类筛选" :value="activeCategory" @change="changeFilters({ category: $event.target.value })">
            <option value="">全部分类</option>
            <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}（{{ group.products.length }}）</option>
          </select>
        </label>
        <label>排序
          <select aria-label="店内排序" :value="filters.sort || ''" @change="changeFilters({ sort: $event.target.value })">
            <option value="">店铺推荐</option>
            <option value="price-asc">价格从低到高</option>
            <option value="price-desc">价格从高到低</option>
          </select>
        </label>
        <el-button-group aria-label="商品排列方式">
          <el-button :type="filters.view === 'list' ? '' : 'primary'" :icon="Grid" aria-label="网格视图"
            :aria-pressed="filters.view !== 'list'" @click="changeFilters({ view: '' })" />
          <el-button :type="filters.view === 'list' ? 'primary' : ''" :icon="List" aria-label="列表视图"
            :aria-pressed="filters.view === 'list'" @click="changeFilters({ view: 'list' })" />
        </el-button-group>
      </form>
      <div v-for="group in visibleGroups" :key="group.id" class="store-group">
        <h3 v-if="group.name">{{ group.name }} <span>{{ group.products.length }}</span></h3>
        <ShopProductGrid :products="group.products" :list="filters.view === 'list'" @product="emit('product', $event)" />
      </div>
      <el-empty v-if="!matchedCount" description="暂无符合条件的店内商品" />
    </section>

    <section v-else class="store-section store-member" aria-label="店铺会员">
      <template v-if="settings.memberEnabled">
        <div class="store-member-title"><el-icon><Medal /></el-icon><h2>{{ settings.memberTitle || '店铺会员' }}</h2></div>
        <div class="store-benefits">
          <article><h3>入会门槛</h3><p>{{ settings.memberThreshold || '待店铺补充' }}</p></article>
          <article><h3>入会优惠</h3><p>{{ settings.memberBenefits || '待店铺补充' }}</p></article>
        </div>
        <div v-if="settings.memberNotes" class="store-member-notes"><h3>使用说明</h3><p>{{ settings.memberNotes }}</p></div>
        <slot name="member-contact" />
      </template>
      <el-empty v-else description="本店暂未公开会员权益" />
    </section>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { Grid, List, Medal } from '@element-plus/icons-vue'
import ShopProductGrid from './ShopProductGrid.vue'
import { DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { filterProductsByKeyword } from '@/utils/product'

const props = defineProps({
  shop: { type: Object, required: true },
  settings: { type: Object, required: true },
  categories: { type: Array, required: true },
  products: { type: Array, required: true },
  tab: { type: String, default: 'home' },
  filters: { type: Object, default: () => ({}) }
})
const emit = defineEmits(['tab', 'filters', 'product'])
const pages = [{ id: 'home', label: '主页' }, { id: 'categories', label: '分类' }, { id: 'member', label: '会员' }]
const keyword = ref('')
watch(() => props.filters.q, value => { keyword.value = value || '' }, { immediate: true })

const homeProducts = computed(() => props.settings.homeMode === 'manual'
  ? props.products.filter(product => product.shopHomeFeatured)
  : props.products.slice(0, 12))

const groups = computed(() => {
  const categories = new Map(props.categories.map(({ id, name }) => [String(id), { id: String(id), name, products: [] }]))
  const uncategorized = { id: 'none', name: '未分类', products: [] }
  for (const product of props.products) {
    const group = categories.get(String(product.shopCategoryId)) || uncategorized
    group.products.push(product)
  }
  return [...categories.values(), uncategorized].filter(group => group.products.length)
})
const activeCategory = computed(() => groups.value.some(group => group.id === props.filters.category) ? props.filters.category : '')

const visibleGroups = computed(() => {
  const { q, sort } = props.filters
  const category = activeCategory.value
  const sortByPrice = sort === 'price-asc' || sort === 'price-desc'
  const sections = !category && sortByPrice
    ? [{ id: 'all', products: props.products }]
    : groups.value.filter(group => !category || category === group.id)
  const priceDirection = sort === 'price-desc' ? -1 : 1
  return sections.map(group => {
    const matches = q ? filterProductsByKeyword(group.products, q) : group.products
    const products = sortByPrice
      ? [...matches].sort((a, b) => priceDirection * (a.price - b.price))
      : matches
    return { ...group, products }
  }).filter(group => group.products.length)
})
const matchedCount = computed(() => visibleGroups.value.reduce((count, group) => count + group.products.length, 0))
const changeFilters = changes => emit('filters', { ...props.filters, ...changes })
</script>

<style scoped>
.shop-storefront { display: grid; gap: 12px; min-width: 0; color: var(--shop-ink); }
.store-cover, .store-section {
  background: var(--shop-surface); border: 1px solid var(--shop-line); border-radius: var(--shop-radius); overflow: hidden;
}
.store-banner { display: block; width: 100%; height: clamp(100px, 19vw, 230px); object-fit: cover; background: var(--shop-accent-soft); }
.store-identity {
  display: grid; grid-template-columns: auto minmax(0, 1fr) auto; gap: 14px; align-items: start;
  padding: clamp(12px, 3.2vw, 26px); background: linear-gradient(112deg, var(--shop-accent-soft), var(--shop-surface) 65%);
}
.store-avatar { width: clamp(52px, 9vw, 76px); aspect-ratio: 1; height: auto; object-fit: cover; border-radius: 12px; border: 1px solid var(--shop-line); background: white; }
.store-heading h1 { margin: 0; font-size: clamp(18px, 3vw, 26px); line-height: 1.3; overflow-wrap: anywhere; }
.store-heading p { margin: 6px 0 0; color: var(--shop-muted); font-size: 14px; white-space: pre-wrap; overflow-wrap: anywhere; }
.store-stats { display: flex; flex-wrap: wrap; gap: 4px 16px; margin: 10px 0 0; font-size: 12px; }
.store-stats div { display: flex; align-items: baseline; gap: 5px; }
.store-stats dt { color: var(--shop-muted); }
.store-stats dd { margin: 0; font-weight: 700; }
.store-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.store-actions :deep(.el-button) { margin: 0; }
.store-tabs {
  display: flex; gap: 6px; padding: 4px; border: 1px solid var(--shop-line);
  border-radius: 10px; background: var(--shop-surface);
}
.store-tabs button {
  min-width: 88px; min-height: 38px; padding: 6px 14px; border: 0; border-radius: 7px;
  font-family: inherit; font-size: 14px; font-weight: 600;
  color: var(--shop-muted); background: transparent; cursor: pointer;
}
.store-tabs button:hover, .store-tabs button[aria-current] { background: var(--shop-accent-soft); color: var(--shop-accent-strong); }
.store-section { padding: clamp(12px, 2.6vw, 22px); }
.store-section-heading { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 6px 12px; margin-bottom: 12px; }
.store-section h2 { font-size: 18px; margin: 0; overflow-wrap: anywhere; }
.store-section-heading span, .store-group h3 span { color: var(--shop-muted); font-size: 12px; font-weight: 400; }
.store-notice { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 10px; margin-bottom: 16px; padding: 9px 12px; border-radius: 8px; background: var(--shop-accent-soft); font-size: 13px; }
.store-notice strong { color: var(--shop-accent-strong); }
.store-notice p { min-width: 0; margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.store-filters { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; margin-bottom: 16px; }
.store-search { display: flex; gap: 6px; flex: 1 1 220px; min-width: 0; }
.store-search .el-input { flex: 1; min-width: 0; }
.store-filters label { display: flex; align-items: center; gap: 6px; color: var(--shop-muted); font-size: 13px; }
.store-filters select { max-width: 150px; padding: 5px 22px 5px 7px; height: 32px; border: 1px solid var(--shop-line); border-radius: 6px; background: var(--shop-surface); font: inherit; color: var(--shop-ink); }
.store-group + .store-group { margin-top: 18px; }
.store-group > h3 { margin: 0 0 8px; font-size: 15px; overflow-wrap: anywhere; }
.store-member-title { display: flex; align-items: center; gap: 8px; color: var(--shop-accent-strong); margin-bottom: 14px; }
.store-member-title .el-icon { font-size: 22px; flex: none; }
.store-benefits { display: grid; gap: 10px; grid-template-columns: repeat(2, minmax(0, 1fr)); }
.store-benefits article, .store-member-notes { padding: 12px; border-radius: 8px; background: var(--shop-page); }
.store-member h3 { margin: 0 0 6px; font-size: 14px; }
.store-member p { margin: 0; color: var(--shop-muted); font-size: 14px; white-space: pre-wrap; overflow-wrap: anywhere; }
.store-member-notes { margin-top: 10px; }
.store-member :deep(.el-button) { margin-top: 14px; }
@media (max-width: 580px) {
  .store-identity { grid-template-columns: auto minmax(0, 1fr); gap: 10px; }
  .store-actions { grid-column: 1 / -1; }
  .store-tabs button { min-width: 0; flex: 1; }
  .store-filters label select { max-width: min(36vw, 150px); }
  .store-benefits { grid-template-columns: 1fr; }
}
</style>
