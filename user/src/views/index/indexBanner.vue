<script setup>
import { computed, ref, onMounted, onUnmounted, onActivated, onDeactivated } from 'vue';
import { useRouter } from 'vue-router';
import { Apple, Box, Brush, Goods, Iphone, OfficeBuilding, Watch } from '@element-plus/icons-vue'
import banner1 from '@/assets/banner1.webp';
import banner2 from '@/assets/banner2.jpg';
import banner3 from '@/assets/banner3.webp';
import banner4 from '@/assets/banner4.webp';
import BlindBox from '@/assets/BlindBox.png';
import { getFrontCategoryTree } from '@/api/system/category';

const router = useRouter()
const categoryIcons = { 手机数码: Iphone, 生鲜绿植: Apple, 美妆护肤: Brush, 珠宝饰品: Watch, 精品服饰: Goods, 家居办公: OfficeBuilding }
const paused = ref(false)
const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)')
const autoplay = ref(!reducedMotion.matches)
const updateAutoplay = () => { autoplay.value = !reducedMotion.matches }
const banners = ref([])
const bannerCarousel = ref(null)
const activeBannerIndex = ref(0)
const categories = ref([])  // 存储分类数据
const loading = ref(false)
const categoryLoading = ref(false)
const categoryLoadFailed = ref(false)
const carouselHeight = ref('400px')
const windowWidth = ref(window.innerWidth)
const hoveredCategory = ref(null)  // 当前悬停的分类ID
const activeCategory = computed(() => categories.value.find(category => category.id === hoveredCategory.value))
const isMouseOverMenu = ref(false)  // 鼠标是否在菜单区域内
let hoverResetTimer = null

// 根据屏幕宽度调整轮播图高度
const updateCarouselHeight = () => {
  const width = window.innerWidth
  windowWidth.value = width

  if (width < 480) {
    carouselHeight.value = '214px'
  } else if (width < 768) {
    carouselHeight.value = '248px'
  } else if (width < 1024) {
    carouselHeight.value = '304px'
  } else {
    carouselHeight.value = '366px'
  }
}

const loadBanners = function () {
  loading.value = true

  // 为每个banner添加对应的商品ID
  banners.value = [
    {
      id: 1,
      imageUrl: banner1,
      title: '小米(MI) L65M4-AQ电视',
      description: '全高清屏，纤薄金属',
      productId: 48,
      link: '/product/detail?id=48'
    },
    {
      id: 2,
      imageUrl: banner2,
      title: '培罗蒙(BAROMON) 西服套装',
      description: '柔软舒适，质感档次',
      productId: 103,
      link: '/product/detail?id=103'
    },
    {
      id: 3,
      imageUrl: banner3,
      title: '苹果(Apple) MacBook',
      description: '纤薄，轻巧，强劲',
      productId: 41,
      link: '/product/detail?id=41'
    },
    {
      id: 4,
      imageUrl: banner4,
      title: '马克华菲(Mark Fairwhale) 韩版衬衫',
      description: '光泽软和，时尚修身',
      productId: 118,
      link: '/product/detail?id=118'
    }
  ]

  loading.value = false
}

const handleBannerChange = (currentIndex) => {
  activeBannerIndex.value = currentIndex
}

const selectBanner = (index) => {
  bannerCarousel.value?.setActiveItem(index)
}

const moveBanner = (offset) => {
  if (!banners.value.length) return
  const nextIndex = (activeBannerIndex.value + offset + banners.value.length) % banners.value.length
  selectBanner(nextIndex)
}

// 加载分类数据
const loadCategories = async function () {
  if (categoryLoading.value) return
  categoryLoading.value = true
  categoryLoadFailed.value = false
  try {
    const response = await getFrontCategoryTree()

    if (response.code === 200 && Array.isArray(response.data)) {
      categories.value = response.data

    } else {
      console.error('获取分类树失败:', response.msg)
      categories.value = []
      categoryLoadFailed.value = true
    }
  } catch (error) {
    console.error('获取分类失败:', error)
    categories.value = []
    categoryLoadFailed.value = true
  } finally {
    categoryLoading.value = false
  }
}

