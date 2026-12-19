<script setup>
import { ref, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  ShoppingCart,
  ShoppingCartFull,
  User,
  ShoppingBag,
  Shop,
  StarFilled,
  Star,
  Location,
  OfficeBuilding,
  Phone,
  Timer,
  Check,
  Plus,
  Minus
} from '@element-plus/icons-vue'
import { getProduct } from '@/api/system/product'
import { addCart } from '@/api/system/cart'
import { getShopInfo } from '@/api/system/shop'
import {
  listProductComments,
  getProductCommentStats,
  getProductCommentsFront,
  getCommentTree,
  likeComment,
  unlikeComment
} from '@/api/system/productComment'
import { DEFAULT_AVATAR_IMAGE, DEFAULT_PRODUCT_IMAGE, DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { recordFootprint } from '@/api/system/footprint'

import { createDirectOrder, payOrder } from '@/api/system/orderInfo'
import { toggleFavorite, checkFavorite } from '@/api/system/favorite'
import { getToken } from '@/utils/auth'
import CompareProduct from '@/components/CompareProduct.vue'
import OpenComparison from '@/components/OpenComparison.vue'
import PurchaseDialog from '@/components/PurchaseDialog/index.vue'
import { buildDirectOrderPayload, formatProductPrice, normalizeProductStock } from '@/utils/productDetail.mjs'

const route = useRoute()
const router = useRouter()

// 商品数据
const product = ref({
  id: 0,
  name: '',
  subTitle: '',
  price: 0,
  stock: 0,
  mainImage: '',
  subImages: '',
  categoryId: 0,
  categoryName: '',
  shopId: null,
  category: {}
})
const productLoading = ref(false)
const productLoadError = ref('')
let productRequestId = 0

// 店铺信息
const shopInfo = ref({
  id: 0,
  userId: 0, // 店铺主人ID，用于发送消息
  shopName: '店铺信息加载中',
  shopLogo: '',
  shopBanner: '',
  description: '',
  contactPhone: '',
  contactAddress: '',
  shopScore: null,
  salesCount: null,
  productCount: null,
  followerCount: null,
  status: 1
})
const shopInfoLoadError = ref(false)

// 商品评价数据
const productComments = ref([])
const commentLikeBusyIds = ref(new Set())
const commentStats = ref({
  total: 0,
  averageScore: 0,
  scoreDistribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
})
const commentLoading = ref(false)
const commentLoadError = ref(false)
const commentPageParams = ref({
  pageNum: 1,
  pageSize: 10,
  total: 0
})

// 商品图片相关
const currentImageIndex = ref(0)
const quantity = ref(1)
const addingToCart = ref(false)
const cartConfirmations = ref(0)
const commentsTab = ref(null)
const isFavorite = ref(false)
const favoriteUpdating = ref(false)
const activeTab = ref('detail')
const availableStock = computed(() => normalizeProductStock(product.value.stock))

// 购买弹窗相关
const purchaseDialogVisible = ref(false)
const checkoutInFlight = ref(false)
const purchaseProducts = ref([])
const purchaseOrder = ref({})

const imagePreview = ref(null)

function viewImages(images, index) {
  imagePreview.value = { urls: images.map(image => getProductImageUrl(image)), index }
}

// 加载商品数据
const loadProductData = async () => {
  const requestId = ++productRequestId
  const productId = route.query.id
  if (!checkoutInFlight.value) {
    purchaseDialogVisible.value = false
    purchaseProducts.value = []
    purchaseOrder.value = {}
  }

  if (!productId) {
    ElMessage.error('商品不存在')
    router.push('/products')
    return
  }

  productLoading.value = true
  productLoadError.value = ''
  product.value = {
    id: 0, name: '', subTitle: '', price: 0, stock: 0, mainImage: '', subImages: '',
    categoryId: 0, categoryName: '', shopId: null, category: {}
  }
  shopInfo.value = {
    id: 0, userId: 0, shopName: '店铺信息加载中', shopLogo: '', shopBanner: '',
    description: '', contactPhone: '', contactAddress: '', shopScore: null,
    salesCount: null, productCount: null, followerCount: null, status: 1
  }
  shopInfoLoadError.value = false
  productComments.value = []
  commentLoading.value = false
  commentLoadError.value = false
  commentStats.value = { total: 0, averageScore: 0, scoreDistribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 } }
  commentPageParams.value.total = 0
  currentImageIndex.value = 0
  quantity.value = 1
  activeTab.value = 'detail'
  imagePreview.value = null
  isFavorite.value = false
  favoriteUpdating.value = false
  try {
    const response = await getProduct(productId)
    if (requestId !== productRequestId) return

    if (response.code === 200 && response.data) {
      product.value = response.data
      if (getToken()) {
        recordFootprint({ targetType: 1, targetId: route.query.id }).catch(() => {})
        checkProductFavorite(productId, requestId) // 检查是否已收藏
      }

      if (!product.value.category && product.value.categoryId) {
        product.value.category = {
          id: product.value.categoryId,
          name: product.value.categoryName || `分类ID: ${product.value.categoryId}`
        }
      }

      loadShopInfo(product.value.shopId, requestId)
      loadProductComments(productId, requestId)
      loadCommentStats(productId, requestId)
    } else {
      productLoadError.value = response.msg || '获取商品信息失败，请重试'
    }
  } catch (error) {
    if (requestId !== productRequestId) return
    console.error('加载商品数据失败:', error)
    const errorMessage = String(error?.message || error || '')
    productLoadError.value = /商品不存在|商品已下架/.test(errorMessage)
      ? '该商品不存在或已下架'
      : '商品信息加载失败，请检查网络后重试'
  } finally {
    if (requestId === productRequestId) productLoading.value = false
  }
}

