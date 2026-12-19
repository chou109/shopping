<template>
  <el-dialog v-model="comparing" class="compare-dialog" title="商品对比" width="min(860px, 96vw)"
    align-center append-to-body destroy-on-close>
    <section class="comparison" aria-label="已选商品对比">
      <div class="compare-head">
        <span>已选 {{ selectedIds.length }} / 3<span v-if="gap !== null"> · 最高与最低相差 <b>¥{{ gap }}</b></span></span>
        <button type="button" :disabled="loading" @click="refresh">{{ loading ? '更新中…' : '刷新价格与库存' }}</button>
      </div>
      <div v-if="offers.length" class="compare-grid" :style="{ '--columns': offers.length }">
        <article v-for="item in offers" :key="item.id">
          <button type="button" class="remove" :aria-label="'移除 ' + (item.name || '失效商品')" @click="toggleProduct(item.id)">×</button>
          <p v-if="item.unavailable" role="alert">暂时无法查看这件商品，请刷新或移除。</p>
          <template v-else>
            <RouterLink :to="{ path: '/product/detail', query: { id: item.id } }" @click="comparing = false">
              <img :src="getProductImageUrl(item.mainImage)" alt="" @error="handleImageError">
              <strong>{{ item.name }}</strong>
            </RouterLink>
            <div class="offer-price">{{ item.price == null ? '暂无报价' : '¥' + formatProductPrice(item.price) }}</div>
            <div class="inventory">
              {{ item.stock == null ? '未标注库存' : item.stock > 0 ? '库存 ' + item.stock + ' 件' : '暂时缺货' }}
              <b v-if="limit && item.price > limit">超预算</b>
            </div>
            <small>商品简介</small><p>{{ item.subTitle || '未提供' }}</p>
            <small>规格信息</small><p>{{ item.specificationsText || '未提供，请咨询店铺' }}</p>
          </template>
        </article>
      </div>
      <div v-if="selectedIds.length < 3" class="compare-more">
        <span v-if="selectedIds.length === 1">再选一件，就能请逛逛帮你比。</span>
        <RouterLink to="/products" @click="comparing = false">继续选商品 →</RouterLink>
      </div>
      <section v-if="selectedIds.length > 1" ref="adviser" class="adviser" aria-label="逛逛选购建议" :aria-busy="asking">
        <h3>让逛逛帮我选</h3>
        <form @submit.prevent="ask">
          <label>我最在意
            <select v-model="focus"><option v-for="option in options" :key="option">{{ option }}</option></select>
          </label>
          <label>单件预算（元）
            <input v-model="budget" inputmode="decimal" maxlength="11" placeholder="不限" :aria-invalid="Number.isNaN(limit)" />
          </label>
          <button type="submit" :disabled="!available || asking || Number.isNaN(limit)">
            {{ asking ? '正在对比…' : !signedIn ? '登录后获取建议' : advice ? '重新分析' : problem ? '重新获取建议' : '获取选购建议' }}
          </button>
        </form>
        <p v-if="Number.isNaN(limit)" role="alert">请输入有效的正数，最多两位小数。</p>
        <p v-else-if="problem" role="alert">{{ problem }}</p>
        <p v-else-if="advice" class="advice" aria-live="polite">{{ advice }}</p>
        <small>{{ asking ? '正在核对当前售价、库存和商品信息…' : 'AI 建议仅供参考，价格和库存以提交订单时为准。' }}</small>
      </section>
    </section>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getProduct } from '@/api/system/product'
import { getToken } from '@/utils/auth'
import api from '@/utils/request'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { formatProductPrice } from '@/utils/productDetail.mjs'
import { isBlindBoxProduct } from '@/utils/product'
import { selectedIds, comparing, toggleProduct } from '@/composables/productComparison'
import { comparisonBudget, priceGap } from '@/utils/productComparison.mjs'

const router = useRouter()
const route = useRoute()
const options = ['主要区别', '预算优先', '购买前要确认什么']
const focus = ref(options[0])
const budget = ref('')
const limit = computed(() => comparisonBudget(budget.value))
const offers = ref([])
const gap = computed(() => priceGap(offers.value))
const signedIn = ref(false)
const loading = ref(false)
const available = computed(() => !loading.value && offers.value.length >= 2 && offers.value.every(item => !item.unavailable))
const asking = ref(false)
const advice = ref('')
const problem = ref('')
const adviser = ref(null)
let offerVersion = 0
let requestVersion = 0

function resetAdvice() {
  requestVersion++
  advice.value = problem.value = ''
  asking.value = false
}

