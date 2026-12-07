<template>
  <div class="user-center">
    <!-- 顶部用户信息卡片 -->
    <div class="user-header-card">
      <div class="header-card-content">
        <div class="user-info-section">
          <div class="avatar-box" role="button" tabindex="0" aria-label="打开个人资料"
            @click="goToProfile" @keydown.enter.prevent="goToProfile" @keydown.space.prevent="goToProfile">
            <img :src="avatarUrl" alt="头像" class="header-avatar" />
          </div>
          <div class="user-text">
            <div class="user-nickname">{{ userInfo.name || '用户' }}</div>
            <div class="user-id">ID: {{ userInfo.userId || '--' }}</div>
          </div>
        </div>
        <div class="header-actions">
          <button type="button" class="action-btn" @click="$router.push('/')">
            <el-icon>
              <HomeFilled />
            </el-icon>
            <span>返回首页</span>
          </button>
        </div>
      </div>
    </div>

    <!-- 主体内容 -->
    <div class="user-main">
      <!-- 左侧导航 -->
      <div class="user-sidebar">
        <nav class="sidebar-nav">
          <ul>
            <li v-for="item in navItems" :key="item.key" :class="{ active: activeNav === item.key }">
              <RouterLink :to="item.route" :aria-current="activeNav === item.key ? 'page' : undefined">
                <el-icon class="nav-icon">
                  <component :is="item.icon" />
                </el-icon>
                <span class="nav-text">{{ item.text }}</span>
                <span v-if="getBadgeCount(item.key)" class="sidebar-badge">
                  {{ formatCount(getBadgeCount(item.key)) }}
                </span>
              </RouterLink>
            </li>
          </ul>
        </nav>
      </div>

      <!-- 右侧内容区域 - 滚动容器 -->
      <div class="user-content" ref="contentRef" @scroll="handleContentScroll">
        <div class="page-header">
          <h2>{{ pageTitle }}</h2>
        </div>
        <component :is="currentComponent" :key="activeNav" />
      </div>

      <!-- 回到顶部按钮 -->
      <transition name="fade">
        <button v-show="showBackTop" type="button" class="back-to-top" aria-label="回到顶部"
          @click="scrollToTop">
          <el-icon>
            <Top />
          </el-icon>
        </button>
      </transition>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, provide } from 'vue'
import { useStore } from 'vuex'
import { useRouter } from 'vue-router'

import {
  User, List, ShoppingCart, Clock, Shop, Star, ChatDotRound, HomeFilled, Top, Message
} from '@element-plus/icons-vue'
import { getUsers } from '@/api/system/user'
import { DEFAULT_AVATAR_IMAGE, getProductImageUrl } from '@/utils/image'

// 导入各个功能组件
import UserProfile from '@/views/User/UserProfile.vue'
import UserOrders from '@/views/User/UserOrders.vue'
import ShoppingCartPage from '@/views/User/ShoppingCart.vue'
import UserFootprint from '@/views/User/UserFootprint.vue'
import FavoriteShops from '@/views/User/FavoriteShops.vue'
import FavoriteProducts from '@/views/User/FavoriteProducts.vue'
import UserReviews from '@/views/User/UserReviews.vue'
import UserMessage from '@/views/User/UserMessage.vue'
const props = defineProps({
  page: { type: String, default: 'profile' }
})

const store = useStore()
const router = useRouter()

// 用户信息
const userInfo = ref({
  userId: null, userName: '', name: '', nickName: '', avatar: '', email: '', phonenumber: '', sex: ''
})

// 头像点击跳转到个人中心
const goToProfile = () => {
  if (activeNav.value !== 'profile') {
    activeNav.value = 'profile'
    router.push({ path: '/user/profile' })
  }
}

const avatarUrl = computed(() => {
  if (userInfo.value.avatar) {
    return getProductImageUrl(userInfo.value.avatar)
  }
  return DEFAULT_AVATAR_IMAGE
})

const loadUserInfo = async () => {
  try {
    const response = await getUsers()
    if (response.code === 200) {
      const userData = response.data
      userInfo.value = {
        userId: userData.userId,
        userName: userData.userName,
        name: userData.nickName || userData.userName,
        nickName: userData.nickName,
        avatar: userData.avatar,
        email: userData.email,
        phonenumber: userData.phonenumber,
        sex: userData.sex
      }
      store.commit('SET_NAME', userData.userName)
      store.commit('SET_AVATAR', userData.avatar)
      store.commit('SET_USERID', userData.userId)
      store.commit('SET_REALNAME', userData.nickName)
    }
  } catch (error) {
    console.error('加载用户信息失败:', error)
  }
}


// 页面配置
const pageConfig = {
  profile: { title: '个人中心' },
  orders: { title: '我的订单' },
  cart: { title: '购物车' },
  footprint: { title: '我的足迹' },
  favoriteShop: { title: '收藏店铺' },
  favoriteProduct: { title: '收藏商品' },
  review: { title: '我的评价' },
  message: { title: '我的消息' }
}

const navItems = [
  { key: 'profile', text: '个人主页', icon: User, route: '/user/profile', badgeKey: null },
  { key: 'orders', text: '我的订单', icon: List, route: '/user/orders', badgeKey: 'orderCount' },
  { key: 'cart', text: '购物车', icon: ShoppingCart, route: '/user/cart', badgeKey: 'cartCount' },
  { key: 'message', text: '我的消息', icon: Message, route: '/user/message', badgeKey: 'messageCount' },
  { key: 'footprint', text: '我的足迹', icon: Clock, route: '/user/footprint', badgeKey: null },
  { key: 'favoriteShop', text: '收藏店铺', icon: Shop, route: '/user/favoriteShop', badgeKey: 'shopFavoriteCount' },
  { key: 'favoriteProduct', text: '收藏商品', icon: Star, route: '/user/favoriteProduct', badgeKey: 'productFavoriteCount' },
  { key: 'review', text: '我的评价', icon: ChatDotRound, route: '/user/review', badgeKey: 'reviewCount' }
]

