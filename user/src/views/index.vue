<template>
  <div class="home-container">
    <!-- 头部导航栏 -->
    <header class="main-header">
      <div class="header-container">
        <!-- Logo区域 -->
        <div class="logo-area">
          <router-link to="/" class="logo" aria-label="ESHOP 首页">
            <span class="eshop-mark" aria-hidden="true"></span>
            <span class="brand-name">ESHOP</span>
          </router-link>
        </div>

        <!-- 功能链接区域 -->
        <div class="nav-links-area">
          <!-- 功能链接 - 用户登录后显示 -->
          <div v-if="userInfo.name" class="user-links">
            <!-- 用户信息下拉菜单 -->
            <el-dropdown class="user-dropdown" trigger="click">
              <div class="user-info-link">
                <el-icon><User /></el-icon>
                <span class="user-name">{{ userInfo.name }}</span>
                <el-icon class="dropdown-icon">
                  <ArrowDown />
                </el-icon>
              </div>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="$router.push('/user/profile')">
                    <el-icon>
                      <User />
                    </el-icon>
                    个人中心
                  </el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/orders')">
                    <el-icon>
                      <List />
                    </el-icon>
                    我的订单
                  </el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/cart')">购物车</el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/favoriteShop')">收藏店铺</el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/favoriteProduct')">收藏商品</el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/review')">我的评价</el-dropdown-item>
                  <el-dropdown-item @click="$router.push('/user/footprint')">
                    <el-icon>
                      <Star />
                    </el-icon>
                    我的足迹
                  </el-dropdown-item>
                  <el-dropdown-item divided @click="logout">
                    <el-icon>
                      <SwitchButton />
                    </el-icon>
                    退出登录
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>

            <!-- 其他功能链接 -->
            <!-- 在首页的 template 部分，修改导航链接 -->
            <!-- 在 index.vue 的功能链接部分，确保使用正确的路由 -->
            <div class="function-links">
              <router-link :to="{ path: '/user/cart' }" class="nav-link">
                <el-icon><ShoppingCart /></el-icon><span class="link-text">购物车</span>
              </router-link>

              <router-link :to="{ path: '/user/orders' }" class="nav-link">
                <el-icon><List /></el-icon><span class="link-text">我的订单</span>
              </router-link>

              <router-link :to="{ path: '/user/favoriteShop' }" class="nav-link">
                <span class="link-text">收藏店铺</span>
              </router-link>

              <router-link :to="{ path: '/user/favoriteProduct' }" class="nav-link">
                <span class="link-text">收藏商品</span>
              </router-link>

              <router-link :to="{ path: '/user/review' }" class="nav-link">
                <span class="link-text">我的评价</span>
              </router-link>
            </div>
          </div>

          <!-- 用户未登录时显示的登录链接 -->
          <router-link v-else to="/login" class="login-link">
            <span class="login-text">请登录</span>
          </router-link>
        </div>

        <!-- 搜索框区域 -->
        <form class="search-area" role="search" @submit.prevent="handleSearch">
          <input v-model="searchKeyword" class="search-input" type="search" maxlength="80"
            aria-label="搜索商品" placeholder="搜索商品…" enterkeyhint="search" />
          <button type="submit" class="search-btn" aria-label="搜索商品">
            <el-icon aria-hidden="true"><Search /></el-icon>
          </button>
        </form>
      </div>
    </header>

    <!-- 主体内容 -->
    <main class="main-content">
      <!-- 轮播图部分 -->
      <div class="banner-section">
        <IndexBanner />
      </div>

      <!-- 首页精选商品区 -->
      <FeaturedProducts />

      <!-- 商品懒加载列表区域 -->
      <div class="lazy-products-section">
        <div class="section-heading"><h2>逛逛好物</h2><RouterLink to="/products">全部商品 <span>›</span></RouterLink></div>
        <LazyProductList />
      </div>
    </main>

    <!-- 页脚 -->
    <footer class="main-footer">
      <div class="footer-content">
        <div class="service-section">
          <div class="service-item">
            <div class="service-icon">
              <svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                <path
                  d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"
                  fill="currentColor" />
              </svg>
            </div>
            <div class="service-text">
              <h3>商品信息</h3>
              <p>商品信息由店铺发布</p>
            </div>
          </div>

          <div class="service-item">
            <div class="service-icon">
              <svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                <path
                  d="M18 18.5c.83 0 1.5-.67 1.5-1.5s-.67-1.5-1.5-1.5-1.5.67-1.5 1.5.67 1.5 1.5 1.5zM3 14h14v-3H3v3zm15.5-6c.83 0 1.5-.67 1.5-1.5S19.33 5 18.5 5 17 5.67 17 6.5 17.67 8 18.5 8zM3 5h9v3H3V5zm1 13h5v-2H4v2zm11-2v2h2v-2h-2zM9 5h5v3H9V5z"
                  fill="currentColor" />
              </svg>
            </div>
            <div class="service-text">
              <h3>订单进度</h3>
              <p>在订单页查看发货状态</p>
            </div>
          </div>

          <div class="service-item">
            <div class="service-icon">
              <svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                <path
                  d="M20 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 14H4V8l8 5 8-5v10zm-8-7L4 6h16l-8 5z"
                  fill="currentColor" />
              </svg>
            </div>
            <div class="service-text">
              <h3>售后服务</h3>
              <p>可在订单页申请售后</p>
            </div>
          </div>
        </div>

        <div class="copyright">
          <p>© ESHOP</p>
        </div>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import {
  ShoppingCart,
  Search,
  ArrowDown,
  User,
  List,
  Star,
  SwitchButton
} from '@element-plus/icons-vue'
import IndexBanner from '@/views/index/indexBanner.vue'
import FeaturedProducts from '@/views/index/FeaturedProducts.vue'
import LazyProductList from '@/views/index/LazyProductList.vue'

defineOptions({ name: 'StoreHome' })
const router = useRouter()
const store = useStore()
const searchKeyword = ref('')

// 用户信息
const userInfo = computed(() => {
  if (store.state.user && store.state.user.name) {
    return {
      name: store.state.user.name
    }
  } else {
    // 从 localStorage 尝试获取用户信息
    const userInfoStr = localStorage.getItem('userInfo')
    if (userInfoStr) {
      try {
        const user = JSON.parse(userInfoStr)
        return {
          name: user.name || user.userName || user.username || ''
        }
      } catch (e) {
        console.error('解析用户信息失败:', e)
        return {}
      }
    }
  }
  return {}
})

const handleSearch = () => {
  if (searchKeyword.value.trim()) {
    router.push({
      path: '/products',
      query: {
        keyword: searchKeyword.value.trim(),
        searchType: 'keyword'
      }
    })
    searchKeyword.value = ''
  }
}

const logout = () => {
  if (store.dispatch && typeof store.dispatch === 'function') {
    store.dispatch('LogOut').then(() => {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      router.push('/login')
    }).catch(error => {
      console.error('退出登录失败:', error)
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      router.push('/login')
    })
  } else {
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
    router.push('/login')
  }
}
</script>