// 处理子分类点击
const handleSubCategoryClick = (subCategoryId) => {
  router.push({
    path: '/products',
    query: {
      categoryId: subCategoryId,
      searchType: 'category'
    }
  })
}

const handleCategoryActivation = (category) => {
  if (category.children?.length) {
    hoveredCategory.value = category.id
  } else {
    hoveredCategory.value = null
    handleSubCategoryClick(category.id)
  }
}

const showCategoryChildren = (category) => {
  hoveredCategory.value = category.children?.length ? category.id : null
}

const handleImageError = function (event) {
  console.error('图片加载失败:', event.target.src)
  event.target.src = 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iMTIwMCIgaGVpZ2h0PSI0MDAiIHZpZXdCb3g9IjAgMCAxMjAwIDQwMCIgZmlsbD0ibm9uZSIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48cmVjdCB3aWR0aD0iMTIwMCIgaGVpZ2h0PSI0MDAiIGZpbGw9IiNlZWVlZWUiLz48dGV4dCB4PSI1MCUiIHk9IjUwJSIgZG9taW5hbnQtYmFzZWxpbmU9Im1pZGRsZSIgdGV4dC1hbmNob3I9Im1pZGRsZSIgZm9udC1mYW1pbHk9IkFyaWFsIiBmb250LXNpemU9IjI0IiBmaWxsPSIjYWFhIj5CYW5uZXIgSW1hZ2U8L3RleHQ+PC9zdmc+'
}

// 鼠标进入菜单区域
const handleMouseEnterMenu = () => {
  isMouseOverMenu.value = true
  if (hoverResetTimer) {
    window.clearTimeout(hoverResetTimer)
    hoverResetTimer = null
  }
}

// 鼠标离开菜单区域
const handleMouseLeaveMenu = () => {
  isMouseOverMenu.value = false
  // 延迟清除悬停状态，避免快速切换时闪烁
  if (hoverResetTimer) window.clearTimeout(hoverResetTimer)
  hoverResetTimer = window.setTimeout(() => {
    hoverResetTimer = null
    if (!isMouseOverMenu.value) {
      hoveredCategory.value = null
    }
  }, 200)
}

onMounted(() => {
  loadBanners()
  loadCategories()
  reducedMotion.addEventListener('change', updateAutoplay)
})

onActivated(() => {
  paused.value = false
  updateCarouselHeight()
  window.addEventListener('resize', updateCarouselHeight)
})

onUnmounted(() => reducedMotion.removeEventListener('change', updateAutoplay))

onDeactivated(() => {
  paused.value = true
  hoveredCategory.value = null
  window.removeEventListener('resize', updateCarouselHeight)
  if (hoverResetTimer) {
    window.clearTimeout(hoverResetTimer)
    hoverResetTimer = null
  }
})
</script>

