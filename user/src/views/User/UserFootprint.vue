<template>
  <div class="user-footprint">
    <div class="filter-tabs">
      <el-radio-group v-model="activeFilter" aria-label="足迹类型" @change="handleFilterChange">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button value="shop">店铺</el-radio-button>
        <el-radio-button value="product">商品</el-radio-button>
      </el-radio-group>
      <span v-if="!loading && !loadError" class="filter-stats" role="status">共 {{ totalCount }} 条记录</span>
      <el-button type="danger" link :disabled="!footprints.length || clearingFootprints || loading || loadingMore || deletingFootprintIds.size > 0"
        :loading="clearingFootprints" @click="handleClearAll">清空全部足迹</el-button>
    </div>

    <!-- 足迹列表 -->
    <div class="footprint-list" v-loading="loading">
      <el-alert v-if="loadError && !loadMoreError" :title="loadError" type="error" :closable="false" show-icon>
        <template #default><el-button link type="primary" :disabled="loading" @click="loadFootprints(true)">重试</el-button></template>
      </el-alert>
      <!-- 先检查 footprints 是否存在且有数据 -->
      <div v-if="filteredFootprints && filteredFootprints.length > 0" class="footprint-container">
        <!-- 再检查 groupedFootprints 是否存在且有数据 -->
        <template v-if="groupedFootprints && Object.keys(groupedFootprints).length > 0">
          <div v-for="(group, date) in groupedFootprints" :key="date" class="footprint-group">
            <div class="group-header">
              <div class="group-date">{{ formatDate(date) }}</div>
              <div class="group-count">共 {{ group.length }} 条记录</div>
            </div>
            <div class="footprint-items">
              <div v-for="item in group" :key="item.id" class="footprint-item"
                :class="{ 'shop-item': item.targetType === 2, 'product-item': item.targetType === 1 }">
                <!-- 图片区域 -->
                <div class="item-image" role="button" tabindex="0" :aria-label="`查看足迹：${item.targetName || '商品或店铺'}`"
                  @click="handleItemClick(item)" @keydown.enter.prevent="handleItemClick(item)"
                  @keydown.space.prevent="handleItemClick(item)">
                  <img loading="lazy" :src="getProductImageUrl(item.targetImage)" :alt="item.targetName || '浏览记录图片'" @error="handleImageError">
                  <!-- 类型标签 -->
                  <div class="type-badge" :class="getTypeBadgeClass(item.targetType)">
                    {{ getTypeText(item.targetType) }}
                  </div>
                </div>

                <!-- 信息区域 -->
                <div class="item-info">
                  <button type="button" class="item-title" :aria-label="`查看足迹：${item.targetName || '商品或店铺'}`" @click="handleItemClick(item)">
                    {{ item.targetName }}
                  </button>
                  <div class="item-meta">
                    <span class="item-time">{{ formatTime(item.lastBrowseTime) }}</span>
                    <span class="item-count">浏览 {{ item.browseCount }} 次</span>
                  </div>
                  <div v-if="item.price && item.targetType === 1" class="item-price">
                    ¥{{ formatPrice(item.price) }}
                  </div>
                  <div v-if="item.targetType === 2" class="shop-info">
                      <span class="follower-count" v-if="item.followerCount">{{ item.followerCount }} 人关注</span>
                  </div>
                </div>

                <!-- 操作区域 -->
                <div class="item-actions">
                  <el-button text :loading="deletingFootprintIds.has(item.id)"
                    :disabled="deletingFootprintIds.has(item.id)" @click="handleDelete(item.id)">
                    删除
                  </el-button>
                  <el-button v-if="item.targetType === 1" type="primary" plain
                    :loading="cartActionIds.has(item.id)" :disabled="cartActionIds.has(item.id)"
                    @click="handleAddToCart(item)">
                    加入购物车
                  </el-button>
                  <el-button v-if="item.targetType === 2" type="primary" plain
                    :loading="followActionIds.has(item.id)" :disabled="followActionIds.has(item.id)"
                    @click="handleFollowShop(item)">
                    关注店铺
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </template>
        <div v-else class="no-data">
          <p>暂无分组数据</p>
        </div>
      </div>

      <!-- 空状态 -->
      <div v-else-if="!loading && !loadError" class="empty-state">
        <el-empty :description="getEmptyDescription()">
          <el-button type="primary" @click="handleEmptyAction">
            {{ getEmptyButtonText() }}
          </el-button>
        </el-empty>
      </div>

      <!-- 加载更多提示 -->
      <div v-if="hasMore && displayedFootprints.length > 0" class="load-more-tip">
        <span v-if="loadingMore">加载中...</span>
        <el-button v-else-if="!loadMoreError" link type="primary" @click="loadMore">加载更多足迹</el-button>
      </div>
      <div v-if="!hasMore && displayedFootprints.length > 0" class="no-more-tip">
        已加载全部
      </div>
      <div v-if="loadError && loadMoreError" class="load-more-tip" role="alert">
        <span>{{ loadError }}</span>
        <el-button link type="primary" :disabled="loadingMore" @click="loadFootprints(false)">重试加载更多</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, onBeforeUnmount } from 'vue'
