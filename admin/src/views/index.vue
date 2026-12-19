<template>
  <div class="dashboard-container">
    <header class="overview-heading">
      <div><h1>经营概览</h1><p>全平台 · {{ today }} · {{ user.name }}</p></div>
      <el-button :icon="Refresh" :loading="updating" @click="reload">刷新数据</el-button>
    </header>
    <div v-if="summary.error" class="overview-error" role="alert">
      {{ summary.error }} <el-button link type="primary" @click="summary.load">重试</el-button>
    </div>
    <el-skeleton v-else-if="!summary.data" animated :rows="3" />
    <template v-else>
      <section class="overview-metrics" aria-label="经营数据">
        <button class="revenue" type="button" @click="details.open('销售明细', { group: 'sales' })">
          <span><el-icon><Wallet /></el-icon>销售总额</span>
          <strong>¥{{ money(summary.data.totalSales) }}</strong>
          <small>已剔除未付款、取消与退款</small>
        </button>
        <button type="button" @click="details.open('订单明细')">
          <span><el-icon><Tickets /></el-icon>订单数量</span>
          <strong>{{ count(summary.data.totalOrders) }}</strong><small>全部订单</small>
        </button>
        <button type="button" @click="navigate('product')">
          <span><el-icon><Goods /></el-icon>总商品数</span>
          <strong>{{ count(summary.data.totalProducts) }}</strong><small>商品推荐</small>
        </button>
        <button type="button" @click="navigate('shop')">
          <span><el-icon><Shop /></el-icon>店铺数量</span>
          <strong>{{ count(summary.data.totalShops) }}</strong><small>店铺管理</small>
        </button>
        <button v-hasPermi="['system:user:list']" type="button" @click="navigate('user')">
          <span><el-icon><User /></el-icon>账号数量</span>
          <strong>{{ count(summary.data.totalUsers) }}</strong><small>用户管理</small>
        </button>
      </section>
      <nav class="overview-queue" aria-label="平台待办">
        <h2>平台待办</h2>
        <RouterLink :to="{ path: '/platform/support', query: { state: 'pending' } }">
          <el-icon><ChatLineRound /></el-icon>待受理咨询<b>{{ summary.data.pendingSupport }}</b>
        </RouterLink>
        <RouterLink :to="{ path: getDashboardActionRoute('order'), query: { status: '2' } }">
          <el-icon><RefreshLeft /></el-icon>待处理售后<b>{{ summary.data.pendingRefunds }}</b>
        </RouterLink>
        <RouterLink :to="{ path: getDashboardActionRoute('order'), query: { queue: 'unassigned' } }">
          <el-icon><Warning /></el-icon>订单归属异常<b>{{ summary.data.unassignedOrders }}</b>
        </RouterLink>
      </nav>
      <BusinessReview :key="reviewVersion" @details="(label, filters) => details.open(label, filters)" />
    </template>

    <div class="overview-grid">
      <DashboardPanel :report="trend" class="overview-trend">
        <template #actions>
          <el-select v-model="range" aria-label="销售时间范围" @change="trend.load">
            <el-option v-for="item in ranges" :key="item.key" :value="item.key" :label="item.label" />
          </el-select>
        </template>
        <div class="trend-totals">
          <strong>¥{{ money(rangeTotal) }}</strong>
          <span>{{ count(rangeOrders) }} 笔 · 按下单日</span>
          <el-button link type="primary" @click="daily = !daily">{{ daily ? '查看图表' : '每日明细' }}</el-button>
        </div>
        <div v-if="daily" class="daily-orders">
          <button v-for="(date, i) in trend.data.dates" :key="date" type="button" @click="openDay(date)">
            <span>{{ date }}</span><span>{{ trend.data.orderCounts[i] }} 笔</span><b>¥{{ money(trend.data.amounts[i]) }}</b>
          </button>
        </div>
        <div v-else ref="chartRoot" class="sales-chart" role="img" aria-label="每日销售额折线和成交笔数柱状图" />
      </DashboardPanel>

      <DashboardPanel :report="distribution">
        <template #actions><el-button link type="primary" @click="details.open('订单明细')">全部订单</el-button></template>
        <div class="status-breakdown">
          <div class="status-ring" :style="{ background: ring }" aria-hidden="true">
            <div><b>{{ count(distributionTotal) }}</b><span>订单</span></div>
          </div>
          <div class="status-list">
            <button v-for="item in distribution.data" :key="item.group" type="button" @click="details.open(item.name + '订单', { group: item.group })">
              <i :style="{ background: item.color }"></i>{{ item.name }}<b>{{ item.value }}</b>
            </button>
          </div>
        </div>
      </DashboardPanel>

      <DashboardPanel :report="recent">
        <template #actions><RouterLink :to="getDashboardActionRoute('order')">平台售后</RouterLink></template>
        <button v-for="item in recent.data" :key="item.orderNo" type="button" class="recent-order"
          @click="details.open('订单明细', { orderNo: item.orderNo })">
          <span><b>{{ item.orderNo }}</b><small>{{ item.createTime }}</small></span>
          <span><b>¥{{ money(item.payment) }}</b><small>{{ item.statusGroup === 'refunded' ? '已退款' : item.statusDesc }}</small></span>
        </button>
      </DashboardPanel>

      <DashboardPanel :report="hot">
        <template #actions><RouterLink :to="getDashboardActionRoute('product')">管理推荐</RouterLink></template>
        <RouterLink v-for="item in hot.data" :key="item.id" class="popular-product"
          :to="{ path: getDashboardActionRoute('product'), query: { name: item.name } }">
          <el-icon v-if="item.isBlindBox || item.mainImage?.endsWith('/blind_box_mystery.jpg')" class="gift-product"><Present /></el-icon>
          <el-image v-else :src="productImage(item.mainImage)" fit="contain"><template #error><el-icon><Goods /></el-icon></template></el-image>
          <span><b>{{ item.name }}</b><small>优先级 {{ item.recommendationRank ?? 0 }} · 库存 {{ item.stock }}</small></span>
          <strong>¥{{ money(item.price) }}</strong>
        </RouterLink>
      </DashboardPanel>

      <DashboardPanel :report="categories" class="overview-categories">
        <template #actions><span>按商品数排序 · 前 10 名</span></template>
        <div class="category-ranking">
          <RouterLink v-for="item in categories.data" :key="item.categoryId"
            :to="{ path: getDashboardActionRoute('product'), query: { categoryId: item.categoryId, category: item.categoryName } }">
            <span>{{ item.categoryName }}</span><b>{{ item.productCount }} 款</b>
            <i><em :style="{ width: item.productCount / categories.data[0].productCount * 100 + '%' }"></em></i>
          </RouterLink>
        </div>
      </DashboardPanel>
    </div>
    <OrderBreakdown ref="details" />
  </div>
