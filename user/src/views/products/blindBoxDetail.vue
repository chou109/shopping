<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  CircleCheck,
  Timer,
  Plus,
  Minus
} from '@element-plus/icons-vue'
import { createBlindBoxOrder, payOrder, checkBlindBoxPurchase } from '@/api/system/orderInfo'
import { getToken } from '@/utils/auth'
import { handleImageError } from '@/utils/image'
import PurchaseDialog from '@/components/PurchaseDialog/index.vue'
import { getBlindBoxOrderFailureMessage } from '@/utils/blindBoxCheckout.mjs'
import { formatProductPrice } from '@/utils/productDetail.mjs'

// 导入盲盒图片
import BlindBoxImage1 from '@/assets/BlindBox/BlindBox.png'
import BlindBoxImage2 from '@/assets/BlindBox/BlindBox (2).png'
import BlindBoxImage3 from '@/assets/BlindBox/BlindBox (3).webp'
import BlindBoxImage4 from '@/assets/BlindBox/BlindBox (4).png'
import BlindBoxImage5 from '@/assets/BlindBox/BlindBox (5).png'
import BlindBoxImage6 from '@/assets/BlindBox/BlindBox (6).png'
import BlindBoxImage7 from '@/assets/BlindBox/BlindBox (7).png'
import BlindBoxImage8 from '@/assets/BlindBox/BlindBox (8).png'
import BlindBoxImage9 from '@/assets/BlindBox/BlindBox (9).png'
import BlindBoxImage10 from '@/assets/BlindBox/BlindBox (10).png'
import BlindBoxImage11 from '@/assets/BlindBox/BlindBox (11).png'
import BlindBoxImage12 from '@/assets/BlindBox/BlindBox (12).png'

const route = useRoute()
const router = useRouter()

const ensureLoginForAction = () => {
  if (getToken()) return true

  ElMessage.warning('请先登录后再购买')
  router.push({ path: '/login', query: { redirect: route.fullPath } })
  return false
}

// 直接创建图片URL数组
const imageUrls = [
  BlindBoxImage1, BlindBoxImage2, BlindBoxImage3,
  BlindBoxImage4, BlindBoxImage5, BlindBoxImage6,
  BlindBoxImage7, BlindBoxImage8, BlindBoxImage9,
  BlindBoxImage10, BlindBoxImage11, BlindBoxImage12
].map(img => {
  return img && typeof img === 'object' && 'default' in img ? img.default : img
})

// 商品数据 - 固定盲盒商品信息
const product = ref({
  id: 9999,
  name: "随机商品盲盒",
  price: 500,
  mainImage: imageUrls[0],
  subImages: imageUrls,
  categoryId: 0,
  categoryName: "盲盒商品",
  shopId: null,
  category: {},
  isBlindBox: true
})

// 商品图片相关
const currentImageIndex = ref(0)
const quantity = ref(1)

// 购买弹窗相关
const purchaseDialogVisible = ref(false)
const checkoutInFlight = ref(false)
const checkoutPreparing = ref(false)
const purchaseProducts = ref([])
const purchaseOrder = ref({})

// 抽奖弹窗相关
const lotteryDialogVisible = ref(false)
const lotteryResult = ref(null)
const confirmingPayment = ref(false)
const paymentConfirmed = ref(false)

// 放大镜相关
const zoomVisible = ref(false)
const zoomImageUrl = ref(imageUrls[0])
const mainImageRef = ref(null)

// 获取当前图片URL
const getCurrentImage = () => {
  return imageUrls[currentImageIndex.value] || imageUrls[0]
}

// 格式化价格
const formatPrice = formatProductPrice

// 放大镜功能 - 修复版本
const handleImageMouseEnter = () => {
  const currentImage = getCurrentImage()
  if (currentImage) {
    zoomImageUrl.value = currentImage
    zoomVisible.value = true
  }
}