import { useListReturn } from '@/composables/useListReturn.mjs'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { listFootprintByUser, deleteFootprint, clearFootprint } from '@/api/system/footprint'
import { addCart } from '@/api/system/cart'
import { addFavorite, checkFavorite } from '@/api/system/favorite'
import { formatProductPrice } from '@/utils/productDetail.mjs'

const router = useRouter()
const store = useStore()
const loading = ref(false)
const loadError = ref('')
const loadMoreError = ref(false)
const footprints = ref([])
const deletingFootprintIds = ref(new Set())
const cartActionIds = ref(new Set())
const followActionIds = ref(new Set())
const clearingFootprints = ref(false)
const { saved, restoreScroll, container: scrollContainer } = useListReturn(() => ({
  filter: activeFilter.value,
  nextPage: pageNum.value
}))
const activeFilter = ref(saved?.filter || 'all')

// 懒加载相关
const pageSize = 10
const loadingMore = ref(false)
const pageNum = ref(1)
const totalCount = ref(0)
let footprintRequestId = 0

// 处理足迹项点击
const handleItemClick = (item) => {
  if (item.targetType === 1) { // 商品
    router.push({
      path: '/product/detail',
      query: { id: item.targetId }
    })
  } else if (item.targetType === 2) { // 店铺
    router.push({
      path: '/shop',
      query: { id: item.targetId }
    })
  }
}

// 筛选后的足迹数据
const filteredFootprints = computed(() => {
  return footprints.value
})

// 当前已从服务端分页加载的足迹
const displayedFootprints = computed(() => {
  return filteredFootprints.value
})

// 是否还有更多
const hasMore = computed(() => {
  return footprints.value.length < totalCount.value
})

// 加载更多
const loadMore = () => {
  if (loadingMore.value || loading.value || !hasMore.value) return
  loadFootprints(false)
}

// 滚动加载更多（监听父容器 .user-content 的滚动事件）
const handleScroll = () => {
  if (!scrollContainer || !scrollContainer.value) return

  const { scrollTop, scrollHeight, clientHeight } = scrollContainer.value

  // 距离底部 200px 时加载更多
  if (scrollHeight - scrollTop - clientHeight < 200 && !loadMoreError.value) {
    loadMore()
  }
}

// 按日期分组（使用懒加载后的数据）
const groupedFootprints = computed(() => {
  if (!displayedFootprints.value || displayedFootprints.value.length === 0) {
    return {}
  }

  const groups = {}

  displayedFootprints.value.forEach(item => {
    if (!item || !item.lastBrowseTime) {
      return
    }

    try {
      const timestamp = new Date(item.lastBrowseTime)
      if (!Number.isFinite(timestamp.getTime())) return
      const date = timestamp.toDateString()

      if (!groups[date]) {
        groups[date] = []
      }
      groups[date].push(item)
    } catch {
      // 无效日期不加入分组，保留其它可显示的记录。
    }
  })

  return groups
})

// 处理筛选变化
const handleFilterChange = () => {
  scrollContainer.value.scrollTop = 0
  loadFootprints(true)
}

// 获取类型徽章样式
const getTypeBadgeClass = (type) => {
  const classMap = {
    1: 'product-badge',
    2: 'shop-badge',
    3: 'activity-badge'
  }
  return classMap[type] || 'default-badge'
}

// 空状态描述
const getEmptyDescription = () => {
  const map = {
    all: '暂无浏览足迹',
    shop: '暂无店铺浏览记录',
    product: '暂无商品浏览记录'
  }
  return map[activeFilter.value] || '暂无数据'
}

// 空状态按钮文字
const getEmptyButtonText = () => {
  const map = {
    all: '去首页逛逛',
    shop: '浏览热门店铺',
    product: '发现热门商品'
  }
  return map[activeFilter.value] || '去首页逛逛'
}

// 空状态按钮动作
const handleEmptyAction = () => {
  if (activeFilter.value === 'shop') {
    router.push('/search?type=shop')
  } else if (activeFilter.value === 'product') {
    router.push('/products')
  } else {
    router.push('/')
  }
}

