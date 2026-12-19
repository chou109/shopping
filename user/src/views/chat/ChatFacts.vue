<template>
  <section v-if="products.size || searches.length" class="facts-group" aria-label="商品结果">
    <div class="facts-heading">
      <h3>{{ products.size ? `相关商品（${products.size}）` : '商品查询' }}</h3>
      <span v-if="message.restored">历史查询，价格以详情为准</span>
    </div>
    <p v-if="!products.size" class="facts-note">
      {{ searches.some(result => result.status === 'error') ? '商品查询失败，请稍后重试。' : '当前条件下没有匹配的商品。' }}
    </p>
    <div v-for="item in products.values()" :key="item.id" class="candidate">
      <RouterLink class="catalog-card" :to="{ path: '/product/detail', query: { id: item.id } }">
        <img :src="getProductImageUrl(item.mainImage || '')" alt="" loading="lazy" @error="useFallback">
        <div class="catalog-copy">
          <strong>{{ item.name }}</strong>
          <span><b v-if="item.price != null">¥{{ Number(item.price).toFixed(2) }}</b><span v-else>暂无报价</span>
            · {{ item.stock == null ? '库存待确认' : Number(item.stock) <= 0 ? '暂时缺货' : `库存 ${item.stock}` }}</span>
        </div>
        <span class="catalog-arrow" aria-hidden="true">›</span>
      </RouterLink>
      <CompareProduct :product="item" />
    </div>
    <OpenComparison v-if="products.size" />
    <RouterLink v-for="(result, index) in linkedSearches" :key="index" class="catalog-all"
      :to="{ path: '/search', query: { ...result.filters, type: 'product' } }">
      {{ linkedSearches.length > 1 ? `查看${result.filters.keyword || result.filters.category || '本次'}的全部匹配商品` : '查看全部匹配商品' }} →
    </RouterLink>
  </section>
  <section v-if="message.sources?.length" class="facts-group" aria-label="参考资料">
    <div class="facts-heading"><h3>参考资料（{{ message.sources.length }}）</h3></div>
    <details v-for="(source, index) in sources" :key="index" class="fact-source">
      <summary>
        <strong v-if="source.cited">资料{{ source.citationNumber }} · </strong>
        {{ source.title || '商城资料' }}
        <span v-if="source.cited === false">（检索结果）</span>
      </summary>
      <p v-if="source.sourceType">
        {{ sourceLabels[source.sourceType.toLowerCase()] || '商城资料' }}<template v-if="source.sourceVersion"> · 版本 {{ source.sourceVersion }}</template>
      </p>
      <p>{{ source.content }}</p>
      <RouterLink v-if="source.productId" :to="{ path: '/product/detail', query: { id: source.productId } }">查看商品 →</RouterLink>
    </details>
  </section>
  <section v-for="(result, index) in orderResults" :key="index" class="facts-group" aria-label="本人订单状态">
    <div class="facts-heading"><h3>本人订单状态</h3></div>
    <div v-for="(item, itemIndex) in result.items" :key="itemIndex" class="fact-order">
      <span>订单尾号 {{ item.orderNoMasked }}</span><strong>{{ item.status }}</strong>
    </div>
    <p v-if="!result.items.length" class="facts-note">暂无符合条件的订单。</p>
    <RouterLink v-else to="/user/orders" class="catalog-all">我的订单 →</RouterLink>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import CompareProduct from '@/components/CompareProduct.vue'
import OpenComparison from '@/components/OpenComparison.vue'
import { DEFAULT_PRODUCT_IMAGE, getProductImageUrl } from '@/utils/image'

const props = defineProps({ message: { type: Object, required: true } })
const sourceLabels = { faq: '常见问题', policy: '商城政策', document: '知识文档', product: '商品资料' }
const sources = computed(() => {
  const all = props.message.sources || []
  return [...all.filter(source => source.cited), ...all.filter(source => !source.cited)]
})
const results = computed(() => props.message.toolResults || [])
const searches = computed(() => results.value.filter(result => result.tool === 'search_products'))
const linkedSearches = computed(() => [...new Map(searches.value.filter(result => result.items.length && result.filters)
  .map(result => [JSON.stringify(result.filters), result])).values()])
const orderResults = computed(() => results.value.filter(result => result.tool === 'get_my_order_status'))
const products = computed(() => {
  const items = new Map()
  for (const result of results.value) {
    if (!['search_products', 'get_product_offer'].includes(result.tool)) continue
    for (const item of result.items) items.set(item.id, { ...items.get(item.id), ...item })
  }
  return items
})
const useFallback = event => {
  if (event.target.getAttribute('src') !== DEFAULT_PRODUCT_IMAGE) event.target.src = DEFAULT_PRODUCT_IMAGE
}
</script>

<style scoped>
.facts-group { display: grid; gap: 10px; min-width: 0; animation: var(--shop-enter); overflow-wrap: anywhere; }
.facts-group + .facts-group { margin-top: 22px; }
.candidate { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; gap: 6px; }
.open-comparison { justify-self: start; }
@media (max-width: 480px) {
  .candidate { grid-template-columns: 1fr; }
  .candidate button { justify-self: end; }
}
.facts-heading { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 4px; }
.facts-heading h3 { margin: 0; font-size: 15px; color: var(--shop-ink); }
.facts-heading span, .facts-note { margin: 0; color: var(--shop-muted); font-size: 12px; }
.catalog-card {
  display: grid; grid-template-columns: 60px minmax(0,1fr) auto; align-items: center; gap: 10px;
  padding: 9px; border: 1px solid var(--shop-line); border-radius: 14px; background: white; color: var(--shop-ink);
  transition: transform .18s, box-shadow .18s, border-color .18s;
}
.catalog-card:hover { transform: translateY(-2px); border-color: var(--shop-accent-line); box-shadow: var(--shop-shadow); }
.catalog-card img { width: 60px; height: 60px; border-radius: 10px; object-fit: contain; background: var(--shop-page); }
.catalog-copy { display: grid; gap: 5px; min-width: 0; }
.catalog-copy strong { font-size: 14px; line-height: 1.55; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.catalog-copy span { color: var(--shop-muted); font-size: 12px; }
.catalog-copy b { color: var(--shop-accent); font-size: 16px; }
.catalog-arrow { color: var(--shop-muted); font-size: 18px; }
.catalog-all, .fact-source a { width: fit-content; padding: 6px 0; font-size: 13px; font-weight: 600; color: var(--shop-accent-strong); }
.fact-source { font-size: 13px; border-radius: 12px; background: var(--shop-page); padding: 12px; }
.fact-source summary { cursor: pointer; line-height: 1.6; }
.fact-source strong { color: var(--shop-accent-strong); }
.fact-source p { white-space: pre-line; color: var(--shop-muted); line-height: 1.8; margin: 8px 0; }
.fact-order { display: flex; flex-wrap: wrap; gap: 8px; justify-content: space-between; background: var(--shop-page); padding: 14px; border-radius: 12px; }
.fact-order strong { color: var(--shop-accent-strong); }
@media (max-width: 480px) {
  .catalog-card { grid-template-columns: 46px 1fr; gap: 8px; }
  .catalog-card img { width: 46px; height: 46px; }
  .catalog-arrow { display: none; }
}
</style>