const handleImageMouseMove = (event) => {
  if (!zoomVisible.value || !mainImageRef.value) return
  
  const container = event.currentTarget
  const rect = container.getBoundingClientRect()
  
  // 计算鼠标在图片上的位置百分比
  const mouseX = event.clientX - rect.left
  const mouseY = event.clientY - rect.top
  
  const width = rect.width
  const height = rect.height
  
  // 确保鼠标位置在图片范围内
  if (mouseX < 0 || mouseX > width || mouseY < 0 || mouseY > height) return
  
  // 计算放大镜中显示的区域
  const xPercent = (mouseX / width) * 100
  const yPercent = (mouseY / height) * 100
  
  // 更新放大镜图片的transform
  const zoomImage = document.querySelector('.zoom-image')
  if (zoomImage) {
    zoomImage.style.transformOrigin = `${xPercent}% ${yPercent}%`
    zoomImage.style.transform = 'scale(2)'
  }
}

const handleImageMouseLeave = () => {
  zoomVisible.value = false
  // 重置transform
  const zoomImage = document.querySelector('.zoom-image')
  if (zoomImage) {
    zoomImage.style.transform = 'scale(1)'
  }
}

// 切换主图
const changeMainImage = (index) => {
  currentImageIndex.value = index
  const newImage = getCurrentImage()
  if (newImage) {
    zoomImageUrl.value = newImage
    // 重置transform
    const zoomImage = document.querySelector('.zoom-image')
    if (zoomImage) {
      zoomImage.style.transform = 'scale(1)'
    }
  }
}

// 数量变化处理
// 立即购买
const handleBuyNow = async () => {
  if (checkoutPreparing.value || purchaseDialogVisible.value || checkoutInFlight.value) return
  if (!ensureLoginForAction()) return

  if (!product.value.id) {
    ElMessage.warning('商品信息不完整')
    return
  }

  checkoutPreparing.value = true
  try {
    // 先检查盲盒购买资格
    const checkRes = await checkBlindBoxPurchase()
    if (checkRes.code !== 200) {
      ElMessage.warning(checkRes.msg || '每个用户只能购买一次盲盒')
      return
    }

    // 准备购买数据，但不生成订单
    purchaseOrder.value = {
      // 创建临时订单对象
      orderNo: '',
      totalAmount: product.value.price * quantity.value,
      orderStatus: 0, // 待支付状态
      isBlindBox: true,
      blindBoxProduct: {
        name: product.value.name,
        mainImage: imageUrls[0],
        price: product.value.price,
        quantity: quantity.value
      }
    }
    
    // 设置购买弹窗数据
    purchaseProducts.value = [{
      name: product.value.name,
      mainImage: imageUrls[0],
      price: product.value.price,
      quantity: quantity.value
    }]
    
    // 显示支付弹窗而不是直接显示抽奖弹窗
    purchaseDialogVisible.value = true
  } catch (error) {
    console.error('购买失败:', error)
    ElMessage.error('购买失败，请稍后重试')
  } finally {
    checkoutPreparing.value = false
  }
}

// 稍后支付
const handlePayLater = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  try {
    const response = await createBlindBoxOrder(orderData.addressId)
    if (response.code !== 200) throw new Error(response.msg || '创建盲盒订单失败')
    ElMessage.success('奖品已抽取并生成待支付订单')
    purchaseDialogVisible.value = false
    router.push('/user/orders')
  } catch (error) {
    ElMessage.error(error.message || '创建订单失败，请稍后重试')
  } finally {
    checkoutInFlight.value = false
  }
}