// 加入购物车
const handleAddToCart = async (item) => {
  if (item.targetType !== 1 || cartActionIds.value.has(item.id)) return
  cartActionIds.value.add(item.id)

  try {
    const cartData = {
      productId: item.targetId,
      productName: item.targetName,
      productMainImage: item.targetImage,
      quantity: 1,
      productUnitPrice: item.price || 0,
      selected: 1
    }

    const response = await addCart(cartData)
    if (response.code === 200) {
      ElMessage.success('已加入购物车')
    } else {
      ElMessage.error(response.msg || '加入购物车失败')
    }
  } catch (error) {
    console.error('加入购物车失败:', error)
    ElMessage.error('加入购物车失败')
  } finally {
    cartActionIds.value.delete(item.id)
  }
}

// 关注店铺
const handleFollowShop = async (item) => {
  if (item.targetType !== 2 || followActionIds.value.has(item.id)) return
  followActionIds.value.add(item.id)
  try {
    const status = await checkFavorite(2, item.targetId)
    if (status.code !== 200) {
      throw new Error(status.msg || '暂时无法确认店铺关注状态，请稍后重试')
    }
    if (status.data === true || status.data?.isFavorite) {
      ElMessage.info('已经关注过该店铺')
      return
    }
    const response = await addFavorite(2, item.targetId)
    if (response.code !== 200) throw new Error(response.msg || '关注失败')
    ElMessage.success('已关注店铺')
  } catch (error) {
    ElMessage.error(error.message || '关注店铺失败')
  } finally {
    followActionIds.value.delete(item.id)
  }
}

// 其他辅助函数保持不变
const formatDate = (dateString) => {
  try {
    const date = new Date(dateString)
    if (!Number.isFinite(date.getTime())) return '日期未知'
    const today = new Date()
    const yesterday = new Date(today)
    yesterday.setDate(yesterday.getDate() - 1)

    if (date.toDateString() === today.toDateString()) {
      return '今天'
    } else if (date.toDateString() === yesterday.toDateString()) {
      return '昨天'
    } else {
      return `${date.getMonth() + 1}月${date.getDate()}日`
    }
  } catch (error) {
    console.error('格式化日期出错:', error)
    return dateString
  }
}

const formatTime = (timeString) => {
  try {
    const date = new Date(timeString)
    if (!Number.isFinite(date.getTime())) return '时间未知'
    return `${date.getHours().toString().padStart(2, '0')}:${date.getMinutes().toString().padStart(2, '0')}`
  } catch (error) {
    console.error('格式化时间出错:', error)
    return timeString
  }
}

const formatPrice = formatProductPrice

const getTypeText = (type) => {
  const typeMap = {
    1: '商品',
    2: '店铺',
    3: '活动'
  }
  return typeMap[type] || '未知'
}

// 加载足迹数据
const loadFootprints = async (reset = true) => {
  const userId = store.state.user?.userId

  if (!userId) {
    ElMessage.warning('请先登录')
    router.push('/login')
    return
  }

  if (reset) {
    pageNum.value = 1
    totalCount.value = 0
    footprints.value = []
    loading.value = true
    loadMoreError.value = false
  } else {
    loadingMore.value = true
  }
  loadError.value = ''
  const requestId = ++footprintRequestId
  const requestedPageNum = pageNum.value
  try {
    const targetType = activeFilter.value === 'shop' ? 2 : activeFilter.value === 'product' ? 1 : undefined
    const response = await listFootprintByUser({
      pageNum: requestedPageNum,
      pageSize,
      targetType
    })
    if (requestId !== footprintRequestId) return
    if (response.code === 200 && Array.isArray(response.rows)) {
      const rows = response.rows
      footprints.value = reset ? rows : footprints.value.concat(rows)
      totalCount.value = Number(response.total) || 0
      pageNum.value += 1
      return rows.length > 0
    } else {
      loadMoreError.value = !reset
      loadError.value = response.msg || '足迹数据格式异常，请重试'
    }
  } catch (error) {
    if (requestId !== footprintRequestId) return
    console.error('加载足迹数据失败:', error)
    loadMoreError.value = !reset
    loadError.value = reset ? '足迹加载失败，请重试' : '更多足迹加载失败，请重试'
  } finally {
    if (requestId === footprintRequestId) {
      loading.value = false
      loadingMore.value = false
    }
  }
}