</template>

<script setup>
import { computed, onActivated, onBeforeUnmount, onDeactivated, onMounted, reactive, ref, watch } from 'vue'
import { useResizeObserver } from '@vueuse/core'
import { useRouter } from 'vue-router'
import { Wallet, Tickets, Goods, Present, Shop, User, ChatLineRound, RefreshLeft, Warning, Refresh } from '@element-plus/icons-vue'
import echarts from '@/utils/echarts'
import useUserStore from '@/store/modules/user'
import {
  getStatistics, getSalesTrend, getHotProducts, getRecentOrders, getCategoryStats, getOrderStatusDistribution
} from '@/api/system/dashboard'
import { DashboardDataError, readDashboardArray, readDashboardObject, readDashboardSalesTrend } from '@/utils/dashboardData.mjs'
import { getDashboardActionRoute } from '@/utils/dashboardRoutes.mjs'
import DashboardPanel from './platform/DashboardPanel.vue'
import BusinessReview from './platform/BusinessReview.vue'
import OrderBreakdown from './platform/OrderBreakdown.vue'

const user = useUserStore()
const router = useRouter()
const navigate = action => router.push(getDashboardActionRoute(action))
const details = ref(null)
const reviewVersion = ref(0)
const today = ref('')
const range = ref('week')
const ranges = [{ key: 'week', label: '近 7 天' }, { key: 'month', label: '近 30 天' },
  { key: 'quarter', label: '近 90 天' }, { key: 'year', label: '近一年' }]