// 加载店铺信息
const loadShopInfo = async (shopId, requestId = productRequestId) => {
  shopInfoLoadError.value = false
  try {
    const response = await getShopInfo(shopId)
    if (requestId !== productRequestId) return

    if (response.code === 200 && response.data) {
      const score = response.data.shopScore ?? response.data.score
      const salesCount = response.data.salesCount ?? response.data.sales
      shopInfo.value = {
        id: response.data.id || response.data.shopId || 0,
        userId: response.data.userId || 0, // 店铺主人ID
        shopName: response.data.shopName || response.data.name || '店铺信息暂不可用',
        shopLogo: response.data.shopLogo || response.data.logo || '',
        shopBanner: response.data.shopBanner || response.data.banner || '',
        description: response.data.description || '',
        contactPhone: response.data.contactPhone || response.data.phone || '',
        contactAddress: response.data.contactAddress || response.data.address || '',
        shopScore: score == null || !Number.isFinite(Number(score)) ? null : Number(score),
        salesCount: salesCount == null || !Number.isFinite(Number(salesCount)) ? null : Number(salesCount),
        productCount: response.data.productCount ?? null,
        followerCount: response.data.followerCount ?? response.data.followers ?? null,
        status: response.data.status || 1
      }
    } else {
      shopInfoLoadError.value = true
      shopInfo.value = { ...shopInfo.value, id: shopId || 0, userId: 0, shopName: '店铺信息暂不可用', shopScore: null, salesCount: null }
    }
  } catch (error) {
    if (requestId !== productRequestId) return
    console.error('加载店铺信息失败:', error)
    shopInfoLoadError.value = true
    shopInfo.value = { ...shopInfo.value, id: shopId || 0, userId: 0, shopName: '店铺信息暂不可用', shopScore: null, salesCount: null }
  }
}

// 跳转到店铺页面
const goToShopPage = () => {
  if (shopInfo.value.id) {
    router.push({
      path: '/shop',
      query: { id: shopInfo.value.id }
    })
  }
}

const contactCustomerService = () => {
  if (!product.value.shopId) return
  router.push({
    path: '/customer-service',
    query: {
      shopId: product.value.shopId,
      productId: product.value.id,
      consultProduct: product.value.name
    }
  })
}

const askGogoAboutProduct = () => {
  if (!product.value.id) {
    ElMessage.warning('商品信息加载完成后即可咨询逛逛')
    return
  }
  router.push({ path: '/chat', query: { productId: String(product.value.id) } })
}

// 加载商品评价
const loadProductComments = async (productId = product.value.id, requestId = productRequestId) => {
  if (!productId) return

  commentLoading.value = true
  commentLoadError.value = false
  try {
    const response = await getCommentTree(productId)
    if (requestId !== productRequestId) return

    if (response.code === 200) {
      let comments = []

      // 增强数据解析逻辑，处理更多可能的响应格式
      if (response.rows && Array.isArray(response.rows)) {
        comments = response.rows
      } else if (response.data && Array.isArray(response.data)) {
        comments = response.data
      } else if (response.data && response.data.comments && Array.isArray(response.data.comments)) {
        comments = response.data.comments
      } else if (Array.isArray(response)) {
        comments = response
      } else if (response.data && typeof response.data === 'object') {
        // 处理可能的单条评论对象
        comments = [response.data]
      } else {
        console.warn('未识别的评论数据格式:', response)
      }

      // 确保评论数组格式正确
      if (Array.isArray(comments)) {
        // 标准化评论数据结构，确保必要字段存在
        const normalizeComment = (comment) => {
          const isAnonymous = Number(comment.isAnonymous) === 1
          return {
            commentId: comment.commentId || comment.id || 0,
            productId: comment.productId || productId,
            userId: comment.userId || 0,
            parentId: comment.parentId || comment.pid || 0,
            nickName: isAnonymous ? '匿名用户' : comment.nickName || comment.userName || comment.username || '',
            avatar: isAnonymous ? DEFAULT_AVATAR_IMAGE
              : getProductImageUrl(comment.userAvatar || comment.avatar, DEFAULT_AVATAR_IMAGE),
            content: comment.content || '',
            score: comment.score || 0,
            images: comment.images || comment.imgs || [],
            likeCount: comment.likeCount || 0,
            likedByCurrentUser: Boolean(comment.likedByCurrentUser),
            replyCount: comment.replyCount || 0,
            createTime: comment.createTime || comment.time || new Date().toISOString(),
            isAnonymous: isAnonymous ? 1 : 0,
            children: (comment.children || comment.replies || []).map(child => normalizeComment(child))
          }
        }

        const normalizedComments = comments.map(comment => normalizeComment(comment))

        productComments.value = normalizedComments
        commentPageParams.value.total = response.total || response.data?.total || normalizedComments.length
      } else {
        console.error('评论数据不是数组:', comments)
        productComments.value = []
      }

      if (productComments.value.length === 0) {
        productComments.value = []
        commentPageParams.value.total = productComments.value.length
      }

      // 评论加载完成后，重新计算统计
      commentStats.value = calculateCommentStatsFromData()
    } else {
      console.warn('评论API返回错误:', response.msg || '未知错误')
      commentLoadError.value = true
      productComments.value = []
      commentPageParams.value.total = productComments.value.length
      commentStats.value = calculateCommentStatsFromData()
    }
  } catch (error) {
    if (requestId !== productRequestId) return
    console.error('加载商品评价失败:', error)
    commentLoadError.value = true
    productComments.value = []
    commentPageParams.value.total = productComments.value.length
    commentStats.value = calculateCommentStatsFromData()
  } finally {
    if (requestId === productRequestId) commentLoading.value = false
  }
}

