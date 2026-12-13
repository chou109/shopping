<template>
  <div class="user-center">
    <header class="user-header-card">
      <div class="header-card-content">
        <RouterLink class="market-brand" to="/" aria-label="返回首页">
          <span class="eshop-mark" aria-hidden="true"></span>ESHOP
        </RouterLink>
        <h1>{{ pageTitle }}</h1>
        <RouterLink class="user-info-section" to="/user/profile" aria-label="打开个人资料">
          <img :src="user.avatar || DEFAULT_AVATAR_IMAGE" alt="" class="header-avatar" />
          <span>{{ user.realName || user.name }}</span>
        </RouterLink>
      </div>
    </header>

    <div class="user-main">
      <nav class="sidebar-nav" ref="navigation" aria-label="个人中心">
        <RouterLink v-for="item in navItems" :key="item.key" :to="item.route"
          :aria-current="activeNav === item.key ? 'page' : undefined">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.text }}</span>
        </RouterLink>
      </nav>
      <main class="user-content" ref="contentRef" @scroll="handleContentScroll" :aria-label="pageTitle">
        <component :is="currentComponent" :key="activeNav" />
      </main>
      <transition name="fade">
        <button v-show="showBackTop" type="button" class="back-to-top" aria-label="回到顶部" @click="scrollToTop">
          <el-icon><Top /></el-icon>
        </button>
      </transition>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, provide } from 'vue'
import { useStore } from 'vuex'
import { User, List, ShoppingCart, Clock, Shop, Star, ChatDotRound, Top, Message } from '@element-plus/icons-vue'
import { DEFAULT_AVATAR_IMAGE } from '@/utils/image'
import UserProfile from '@/views/User/UserProfile.vue'
import UserOrders from '@/views/User/UserOrders.vue'
import ShoppingCartPage from '@/views/User/ShoppingCart.vue'
import UserFootprint from '@/views/User/UserFootprint.vue'
import FavoriteShops from '@/views/User/FavoriteShops.vue'
import FavoriteProducts from '@/views/User/FavoriteProducts.vue'
import UserReviews from '@/views/User/UserReviews.vue'
import UserMessage from '@/views/User/UserMessage.vue'

const props = defineProps({ page: { type: String, default: 'profile' } })
const user = useStore().state.user
const navigation = ref(null)
const contentRef = ref(null)
const showBackTop = ref(false)
provide('scrollContainer', contentRef)

const navItems = [
  { key: 'profile', text: '个人主页', icon: User, route: '/user/profile' },
  { key: 'orders', text: '我的订单', icon: List, route: '/user/orders' },
  { key: 'cart', text: '购物车', icon: ShoppingCart, route: '/user/cart' },
  { key: 'message', text: '我的消息', icon: Message, route: '/user/message' },
  { key: 'footprint', text: '我的足迹', icon: Clock, route: '/user/footprint' },
  { key: 'favoriteShop', text: '收藏店铺', icon: Shop, route: '/user/favoriteShop' },
  { key: 'favoriteProduct', text: '收藏商品', icon: Star, route: '/user/favoriteProduct' },
  { key: 'review', text: '我的评价', icon: ChatDotRound, route: '/user/review' }
]

const pages = {
  profile: UserProfile, orders: UserOrders, cart: ShoppingCartPage, footprint: UserFootprint,
  favoriteShop: FavoriteShops, favoriteProduct: FavoriteProducts, review: UserReviews, message: UserMessage
}
const activeNav = computed(() => Object.hasOwn(pages, props.page) ? props.page : 'profile')
const pageTitle = computed(() => navItems.find(item => item.key === activeNav.value).text)
const currentComponent = computed(() => pages[activeNav.value])

function handleContentScroll(event) {
  showBackTop.value = event.target.scrollTop > 300
}

function scrollToTop() {
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  contentRef.value?.scrollTo({ top: 0, behavior: reduce ? 'instant' : 'smooth' })
}

