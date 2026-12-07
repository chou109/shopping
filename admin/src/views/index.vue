<template>
  <div class="dashboard-container">
    <!-- 页面标题 -->
    <h1 class="page-title">{{ pageTitle }}</h1>
    <div v-if="dashboardErrors.statistics" class="dashboard-error" role="alert">
      <span>{{ dashboardErrors.statistics }}</span>
      <el-button link type="primary" :disabled="loading.statistics" @click="loadStatistics">重试</el-button>
    </div>
    
    <!-- 用户欢迎区域 -->
    <div class="welcome-section">
      <el-card shadow="never" class="welcome-card">
        <div class="welcome-content">
          <div class="user-info">
            <el-avatar :size="64" :src="userInfo.avatar" class="user-avatar">
              {{ userInfo.name ? userInfo.name.charAt(0) : 'U' }}
            </el-avatar>
            <div class="user-details">
              <h2 class="greeting">{{ getGreeting() }}，{{ userInfo.name }}，欢迎回来！</h2>
              <p class="user-role">{{ userInfo.position }} | {{ userInfo.dept }}</p>
              <p class="role-badge" v-if="statistics.role">
                <el-tag :type="statistics.role === 'admin' ? 'danger' : 'success'" size="small">
                  {{ statistics.role === 'admin' ? '超级管理员' : '商家' }}
                </el-tag>
                <span v-if="statistics.shopName" class="shop-name">{{ statistics.shopName }}</span>
              </p>
            </div>
          </div>
          <div class="quick-actions">
            <el-button type="primary" @click="handleAction('product')">
              <el-icon><ShoppingCart /></el-icon>
              商品管理
            </el-button>
            <el-button @click="handleAction('order')">
              <el-icon><List /></el-icon>
              订单管理
            </el-button>
            <el-button v-if="userStore.userId === 1" @click="handleAction('shop')">
              <el-icon><Shop /></el-icon>
              店铺管理
            </el-button>
            <el-button v-if="userStore.userId === 1" @click="handleAction('user')">
              <el-icon><User /></el-icon>
              用户管理
            </el-button>
          </div>
        </div>
      </el-card>
    </div>

    <!-- 统计数据卡片 -->
    <div class="stats-section">
      <el-row :gutter="20">
        <el-col :xs="24" :sm="12" :md="6" v-for="stat in statsData" :key="stat.title">
          <el-card shadow="never" class="stat-card" :loading="loading.stats">
            <div class="stat-content">
              <div class="stat-icon" >
                <el-icon :size="28">
                  <component :is="getIconComponent(stat.icon)" />
                </el-icon>
              </div>
              <div class="stat-info">
                <div class="stat-title">{{ stat.title }}</div>
                <div class="stat-value">{{ stat.value }}</div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>
      <div v-if="dashboardErrors.stats" class="dashboard-error" role="alert">
        <span>{{ dashboardErrors.stats }}</span>
        <el-button link type="primary" :disabled="loading.stats" @click="loadStatsCards">重试</el-button>
      </div>
    </div>

    <!-- 图表区域 -->
    <div class="charts-section">
      <el-row :gutter="20">
        <el-col :xs="24" :lg="16">
          <el-card shadow="never">
            <template #header>
              <div class="chart-header">
                <h3>销售趋势</h3>
                <el-select v-model="timeRange" size="small" style="width: 120px" @change="loadSalesTrend">
                  <el-option label="本周" value="week" />
                  <el-option label="本月" value="month" />
                  <el-option label="本季" value="quarter" />
                  <el-option label="本年" value="year" />
                </el-select>
              </div>
            </template>
            <div ref="salesChart" class="chart-container" v-loading="loading.salesTrend"></div>
            <div v-if="dashboardErrors.salesTrend" class="dashboard-error" role="alert">
              <span>{{ dashboardErrors.salesTrend }}</span>
              <el-button link type="primary" :disabled="loading.salesTrend" @click="loadSalesTrend">重试</el-button>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="8">
          <el-card shadow="never">
            <template #header>
              <h3>订单状态分布</h3>
            </template>
            <div ref="orderStatusChart" class="chart-container" v-loading="loading.orderStatus"></div>
            <div v-if="dashboardErrors.orderStatus" class="dashboard-error" role="alert">
              <span>{{ dashboardErrors.orderStatus }}</span>
              <el-button link type="primary" :disabled="loading.orderStatus" @click="loadOrderStatus">重试</el-button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>

    <!-- 热门商品与最新订单 -->
    <div class="content-section">
      <el-row :gutter="20">
        <el-col :xs="24" :lg="12">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <h3>热门商品</h3>
                <el-button type="primary" link @click="handleAction('product')" >查看全部</el-button>
              </div>
            </template>
            <div class="products-list" v-loading="loading.hotProducts">
              <div v-if="dashboardErrors.hotProducts" class="dashboard-error" role="alert">
                <span>{{ dashboardErrors.hotProducts }}</span>
                <el-button link type="primary" :disabled="loading.hotProducts" @click="loadHotProducts">重试</el-button>
              </div>
              <el-empty v-else-if="hotProducts.length === 0" description="暂无热门商品" />
              <div v-else v-for="product in hotProducts" :key="product.id" class="product-item">
                <div class="product-image">
                  <el-image :src="getProductImage(product.mainImage)" fit="cover" style="width: 60px; height: 60px; border-radius: 8px;">
                    <template #error>
                      <div class="image-placeholder">
                        <el-icon><Picture /></el-icon>
                      </div>
                    </template>
                  </el-image>
                </div>
                <div class="product-info">
                  <div class="product-name">{{ product.name }}</div>
                  <div class="product-price">¥{{ product.price }}</div>
                </div>
                <div class="product-stats">
                  <el-tag type="success" size="small">库存: {{ product.stock }}</el-tag>
                  <el-tag v-if="product.hotFlag === 1" type="danger" size="small">热门</el-tag>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="12">
          <el-card shadow="never">
            <template #header>
              <div class="card-header">
                <h3>最新订单</h3>
                <el-button type="primary" link @click="handleAction('order')">查看全部</el-button>
              </div>
            </template>
            <div class="orders-list" v-loading="loading.recentOrders">
              <div v-if="dashboardErrors.recentOrders" class="dashboard-error" role="alert">
                <span>{{ dashboardErrors.recentOrders }}</span>
                <el-button link type="primary" :disabled="loading.recentOrders" @click="loadRecentOrders">重试</el-button>
              </div>
              <el-empty v-else-if="recentOrders.length === 0" description="暂无订单" />
              <div v-else v-for="order in recentOrders" :key="order.id" class="order-item">
                <div class="order-info">
                  <div class="order-no">{{ order.orderNo }}</div>
                  <div class="order-time">{{ formatTime(order.createTime) }}</div>
                </div>
                <div class="order-amount">¥{{ order.payment }}</div>
                <div class="order-status">
                  <el-tag :type="getOrderStatusType(order.status)" size="small">
                    {{ order.statusDesc || getOrderStatusText(order.status) }}
                  </el-tag>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>

    <!-- 分类统计 -->
    <div class="category-section">
      <el-card shadow="never">
        <template #header>
          <h3>商品分类分布</h3>
        </template>
        <div ref="categoryChart" class="chart-container" v-loading="loading.categoryStats"></div>
        <div v-if="dashboardErrors.categoryStats" class="dashboard-error" role="alert">
          <span>{{ dashboardErrors.categoryStats }}</span>
          <el-button link type="primary" :disabled="loading.categoryStats" @click="loadCategoryStats">重试</el-button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, computed } from 'vue'
