<template>
  <div class="favorite-shops">
    <!-- 页面头部 -->
    <div class="collection-summary">
      <span v-if="!loading && !loadError" class="count" role="status">共关注 {{ favoriteList.length }} 家店铺</span>
    </div>

    <!-- 店铺列表 -->
    <div class="shops-container" v-loading="loading">
      <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
        <template #default><el-button link type="primary" :disabled="loading" @click="loadFavorites">重试</el-button></template>
      </el-alert>
      <div v-if="!loading && !loadError && favoriteList.length === 0" class="empty-state">
        <el-empty description="暂无关注的店铺">
          <el-button type="primary" @click="goShopping">去逛逛</el-button>
        </el-empty>
      </div>

      <div v-if="favoriteList.length > 0" class="shop-list">
        <article v-for="item in favoriteList" :key="item.favoriteId" class="shop-card">
          <router-link class="shop-card-link" :to="{ path: '/shop', query: { id: item.targetId } }"
            :aria-label="`查看店铺：${item.shopName || '未知店铺'}`">
            <div class="shop-logo">
              <img loading="lazy" :src="getShopLogoUrl(item.shopLogo)" :alt="item.shopName" @error="handleLogoError" />
            </div>
            <div class="shop-info">
              <div class="shop-name">{{ item.shopName || '未知店铺' }}</div>
              <div class="shop-meta">
                <span class="followers">
                  <el-icon>
                    <User />
                  </el-icon>
                  {{ formatNumber(item.shopFollowers) }} 粉丝
                </span>
                <span class="rating" v-if="item.shopRating != null">
                  <el-icon>
                    <Star />
                  </el-icon>
                  {{ item.shopRating }}
                </span>
              </div>
              <div class="favorite-time">
                关注于 {{ formatTime(item.createTime) }}
              </div>
            </div>
          </router-link>
          <div class="shop-actions">
            <el-button plain :loading="removingFavoriteIds.has(item.favoriteId)"
              :disabled="removingFavoriteIds.has(item.favoriteId)" @click="handleRemoveFavorite(item)">
              取消关注
            </el-button>
            <el-button type="primary" @click="goShopDetail(item.targetId)">
              进入店铺
            </el-button>
          </div>
        </article>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useListReturn } from '@/composables/useListReturn.mjs'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, Star } from '@element-plus/icons-vue'
import { getMyShopFavorites, removeFavorite } from '@/api/system/favorite'
import { DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'

const router = useRouter()
const { restoreScroll } = useListReturn()

// 响应式数据
const loading = ref(false)
const loadError = ref('')
const favoriteList = ref([])
const removingFavoriteIds = ref(new Set())
let favoritesRequestId = 0

// 加载收藏列表
const loadFavorites = async () => {
  const requestId = ++favoritesRequestId
  loading.value = true
  loadError.value = ''
  try {
    const res = await getMyShopFavorites()
    if (requestId !== favoritesRequestId) return
    if (res.code !== 200 || !Array.isArray(res.data)) throw new Error(res.msg || '关注数据格式异常')
    favoriteList.value = res.data
  } catch (e) {
    if (requestId === favoritesRequestId) {
      console.error('加载收藏列表失败', e)
      loadError.value = '关注店铺列表加载失败，请重试'
    }
  } finally {
    if (requestId === favoritesRequestId) loading.value = false
  }
}

// 取消关注
const handleRemoveFavorite = async (item) => {
  if (removingFavoriteIds.value.has(item.favoriteId)) return
  removingFavoriteIds.value.add(item.favoriteId)
  try {
    await ElMessageBox.confirm('确定要取消关注该店铺吗？', '取消关注', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const res = await removeFavorite(2, item.targetId) // 2表示店铺
    if (res.code === 200) {
      ElMessage.success('已取消关注')
      // 从列表中移除
      favoriteList.value = favoriteList.value.filter(f => f.favoriteId !== item.favoriteId)
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') console.error('取消关注失败', e)
  } finally {
    removingFavoriteIds.value.delete(item.favoriteId)
  }
}

// 获取店铺Logo URL
const getShopLogoUrl = (logo) => {
  return logo ? getProductImageUrl(logo) : DEFAULT_SHOP_IMAGE
}

// Logo加载失败处理
const handleLogoError = (event) => handleImageError(event, DEFAULT_SHOP_IMAGE)

// 格式化数字
const formatNumber = (num) => {
  if (!num) return 0
  if (num >= 10000) {
    return (num / 10000).toFixed(1) + '万'
  }
  return num
}

// 格式化时间
const formatTime = (time) => {
  if (!time) return ''
  const date = new Date(time)
  return Number.isFinite(date.getTime()) ? date.toLocaleDateString('zh-CN') : '时间未知'
}

// 跳转店铺详情
const goShopDetail = (shopId) => {
  router.push({
    path: '/shop',
    query: { id: shopId }
  })
}

// 去购物
const goShopping = () => {
  router.push('/search?type=shop')
}

onMounted(async () => {
  await loadFavorites()
  await restoreScroll()
})

onBeforeUnmount(() => {
  favoritesRequestId++
})
</script>

<style scoped>
.shop-list { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: var(--market-gap); }
.shop-card { display: flex; flex-direction: column; gap: 18px; background: white; border: 1px solid var(--shop-line); border-radius: var(--shop-radius); padding: clamp(16px,2.3cqi,24px); transition: border-color .2s, box-shadow .2s; }
.shop-card-link { display: flex; align-items: center; gap: 16px; min-width: 0; }
.shop-logo { width: clamp(62px,9cqi,88px); aspect-ratio: 1; flex: none; border: 1px solid var(--shop-line); border-radius: 16px; overflow: hidden; }
.shop-logo img { display: block; width: 100%; height: 100%; object-fit: contain; transition: transform .3s var(--shop-ease); }
.shop-info { min-width: 0; overflow-wrap: anywhere; }
.shop-name { font-size: 17px; color: var(--shop-ink); font-weight: 650; }
.shop-meta, .shop-meta span, .shop-actions { display: flex; flex-wrap: wrap; align-items: center; }
.shop-meta { margin: 6px 0; gap: 14px; font-size: 13px; }
.shop-meta span { gap: 4px; }
.rating { color: var(--shop-accent-strong); }
.favorite-time { color: var(--shop-muted); font-size: 12px; }
.shop-actions { margin-top: auto; gap: 10px; padding-top: 16px; border-top: 1px solid var(--shop-line); justify-content: flex-end; }
.shop-actions .el-button { margin: 0; height: 38px; }
@media (hover:hover) {
  .shop-card:hover { border-color: var(--shop-accent-line); box-shadow: var(--shop-shadow); }
  .shop-card-link:hover img { transform: scale(1.05); }
}
@container (max-width: 680px) {
  .shop-list { grid-template-columns: 100%; }
  .shop-actions .el-button { flex: 1; }
}
</style>