// 立即支付
const handlePayNow = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  try {
    const createResponse = await createBlindBoxOrder(orderData.addressId)
    if (createResponse.code !== 200) throw new Error(createResponse.msg || '创建盲盒订单失败')
    const order = createResponse.data
    if (order?.orderNo) purchaseOrder.value.orderNo = order.orderNo
    const prize = order.orderDetails?.[0]
    if (!order.orderNo || !prize) throw new Error('服务端未返回有效的抽奖结果')
    purchaseOrder.value.paymentType = orderData.paymentType
    lotteryResult.value = {
      name: prize.productName?.replace('【盲盒】', '') || '中奖商品',
      image: prize.productMainImage,
      productId: prize.productId
    }
    lotteryDialogVisible.value = true
    purchaseDialogVisible.value = false
    confirmingPayment.value = true
    paymentConfirmed.value = false
    const payResponse = await payOrder(order.orderNo, orderData.paymentType)
    if (payResponse.code !== 200) {
      ElMessage.warning('奖品已锁定，订单仍待支付，可在订单页面继续支付')
      return
    }
    paymentConfirmed.value = true
    ElMessage.success(`已抽中${lotteryResult.value.name}，支付成功`)
  } catch (error) {
    if (purchaseOrder.value.orderNo) {
      ElMessage.warning(getBlindBoxOrderFailureMessage(purchaseOrder.value.orderNo))
    } else {
      ElMessage.error(error.message || '创建盲盒订单失败，请稍后重试')
    }
  } finally {
    confirmingPayment.value = false
    checkoutInFlight.value = false
  }
}

const viewOrder = () => {
  if (!purchaseOrder.value.orderNo) return
  lotteryDialogVisible.value = false
  router.push('/user/orders')
}

onMounted(() => {
  // 确保放大镜图片URL正确初始化
  zoomImageUrl.value = getCurrentImage()
  // 预热抽奖池
})
</script>