import { useRouter } from 'vue-router'
import echarts from '@/utils/echarts'
import {
  ShoppingCart, List, Shop, User,
  Plus, Edit, Setting, Picture, TrendCharts,
  Money, Star, Document, Upload, Download, Search
} from '@element-plus/icons-vue'
import {
  getStatistics,
  getStatsCards,
  getSalesTrend,
  getHotProducts,
  getRecentOrders,
  getCategoryStats,
  getOrderStatusDistribution
} from '@/api/system/dashboard'
import { getDashboardActionRoute } from '@/utils/dashboardRoutes.mjs'
import {
  DashboardDataError,
  readDashboardArray,
  readDashboardObject,
  readDashboardSalesTrend
} from '@/utils/dashboardData.mjs'
import useUserStore from '@/store/modules/user'

const dashboardColor = name => getComputedStyle(document.documentElement).getPropertyValue(name).trim()

const router = useRouter()
const userStore = useUserStore()

// 加载状态
const loading = ref({
  statistics: false,
  stats: false,
  salesTrend: false,
  hotProducts: false,
  recentOrders: false,
  categoryStats: false,
  orderStatus: false
})
const dashboardErrors = ref({
  statistics: '',
  stats: '',
  salesTrend: '',
  hotProducts: '',
  recentOrders: '',
  categoryStats: '',
  orderStatus: ''
})
const requestVersions = Object.create(null)
let dashboardActive = false

