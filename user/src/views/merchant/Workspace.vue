<template>
  <div class="merchant-shell">
    <header class="merchant-header">
      <div class="merchant-brand"><img src="@/assets/logo/logo.png" alt="" />商家工作台</div>
      <el-button text :loading="loggingOut" @click="logout">退出登录</el-button>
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
          <h1>{{ shop.shopName }}</h1>
          <el-tag :type="shop.status === 1 ? 'success' : 'info'">{{ shop.status === 1 ? '营业中' : '未营业' }}</el-tag>
        </div>
        <nav class="merchant-nav" aria-label="店铺管理">
          <RouterLink to="/merchant/products">商品管理</RouterLink>
          <RouterLink to="/merchant/shop">店铺管理</RouterLink>
          <RouterLink to="/merchant/orders">订单发货</RouterLink>
          <RouterLink to="/merchant/refunds">退款售后</RouterLink>
          <RouterLink to="/merchant/support">店铺客服</RouterLink>
        </nav>
        <el-alert v-if="shop.status !== 1" class="merchant-status" title="店铺未营业，仍可处理存量订单和售后。" type="warning" :closable="false" />
        <RouterView v-slot="{ Component, route }">
          <component :is="Component" :key="route.name" :shop="shop" @shop-updated="updateShop" />
        </RouterView>
      </template>
    </main>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { getMerchantShop } from '@/api/system/merchant'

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

onMounted(loadShop)
</script>

<style src="./workspace.css"></style>