const daily = ref(false)
const count = value => Number(value).toLocaleString('zh-CN')
const money = value => Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const productImage = path => !path || /^https?:/.test(path) ? path : import.meta.env.VITE_APP_BASE_API + path
let active = false

function report(title, request, parse = readDashboardArray) {
  let version = 0
  const state = reactive({ title, data: null, loading: false, error: '', load })
  async function load() {
    const current = ++version
    state.loading = true
    state.error = ''
    try {
      const data = parse(await request(), title)
      if (current === version && active) state.data = data
    } catch (error) {
      if (current === version && active) state.error = error instanceof DashboardDataError ? error.message : title + '加载失败'
    } finally {
      if (current === version) state.loading = false
    }
  }
  return state
}
const summary = report('经营数据', getStatistics, readDashboardObject)
const trend = report('销售趋势', () => getSalesTrend(range.value), readDashboardSalesTrend)
const distribution = report('订单状态', getOrderStatusDistribution)
const recent = report('最近订单', () => getRecentOrders(5))
const hot = report('热门商品', () => getHotProducts(5))
const categories = report('商品分类', getCategoryStats)
const reports = [summary, trend, distribution, recent, hot, categories]
const updating = computed(() => reports.some(item => item.loading))
function reload() {
  reviewVersion.value++
  today.value = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' })
  reports.forEach(item => item.load())
}
const sum = values => (values || []).reduce((total, n) => total + Number(n), 0)
const rangeTotal = computed(() => sum(trend.data?.amounts))
const rangeOrders = computed(() => sum(trend.data?.orderCounts))
const distributionTotal = computed(() => sum(distribution.data?.map(item => item.value)))
const ring = computed(() => {
  if (!distributionTotal.value) return 'var(--shop-line)'
  let end = 0
  const arcs = distribution.data.map(item => {
    const start = end
    end += item.value / distributionTotal.value * 100
    return item.color + ' ' + start + '% ' + end + '%'
  })
  return 'conic-gradient(' + arcs.join(',') + ')'
})

const chartRoot = ref(null)
let chart
function openDay(day) {
  details.value.open(day + ' 销售明细', { group: 'sales', day })
}
function renderChart() {
  if (!chartRoot.value || !trend.data) {
    chart?.dispose()
    chart = null
    return
  }
  if (!chart) {
    chart = echarts.init(chartRoot.value)
    chart.on('click', item => openDay(item.name))
  }
  chart.setOption({
    animation: !window.matchMedia('(prefers-reduced-motion: reduce)').matches,
    animationDuration: 420,
    color: ['#3154c9', '#86caca'],
    tooltip: { trigger: 'axis', confine: true },
    legend: { top: 0, right: 0, itemWidth: 14, itemHeight: 9 },
    grid: { left: 2, right: 4, top: 48, bottom: 4, containLabel: true },
    xAxis: { type: 'category', data: trend.data.dates, axisLabel: { formatter: date => date.slice(5) } },
    yAxis: [
      { type: 'value', minInterval: 1, splitLine: { lineStyle: { color: '#e8edf6' } } },
      { type: 'value', minInterval: 1, splitLine: { show: false } }
    ],
    series: [
      { name: '销售额（元）', type: 'line', data: trend.data.amounts, smooth: 0.18, symbolSize: 7,
        lineStyle: { width: 3 }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#3154c940' }, { offset: 1, color: '#3154c902' }
        ]) } },
      { name: '订单（笔）', type: 'bar', data: trend.data.orderCounts, yAxisIndex: 1, barMaxWidth: 24,
        itemStyle: { borderRadius: [5, 5, 0, 0] } }
    ]
  })
}
watch([chartRoot, () => trend.data], renderChart, { flush: 'post' })
useResizeObserver(chartRoot, () => chart?.resize())
function activate() {
  if (active) return
  active = true
  reload()
}
onMounted(activate)
onActivated(activate)
onDeactivated(() => { active = false })
onBeforeUnmount(() => {
  active = false
  chart?.dispose()
})
</script>

