<template>
  <main class="shop-detail-page">
    <nav class="shop-breadcrumb" aria-label="当前位置">
      <RouterLink class="market-brand" to="/"><span class="eshop-mark" aria-hidden="true"></span>ESHOP</RouterLink><span aria-hidden="true">/</span><span>{{ catalog?.shop.shopName || '店铺' }}</span>
    </nav>
    <div :data-browse-location="route.fullPath" :aria-busy="loading">
      <el-skeleton v-if="loading" :rows="5" animated />
      <el-alert v-else-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
        <el-button link type="primary" @click="loadShop">重试</el-button>
      </el-alert>
      <ShopStorefront v-else-if="catalog" v-bind="catalog" :tab="tab" :filters="filters"
        @tab="showTab" @filters="updateFilters" @product="openProduct">
        <template #actions>
          <el-button type="primary" :icon="Star" :loading="updating" @click="followShop">
            {{ followed ? '已关注' : '关注店铺' }}
          </el-button>
          <el-button :icon="Service" @click="contactShop">店铺客服</el-button>
        </template>
        <template #member-contact>
          <el-button type="primary" plain @click="contactShop">咨询入会</el-button>
        </template>
      </ShopStorefront>
    </div>
  </main>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, Service } from '@element-plus/icons-vue'
import ShopStorefront from '@/components/ShopStorefront.vue'
import { getShopCatalog } from '@/api/system/shop'
import { recordFootprint } from '@/api/system/footprint'
import { checkFavorite, toggleFavorite } from '@/api/system/favorite'
import { getToken } from '@/utils/auth'

const route = useRoute()
const router = useRouter()
const catalog = ref(null)
const loading = ref(false)
const loadError = ref('')
const followed = ref(false)
const updating = ref(false)
let requestId = 0

const filters = computed(() => ({
  q: typeof route.query.q === 'string' ? route.query.q.slice(0, 80) : '',
  category: typeof route.query.category === 'string' ? route.query.category : '',
  sort: ['price-asc', 'price-desc'].includes(route.query.sort) ? route.query.sort : '',
  view: route.query.view === 'list' ? 'list' : ''
}))
const tab = computed(() => {
  if (['home', 'categories', 'member'].includes(route.query.tab)) return route.query.tab
  return Object.values(filters.value).some(Boolean) ? 'categories' : 'home'
})

function showTab(value) {
  if (value !== tab.value) router.push({ query: { ...route.query, tab: value } })
}

function updateFilters(values) {
  const entries = Object.entries(values).map(([key, value]) => [key, value || undefined])
  router.replace({ query: { ...route.query, ...Object.fromEntries(entries), tab: 'categories' } })
}

function openProduct(id) {
  router.push({ path: '/product/detail', query: { id } })
}

function contactShop() {
  router.push({ path: '/customer-service', query: { shopId: catalog.value.shop.id } })
}

async function followShop() {
  if (updating.value) return
  if (!getToken()) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  const request = requestId
  updating.value = true
  try {
    const { data } = await toggleFavorite(2, catalog.value.shop.id)
    if (request !== requestId) return
    followed.value = data === true
    ElMessage.success(followed.value ? '已关注店铺' : '已取消关注')
  } catch { /* 请求层已显示操作失败。 */ }
  finally { if (request === requestId) updating.value = false }
}

async function loadShop() {
  const id = route.query.id
  const request = ++requestId
  loading.value = true
  loadError.value = ''
  catalog.value = null
  updating.value = false
  followed.value = false
  try {
    if (typeof id !== 'string' || !/^[1-9]\d{0,17}$/.test(id)) throw new Error('缺少有效的店铺编号')
    const { data } = await getShopCatalog(id)
    if (request !== requestId) return
    catalog.value = data
    if (getToken()) {
      recordFootprint({ targetType: 2, targetId: id }).catch(() => {})
      checkFavorite(2, id, { silentAuthFailure: true }).then(response => {
        if (request === requestId && !updating.value) followed.value = response.data?.isFavorite === true
      }).catch(() => {})
    }
  } catch (error) {
    if (request === requestId) loadError.value = error.message || '店铺加载失败，请重试'
  } finally {
    if (request === requestId) loading.value = false
  }
}

watch(() => route.query.id, () => { if (route.name === 'ShopDetail') loadShop() }, { immediate: true })
</script>

<style scoped>
.shop-detail-page { width: var(--market-width); margin: 0 auto; padding: 22px 0 calc(40px + var(--market-nav)); animation: var(--shop-enter); }
.shop-breadcrumb { display: flex; align-items: center; gap: 14px; margin: 0 0 20px; color: var(--shop-muted); }
.shop-breadcrumb .market-brand { font-size: 20px; }
.shop-breadcrumb .eshop-mark { width: 30px; }
.shop-breadcrumb span:last-child { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
@media (max-width: 600px) { .shop-detail-page { padding-top: 15px; } }
</style>
