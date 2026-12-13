<template>
  <div class="user-reviews">
    <div v-if="!loading && !loadError" class="collection-summary" role="status">共 {{ total }} 条评价</div>
    <div v-if="loading" class="loading-container">
      <el-icon class="loading-icon">
        <Loading />
      </el-icon>
      <span>加载中...</span>
    </div>

    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
      <template #default>
        <el-button link type="primary" :disabled="loading" @click="fetchReviews">重试</el-button>
      </template>
    </el-alert>

    <!-- 空状态 -->
    <div v-if="!loading && !loadError && reviews.length === 0" class="empty-container">
      <el-empty description="暂无评价记录">
        <el-button type="primary" @click="goShopping">去购物</el-button>
      </el-empty>
    </div>

    <!-- 评价列表 -->
    <div v-if="!loading && reviews.length > 0" class="reviews-list">
      <div v-for="review in reviews" :key="review.commentId" class="review-card">
        <!-- 商品信息 -->
        <router-link class="product-info" :to="{ path: '/product/detail', query: { id: review.productId } }" :aria-label="`查看商品：${review.productName || '商品'}`">
          <img :src="getImageUrl(review.productImage)" :alt="`${review.productName || '商品'}图片`" class="product-image" @error="handleImageError" />
          <div class="review-product-copy">
            <div class="product-name">{{ review.productName || '商品' }}</div>
            <div class="product-price">{{ formatPrice(review.productPrice) }}</div>
          </div>
        </router-link>

        <!-- 评价内容 -->
        <div class="review-content">
          <div class="review-header">
            <div class="rating" :aria-label="`评分 ${review.score} 星`">
              <span v-for="n in 5" :key="n" class="star" aria-hidden="true" :class="{ active: n <= review.score }">★</span>
              <span class="score-text">{{ getScoreText(review.score) }}</span>
            </div>
            <div class="review-time">{{ formatTime(review.createTime) }}</div>
          </div>

          <div class="review-text">{{ review.content }}</div>

          <!-- 评价图片 -->
          <div v-if="review.images && review.images.length > 0" class="review-images">
            <el-image v-for="(img, index) in parseImages(review.images)" :key="index" :src="getImageUrl(img)"
              :preview-src-list="parseImages(review.images).map(i => getImageUrl(i))" :initial-index="index" fit="cover"
              class="review-image" preview-teleported />
          </div>

          <!-- 商家回复 -->
          <div v-if="review.replyContent" class="merchant-reply">
            <div class="reply-label">商家回复：</div>
            <div class="reply-text">{{ review.replyContent }}</div>
          </div>

          <!-- 操作按钮 -->
          <div class="review-actions">
            <span class="like-count">
              <el-icon>
                <Pointer />
              </el-icon>
              {{ review.likeCount || 0 }} 人觉得有用
            </span>
            <el-popconfirm title="确定要删除这条评价吗？" @confirm="handleDelete(review.commentId)">
              <template #reference>
                <el-button type="danger" link size="small"
                  :loading="deletingCommentIds.has(review.commentId)"
                  :disabled="deletingCommentIds.has(review.commentId)">删除</el-button>
              </template>
            </el-popconfirm>
          </div>
        </div>
      </div>

      <!-- 分页 -->
      <div v-if="total > 10" class="pagination-container">
        <el-pagination v-model:current-page="queryParams.pageNum" v-model:page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50]" :total="total" size="small" :pager-count="5" layout="sizes, prev, pager, next"
          @size-change="handleSizeChange" @current-change="handleCurrentChange" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { useListReturn } from '@/composables/useListReturn.mjs'
import { DEFAULT_PRODUCT_IMAGE, handleImageError } from '@/utils/image'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { getMyComments, deleteComment } from '@/api/comment'
import { ElMessage } from 'element-plus'
import { Loading, Pointer } from '@element-plus/icons-vue'

const router = useRouter()

const loading = ref(false)
const loadError = ref('')
const reviews = ref([])
const deletingCommentIds = ref(new Set())
const total = ref(0)
const queryParams = ref({
  pageNum: 1,
  pageSize: 10
})
let reviewsRequestId = 0
const { saved, restoreScroll } = useListReturn(() => ({ ...queryParams.value }))
if (saved) queryParams.value = { pageNum: saved.pageNum, pageSize: saved.pageSize }