// 加载评价统计
const loadCommentStats = async (productId = product.value.id, requestId = productRequestId) => {
  if (!productId) return

  try {
    // 先尝试使用独立API
    const response = await getProductCommentStats(productId)
    if (requestId !== productRequestId) return

    if (response.code === 200 && response.data) {
      const statsData = response.data

      commentStats.value = {
        total: statsData.total || statsData.totalCount || 0,
        averageScore: parseFloat(statsData.averageScore || statsData.avgScore || 0),
        scoreDistribution: statsData.scoreDistribution || { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
      }
    } else {
      // 如果API失败，自己计算统计（只统计根评论）
      commentStats.value = calculateCommentStatsFromData()
    }
  } catch (error) {
    if (requestId !== productRequestId) return
    console.error('加载评价统计失败:', error)
    // 自己计算统计
    commentStats.value = calculateCommentStatsFromData()
  }
}

// 从评论数据计算统计（只统计根评论）
const calculateCommentStatsFromData = () => {
  if (!productComments.value || productComments.value.length === 0) {
    return {
      total: 0,
      averageScore: 0,
      scoreDistribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
    }
  }

  // 只统计根评论（排除回复）
  const rootComments = productComments.value.filter(comment =>
    !comment.parentId || comment.parentId === 0
  )

  if (rootComments.length === 0) {
    return {
      total: 0,
      averageScore: 0,
      scoreDistribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
    }
  }

  // 计算总评分和分布
  let totalScore = 0
  const scoreDistribution = { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }

  rootComments.forEach(comment => {
    const score = comment.score || 0
    if (score >= 1 && score <= 5) {
      totalScore += score
      scoreDistribution[score] = (scoreDistribution[score] || 0) + 1
    }
  })

  const total = rootComments.length
  const averageScore = total > 0 ? parseFloat((totalScore / total).toFixed(1)) : 0

  return {
    total,
    averageScore,
    scoreDistribution
  }
}

// 计算所有图片
const allImages = computed(() => {
  const images = []

  if (product.value.mainImage) {
    images.push(product.value.mainImage)
  }

  if (product.value.subImages) {
    try {
      const subImages = product.value.subImages.split(',')
      subImages.forEach(img => {
        if (img.trim()) {
          images.push(img.trim())
        }
      })
    } catch (e) {
      console.error('解析子图片失败:', e)
    }
  }

  if (images.length === 0) {
    images.push(DEFAULT_PRODUCT_IMAGE)
  }

  return images
})

// 格式化价格
const formatPrice = (price) => {
  return formatProductPrice(price)
}

// 数量变化处理
const handleQuantityChange = (value) => {
  const requestedQuantity = Number(value)
  if (!Number.isInteger(requestedQuantity) || requestedQuantity < 1) {
    ElMessage.warning('购买数量至少为 1 件')
    quantity.value = 1
  } else if (requestedQuantity > availableStock.value) {
    ElMessage.warning('库存不足')
    quantity.value = availableStock.value || 1
  }
}

const increaseQuantity = () => {
  if (quantity.value < availableStock.value) {
    quantity.value++
  }
}

const decreaseQuantity = () => {
  if (quantity.value > 1) {
    quantity.value--
  }
}

const ensureLoginForAction = (message = '请先登录后再操作') => {
  if (getToken()) return true

  ElMessage.warning(message)
  router.push({ path: '/login', query: { redirect: route.fullPath } })
  return false
}

const toggleCommentLike = async (comment) => {
  if (!ensureLoginForAction('请先登录后再为评价点赞')) return
  const commentId = Number(comment?.commentId)
  if (!Number.isSafeInteger(commentId) || commentId < 1 || commentLikeBusyIds.value.has(commentId)) return

  const wasLiked = Boolean(comment.likedByCurrentUser)
  commentLikeBusyIds.value.add(commentId)
  try {
    const response = wasLiked ? await unlikeComment(commentId) : await likeComment(commentId)
    if (response?.code !== 200) throw new Error(response?.msg || '评价点赞状态更新失败')

    // A false result means the persisted state already differed (for example, after a lost response).
    // Reload the server version instead of guessing whether the count changed.
    if (!response.data) {
      await loadProductComments(product.value.id)
      return
    }

    const likeCount = Number(comment.likeCount)
    const currentCount = Number.isFinite(likeCount) && likeCount >= 0 ? likeCount : 0
    comment.likedByCurrentUser = !wasLiked
    comment.likeCount = Math.max(0, currentCount + (wasLiked ? -1 : 1))
  } catch (error) {
    ElMessage.error(error?.message || '评价点赞状态更新失败，请稍后重试')
  } finally {
    commentLikeBusyIds.value.delete(commentId)
  }
}

// 添加到购物车
const handleAddToCart = async () => {
  if (!ensureLoginForAction('请先登录后再购买')) return

  if (!product.value.id) {
    ElMessage.warning('商品信息不完整')
    return
  }

  // 验证是否选择了所有规格
  // if (productSpecs.value.length > 0 && selectedSpecs.value.length < productSpecs.value.length) {
  //   ElMessage.warning('请选择所有商品规格')
  //   return
  // }

  // 验证库存
  if (quantity.value > availableStock.value) {
    ElMessage.warning('库存不足')
    return
  }

  addingToCart.value = true
  try {
    const cartData = {
      productId: product.value.id,
      productName: product.value.name,
      productSubtitle: product.value.subTitle,
      productMainImage: product.value.mainImage,
      quantity: quantity.value,
      productUnitPrice: product.value.price,
      selected: 1,
      productTotalPrice: product.value.price * quantity.value,
      shopId: product.value.shopId
    }

    const response = await addCart(cartData)

    if (response.code === 200) {
      if (product.value.id === cartData.productId) cartConfirmations.value++
      ElMessage.success('已成功加入购物车')
    } else {
      ElMessage.error(response.msg || '加入购物车失败')
    }
  } catch (error) {
    console.error('添加到购物车失败:', error)
    ElMessage.error('添加到购物车失败，请稍后重试')
  } finally {
    addingToCart.value = false
  }
}

// 立即购买
const handleBuyNow = () => {
  if (purchaseDialogVisible.value || checkoutInFlight.value) return
  if (!ensureLoginForAction('请先登录后再购买')) return

  if (!product.value.id) {
    ElMessage.warning('商品信息不完整')
    return
  }

  // 验证是否选择了所有规格
  // if (productSpecs.value.length > 0 && selectedSpecs.value.length < productSpecs.value.length) {
  //   ElMessage.warning('请选择所有商品规格')
  //   return
  // }

  // 验证库存
  if (quantity.value > availableStock.value) {
    ElMessage.warning('库存不足')
    return
  }

  purchaseProducts.value = [{
    productId: product.value.id,
    name: product.value.name,
    mainImage: product.value.mainImage,
    price: product.value.price,
    quantity: quantity.value
  }]
  purchaseOrder.value = {
    productId: product.value.id,
    price: product.value.price,
    requestId: crypto.randomUUID(),
    quantity: quantity.value
  }
  purchaseDialogVisible.value = true
}

const createPurchaseOrder = async (orderData) => {
  try {
    const orderRes = await createDirectOrder(buildDirectOrderPayload(purchaseOrder.value, orderData.addressId))
    return orderRes.data
  } catch (error) {
    if (error.code === 500) {
      purchaseDialogVisible.value = false
      await loadProductData()
    }
    throw error
  }
}

// 稍后支付
const handlePayLater = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  try {
    await createPurchaseOrder(orderData)
    ElMessage.success('订单已创建，请尽快完成支付')
    purchaseDialogVisible.value = false
    router.push('/user/orders')
  } catch (error) {
    if (error.code !== 500) ElMessage.warning('未收到下单结果，可重试本次提交或查看我的订单')
  } finally {
    checkoutInFlight.value = false
  }
}