// 删除单个足迹
const handleDelete = async (footprintId) => {
  if (clearingFootprints.value || deletingFootprintIds.value.has(footprintId)) return
  deletingFootprintIds.value.add(footprintId)
  try {
    await ElMessageBox.confirm('确定要删除这条足迹吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const response = await deleteFootprint(footprintId)
    if (response.code === 200) {
      ElMessage.success('删除成功')
      // 重新加载数据
      await loadFootprints()
    } else {
      ElMessage.error(response.msg || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      console.error('删除足迹失败:', error)
      ElMessage.error('删除失败')
    }
  } finally {
    deletingFootprintIds.value.delete(footprintId)
  }
}

// 清空全部足迹
const handleClearAll = async () => {
  if (clearingFootprints.value || loading.value || loadingMore.value || deletingFootprintIds.value.size > 0) return
  clearingFootprints.value = true
  try {
    await ElMessageBox.confirm('确定要清空所有足迹吗？此操作不可恢复', '警告', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const userId = store.state.user?.userId
    if (!userId) {
      ElMessage.warning('用户未登录')
      return
    }

    const response = await clearFootprint()
    if (response.code === 200) {
      ElMessage.success('清空成功')
      footprints.value = []
      totalCount.value = 0
      loadError.value = ''
      loadMoreError.value = false
    } else {
      ElMessage.error(response.msg || '清空失败')
    }
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      console.error('清空足迹失败:', error)
      ElMessage.error('清空失败')
    }
  } finally {
    clearingFootprints.value = false
  }
}

onMounted(async () => {
  scrollContainer.value.addEventListener('scroll', handleScroll)
  if (!await loadFootprints()) return
  // 返回深层记录时先补齐原页，防止滚动位置被首屏高度截断。
  while (saved?.filter === activeFilter.value && pageNum.value < saved.nextPage && hasMore.value) {
    if (!await loadFootprints(false)) return
  }
  if (saved?.filter === activeFilter.value) await restoreScroll()
})

onBeforeUnmount(() => {
  footprintRequestId++
  scrollContainer.value?.removeEventListener('scroll', handleScroll)
})
</script>

<style scoped>
.filter-tabs, .group-header, .item-meta, .item-actions { display: flex; gap: 12px; align-items: center; flex-wrap: wrap; }
.filter-tabs { border-radius: 14px; padding: 14px 18px; background: white; border: 1px solid var(--shop-line); }
.filter-tabs .el-button { margin-left: auto; min-height: 36px; }
.filter-tabs :deep(.el-radio-button__inner) { padding: 10px 18px; }
.filter-stats, .group-count, .item-meta, .shop-info, .load-more-tip, .no-more-tip { color: var(--shop-muted); font-size: 13px; }
.footprint-list { min-height: 160px; }
.group-header { margin: 22px 0 12px; }
.group-date { font-size: 17px; font-weight: 650; }
.footprint-items { display: grid; gap: 10px; }
.footprint-item {
  display: grid; grid-template-columns: 94px minmax(0,1fr) auto; gap: 18px; align-items: center;
  padding: 14px; background: white; border: 1px solid var(--shop-line); border-radius: var(--shop-radius);
  transition: border-color .2s, box-shadow .2s;
}
.item-image { position: relative; background: var(--shop-page); border-radius: 10px; aspect-ratio: 1; overflow: hidden; cursor: pointer; }
.item-image img { width: 100%; height: 100%; object-fit: contain; mix-blend-mode: multiply; padding: 6px; transition: transform .28s var(--shop-ease); }
.type-badge { position: absolute; left: 0; bottom: 0; padding: 2px 8px; font-size: 11px; background: #343740e6; color: white; border-top-right-radius: 9px; }
.shop-badge { background: #146553; }
.item-title {
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere;
  text-align: left; font: 600 15px/1.55 var(--shop-font); cursor: pointer; padding: 0; background: none; color: var(--shop-ink); border: 0;
}
.item-meta { margin: 6px 0; }
.item-price { font-size: 18px; color: var(--shop-accent); font-weight: 700; }
.item-actions .el-button { margin-left: 0; min-height: 38px; }
.load-more-tip, .no-more-tip { padding: 18px; text-align: center; }
@media (hover:hover) {
  .footprint-item:hover { border-color: var(--shop-accent-line); box-shadow: var(--shop-shadow); }
  .item-image:hover img { transform: scale(1.05); }
  .item-title:hover { color: var(--shop-accent); }
}
@container (max-width: 640px) {
  .filter-tabs { padding: 10px 12px; gap: 8px; }
  .filter-tabs :deep(.el-radio-button__inner) { padding-inline: 12px; }
  .filter-stats { display: none; }
  .footprint-item { grid-template-columns: 80px minmax(0,1fr); gap: 8px 12px; padding: 12px; }
  .item-actions { grid-column: 1/-1; gap: 6px; justify-content: flex-end; }
  .item-actions .el-button { min-height: 36px; }
  .item-title { font-size: 14px; }
  .item-meta { font-size: 12px; margin: 3px 0; gap: 4px 8px; }
  .item-price { font-size: 16px; }
}
</style>