// 用户信息
const userInfo = computed(() => {
  return {
    name: userStore.name || '用户',
    avatar: userStore.avatar || '',
    position: userStore.roles?.includes('admin') ? '系统管理员' : '商家用户',
    dept: '运营部门'
  }
})

// 页面标题
const pageTitle = computed(() => {
  return statistics.value.role === 'admin' ? '管理员控制台' : '商家工作台'
})

// 统计数据
const statistics = ref({})
const statsData = ref([])

// 时间范围
const timeRange = ref('week')

// 图表实例
const salesChart = ref(null)
const orderStatusChart = ref(null)
const categoryChart = ref(null)
let salesChartInstance = null
let orderStatusChartInstance = null
let categoryChartInstance = null

// 数据
const hotProducts = ref([])
const recentOrders = ref([])
const categoryStats = ref([])
const orderStatusData = ref([])
const salesTrendData = ref({ dates: [], amounts: [], orderCounts: [] })

// 获取问候语
const getGreeting = () => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 17) return '下午好'
  if (hour < 19) return '傍晚好'
  return '晚上好'
}

// 获取图标组件
const getIconComponent = (iconName) => {
  const iconMap = {
    'ShoppingCart': ShoppingCart,
    'List': List,
    'Money': Money,
    'Shop': Shop,
    'User': User,
    'TrendCharts': TrendCharts,
    'Star': Star
  }
  return iconMap[iconName] || ShoppingCart
}

// 获取商品图片
const getProductImage = (imagePath) => {
  if (!imagePath) return ''
  if (imagePath.startsWith('http')) return imagePath
  return import.meta.env.VITE_APP_BASE_API + imagePath
}

// 格式化时间
const formatTime = (time) => {
  if (!time) return ''
  const date = new Date(time)
  const now = new Date()
  const diff = now - date
  
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
  if (diff < 604800000) return Math.floor(diff / 86400000) + '天前'
  
  return date.toLocaleDateString()
}

// 获取订单状态类型
const getOrderStatusType = (status) => {
  const typeMap = {
    10: 'warning',  // 待付款
    20: 'primary',  // 待发货
    30: 'info',     // 待收货
    40: '',         // 待评价
    50: 'success',  // 交易完成
    60: 'danger'    // 已取消
  }
  return typeMap[status] || 'info'
}

// 获取订单状态文本
const getOrderStatusText = (status) => {
  const textMap = {
    10: '待付款',
    20: '待发货',
    30: '待收货',
    40: '待评价',
    50: '交易完成',
    60: '已取消'
  }
  return textMap[status] || '未知'
}

const loadDashboardSection = async (key, label, request, parse, apply) => {
  const requestVersion = (requestVersions[key] || 0) + 1
  requestVersions[key] = requestVersion
  dashboardErrors.value[key] = ''
  loading.value[key] = true

  const isCurrent = () => dashboardActive && requestVersions[key] === requestVersion
  try {
    const data = parse(await request())
    if (isCurrent()) apply(data)
  } catch (error) {
    if (isCurrent()) {
      dashboardErrors.value[key] = error instanceof DashboardDataError
        ? error.message
        : `${label}加载失败，请检查网络后重试`
    }
  } finally {
    if (isCurrent()) loading.value[key] = false
  }
}