// 立即支付
const handlePayNow = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  let createdOrder = null
  try {
    createdOrder = await createPurchaseOrder(orderData)
    const payRes = await payOrder(createdOrder.orderNo, orderData.paymentType)
    if (payRes.code === 200) {
      ElMessage.success('支付成功')
      purchaseDialogVisible.value = false
      router.push('/user/orders')
    } else {
      ElMessage.error(payRes.msg || '支付失败，订单已保留待支付')
      purchaseDialogVisible.value = false
      router.push('/user/orders')
    }
  } catch (error) {
    if (createdOrder) {
      ElMessage.warning('订单已创建，支付结果需确认；请前往订单页面查看订单状态')
      purchaseDialogVisible.value = false
      router.push('/user/orders')
    } else {
      if (error.code !== 500) ElMessage.warning('未收到下单结果，可重试本次提交或查看我的订单')
    }
  } finally {
    checkoutInFlight.value = false
  }
}

// 检查商品是否已收藏
const checkProductFavorite = async (productId, requestId = productRequestId) => {
  try {
    const res = await checkFavorite(1, productId, { silentAuthFailure: true }) // 登录失效时不打断公开详情页浏览
    if (requestId === productRequestId && res.code === 200 && res.data) {
      isFavorite.value = res.data.isFavorite || false
    }
  } catch (e) {
    console.error('检查收藏状态失败', e)
  }
}

