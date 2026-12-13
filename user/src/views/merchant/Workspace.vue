<template>
  <div class="merchant-shell" :class="{ 'with-shop': shop }">
    <header class="merchant-header">
      <div class="merchant-brand"><i aria-hidden="true"></i>商家工作台</div>
      <nav v-if="shop" class="merchant-nav" aria-label="店铺管理">
        <RouterLink v-for="item in pages" :key="item.path" :to="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
          <b v-if="pending?.[item.key]" :aria-label="`${pending[item.key]} 项待处理`">{{ pending[item.key] }}</b>
        </RouterLink>
      </nav>
      <el-button text :icon="SwitchButton" :loading="loggingOut" @click="logout">退出登录</el-button>
    </header>
    <main class="merchant-content" :aria-busy="loading">
      <div v-if="loading" class="merchant-panel"><el-skeleton :rows="2" animated /></div>
      <div v-else-if="error" class="merchant-panel" role="alert">
        <el-alert title="店铺信息加载失败" type="error" :closable="false" />
        <el-button @click="loadShop">重试</el-button>
      </div>
      <el-empty v-else-if="!shop" class="merchant-panel" description="账号尚未绑定店铺，请联系平台" />
      <template v-else>
        <div class="merchant-heading">
          <div>
            <div class="merchant-identity">
              <strong>{{ shop.shopName }}</strong>
              <span :class="{ 'is-open': shop.status === 1 }">{{ shop.status === 1 ? '营业中' : '未营业' }}</span>
            </div>
            <h1>{{ pages.find(item => item.path === route.path)?.label }}</h1>
          </div>
          <nav class="merchant-inbox" aria-label="本店待办">
            <RouterLink v-for="item in tasks" :key="item.key" :to="{ path: item.path, query: { pending: '1' } }"
              :class="{ selected: route.path === item.path && route.query.pending === '1' }">
              <span>{{ item.task }}</span><strong>{{ pending?.[item.key] ?? '—' }}</strong>
            </RouterLink>
            <el-button :icon="Refresh" text circle aria-label="刷新待办" :loading="refreshing" @click="refreshWorkspace" />
          </nav>
        </div>
        <el-alert v-if="pendingError" class="merchant-status" title="待办统计加载失败，请刷新待办" type="warning" :closable="false" />
        <el-alert v-if="shop.status !== 1" class="merchant-status" title="店铺未营业，仍可处理存量订单和售后。" type="warning" :closable="false" />
        <RouterView v-slot="{ Component }">
          <component :is="Component" ref="activePage" :key="route.name" :shop="shop" @shop-updated="updateShop" @tasks-changed="refreshPending" />
        </RouterView>
      </template>
    </main>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Box, Shop, Van, RefreshLeft, ChatDotRound, SwitchButton, Refresh } from '@element-plus/icons-vue'
import { useStore } from 'vuex'
import { getMerchantPending, getMerchantShop } from '@/api/system/merchant'

const route = useRoute()
const pages = [
  { key: 'products', label: '商品管理', icon: Box },
  { key: 'shop', label: '店铺管理', icon: Shop },
  { key: 'orders', label: '订单发货', icon: Van, task: '待发货' },
  { key: 'refunds', label: '退款售后', icon: RefreshLeft, task: '待审核' },
  { key: 'support', label: '店铺客服', icon: ChatDotRound, task: '待回复' }
].map(item => ({ ...item, path: `/merchant/${item.key}` }))
const tasks = pages.filter(item => item.task)
const activePage = ref(null)
const pending = ref(null)
const refreshing = ref(false)
const pendingError = ref(false)
let request = 0

function refreshWorkspace() {
  refreshPending()
  activePage.value?.refreshTasks?.()
}

async function refreshPending() {
  if (!shop.value || loggingOut.value) return
  const version = ++request
  refreshing.value = true
  try {
    const { data } = await getMerchantPending()
    if (version !== request) return
    pending.value = data
    pendingError.value = false
  } catch {
    if (version !== request) return
    pending.value = null
    pendingError.value = true
  } finally {
    if (version === request) refreshing.value = false
  }
}

const store = useStore()
const router = useRouter()
const shop = ref(null)
const loading = ref(true)
const error = ref(false)
const loggingOut = ref(false)

async function loadShop() {
  loading.value = true
  error.value = false
  try {
    shop.value = (await getMerchantShop()).data || null
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

async function logout() {
  loggingOut.value = true
  try {
    await store.dispatch('LogOut')
  } finally {
    await store.dispatch('FedLogOut')
    await router.replace({ path: '/login', query: { role: 'merchant' } })
    loggingOut.value = false
  }
}

function updateShop(profile) {
  shop.value = { ...shop.value, ...profile }
}

watch([shop, () => route.fullPath], refreshPending)
onMounted(() => {
  loadShop()
  window.addEventListener('focus', refreshWorkspace)
})
onBeforeUnmount(() => window.removeEventListener('focus', refreshWorkspace))
</script>

<style src="./workspace.css"></style>