const loadStatistics = () => loadDashboardSection(
  'statistics', '统计信息', getStatistics, readDashboardObject,
  data => { statistics.value = data }
)

const loadStatsCards = () => loadDashboardSection(
  'stats', '统计卡片', getStatsCards,
  response => readDashboardArray(response, '统计卡片'),
  data => { statsData.value = data }
)

const loadSalesTrend = () => {
  const range = timeRange.value
  return loadDashboardSection(
    'salesTrend', '销售趋势', () => getSalesTrend(range), readDashboardSalesTrend,
    data => {
      salesTrendData.value = data
      renderSalesChart()
    }
  )
}

const loadHotProducts = () => loadDashboardSection(
  'hotProducts', '热门商品', () => getHotProducts(5),
  response => readDashboardArray(response, '热门商品'),
  data => { hotProducts.value = data }
)

const loadRecentOrders = () => loadDashboardSection(
  'recentOrders', '最新订单', () => getRecentOrders(5),
  response => readDashboardArray(response, '最新订单'),
  data => { recentOrders.value = data }
)

const loadCategoryStats = () => loadDashboardSection(
  'categoryStats', '商品分类统计', getCategoryStats,
  response => readDashboardArray(response, '商品分类统计'),
  data => {
    categoryStats.value = data
    renderCategoryChart()
  }
)

const loadOrderStatus = () => loadDashboardSection(
  'orderStatus', '订单状态分布', getOrderStatusDistribution,
  response => readDashboardArray(response, '订单状态分布'),
  data => {
    orderStatusData.value = data
    renderOrderStatusChart()
  }
)

// 渲染销售图表
const renderSalesChart = () => {
  if (!salesChart.value) return
  
  if (!salesChartInstance) {
    salesChartInstance = echarts.init(salesChart.value)
  }
  
  const data = salesTrendData.value
  const dates = data.dates || []
  const amounts = data.amounts || []
  const orderCounts = data.orderCounts || []
  
  // 格式化日期显示
  const formattedDates = dates.map(d => {
    if (!d) return ''
    const date = new Date(d)
    return (date.getMonth() + 1) + '/' + date.getDate()
  })
  
  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'cross' }
    },
    legend: {
      data: ['销售额', '订单数']
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '15%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: formattedDates,
      axisLine: { lineStyle: { color: '#e8e8e8' } }
    },
    yAxis: [
      {
        type: 'value',
        name: '销售额',
        axisLine: { lineStyle: { color: dashboardColor('--shop-accent') } },
        splitLine: { lineStyle: { color: '#f0f0f0' } }
      },
      {
        type: 'value',
        name: '订单数',
        axisLine: { lineStyle: { color: dashboardColor('--shop-muted') } }
      }
    ],
    series: [
      {
        name: '销售额',
        type: 'bar',
        data: amounts,
        itemStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: dashboardColor('--el-color-primary-light-5') },
            { offset: 1, color: dashboardColor('--shop-accent') }
          ])
        }
      },
      {
        name: '订单数',
        type: 'line',
        yAxisIndex: 1,
        data: orderCounts,
        smooth: true,
        itemStyle: { color: dashboardColor('--shop-muted') }
      }
    ]
  }
  
  salesChartInstance.setOption(option)
}

// 渲染订单状态图表
const renderOrderStatusChart = () => {
  if (!orderStatusChart.value) return
  
  if (!orderStatusChartInstance) {
    orderStatusChartInstance = echarts.init(orderStatusChart.value)
  }
  
  const data = orderStatusData.value.map(item => ({
    name: item.name,
    value: item.value,
    itemStyle: { color: item.color }
  }))
  
  const option = {
    tooltip: {
      trigger: 'item',
      formatter: '{b}: {c} ({d}%)'
    },
    legend: {
      orient: 'vertical',
      left: 'right',
      top: 'center'
    },
    series: [
      {
        type: 'pie',
        radius: ['40%', '70%'],
        avoidLabelOverlap: false,
        itemStyle: {
          borderRadius: 10,
          borderColor: '#fff',
          borderWidth: 2
        },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: '16', fontWeight: 'bold' }
        },
        data: data
      }
    ]
  }
  
  orderStatusChartInstance.setOption(option)
}