<template>
  <div class="banner-container" v-loading="loading">
    <!-- 商品分类导航 - 独立于轮播图，固定在轮播图上方 -->
    <div class="home-category" v-if="categories.length > 0" @mouseenter="handleMouseEnterMenu"
      @mouseleave="handleMouseLeaveMenu" @keydown.esc="hoveredCategory = null">
      <div class="category-heading">
        <span class="category-heading-title">商品分类</span>
        <RouterLink class="category-heading-hint" to="/products">全部 ›</RouterLink>
      </div>
      <ul class="menu">
        <li v-for="item in categories" :key="item.id" :class="{ 'active': hoveredCategory === item.id }"
          role="button" tabindex="0" :aria-expanded="Boolean(item.children?.length && hoveredCategory === item.id)"
          :aria-label="`分类：${item.name}`"
          @pointerenter="event => event.pointerType !== 'touch' && showCategoryChildren(item)"
          @focus="showCategoryChildren(item)"
          @click="handleCategoryActivation(item)" @keydown.enter.prevent="handleCategoryActivation(item)"
          @keydown.space.prevent="handleCategoryActivation(item)">
          <div class="category-main"><el-icon><component :is="categoryIcons[item.name] || Box" /></el-icon>{{ item.name }}<small v-if="item.hotFlag === 1" class="category-hot">热</small></div>
        </li>
      </ul>

      <!-- 统一的子目录层 - 所有子分类都显示在这个固定位置 -->
      <div class="layer" :key="activeCategory.id" v-if="activeCategory?.children?.length">
        <div class="layer-heading">
          <span>{{ activeCategory.name }}</span>
          <span class="layer-heading-hint">子分类</span>
          <button type="button" class="layer-close" aria-label="收起子分类" @click.stop="hoveredCategory = null">收起</button>
        </div>
        <ul>
          <li v-for="child in activeCategory.children" :key="child.id"
            role="button" tabindex="0" :aria-label="`查看分类：${child.name}`"
            @click="handleSubCategoryClick(child.id)" @keydown.enter.prevent="handleSubCategoryClick(child.id)"
            @keydown.space.prevent="handleSubCategoryClick(child.id)">
            <div class="sub-category-item">
              <p class="name ellipsis-2">
                {{ child.name }}<small v-if="child.hotFlag === 1" class="category-hot">热</small>
              </p>
            </div>
          </li>
        </ul>
      </div>
    </div>
    <div v-else-if="categoryLoading || categoryLoadFailed" class="category-placeholder" role="status" aria-live="polite">
      <span>{{ categoryLoadFailed ? '商品分类暂时无法加载' : '正在加载商品分类…' }}</span>
      <button v-if="categoryLoadFailed" type="button" @click="loadCategories" :disabled="categoryLoading">
        {{ categoryLoading ? '正在重试…' : '重试' }}
      </button>
    </div>

    <!-- 轮播图 - 分类导航不随轮播图轮播 -->
    <div class="banner-wrapper">
      <el-carousel
        ref="bannerCarousel"
        :interval="6000"
        :autoplay="autoplay && !paused"
        :height="carouselHeight"
        :indicator="false"
        indicator-position="none"
        arrow="never"
        @change="handleBannerChange"
      >
        <el-carousel-item v-for="banner in banners" :key="banner.id">
          <router-link :to="banner.link" class="banner-item" :tabindex="banner.id === banners[activeBannerIndex]?.id ? 0 : -1" :aria-label="`查看商品：${banner.title}`">
            <img :src="banner.imageUrl" :alt="banner.title || 'Banner'" class="banner-image"
              @error="handleImageError" />
            <div class="banner-content">
              <span class="banner-label">今日精选</span>
                <h3>{{ banner.title }}</h3>
              <p>{{ banner.description }}</p>
            </div>
          </router-link>
        </el-carousel-item>
      </el-carousel>
      <div v-if="banners.length > 1" class="banner-controls" role="group" aria-label="首页轮播图切换">
        <button type="button" class="banner-arrow" aria-label="上一张轮播图" @click="moveBanner(-1)">
          <span aria-hidden="true">‹</span>
        </button>
        <button
          v-for="(banner, index) in banners"
          :key="`banner-control-${banner.id}`"
          type="button"
          class="banner-indicator"
          :class="{ 'is-active': activeBannerIndex === index }"
          :aria-label="`显示第 ${index + 1} 张轮播图：${banner.title}`"
          :aria-current="activeBannerIndex === index ? 'true' : null"
          @click="selectBanner(index)"
        />
        <button type="button" class="banner-arrow" aria-label="下一张轮播图" @click="moveBanner(1)">
          <span aria-hidden="true">›</span>
        </button>
      </div>
    </div>

    <!-- 右侧跳转模块 -->
    <router-link to="/product/blind-box" class="jump-module" aria-label="浏览随机商品盲盒">
      <div class="jump-content">
        <div class="jump-text">
          <div class="jump-text-large">惊喜盲盒</div>
          <div class="jump-text-small">随机开出一件好物</div>
        </div>
        <div class="jump-image">
          <img :src="BlindBox" alt="">
        </div>
        <span class="jump-link">查看玩法 <span aria-hidden="true">↗</span></span>
      </div>
    </router-link>
  </div>
</template>