function revealLink() {
  navigation.value?.querySelector('[aria-current="page"]')?.scrollIntoView({ block: 'nearest', inline: 'center' })
}

const resizeObserver = new ResizeObserver(revealLink)
onMounted(() => resizeObserver.observe(navigation.value))
onBeforeUnmount(() => resizeObserver.disconnect())
watch(activeNav, () => {
  contentRef.value.scrollTop = 0
  showBackTop.value = false
  revealLink()
}, { flush: 'post' })
</script>

<style scoped>
.user-center { display: flex; flex-direction: column; height: 100dvh; overflow: hidden; }
.user-header-card { flex: none; background: white; border-bottom: 1px solid var(--shop-line); }
.header-card-content, .user-main { width: var(--market-width); margin: 0 auto; }
.header-card-content, .user-info-section, .sidebar-nav a { display: flex; align-items: center; }
.header-card-content { gap: 24px; min-height: 76px; }
.header-card-content h1 { margin: 0; padding-left: 24px; border-left: 1px solid var(--shop-line); font-size: 20px; flex: none; }
.user-info-section { min-width: 0; margin-left: auto; gap: 10px; font-weight: 600; }
.user-info-section span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.header-avatar { width: 38px; height: 38px; flex: none; border-radius: 50%; object-fit: cover; background: var(--shop-page); }
.user-main {
  display: grid; position: relative; grid-template-columns: clamp(160px,16vw,208px) minmax(0,1fr); gap: 20px; flex: 1; min-height: 0;
  padding: 24px 0 max(18px,var(--market-nav)); align-items: start;
}
.sidebar-nav {
  display: grid; width: 100%; gap: 5px; max-height: 100%; overflow-y: auto; padding: 12px;
  border: 1px solid var(--shop-line); border-radius: var(--shop-radius); background: white;
}
.sidebar-nav a {
  gap: 12px; padding: 12px 16px; border-radius: 10px; color: var(--shop-muted); font-size: 15px; white-space: nowrap;
  transition: color .18s, background .18s;
}
.sidebar-nav .el-icon { font-size: 18px; transition: transform .18s var(--shop-ease); }
.sidebar-nav a:hover { color: var(--shop-ink); background: var(--shop-page); }
.sidebar-nav a:hover .el-icon { transform: translateX(2px); }
.sidebar-nav a[aria-current] { font-weight: 650; color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
.user-content { align-self: stretch; min-width: 0; min-height: 0; overflow-y: auto; overscroll-behavior: contain; container-type: inline-size; }
.user-content > :first-child { animation: var(--shop-enter); }
.user-content :deep(.collection-summary) { color: var(--shop-muted); margin-bottom: 14px; }
.back-to-top {
  position: absolute; right: 14px; bottom: calc(30px + var(--market-nav)); z-index: 5; display: grid; place-items: center;
  width: 40px; height: 40px; border-radius: 50%; border: 1px solid var(--shop-line); box-shadow: var(--shop-shadow);
  background: white; color: var(--shop-accent-strong); cursor: pointer; font-size: 18px;
}
@media (max-width: 900px) {
  .header-card-content { min-height: 60px; gap: 14px; }
  .header-card-content h1 { padding-left: 14px; font-size: 17px; }
  .market-brand { font-size: 18px; gap: 6px; }
  .eshop-mark, .header-avatar { width: 29px; height: 29px; }
  .user-main { grid-template-columns: minmax(0,1fr); grid-template-rows: auto minmax(0,1fr); gap: 12px; padding-top: 10px; }
  .sidebar-nav { display: flex; padding: 4px; gap: 2px; overflow-x: auto; scrollbar-width: none; border-radius: 12px; }
  .sidebar-nav a { flex: none; padding: 9px 12px; border-radius: 8px; font-size: 14px; }
  .sidebar-nav .el-icon { display: none; }
}
@media (max-width: 520px) {
  .user-info-section span { display: none; }
}
</style>