// 渲染分类图表
const renderCategoryChart = () => {
  if (!categoryChart.value) return
  
  if (!categoryChartInstance) {
    categoryChartInstance = echarts.init(categoryChart.value)
  }
  
  const names = categoryStats.value.map(item => item.categoryName)
  const values = categoryStats.value.map(item => item.productCount)
  
  const option = {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' }
    },
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '3%',
      containLabel: true
    },
    xAxis: {
      type: 'value'
    },
    yAxis: {
      type: 'category',
      data: names.reverse(),
      axisLabel: {
        width: 80,
        overflow: 'truncate'
      }
    },
    series: [
      {
        type: 'bar',
        data: values.reverse(),
        itemStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: dashboardColor('--shop-accent') },
            { offset: 1, color: dashboardColor('--shop-accent-strong') }
          ])
        }
      }
    ]
  }
  
  categoryChartInstance.setOption(option)
}

// 处理操作
const handleAction = (type) => {
  const route = getDashboardActionRoute(type)
  if (route) router.push(route)
}

// 跳转
const gotoProducts = () => router.push('/system/product')
const gotoOrders = () => router.push('/system/info')

// 窗口大小调整
const handleResize = () => {
  salesChartInstance?.resize()
  orderStatusChartInstance?.resize()
  categoryChartInstance?.resize()
}

// 加载所有数据
const loadAllData = async () => {
  await Promise.all([
    loadStatistics(),
    loadStatsCards(),
    loadSalesTrend(),
    loadHotProducts(),
    loadRecentOrders(),
    loadCategoryStats(),
    loadOrderStatus()
  ])
}

// 生命周期
onMounted(() => {
  dashboardActive = true
  loadAllData()
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  dashboardActive = false
  Object.keys(requestVersions).forEach(key => { requestVersions[key] += 1 })
  salesChartInstance?.dispose()
  orderStatusChartInstance?.dispose()
  categoryChartInstance?.dispose()
  window.removeEventListener('resize', handleResize)
})
</script>

<style lang='scss' scoped>
.dashboard-container {
  padding: 20px;
  min-height: calc(100vh - 120px);
  background-color: #f0f2f5;
}

.page-title {
  margin: 0 0 20px 0;
  font-size: 24px;
  font-weight: 600;
  color: #333;
}

.dashboard-error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin: 8px 0;
  padding: 10px 12px;
  border-radius: 6px;
  background: #fff2f0;
  color: #b42318;
  font-size: 13px;
}

// 欢迎区域样式
.welcome-section {
  margin-bottom: 20px;
  
  .welcome-card {
    background: var(--shop-surface);
    border: 1px solid var(--shop-line);
    border: none;
    
    :deep(.el-card__body) {
      padding: 0;
    }
    
    .welcome-content {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 30px;
      
      .user-info {
        display: flex;
        align-items: center;
        
        .user-avatar {
          margin-right: 20px;
          background: rgba(255, 255, 255, 0.2);
          font-size: 24px;
          color: var(--shop-ink);
        }
        
        .user-details {
          color: var(--shop-ink);
          
          .greeting {
            margin: 0 0 8px 0;
            font-size: 20px;
            font-weight: 500;
          }
          
          .user-role {
            margin: 0 0 8px 0;
            opacity: 0.9;
            font-size: 14px;
          }
          
          .role-badge {
            display: flex;
            align-items: center;
            gap: 10px;
            
            .shop-name {
              font-size: 14px;
              opacity: 0.9;
            }
          }
        }
      }
      
      .quick-actions {
        .el-button {
          margin-left: 10px;
          background: rgba(255, 255, 255, 0.1);
          border: 1px solid rgba(255, 255, 255, 0.2);
          color: var(--shop-ink);
          
          &:hover {
            background: rgba(255, 255, 255, 0.2);
          }
        }
      }
    }
  }
}