const activeNav = ref(props.page)
const badgeCounts = ref({ cartCount: 0, orderCount: 0, productFavoriteCount: 0, shopFavoriteCount: 0, reviewCount: 0 })

const pageTitle = computed(() => pageConfig[activeNav.value]?.title || '用户中心')

const currentComponent = computed(() => {
  const map = {
    'profile': UserProfile, 'orders': UserOrders, 'cart': ShoppingCartPage,
    'footprint': UserFootprint, 'favoriteShop': FavoriteShops,
    'favoriteProduct': FavoriteProducts, 'review': UserReviews, 'message': UserMessage
  }
  return map[activeNav.value] || UserProfile
})

// 内容区域滚动容器引用
const contentRef = ref(null)

// 提供滚动容器给子组件使用（用于懒加载）
provide('scrollContainer', contentRef)

// 回到顶部相关
const showBackTop = ref(false)

const handleContentScroll = () => {
  if (contentRef.value) {
    showBackTop.value = contentRef.value.scrollTop > 300
  }
}

const scrollToTop = () => {
  if (contentRef.value) {
    contentRef.value.scrollTo({
      top: 0,
      behavior: 'smooth'
    })
  }
}

const formatCount = (count) => count > 99 ? '99+' : count.toString()
const getBadgeCount = (navKey) => {
  const item = navItems.find(i => i.key === navKey)
  return item?.badgeKey ? (badgeCounts.value[item.badgeKey] || 0) : 0
}

onMounted(async () => {
  await loadUserInfo()
  if (!userInfo.value.name) router.replace('/login')
})

watch(() => props.page, (newPage) => {
  if (newPage && newPage !== activeNav.value) activeNav.value = newPage
}, { immediate: true })
</script>

<style scoped>
.user-center { display: flex; flex-direction: column; height: 100dvh; overflow: hidden; background: var(--shop-page); }
.user-header-card { flex: none; background: var(--shop-surface); border-bottom: 1px solid var(--shop-line); }
.header-card-content { display: flex; justify-content: space-between; align-items: center; gap: 10px; max-width: 1320px; margin: auto; padding: 10px clamp(10px, 3vw, 24px); }
.user-info-section { display: flex; align-items: center; gap: 10px; min-width: 0; }
.avatar-box { flex: none; width: 42px; height: 42px; border-radius: 10px; cursor: pointer; overflow: hidden; }
.header-avatar { display: block; width: 100%; height: 100%; object-fit: cover; }
.user-text { min-width: 0; }
.user-nickname { font-size: 16px; font-weight: 650; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.user-id { color: var(--shop-muted); font-size: 12px; }
.action-btn { display: flex; align-items: center; gap: 6px; border: 1px solid var(--shop-line); border-radius: 8px; background: var(--shop-surface); color: var(--shop-accent-strong); padding: 7px 10px; white-space: nowrap; cursor: pointer; }
.user-main { position: relative; flex: 1; display: grid; grid-template-columns: 194px minmax(0, 1fr); align-items: start; gap: 14px; width: 100%; min-height: 0; max-width: 1320px; margin: auto; padding: 14px clamp(10px, 3vw, 24px); }
.user-sidebar { min-width: 0; max-height: 100%; overflow: auto; border: 1px solid var(--shop-line); border-radius: var(--shop-radius); background: var(--shop-surface); }
.sidebar-nav ul { display: grid; gap: 4px; list-style: none; margin: 0; padding: 7px; }
.sidebar-nav a { display: flex; align-items: center; gap: 8px; padding: 8px 9px; min-height: 36px; border-radius: 7px; color: var(--shop-muted); font-size: 13px; white-space: nowrap; }
.sidebar-nav .active a, .sidebar-nav a:hover { color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
.sidebar-nav .active a { font-weight: 650; }
.sidebar-badge { margin-left: auto; border-radius: 20px; padding: 0 5px; background: var(--shop-accent); color: #fff; font-size: 11px; }
.user-content { align-self: stretch; min-width: 0; min-height: 0; overflow: auto; overscroll-behavior: contain; padding: 0 clamp(10px, 1.6vw, 20px) 16px; border: 1px solid var(--shop-line); border-radius: var(--shop-radius); background: var(--shop-surface); }
.page-header { padding: 12px 0; border-bottom: 1px solid var(--shop-line); margin-bottom: 12px; }
.page-header h2 { margin: 0; font-size: 19px; }
.back-to-top { position: absolute; right: 24px; bottom: 26px; z-index: 5; display: grid; place-items: center; width: 36px; height: 36px; border-radius: 8px; border: 1px solid var(--shop-accent-line); background: var(--shop-surface); color: var(--shop-accent-strong); cursor: pointer; }
@media (max-width: 768px) {
  .user-main { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto minmax(0, 1fr); gap: 8px; padding-top: 8px; }
  .sidebar-nav ul { display: flex; overflow-x: auto; padding: 5px; }
  .sidebar-nav li { flex: none; }
  .user-content { padding-bottom: calc(62px + env(safe-area-inset-bottom)); }
  .back-to-top { bottom: calc(66px + env(safe-area-inset-bottom)); right: 16px; }
}
</style>