<template>
  <div class="product-detail blind-offer">
    <!-- 面包屑导航 -->
    <div class="breadcrumb-nav">
      <RouterLink class="market-brand" to="/" aria-label="ESHOP 首页"><span class="eshop-mark" aria-hidden="true"></span>ESHOP</RouterLink>
      <div class="container">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item>盲盒</el-breadcrumb-item>
          <el-breadcrumb-item>{{ product.name }}</el-breadcrumb-item>
        </el-breadcrumb>
      </div>
    </div>

    <!-- 主商品区域 -->
    <div class="product-main">
      <div class="container">
        <div class="product-layout">
          <div class="product-gallery">
            <!-- 主图区域 -->
            <div class="main-image-area">
              <div class="main-image-container"
                @mouseenter="handleImageMouseEnter"
                @mousemove="handleImageMouseMove"
                @mouseleave="handleImageMouseLeave">
                <img
                  :src="getCurrentImage()"
                  :alt="product.name"
                  class="main-image"
                  ref="mainImageRef"
                  @error="handleImageError"
                />
              </div>

              <!-- 放大镜预览区域 -->
              <div v-show="zoomVisible" class="zoom-preview">
                <div class="zoom-image-container">
                  <img
                    :src="zoomImageUrl"
                    :alt="product.name"
                    class="zoom-image"
                    @error="handleImageError"
                    :style="{
                      width: '100%',
                      height: '100%',
                      objectFit: 'contain'
                    }"
                  />
                </div>
              </div>
            </div>

            <!-- 缩略图列表 -->
            <div class="thumbnail-list">
              <button v-for="(img, index) in imageUrls" :key="index" type="button"
                :class="['thumbnail-item', { active: currentImageIndex === index }]"
                :aria-label="`查看第 ${index + 1} 张盲盒图片`" :aria-pressed="currentImageIndex === index"
                @click="changeMainImage(index)">
                <img :src="img" :alt="`${product.name}-${index + 1}`" @error="handleImageError" />
              </button>
            </div>
          </div>

          <div class="info-card">
            <!-- 商品标题 -->
            <span class="box-label">每人限购一次</span>
            <h1 class="product-title">{{ product.name }}</h1>
            <p class="product-subtitle">下单后随机抽取一件商品，图片仅展示部分款式。</p>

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
                <span class="stock">每人限购 1 件</span>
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
              <div class="service-item">
                <el-icon>
                  <CircleCheck />
                </el-icon>
                <span>盲盒下单后占用限购次数，付款后不支持退款</span>
              </div>
            </div>

            <!-- 数量选择（盲盒限购1件） -->
            <div class="quantity-section">
              <div id="blind-box-quantity-label" class="quantity-label">数量</div>
              <div class="quantity-control">
                <button type="button" class="quantity-btn minus" aria-label="减少购买数量" disabled>
                  <el-icon>
                    <Minus />
                  </el-icon>
                </button>
                <input v-model.number="quantity" type="number" min="1" max="1" aria-labelledby="blind-box-quantity-label"
                  class="quantity-input" readonly />
                <button type="button" class="quantity-btn plus" aria-label="增加购买数量" disabled>
                  <el-icon>
                    <Plus />
                  </el-icon>
                </button>
              </div>
            </div>

            <!-- 操作按钮 -->
            <div class="action-buttons">
              <!-- 盲盒不支持加入购物车，只能直接购买 -->
              <button type="button" class="btn buy-now full-width" @click="handleBuyNow"
                :disabled="checkoutInFlight || checkoutPreparing">
                {{ checkoutPreparing ? '正在检查购买资格…' : '立即购买' }}
              </button>
            </div>
          </div>

          <!-- 商品详情区域 -->
          <div class="product-tabs">
            <div class="tabs-header">
              <h2 class="tab-item active">
                图文详情
              </h2>
            </div>

            <div class="tabs-content">
              <!-- 图文详情 -->
              <div class="tab-pane detail-pane">
                <div class="detail-images">
                  <div v-for="(img, index) in imageUrls" :key="index" class="detail-image-item">
                    <img :src="img" :alt="`${product.name}-图${index + 1}`" loading="lazy" @error="handleImageError" />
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
    :processing="checkoutInFlight" @pay-later="handlePayLater" @pay-now="handlePayNow" />

  <!-- 抽奖弹窗 -->
  <el-dialog
    v-model="lotteryDialogVisible"
    title="盲盒订单" align-center append-to-body
    width="500px"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    :show-close="!confirmingPayment"
  >
    <div class="lottery-container">
      <div v-if="confirmingPayment" class="lottery-drawing">
        <img src="@/assets/images/BlindBox.png" alt="盲盒抽奖" class="blind-box-image" />
        <div class="drawing-text">已抽取商品，正在确认支付…</div>
      </div>
      <div v-else-if="lotteryResult" class="lottery-result" role="status">
        <div class="result-title">{{ paymentConfirmed ? '支付成功' : '支付结果待确认' }}</div>
        <div class="result-prize">{{ lotteryResult.name }}</div>
        <div class="result-info">{{ paymentConfirmed ? '奖品已写入订单，等待商家发货' : '奖品已锁定，请在订单页核对支付状态' }}</div>
      </div>
    </div>
    <template #footer>
      <el-button v-if="lotteryResult && !confirmingPayment" type="primary" @click="viewOrder">查看订单</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.blind-offer .box-label { align-self: flex-start; color: #694219; background: #ffebba; font-size: 13px; font-weight: 600; border-radius: 20px; padding: 6px 12px; margin-bottom: 14px; }
.blind-offer .full-width { grid-column: 1/-1; }
.blind-offer .info-card { background: radial-gradient(ellipse at top right,#fff1d5,transparent 48%),white; }
.blind-offer .service-item:last-child { color: var(--shop-accent-strong); font-weight: 600; }
.zoom-preview { position: absolute; background: white; inset: 0 auto auto calc(100% + 18px); width: 100%; height: 100%; z-index: 4; border-radius: 18px; box-shadow: var(--shop-shadow); overflow: hidden; pointer-events: none; }
.zoom-image-container { width: 100%; height: 100%; }
.lottery-container { padding: 28px 16px; border-radius: 16px; text-align: center; color: var(--shop-ink); background: linear-gradient(120deg,#ffedd3,#fff5ed); }
.blind-box-image { width: 100px; height: 100px; object-fit: contain; animation: draw .55s alternate infinite ease-in-out; }
@keyframes draw { to { transform: translateY(-6px) rotate(6deg); } }
.lottery-result { animation: shop-pop .24s var(--shop-ease); }
.result-title { font-size: 22px; font-weight: 690; }
.result-prize { margin: 16px auto 10px; font-size: 18px; font-weight: 600; color: var(--shop-accent-strong); }
.result-info { color: var(--shop-muted); }
@media (max-width:767px), (hover:none) {
  .zoom-preview { display: none; }
  .blind-offer .main-image-container { cursor: default; }
}
</style>
