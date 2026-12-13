<template>
  <!-- 右侧固定侧边栏 -->
  <div class="fixed-sidebar" :class="{ 'sidebar-hidden': isHidden }">
    <!-- 回到首页 -->
    <button v-if="showHomeButton" type="button" class="sidebar-item" @click="goToHome" :title="currentRoute === '/' ? '当前已在首页' : '回到首页'">
      <div class="item-icon">
        <el-icon>
          <House />
        </el-icon>
      </div>
      <div class="item-text">首页</div>
    </button>

    <!-- 购物车 -->
    <button v-if="showCartButton" type="button" class="sidebar-item" @click="goToCart"
      :title="currentRoute.includes('/user/cart') ? '当前已在购物车' : '购物车'">
      <div class="item-icon">
        <el-icon>
          <ShoppingCart />
        </el-icon>
      </div>
      <div class="item-text">购物车</div>
    </button>

    <!-- 消息 -->
    <button v-if="showMessageButton" type="button" class="sidebar-item" @click="goToMessage"
      :title="currentRoute.includes('/user/message') ? '当前已在消息页' : '查看消息'">
      <div class="item-icon">
        <el-icon>
          <Message />
        </el-icon>
        <span v-if="messageCount > 0" class="item-badge">{{ formatCount(messageCount) }}</span>
      </div>
      <div class="item-text">消息</div>
    </button>

    <!-- 逛逛 -->
    <button v-if="showServiceButton" type="button" class="sidebar-item" @click="goToChat"
      :title="currentRoute.includes('/chat') ? '当前已在逛逛页' : '逛逛'">
      <div class="item-icon">
        <el-icon>
          <Headset />
        </el-icon>
      </div>
      <div class="item-text">逛逛</div>
    </button>

    <!-- 人工客服 -->
    <button v-if="showHumanServiceButton" type="button" class="sidebar-item human-service" @click="goToCustomerService"
      title="平台客服">
      <div class="item-icon">
        <el-icon>
          <ChatDotRound />
        </el-icon>
      </div>
      <div class="item-text">人工</div>
    </button>

    <!-- 回到顶部 -->
    <button v-if="showTopButton" type="button" class="sidebar-item" @click="scrollToTop" title="回到顶部">
      <div class="item-icon">
        <el-icon>
          <Top />
        </el-icon>
      </div>
      <div class="item-text">顶部</div>
    </button>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useStore } from 'vuex'
import {
  House,
  ShoppingCart,
  Headset,
  Top,
  Message,
  ChatDotRound
} from '@element-plus/icons-vue'
import { getUnreadCount } from '@/api/system/customerMessage'

const route = useRoute()
const router = useRouter()
const store = useStore()

// 响应式数据
const isHidden = ref(false)
const scrollY = ref(0)
const messageCount = ref(0) // 未读消息数量

// 计算当前路由路径
const currentRoute = computed(() => route.path)

// 计算属性：控制按钮显示
const showHomeButton = computed(() => {
  return currentRoute.value !== '/' && !currentRoute.value.includes('/index')
})

const showCartButton = computed(() => {
  return !currentRoute.value.includes('/user/cart')
})

const showMessageButton = computed(() => {
  return !currentRoute.value.includes('/user/message')
})

const showServiceButton = computed(() => {
  // 如果当前已经在逛逛页面，就不显示入口
  return !currentRoute.value.includes('/chat')
})

const showHumanServiceButton = computed(() => {
  // 如果当前已经在人工客服页面，就不显示按钮
  return !currentRoute.value.includes('/customer-service')
})

const showTopButton = computed(() => {
  return scrollY.value > 300
})

// 格式化数量显示
const formatCount = (count) => {
  if (count > 99) return '99+'
  return count.toString()
}

// 导航方法
const goToHome = () => {
  if (showHomeButton.value) {
    router.push('/')
  }
}

const goToCart = () => {
  if (showCartButton.value) {
    router.push('/user/cart')
  }
}

const goToMessage = () => {
  if (showMessageButton.value) {
    router.push('/user/message')
  }
}

// 跳转到逛逛页面
const goToChat = () => {
  if (showServiceButton.value) {
    router.push('/chat')
  }
}

// 跳转到人工客服页面（和id为1的最高管理员对话）
const goToCustomerService = () => {
  if (showHumanServiceButton.value) {
    router.push({
      path: '/customer-service',
      query: {
        receiverId: 1, // 最高管理员ID
        shopName: '平台客服'
      }
    })
  }
}

const scrollToTop = () => {
  if (showTopButton.value) {
    window.scrollTo({
      top: 0,
      behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth'
    })
  }
}

// 滚动事件处理
const handleScroll = () => {
  const previousScrollY = scrollY.value
  const currentScrollY = window.scrollY || document.documentElement.scrollTop
  isHidden.value = currentScrollY > previousScrollY && currentScrollY > 200
  scrollY.value = currentScrollY
}

watch(() => store.getters.roles.includes('common') ? store.getters.userId : null, (id, _previous, onCleanup) => {
  messageCount.value = 0
  if (!id) return
  let active = true
  async function refresh() {
    try {
      const response = await getUnreadCount()
      if (active) messageCount.value = response.data || 0
    } catch {
      if (active) messageCount.value = 0
    }
  }
  refresh()
  const timer = setInterval(refresh, 30000)
  onCleanup(() => {
    active = false
    clearInterval(timer)
  })
}, { immediate: true })

// 生命周期
onMounted(() => {
  window.addEventListener('scroll', handleScroll, { passive: true })

  // 初始化滚动位置
  scrollY.value = window.scrollY || document.documentElement.scrollTop

})

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll)
})
</script>