async function refresh() {
  resetAdvice()
  signedIn.value = !!getToken()
  const version = ++offerVersion
  loading.value = true
  offers.value = []
  const rows = await Promise.all(selectedIds.value.map(async id => {
    try {
      const { data } = await getProduct(id)
      if (Number(data?.id) === id && !isBlindBoxProduct(data)) return data
    } catch { /* 失效商品仍可移出对比 */ }
    return { id, unavailable: true }
  }))
  if (version !== offerVersion) return
  offers.value = rows
  loading.value = false
}

async function ask() {
  if (!available.value || asking.value || Number.isNaN(limit.value)) return
  if (!getToken()) {
    comparing.value = false
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  resetAdvice()
  asking.value = true
  const version = requestVersion
  try {
    const { data } = await api({ url: '/ai/compare', method: 'post', timeout: 65000,
      data: { ids: selectedIds.value, focus: focus.value, budget: limit.value } })
    if (version !== requestVersion) return
    offers.value = data.offers.map(item => ({ ...offers.value.find(row => row.id === item.id), ...item }))
    advice.value = data.advice
  } catch (err) {
    if (version === requestVersion) problem.value = err?.code === 500 ? err.message : '暂时无法获取建议，你可以继续查看商品信息。'
  } finally {
    if (version === requestVersion) asking.value = false
  }
}

watch([focus, budget], resetAdvice, { flush: 'sync' })
watch(advice, text => {
  if (text) adviser.value?.scrollIntoView({ block: 'nearest' })
}, { flush: 'post' })
watch(selectedIds, () => { if (comparing.value && selectedIds.value.length) refresh() }, { immediate: true })
watch(comparing, open => {
  if (!open) {
    offerVersion++
    resetAdvice()
  }
})
watch(() => route.fullPath, () => { comparing.value = false })
</script>

<style scoped>
.comparison { color: var(--shop-ink); max-height: 70dvh; overflow: auto; padding: 0 4px 4px; overscroll-behavior: contain; }
.compare-head, .compare-more { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 5px; }
.compare-head button, .compare-more a { color: var(--shop-accent-strong); background: none; padding: 6px 0; }
.comparison button { cursor: pointer; border: 0; font: inherit; }
.comparison button:disabled { opacity: .6; cursor: default; }
.compare-grid { display: grid; grid-template-columns: repeat(var(--columns), minmax(0, 1fr)); gap: 10px; margin: 9px 0; }
.compare-grid article { position: relative; background: var(--shop-page); padding: 12px; border-radius: 16px; overflow-wrap: anywhere; }
@supports (grid-template-rows: subgrid) {
  .compare-grid article { display: grid; grid-row: span 7; grid-template-rows: subgrid; row-gap: 0; }
}
.remove { position: absolute; right: 4px; top: 4px; background: white; width: 32px; height: 32px; border-radius: 50%; color: var(--shop-muted); }
.compare-grid img { display: block; margin: 6px auto 12px; width: 100%; height: 104px; object-fit: contain; mix-blend-mode: multiply; pointer-events: none; }
.compare-grid strong { display: block; color: var(--shop-ink); line-height: 1.5; }
.compare-grid a:hover strong { text-decoration: underline; }
.offer-price { color: var(--shop-accent-strong); font-size: clamp(14px, 2.2vw, 20px); font-weight: 700; margin: 6px 0 0; }
.inventory { display: flex; flex-wrap: wrap; gap: 4px; font-size: 12px; }
.inventory b, .comparison [role=alert] { color: var(--shop-accent-strong); }
.comparison small { display: block; margin-top: 12px; font-size: 12px; color: var(--shop-muted); }
.comparison p { margin: 4px 0; line-height: 1.65; white-space: pre-line; }
.adviser { margin-top: 12px; border: 1px solid var(--shop-accent-line); background: var(--shop-accent-soft); padding: 15px; border-radius: 16px; }
.adviser h3 { margin: 0 0 12px; font-size: 16px; }
.adviser form { display: flex; flex-wrap: wrap; gap: 10px; align-items: end; }
.adviser label { display: grid; gap: 4px; min-width: 0; flex: 1 1 150px; font-size: 13px; }
.adviser :is(input,select,button) { width: 100%; border: 1px solid var(--shop-line); border-radius: 10px; min-width: 0; height: 40px; padding: 0 10px; background: white; color: inherit; }
.adviser form button { width: auto; flex: 1 1 140px; background: var(--shop-ink); color: white; font-weight: 600; }
.adviser .advice { margin-top: 14px; line-height: 1.85; overflow-wrap: anywhere; animation: var(--shop-enter); }
@media (max-width: 560px) {
  .compare-grid { gap: 4px; }
  .compare-grid article { padding: 6px; font-size: 12px; }
  .compare-grid img { margin-top: 28px; height: 72px; }
  .adviser { padding: 10px; }
  .adviser label { flex-basis: 112px; }
}
</style>
