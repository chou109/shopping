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
          <el-button native-type="submit" type="primary">搜索</el-button>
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
.shop-storefront { container-type: inline-size; color: var(--shop-ink); overflow-wrap: anywhere; }
.shop-storefront :is(h1,h2,h3,p,dl,dd) { margin: 0; }
.store-cover { overflow: hidden; background: white; border-radius: var(--shop-radius); box-shadow: var(--shop-shadow); }
.store-banner { display: block; width: 100%; max-height: 280px; object-fit: cover; }
.store-identity { display: flex; align-items: center; gap: 22px; padding: clamp(18px,3cqi,38px); }
.store-avatar { width: clamp(72px,10cqi,116px); aspect-ratio: 1; object-fit: contain; border: 1px solid var(--shop-line); border-radius: 18%; background: white; }
.store-heading { min-width: 0; flex: 1; }
.store-heading h1 { font-size: clamp(20px,2.3cqi,30px); letter-spacing: -.03em; }
.store-heading p { margin-top: 8px; font-size: 14px; color: var(--shop-muted); line-height: 1.7; }
.store-stats, .store-stats div, .store-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.store-stats { margin-top: 14px; gap: 8px 24px; font-size: 13px; color: var(--shop-muted); }
.store-stats dd { font-size: 16px; font-weight: 700; color: var(--shop-ink); }
.store-actions :deep(.el-button) { margin: 0; height: 40px; border-radius: 20px; }
.store-tabs { display: flex; gap: 28px; border-bottom: 1px solid var(--shop-line); margin: 10px 0 24px; }
.store-tabs button { position: relative; cursor: pointer; font: 600 16px var(--shop-font); color: var(--shop-muted); background: none; border: 0; padding: 16px 8px; }
.store-tabs button::after { content: ''; position: absolute; inset: auto 8px 0; height: 3px; background: currentColor; border-radius: 4px; transform: scaleX(0); transition: transform .2s var(--shop-ease); }
.store-tabs button:is([aria-current],:hover) { color: var(--shop-accent); }
.store-tabs button[aria-current]::after { transform: scaleX(1); }
.store-section, .store-group { animation: var(--shop-enter); }
.store-notice { display: flex; gap: 12px; margin-bottom: 22px; padding: 14px 18px; border-radius: 12px; color: var(--shop-accent-strong); background: var(--shop-accent-soft); font-size: 14px; line-height: 1.7; }
.store-notice strong { flex-shrink: 0; }
.store-section p { white-space: pre-line; }
.store-section-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 16px; font-size: 14px; color: var(--shop-muted); }
.store-section-heading h2 { color: var(--shop-ink); font-size: clamp(19px,2.2cqi,25px); }
.store-section-heading :is(button,span) { flex-shrink: 0; }
.store-filters { display: grid; grid-template-columns: 1fr minmax(150px,24%) minmax(150px,20%) auto; align-items: center; gap: 16px; background: white; border: 1px solid var(--shop-line); border-radius: 14px; padding: 16px; }
.store-search, .store-filters label { display: flex; gap: 8px; align-items: center; font-size: 14px; }
.store-filters select { min-width: 0; flex: 1; padding: 0 6px; background: white; color: var(--shop-ink); border-radius: 9px; border: 1px solid var(--shop-line); font: inherit; }
.store-filters :deep(.el-button), .store-filters select, .store-search :deep(.el-input) { height: 40px; }
.store-group { margin-top: 24px; }
.store-group h3 { margin-bottom: 14px; font-size: 17px; }
.store-group h3 span { margin-left: 4px; color: var(--shop-muted); font-size: 14px; font-weight: 500; }
.store-member { padding: clamp(18px,4cqi,44px); background: white; border-radius: var(--shop-radius); box-shadow: var(--shop-shadow); }
.store-member-title { display: flex; align-items: center; gap: 12px; color: #755026; }
.store-member-title .el-icon { font-size: 28px; background: #fff3d9; border-radius: 14px; padding: 10px; box-sizing: content-box; }
.store-member-title h2 { font-size: clamp(19px,2.3cqi,26px); }
.store-benefits { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 14px; margin: 24px 0; }
.store-benefits article { background: #fcf8f1; padding: 20px; border-radius: 12px; }
.store-member h3 { font-size: 16px; }
.store-member p { margin-top: 8px; color: var(--shop-muted); font-size: 14px; line-height: 1.8; }
.store-member-notes { margin-bottom: 24px; }
@container (max-width: 840px) {
  .store-filters { grid-template-columns: 1fr 1fr; gap: 10px; }
  .store-search { grid-column: 1/-1; }
  .store-identity { flex-wrap: wrap; gap: 14px; }
  .store-actions { width: 100%; }
  .store-actions :deep(.el-button) { flex: 1; }
}
@container (max-width: 560px) {
  .store-avatar { align-self: flex-start; width: 54px; }
  .store-identity { padding: 14px; }
  .store-stats { gap: 6px 12px; margin-top: 8px; }
  .store-stats div { gap: 4px; font-size: 12px; }
  .store-stats dd { font-size: 14px; }
  .store-tabs { justify-content: space-around; gap: 0; margin: 0 0 16px; }
  .store-filters { padding: 12px; grid-template-columns: 1fr auto; }
  .store-filters label:first-of-type { grid-column: 1/-1; }
  .store-filters label { font-size: 13px; }
  .store-notice { display: block; }
  .store-benefits { grid-template-columns: 1fr; }
  .store-benefits article { padding: 16px; }
}
</style>