// 统计数据区域
.stats-section {
  margin-bottom: 20px;
  
  .stat-card {
    height: 100%;
    
    .stat-content {
      display: flex;
      align-items: center;
      padding: 10px 0;
      
      .stat-icon {
        background: var(--shop-accent-soft);
        width: 56px;
        height: 56px;
        border-radius: 12px;
        display: flex;
        align-items: center;
        justify-content: center;
        margin-right: 16px;
        color: var(--shop-accent-strong);
      }
      
      .stat-info {
        flex: 1;
        
        .stat-title {
          font-size: 14px;
          color: #666;
          margin-bottom: 8px;
        }
        
        .stat-value {
          font-size: 24px;
          font-weight: 600;
          color: #333;
          margin-bottom: 4px;
        }
        
      }
    }
  }
}

// 图表区域
.charts-section, .category-section {
  margin-bottom: 20px;
  
  .el-card { height: 100%; }
  
  .chart-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    
    h3 {
      margin: 0;
      font-size: 16px;
      font-weight: 500;
    }
  }
  
  .chart-container {
    height: 350px;
  }
}

h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 500;
}

// 内容区域
.content-section {
  margin-bottom: 20px;
  
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }
  
  .products-list {
    .product-item {
      display: flex;
      align-items: center;
      padding: 12px 0;
      border-bottom: 1px solid #f0f0f0;
      
      &:last-child { border-bottom: none; }
      
      .product-image {
        margin-right: 12px;
        
        .image-placeholder {
          width: 60px;
          height: 60px;
          background: #f5f5f5;
          display: flex;
          align-items: center;
          justify-content: center;
          border-radius: 8px;
          color: #999;
        }
      }
      
      .product-info {
        flex: 1;
        
        .product-name {
          font-size: 14px;
          font-weight: 500;
          color: #333;
          margin-bottom: 4px;
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
          max-width: 200px;
        }
        
        .product-price {
          font-size: 16px;
          color: #f5222d;
          font-weight: 600;
        }
      }
      
      .product-stats {
        display: flex;
        gap: 8px;
      }
    }
  }
  
  .orders-list {
    .order-item {
      display: flex;
      align-items: center;
      padding: 12px 0;
      border-bottom: 1px solid #f0f0f0;
      
      &:last-child { border-bottom: none; }
      
      .order-info {
        flex: 1;
        
        .order-no {
          font-size: 14px;
          font-weight: 500;
          color: #333;
          margin-bottom: 4px;
        }
        
        .order-time {
          font-size: 12px;
          color: #999;
        }
      }
      
      .order-amount {
        font-size: 16px;
        color: #f5222d;
        font-weight: 600;
        margin-right: 16px;
      }
    }
  }
}

// 快捷操作区域
.quick-section {
  margin-bottom: 20px;
  
  .quick-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(120px, 1fr));
    gap: 20px;
    
    .quick-item {
      display: flex;
      flex-direction: column;
      align-items: center;
      cursor: pointer;
      transition: transform 0.2s;
      
      &:hover {
        transform: translateY(-4px);
        
        .quick-icon {
          box-shadow: 0 6px 16px rgba(0, 0, 0, 0.15);
        }
      }
      
      .quick-icon {
        width: 56px;
        height: 56px;
        border-radius: 12px;
        display: flex;
        align-items: center;
        justify-content: center;
        margin-bottom: 12px;
        color: white;
        transition: box-shadow 0.2s;
      }
      
      .quick-name {
        font-size: 14px;
        color: #333;
        text-align: center;
      }
    }
  }
}

// 响应式设计
@media (max-width: 768px) {
  .dashboard-container {
    padding: 10px;
  }
  
  .welcome-content {
    flex-direction: column !important;
    align-items: flex-start !important;
    
    .quick-actions {
      margin-top: 16px;
      width: 100%;
      display: flex;
      flex-wrap: wrap;
      
      .el-button {
        margin: 5px 5px 0 0 !important;
        flex: 1 1 calc(50% - 10px);
      }
    }
  }
  
  .stats-section .el-col {
    margin-bottom: 16px;
  }
  
  .charts-section .el-col {
    margin-bottom: 16px;
  }
  
  .content-section .el-col {
    margin-bottom: 16px;
  }
  
  .quick-grid {
    grid-template-columns: repeat(auto-fill, minmax(100px, 1fr)) !important;
    gap: 16px !important;
  }
}
</style>