// 获取评价列表
const fetchReviews = async () => {
  const requestId = ++reviewsRequestId
  loading.value = true
  loadError.value = ''
  try {
    const res = await getMyComments(queryParams.value)
    if (requestId !== reviewsRequestId) return
    if (!Array.isArray(res.rows)) throw new Error('评价数据格式异常')
    reviews.value = res.rows
    total.value = Number(res.total) || 0
  } catch (error) {
    if (requestId === reviewsRequestId) {
      console.error('获取评价失败:', error)
      loadError.value = '评价加载失败，请重试'
    }
  } finally {
    if (requestId === reviewsRequestId) loading.value = false
  }
}

const formatPrice = (value) => {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '-'
  return `¥${Number(value).toFixed(2)}`
}

// 解析图片
const parseImages = (images) => {
  if (!images) return []
  if (Array.isArray(images)) return images
  try {
    return JSON.parse(images)
  } catch {
    return images.split(',').filter(Boolean)
  }
}

// 获取图片URL
const getImageUrl = (url) => {
  if (!url) return DEFAULT_PRODUCT_IMAGE
  if (url.startsWith('http')) return url
  return import.meta.env.VITE_APP_BASE_API + url
}

// 格式化时间
const formatTime = (time) => {
  if (!time) return ''
  const date = new Date(time)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

// 评分文字
const getScoreText = (score) => {
  const texts = ['', '非常差', '差', '一般', '好', '非常好']
  return texts[score] || ''
}

// 去购物
const goShopping = () => {
  router.push('/index')
}

// 删除评价
const handleDelete = async (commentId) => {
  if (deletingCommentIds.value.has(commentId)) return
  const pageAtDelete = queryParams.value.pageNum
  const wasLastItemOnPage = reviews.value.length === 1
  deletingCommentIds.value.add(commentId)
  try {
    await deleteComment(commentId)
    ElMessage.success('删除成功')
    if (wasLastItemOnPage && queryParams.value.pageNum === pageAtDelete && pageAtDelete > 1) queryParams.value.pageNum--
    await fetchReviews()
  } catch (error) {
    console.error('删除评价失败:', error)
    ElMessage.error('删除失败')
  } finally {
    deletingCommentIds.value.delete(commentId)
  }
}

// 分页
const handleSizeChange = (val) => {
  queryParams.value.pageSize = val
  fetchReviews()
}

const handleCurrentChange = (val) => {
  queryParams.value.pageNum = val
  fetchReviews()
}

onMounted(async () => {
  await fetchReviews()
  await restoreScroll()
})

onBeforeUnmount(() => {
  reviewsRequestId++
})
</script>

<style scoped>
.reviews-list { display: grid; gap: 14px; }
.review-card { padding: clamp(14px,2.2cqi,24px); background: white; border-radius: var(--shop-radius); border: 1px solid var(--shop-line); animation: var(--shop-enter); overflow-wrap: anywhere; }
.product-info, .review-header, .review-actions, .review-images, .like-count, .loading-container, .rating, .pagination-container { display: flex; align-items: center; gap: 8px; }
.product-info { gap: 14px; padding-bottom: 16px; border-bottom: 1px solid var(--shop-line); margin-bottom: 12px; }
.product-image { width: 66px; height: 66px; object-fit: contain; border-radius: 10px; }
.product-name { color: var(--shop-ink); font-size: 15px; font-weight: 600; }
.product-price { margin-top: 5px; font-size: 14px; color: var(--shop-muted); }
.product-info:hover .product-name { color: var(--shop-accent); }
.review-header, .review-actions { justify-content: space-between; flex-wrap: wrap; }
.rating { gap: 2px; }
.star { font-size: 18px; color: var(--shop-line); }
.star.active { color: #d98511; }
.score-text { margin-left: 6px; color: #865309; font-weight: 600; }
.review-time, .like-count, .loading-container { font-size: 13px; color: var(--shop-muted); }
.review-text, .reply-text { white-space: pre-wrap; line-height: 1.8; }
.review-text, .review-images, .merchant-reply { margin: 12px 0; }
.review-images { flex-wrap: wrap; }
.review-image { width: 80px; height: 80px; border-radius: 10px; }
.merchant-reply { padding: 14px; border-radius: 10px; background: var(--shop-page); }
.reply-label { font-weight: 600; margin-bottom: 5px; }
.review-actions .el-button { min-height: 34px; padding-inline: 8px; }
.loading-container, .pagination-container { justify-content: center; padding: 22px 0; }
.loading-icon { animation: rotating 1.8s linear infinite; }
.pagination-container :deep(.el-pagination) { flex-wrap: wrap; justify-content: center; gap: 8px; }
</style>