<style scoped>
.dashboard-container { padding: var(--platform-gap); display: grid; grid-template-columns: minmax(0, 1fr); gap: var(--platform-gap); }
.overview-heading, .overview-queue, .overview-queue a, .overview-metrics span, .trend-totals, .status-breakdown, .status-list button,
.recent-order, .popular-product, .daily-orders button { display: flex; align-items: center; gap: 10px; }
.dashboard-container button:not(.el-button) { color: inherit; font: inherit; text-align: left; border: 0; background: transparent; cursor: pointer; }
.overview-heading { justify-content: space-between; }
.overview-heading h1 { font-weight: 700; font-size: clamp(23px, 2.3vw, 30px); letter-spacing: -.5px; margin: 0; }
.overview-heading p { margin: 3px 0 0; color: var(--shop-muted); font-size: 13px; overflow-wrap: anywhere; }
.overview-error { color: #b42318; background: #fff3eb; border-radius: 12px; padding: 12px; }
.overview-metrics { display: grid; grid-template-columns: minmax(0, 1.44fr) repeat(4, minmax(0, 1fr)); gap: 14px; }
.overview-metrics button:not(.el-button) {
  min-width: 0;
  display: grid;
  gap: 5px;
  align-content: center;
  background: white;
  border-radius: 16px;
  padding: clamp(14px, 1.5vw, 22px);
  box-shadow: var(--shop-shadow);
  border: 1px solid var(--shop-line);
  transition: transform .18s, box-shadow .18s;
}
.overview-metrics button:not(.el-button):hover { transform: translateY(-3px); box-shadow: 0 9px 22px #203f8315; }
.overview-metrics span, .overview-metrics small, .trend-totals span, .overview-categories :deep(header span) { color: var(--shop-muted); font-size: 13px; }
.overview-metrics span { gap: 6px; font-weight: 550; }
.overview-metrics .el-icon { color: var(--shop-accent); font-size: 17px; }
.overview-metrics strong { font-size: clamp(23px, 2.2vw, 32px); letter-spacing: -.7px; overflow-wrap: anywhere; }
.overview-metrics button.revenue {
  color: white;
  border: 0;
  background: radial-gradient(ellipse at 104% -40%, #7099fa, transparent 66%), linear-gradient(142deg, #203fa0, #315bcb);
}
.revenue :is(span,small,.el-icon) { color: #edf2ff; }
.revenue small { font-size: 12px; }
.overview-queue a, .overview-metrics small { line-height: 1.5; }
.overview-queue { flex-wrap: wrap; background: white; border-radius: 14px; padding: 10px 16px; border: 1px solid var(--shop-line); }
.overview-queue h2 { margin: 0 16px 0 0; font-size: 16px; }
.overview-queue a { color: var(--shop-ink); padding: 8px 14px; border-radius: 9px; flex: 1; white-space: nowrap; }
.overview-queue .el-icon { color: var(--shop-accent); font-size: 18px; }
.overview-queue b { margin-left: auto; color: var(--shop-accent-strong); font-size: 16px; }
.overview-grid { display: grid; grid-template-columns: minmax(0, 1.32fr) minmax(0, 1fr); gap: var(--platform-gap); }
.overview-grid :deep(header a) { color: var(--shop-accent); font-weight: 550; }
.overview-trend .el-select { width: 118px; }
.trend-totals { flex-wrap: wrap; gap: 6px 12px; }
.trend-totals strong { font-size: 21px; }
.trend-totals .el-button { margin-left: auto; padding: 4px; }
.sales-chart, .daily-orders { height: 236px; margin-top: 10px; }
.daily-orders { overflow: auto; }
.daily-orders button, .status-list button { justify-content: space-between; border-radius: 8px; width: 100%; padding: 8px; }
.status-breakdown { gap: clamp(10px, 1.6vw, 30px); }
.status-ring {
  position: relative;
  flex: 0 0 41%;
  aspect-ratio: 1;
  border-radius: 50%;
  animation: var(--shop-enter);
}
.status-ring > div { position: absolute; inset: 13%; border-radius: 50%; background: white; display: grid; justify-items: center; align-content: center; }
.status-ring b { font-size: clamp(20px, 2vw, 30px); }
.status-ring span { font-size: 13px; color: var(--shop-muted); }
.status-list { flex: 1; min-width: 0; }
.status-list button { padding: 9px 6px; color: var(--shop-muted); }
.status-list i { width: 9px; height: 9px; border-radius: 50%; }
.status-list b { margin-left: auto; }
.recent-order, .popular-product { width: 100%; min-width: 0; border-radius: 10px; padding: 10px 6px; min-height: 66px; }
.recent-order { justify-content: space-between; }
.recent-order span:last-child { text-align: right; }
.recent-order b { font-size: 14px; overflow-wrap: anywhere; }
.recent-order small, .popular-product small { display: block; color: var(--shop-muted); font-size: 12px; margin-top: 3px; }
.popular-product .gift-product { font-size: 25px; color: var(--shop-accent); }
.popular-product .gift-product, .popular-product .el-image { flex: 0 0 46px; height: 46px; background: var(--shop-page); border-radius: 9px; }
.popular-product span { min-width: 0; }
.popular-product b, .popular-product small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.popular-product strong { margin-left: auto; font-size: 13px; }
.overview-categories { grid-column: 1 / -1; }
.category-ranking { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 6px 30px; }
.category-ranking a { padding: 8px; display: grid; grid-template-columns: 1fr auto; gap: 7px; border-radius: 8px; }
.category-ranking span { overflow-wrap: anywhere; }
.category-ranking i { grid-column: 1 / -1; border-radius: 5px; background: var(--shop-page); height: 7px; }
.category-ranking em { display: block; height: 100%; border-radius: inherit; background: #5175d7; transition: width .3s; }
.overview-queue a:hover, .status-list button:not(.el-button):hover, .daily-orders button:not(.el-button):hover,
.dashboard-container .recent-order:not(.el-button):hover, .popular-product:hover, .category-ranking a:hover { background: var(--shop-accent-soft); }
@media (max-width: 1140px) {
  .overview-metrics { gap: 10px; }
  .overview-grid { grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr); }
}
@media (max-width: 860px), (min-width: 993px) and (max-width: 1070px) {
  .overview-grid { grid-template-columns: minmax(0, 1fr); }
  .overview-metrics { grid-template-columns: repeat(4, minmax(0, 1fr)); }
  .overview-metrics .revenue { grid-column: 1 / -1; }
  .status-ring { flex-basis: min(42%, 180px); }
}
@media (max-width: 600px) {
  .overview-metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .overview-metrics button:not(.el-button) { gap: 2px; border-radius: 12px; padding: 12px 14px; }
  .overview-queue { display: grid; gap: 3px; }
  .overview-queue a { padding-inline: 4px; }
  .trend-totals { gap: 4px 8px; }
  .category-ranking { grid-template-columns: minmax(0, 1fr); }
  .recent-order, .popular-product { padding-inline: 0; gap: 6px; }
  .recent-order b { font-size: 13px; }
  .overview-heading > div { min-width: 0; }
}
</style>