// 收藏商品
const handleToggleFavorite = async () => {
  if (favoriteUpdating.value) return
  if (!ensureLoginForAction('请先登录后再收藏')) return

  const requestId = productRequestId
  const productId = route.query.id
  favoriteUpdating.value = true
  try {
    const res = await toggleFavorite(1, productId) // 1表示商品
    if (requestId !== productRequestId) return
    if (res.code === 200) {
      isFavorite.value = res.data
      if (isFavorite.value) {
        ElMessage.success('已收藏商品')
      } else {
        ElMessage.info('已取消收藏')
      }
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    if (requestId !== productRequestId) return
    console.error('收藏操作失败', e)
    ElMessage.error('操作失败')
  } finally {
    if (requestId === productRequestId) favoriteUpdating.value = false
  }
}

function switchProductTab() {
  activeTab.value = activeTab.value === 'detail' ? 'comments' : 'detail'
  document.getElementById(`product-${activeTab.value}-tab`)?.focus()
}

// 评分分布相关
const getScorePercentage = (score) => {
  if (commentStats.value.total === 0) return 0

  // 确保 scoreDistribution 存在
  const distribution = commentStats.value.scoreDistribution || { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
  const count = distribution[score] || 0
  return commentStats.value.total > 0 ? (count / commentStats.value.total) * 100 : 0
}

const getScoreCount = (score) => {
  const distribution = commentStats.value.scoreDistribution || { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 }
  return distribution[score] || 0
}

const formatTime = (timeString) => {
  if (!timeString) return ''
  try {
    return new Date(timeString).toLocaleDateString('zh-CN')
  } catch (error) {
    return timeString
  }
}

onMounted(() => {
  loadProductData()
})

watch(() => route.query.id, (newId, oldId) => {
  if (newId !== oldId) loadProductData()
})
</script>

<template>
  <div class="product-detail">
    <!-- 面包屑导航 -->
    <div class="breadcrumb-nav">
      <RouterLink class="market-brand" to="/" aria-label="ESHOP 首页"><span class="eshop-mark" aria-hidden="true"></span>ESHOP</RouterLink>
      <div class="container">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item :to="{ path: '/products' }">全部商品</el-breadcrumb-item>
          <el-breadcrumb-item v-if="product.categoryName"
            :to="product.categoryId ? { path: '/products', query: { categoryId: product.categoryId } } : undefined">
            {{ product.categoryName }}
          </el-breadcrumb-item>
          <el-breadcrumb-item>{{ product.name }}</el-breadcrumb-item>
        </el-breadcrumb>
      </div>
    </div>

    <div v-if="productLoadError" class="container">
      <el-alert :title="productLoadError" type="error" :closable="false" show-icon>
        <template #default>
          <el-button link type="primary" @click="loadProductData">重试</el-button>
          <el-button link @click="router.push('/products')">返回商品列表</el-button>
        </template>
      </el-alert>
    </div>

    <!-- 主商品区域 -->
    <div v-else-if="productLoading && !product.id" class="container product-loading">
      <el-skeleton :rows="8" animated />
    </div>

    <div v-else-if="product.id" v-loading="productLoading" class="product-main">
      <div class="container">
        <div class="product-layout">
          <div class="product-gallery">
            <!-- 主图区域 -->
            <div class="main-image-area">
              <button type="button" class="main-image-container" aria-label="查看商品大图"
                @click="viewImages(allImages, currentImageIndex)">
                <img :key="currentImageIndex" :src="getProductImageUrl(allImages[currentImageIndex])" :alt="product.name" class="main-image"
                  @error="handleImageError" />
                <span v-if="allImages.length > 1" class="image-count">{{ currentImageIndex + 1 }} / {{ allImages.length }}</span>
                <span v-if="product.stock === 0" class="out-of-stock">已售罄</span>
              </button>
            </div>

            <!-- 缩略图列表 -->
            <div v-if="allImages.length > 1" class="thumbnail-list">
              <button v-for="(img, index) in allImages" :key="index" type="button"
                :class="['thumbnail-item', { active: currentImageIndex === index }]"
                :aria-label="`查看${product.name}第 ${index + 1} 张图片`"
                :aria-pressed="currentImageIndex === index" @click="currentImageIndex = index">
                <img :src="getProductImageUrl(img)" :alt="`${product.name}-${index + 1}`" @error="handleImageError" />
              </button>
            </div>
          </div>

          <!-- 店铺信息卡片 -->
          <div class="shop-card">
            <div class="shop-header">
              <div class="shop-logo">
                <img :src="getProductImageUrl(shopInfo.shopLogo, DEFAULT_SHOP_IMAGE)"
                  :alt="shopInfo.shopName" @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
              </div>
              <div class="shop-info">
                <div class="shop-name">{{ shopInfo.shopName }}</div>
                <el-button v-if="shopInfoLoadError" link type="primary" @click="loadShopInfo(product.shopId)">重试加载店铺</el-button>
                <div class="shop-rating">
                  <span class="rating-score">{{ shopInfo.shopScore == null ? '暂无评分' : shopInfo.shopScore.toFixed(1) }}</span>
                  <div v-if="shopInfo.shopScore != null" class="stars">
                    <span v-for="n in 5" :key="n"
                      :class="['star', { active: n <= Math.floor(shopInfo.shopScore) }]">★</span>
                  </div>
                  <span class="rating-text">店铺评分</span>
                </div>
              </div>
              <div class="shop-actions">
                <el-button size="small" class="enter-shop" @click="goToShopPage">
                  进店逛逛
                </el-button>
                <el-button size="small" class="contact-service" :disabled="!product.shopId" @click="contactCustomerService">
                  店铺客服
                </el-button>
              </div>
            </div>
          </div>

          <div class="info-card">
            <button class="offer-score" type="button" @click="activeTab = 'comments'; commentsTab?.focus()">
              {{ commentStats.total ? '查看 ' + commentStats.total + ' 条评价' : '暂无评价' }} ↓
            </button>
            <!-- 商品标题 -->
            <h1 class="product-title">{{ product.name }}</h1>

            <!-- 商品副标题 -->
            <div class="product-subtitle">{{ product.subTitle }}</div>

            <!-- 价格区域 -->
            <div class="price-section">
              <div class="price-row">
                <span class="price-label">价格</span>
                <div class="price-main">
                  <span class="price-currency">¥</span>
                  <span class="price-value">{{ formatPrice(product.price) }}</span>
                </div>
              </div>
              <div class="price-extra">
                <span class="sales" v-if="shopInfo.salesCount != null">店铺销量 {{ shopInfo.salesCount }} 件</span>
                <span class="stock">库存 {{ product.stock || 0 }} 件</span>
              </div>
            </div>

            <!-- 服务承诺 -->
            <div class="service-promise">
              <div class="service-item">
                <el-icon>
                  <Timer />
                </el-icon>
                <span>付款后由店铺安排发货</span>
              </div>
            </div>

            <!-- 数量选择 -->
            <div class="quantity-section">
              <div id="product-quantity-label" class="quantity-label">数量</div>
              <div class="quantity-control">
                <button type="button" class="quantity-btn minus" aria-label="减少购买数量" @click="decreaseQuantity" :disabled="quantity <= 1">
                  <el-icon>
                    <Minus />
                  </el-icon>
                </button>
                <input v-model.number="quantity" type="number" min="1" :max="Math.max(availableStock, 1)"
                  class="quantity-input" aria-labelledby="product-quantity-label" :disabled="availableStock === 0"
                  @change="handleQuantityChange" />
                <button type="button" class="quantity-btn plus" aria-label="增加购买数量" @click="increaseQuantity"
                  :disabled="availableStock === 0 || quantity >= availableStock">
                  <el-icon>
                    <Plus />
                  </el-icon>
                </button>
              </div>
            </div>

            <!-- 操作按钮 -->
            <div class="action-buttons">
              <button type="button" class="btn add-cart" :class="{ loading: addingToCart }" @click="handleAddToCart"
                :disabled="availableStock === 0 || addingToCart">
                <el-icon>
                  <ShoppingCartFull :key="cartConfirmations" :class="{ 'cart-added': cartConfirmations }" />
                </el-icon>
                <span v-if="!addingToCart">加入购物车</span>
                <span v-else>添加中...</span>
              </button>
              <button type="button" class="btn buy-now" @click="handleBuyNow"
                :disabled="availableStock === 0 || checkoutInFlight">
                立即购买
              </button>
              <button type="button" class="btn favorite" :aria-label="isFavorite ? '取消收藏商品' : '收藏商品'"
                :aria-pressed="isFavorite" :aria-busy="favoriteUpdating" :disabled="favoriteUpdating"
                @click="handleToggleFavorite">
                <el-icon :class="{ 'favorited': isFavorite }">
                  <StarFilled v-if="isFavorite" />
                  <Star v-else />
                </el-icon>
              </button>
            </div>
            <div class="detail-comparison">
              <CompareProduct :product="product" />
              <OpenComparison />
            </div>
            <button type="button" class="ask-gogo-btn" @click="askGogoAboutProduct" :disabled="!product.id">
              <el-icon><ChatDotRound /></el-icon>
              <span>问一问逛逛</span>
              <small>已带入当前商品信息</small>
              <span class="ask-gogo-arrow">→</span>
            </button>
          </div>

          <!-- 商品详情和评价区域 -->
          <div class="product-tabs">
            <div class="tabs-header" role="tablist" aria-label="商品详情内容"
              @keydown.left.prevent="switchProductTab" @keydown.right.prevent="switchProductTab">
              <button type="button" id="product-detail-tab" role="tab"
                :class="['tab-item', { active: activeTab === 'detail' }]"
                :aria-selected="activeTab === 'detail'" :aria-controls="'product-detail-panel'"
                :tabindex="activeTab === 'detail' ? 0 : -1" @click="activeTab = 'detail'">
                图文详情
              </button>
              <button type="button" id="product-comments-tab" ref="commentsTab" role="tab"
                :class="['tab-item', { active: activeTab === 'comments' }]"
                :aria-selected="activeTab === 'comments'" :aria-controls="'product-comments-panel'"
                :tabindex="activeTab === 'comments' ? 0 : -1" @click="activeTab = 'comments'">
                商品评价
                <span class="comment-count" v-if="commentStats.total > 0">({{ commentStats.total }})</span>
              </button>
            </div>

            <div class="tabs-content">
              <!-- 图文详情 -->
              <div id="product-detail-panel" role="tabpanel" aria-labelledby="product-detail-tab" tabindex="0"
                v-show="activeTab === 'detail'" class="tab-pane detail-pane">
                <p v-if="product.descriptionText" class="product-detail-text">{{ product.descriptionText }}</p>
                <div v-if="product.specificationsText" class="product-detail-text">
                  <h3>规格参数</h3>
                  <p>{{ product.specificationsText }}</p>
                </div>
                <div class="detail-images">
                  <div v-for="(img, index) in allImages" :key="index" class="detail-image-item">
                    <img :src="getProductImageUrl(img)" :alt="`${product.name}-图${index + 1}`"
                      @error="handleImageError" />
                  </div>
                </div>
              </div>

              <!-- 商品评价 -->
              <div id="product-comments-panel" role="tabpanel" aria-labelledby="product-comments-tab" tabindex="0"
                v-show="activeTab === 'comments'" class="tab-pane comments-pane">
                <!-- 评价概览 -->
                <div class="comments-overview">
                  <div class="overview-score">
                    <div class="score-main">{{ commentStats.averageScore.toFixed(1) }}</div>
                    <div class="score-text">综合评分</div>
                    <div class="score-total">{{ commentStats.total }}人评价</div>
                  </div>

                  <div class="overview-distribution">
                    <div v-for="score in 5" :key="6 - score" class="distribution-item">
                      <span class="score-star">{{ 6 - score }}星</span>
                      <div class="progress-bar">
                        <div class="progress-fill" :style="{ width: `${getScorePercentage(6 - score)}%` }"></div>
                      </div>
                      <span class="score-count">{{ getScoreCount(6 - score) }}</span>
                    </div>
                  </div>
                </div>

                <!-- 评价列表 -->
                <div class="comments-list">
                  <div v-if="commentLoading" class="loading-comments">
                    加载中...
                  </div>
                  <div v-else-if="commentLoadError" class="no-comments">
                    <div class="empty-state">
                      <p>评价加载失败</p>
                      <el-button link type="primary" @click="loadProductComments(product.id)">重试</el-button>
                    </div>
                  </div>
                  <div v-else-if="productComments.length > 0">
                    <!-- 递归渲染评论树 -->
                    <template v-for="comment in productComments" :key="comment.commentId">
                      <div class="comment-item">
                        <!-- 评论内容 -->
                        <div class="comment-header">
                          <img :src="comment.avatar" :alt="comment.nickName" class="user-avatar"
                            @error="handleImageError($event, DEFAULT_AVATAR_IMAGE)" />
                          <div class="user-info">
                            <div class="user-name">{{ comment.isAnonymous === 1 ? '匿名用户' : (comment.nickName ||
                              `用户${comment.userId}`) }}</div>
                            <div class="comment-time">{{ formatTime(comment.createTime) }}</div>
                          </div>
                        </div>

                        <div class="comment-rating">
                          <div class="stars">
                            <span v-for="n in 5" :key="n" :class="['star', { active: n <= comment.score }]">★</span>
                          </div>
                        </div>

                        <div class="comment-content">
                          {{ comment.content }}
                        </div>

                        <div v-if="comment.images && comment.images.length > 0" class="comment-images">
                          <button v-for="(img, imgIndex) in comment.images" :key="imgIndex" type="button" class="comment-image"
                            :aria-label="`查看评价图片 ${imgIndex + 1}`" @click="viewImages(comment.images, imgIndex)">
                            <img :src="getProductImageUrl(img)" :alt="`评价图片${imgIndex + 1}`"
                              @error="handleImageError" />
                          </button>
                        </div>

                        <!-- 渲染回复 -->
                        <div v-if="comment.children && comment.children.length > 0" class="comment-replies">
                          <div v-for="reply in comment.children" :key="reply.commentId" class="reply-item">
                            <div class="reply-header">
                              <img :src="reply.avatar" :alt="reply.nickName"
                                class="reply-avatar" @error="handleImageError($event, DEFAULT_AVATAR_IMAGE)" />
                              <div class="reply-user-info">
                                <div class="reply-user-name">
                                  <span v-if="reply.userId === shopInfo.userId" class="shop-tag">商家</span>
                                  {{ reply.isAnonymous === 1 ? '匿名用户' : (reply.nickName || `用户${reply.userId}`) }}
                                </div>
                                <div class="reply-time">{{ formatTime(reply.createTime) }}</div>
                              </div>
                            </div>
                            <div class="reply-content">
                              {{ reply.content }}
                            </div>
                            <div v-if="reply.images && reply.images.length > 0" class="reply-images">
                              <button v-for="(img, imgIndex) in reply.images" :key="imgIndex" type="button" class="reply-image"
                                :aria-label="`查看回复图片 ${imgIndex + 1}`" @click="viewImages(reply.images, imgIndex)">
                                <img :src="getProductImageUrl(img)" :alt="`回复图片${imgIndex + 1}`" @error="handleImageError" />
                              </button>
                            </div>

                            <!-- 如果有更深层的回复（二级回复） -->
                            <div v-if="reply.children && reply.children.length > 0" class="reply-replies">
                              <div v-for="subReply in reply.children" :key="subReply.commentId"
                                class="sub-reply-item">
                                <div class="sub-reply-header">
                                  <img :src="subReply.avatar"
                                    :alt="subReply.nickName" class="sub-reply-avatar" @error="handleImageError($event, DEFAULT_AVATAR_IMAGE)" />
                                  <div class="sub-reply-user-info">
                                    <div class="sub-reply-user-name">
                                      <span v-if="subReply.userId === shopInfo.userId" class="shop-tag">商家</span>
                                      {{ subReply.isAnonymous === 1 ? '匿名用户' : (subReply.nickName ||
                                        `用户${subReply.userId}`) }}
                                    </div>
                                    <div class="sub-reply-time">{{ formatTime(subReply.createTime) }}</div>
                                  </div>
                                </div>
                                <div class="sub-reply-content">
                                  {{ subReply.content }}
                                </div>
                                <div v-if="subReply.images && subReply.images.length > 0" class="sub-reply-images">
                                  <button v-for="(img, imgIndex) in subReply.images" :key="imgIndex" type="button"
                                    class="sub-reply-image" :aria-label="`查看二级回复图片 ${imgIndex + 1}`"
                                    @click="viewImages(subReply.images, imgIndex)">
                                    <img :src="getProductImageUrl(img)" :alt="`二级回复图片${imgIndex + 1}`" @error="handleImageError" />
                                  </button>
                                </div>
                              </div>
                            </div>
                          </div>
                        </div>

                        <div class="comment-footer">
                          <button type="button" class="comment-like-button"
                            :aria-pressed="Boolean(comment.likedByCurrentUser)"
                            :aria-label="`${comment.likedByCurrentUser ? '取消有用评价' : '觉得这条评价有用'}，${comment.likeCount || 0} 人觉得有用`"
                            :disabled="commentLikeBusyIds.has(comment.commentId)"
                            @click="toggleCommentLike(comment)">
                            👍 {{ comment.likedByCurrentUser ? '已觉得有用' : '觉得有用' }} · {{ comment.likeCount || 0 }}
                          </button>
                          <span class="reply-count" v-if="comment.replyCount > 0">💬 {{ comment.replyCount }}</span>
                        </div>
                      </div>
                    </template>
                  </div>

                  <div v-else class="no-comments">
                    <div class="empty-state">
                      <el-icon>
                        <ChatDotRound />
                      </el-icon>
                      <p>暂无评价</p>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>

  <!-- 购买弹窗 -->
  <PurchaseDialog v-model="purchaseDialogVisible" :products="purchaseProducts" :order="purchaseOrder"
    :processing="checkoutInFlight" @pay-later="handlePayLater" @pay-now="handlePayNow"
    @cancel="purchaseDialogVisible = false" />
  <el-image-viewer v-if="imagePreview" :url-list="imagePreview.urls" :initial-index="imagePreview.index"
    teleported hide-on-click-modal @close="imagePreview = null" />
</template>

<style scoped>
.image-count, .out-of-stock { position: absolute; color: white; background: #1b2434ba; font-size: 12px; padding: 6px 12px; border-radius: 24px; }
.image-count { right: 14px; bottom: 14px; }
.out-of-stock { font-size: 16px; padding: 12px 24px; }
.product-detail .shop-card { grid-area: seller; padding: 18px 20px; }
.detail-comparison { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.shop-header, .shop-rating, .shop-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 14px; }
.shop-info { min-width: 0; flex: 1 1 140px; }
.shop-name { font-weight: 620; font-size: 16px; overflow-wrap: anywhere; }
.shop-logo img { display: block; object-fit: contain; width: 50px; height: 50px; border-radius: 14px; border: 1px solid var(--shop-line); }
.shop-rating { margin-top: 4px; font-size: 12px; gap: 6px; color: var(--shop-muted); }
.rating-score, .score-main { font-weight: 700; color: var(--shop-accent); }
.star { color: #d5dae0; }
.star.active { color: #ee942b; }
.shop-actions { gap: 8px; }
.shop-actions .el-button { font-size: 13px; padding: 10px 14px; margin: 0; height: 36px; border-radius: 10px; }
.shop-actions .contact-service { color: var(--shop-accent-strong); background: var(--shop-accent-soft); border-color: var(--shop-accent-line); }
.offer-score { padding: 0; align-self: flex-start; color: var(--shop-accent-strong); border: 0; background: none; font-size: 13px; cursor: pointer; margin-bottom: 12px; }
.product-detail .btn.add-cart { background: var(--shop-ink); color: white; }
.product-detail .btn.favorite { background: var(--shop-page); border: 1px solid var(--shop-line); font-size: 22px; }
.product-detail .favorite[aria-pressed="true"] { background: #fff7e2; color: #ce8200; border-color: #f2d296; }
.cart-added, .favorited { animation: cart-confirm .22s var(--shop-ease); }
@keyframes cart-confirm { 45% { transform: translateY(-3px) scale(1.28); } }
.ask-gogo-btn {
  margin-top: 14px; display: flex; align-items: center; justify-content: flex-start; gap: 9px; border: 0; text-align: left; padding: 16px;
  border-radius: 12px; color: #334d82; background: #eff4fc; font-size: 14px; font-weight: 600; cursor: pointer;
}
.ask-gogo-btn small { font-weight: 400; color: #526484; }
.ask-gogo-arrow { margin-left: auto; font-size: 17px; transition: transform .16s; }
.ask-gogo-btn:hover .ask-gogo-arrow { transform: translateX(3px); }
.product-detail-text { white-space: pre-wrap; line-height: 1.85; overflow-wrap: anywhere; margin: 16px auto; max-width: 900px; }
.product-detail-text h3 { margin: 0 0 8px; }
.tab-pane { animation: var(--shop-enter); }
.comments-overview { display: flex; flex-wrap: wrap; gap: 38px; align-items: center; background: var(--shop-page); border-radius: 16px; padding: 22px; }
.overview-score, .empty-state, .loading-comments { text-align: center; color: var(--shop-muted); }
.empty-state, .loading-comments { padding: 36px 16px; }
.empty-state :deep(svg) { max-width: 60px; max-height: 60px; }
.score-main { font-size: 36px; }
.overview-distribution { flex: 1; min-width: 145px; max-width: 380px; }
.distribution-item { display: grid; align-items: center; grid-template-columns: 35px minmax(0,1fr) 40px; gap: 9px; line-height: 22px; font-size: 12px; }
.progress-bar { height: 6px; border-radius: 6px; overflow: hidden; background: #e5e7eb; }
.progress-fill { height: 100%; background: #e89333; transition: width .26s; }
.comment-item { padding: 22px 0; border-bottom: 1px solid var(--shop-line); }
.comment-header, .reply-header, .sub-reply-header, .comment-footer { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
.user-avatar, .reply-avatar, .sub-reply-avatar { width: 38px; height: 38px; border-radius: 50%; object-fit: cover; }
.user-name, .reply-user-name, .sub-reply-user-name { font-weight: 600; overflow-wrap: anywhere; }
.comment-time, .reply-time, .sub-reply-time, .reply-count { color: var(--shop-muted); font-size: 12px; }
.comment-rating { margin-left: auto; }
.comment-content, .reply-content, .sub-reply-content { margin: 14px 0; font-size: 15px; line-height: 1.8; overflow-wrap: anywhere; white-space: pre-wrap; }
.comment-images, .reply-images, .sub-reply-images { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.comment-image, .reply-image, .sub-reply-image { border: 0; background: none; padding: 0; cursor: zoom-in; }
:is(.comment-image,.reply-image,.sub-reply-image) img { display: block; width: 90px; height: 90px; object-fit: cover; border-radius: 12px; }
.comment-replies { background: var(--shop-page); margin: 10px 0; padding: 16px; border-radius: 12px; }
.sub-reply-item { margin: 10px 0 0 20px; }
.comment-like-button, .shop-tag { background: var(--shop-page); border: none; font-size: 12px; border-radius: 18px; padding: 8px 14px; color: var(--shop-muted); cursor: pointer; }
.shop-tag, .comment-like-button[aria-pressed="true"] { background: var(--shop-accent-soft); color: var(--shop-accent-strong); }
@media (max-width: 767px) {
  .product-detail .shop-card { padding: 15px; }
  .shop-actions { flex: 1 0 100%; }
  .shop-actions .el-button { flex: 1; height: 40px; }
  .offer-score { margin-bottom: 8px; }
  .ask-gogo-btn { padding: 14px 10px; gap: 6px; }
  .comments-overview { padding: 15px; gap: 14px; }
  .score-main { font-size: 26px; }
}
@media (max-width:360px) { .ask-gogo-btn small { display: none; } }
</style>
