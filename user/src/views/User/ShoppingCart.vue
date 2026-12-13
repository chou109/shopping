<template>
  <div class="shopping-cart">
    <!-- 购物车内容 -->
    <div class="cart-content" v-loading="loading">
      <div v-if="loadError" class="cart-load-error" role="alert">
        <span>{{ loadError }}</span>
        <el-button link type="primary" :disabled="loading" @click="loadCartData">重试</el-button>
      </div>
      <div v-if="cartItems.length > 0" class="cart-container">
        <!-- 左侧商品列表 -->
        <div class="cart-list-section">
          <!-- 购物车工具栏 -->
          <div class="cart-toolbar">
            <div class="toolbar-left">
              <el-checkbox v-model="isAllSelected" :disabled="selectionBatchSaving || selectionSavingIds.size > 0 || cartInteractionLocked"
                @change="handleSelectAll" :indeterminate="isIndeterminate">
                全选
              </el-checkbox>
              <span class="selected-count" role="status">已选 {{ selectedQuantity }} 件</span>
            </div>
            <div class="toolbar-right">
              <el-button link @click="handleBatchDelete" :disabled="selectedCount === 0 || cartInteractionLocked" :loading="batchDeleting">
                删除选中
              </el-button>
              <el-button type="danger" link :disabled="cartInteractionLocked || cartMutationInFlight"
                :loading="clearingCart" @click="handleClearCart">清空购物车</el-button>
            </div>
          </div>

          <!-- 商品列表 -->
          <div class="cart-items">
            <div v-for="item in cartItems" :key="item.id" class="cart-item" :class="{ selected: item.selected }">
              <div class="item-select">
                <el-checkbox v-model="item.selected" :aria-label="`选择商品：${item.productName}`"
                  :disabled="selectionBatchSaving || selectionSavingIds.has(item.id) || cartInteractionLocked"
                  @change="handleItemSelect(item)" />
              </div>

              <div class="item-content">
                <!-- 商品图片 -->
                <router-link class="item-image" :to="productDetailLocation(item)"
                  :aria-label="`查看商品：${item.productName}`">
                  <img
                    :src="isBlindBoxCartItem(item) ? BLIND_BOX_IMAGE : getProductImageUrl(item.productMainImage)"
                    :alt="item.productName" @error="handleImageError" />
                </router-link>

                <!-- 商品信息 -->
                <div class="item-info">
                  <router-link v-if="item.shopName && item.product?.shopId" class="cart-store" :to="{ path: '/shop', query: { id: item.product.shopId } }">
                    <el-icon><Shop /></el-icon>{{ item.shopName }}
                  </router-link>
                  <h3 class="product-name">
                    <router-link class="product-name-link" :to="productDetailLocation(item)">
                      {{ item.productName }}
                    </router-link>
                  </h3>
                  <p v-if="item.productSubtitle" class="product-subtitle">{{ item.productSubtitle }}</p>
                  <p v-if="item.priceChanged" class="price-change">价格已更新，结算按当前价</p>
                  <p v-if="cartItemIssue(item)" class="stock-warning">{{ cartItemIssue(item) }}</p>
                  <p v-else-if="cartItemStock(item) != null" class="item-stock">库存 {{ cartItemStock(item) }} 件</p>
                  <div class="product-spec" v-if="item.specifications">
                    {{ item.specifications }}
                  </div>
                </div>

                <!-- 价格和数量控制区域 -->
                <div class="item-controls">
                  <!-- 价格 -->
                  <div class="price-section">
                    <span class="current-price">¥{{ formatPrice(item.productUnitPrice) }}</span>
                  </div>

                  <!-- 数量控制 -->
                  <div class="quantity-control">
                    <el-input-number :model-value="item.quantity" :min="1" :precision="0" :max="Math.max(item.quantity, cartItemStock(item) ?? 999)"
                      :aria-label="`${item.productName}的数量`"
                      :disabled="quantitySavingIds.has(item.id) || cartItemStock(item) === 0 || Number(item.product?.status) !== 1 || cartInteractionLocked"
                      @change="updateQuantity(item, $event)" />
                  </div>

                  <!-- 小计 -->
                  <div class="total-price">小计 ¥{{ formatPrice(item.productTotalPrice) }}</div>
                </div>

                <!-- 操作按钮 -->
                <div class="item-actions">
                  <el-button text :loading="deletingCartIds.has(item.id)"
                    :disabled="deletingCartIds.has(item.id) || favoriteSavingIds.has(item.id) || cartInteractionLocked" @click="handleDeleteItem(item.id)">
                    删除
                  </el-button>
                  <el-button type="primary" text :loading="favoriteSavingIds.has(item.id)"
                    :disabled="favoriteSavingIds.has(item.id) || deletingCartIds.has(item.id) || batchDeleting || clearingCart || cartInteractionLocked"
                    @click="moveToFavorites(item)">
                    移入收藏
                  </el-button>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 右侧结算面板 -->
        <div class="checkout-section">
          <div class="checkout-panel">
            <div class="panel-header">
              <h3>结算信息</h3>
            </div>

            <el-alert
              v-if="hasMultipleSelectedShops"
              class="multi-shop-alert"
              title="所选商品来自多个店铺，请按店铺分开选择并结算"
              type="warning"
              :closable="false"
              show-icon
            />

            <el-alert v-else-if="invalidSelection" type="warning" :closable="false" show-icon
              title="所选商品中有无法结算的商品，请调整数量或取消选择。" />
            <div class="price-details">
              <div class="price-row">
                <span class="label">商品总价</span>
                <span class="value">¥{{ formatPrice(selectedTotalPrice) }}</span>
              </div>
              <div class="price-row total">
                <span class="label">应付金额</span>
                <span class="value total-amount">¥{{ formatPrice(actualTotalPrice) }}</span>
              </div>
            </div>

            <div class="checkout-actions">
              <el-button type="primary" size="large" class="checkout-btn"
                :disabled="selectedCount === 0 || hasMultipleSelectedShops || invalidSelection || loading || !!loadError || cartInteractionLocked || cartMutationInFlight"
                @click="handleCheckout">
                去结算 ({{ selectedQuantity }}件)
              </el-button>

              <div class="security-tips">
                <el-icon>
                  <Lock />
                </el-icon>
                <span>账户余额支付</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 空购物车状态 -->
      <div v-else-if="!loading && !loadError" class="empty-cart">
        <el-empty description="购物车还是空的">
          <el-button type="primary" @click="goShopping">去逛逛</el-button>
        </el-empty>
      </div>
    </div>
  </div>

  <!-- 购买弹窗 -->
  <PurchaseDialog v-model="purchaseDialogVisible" :products="purchaseProducts" :order="purchaseOrder"
    :processing="checkoutInFlight" @pay-later="handlePayLater" @pay-now="handlePayNow"
    @cancel="purchaseDialogVisible = false" />

</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useListReturn } from '@/composables/useListReturn.mjs'
import { Lock, Shop } from '@element-plus/icons-vue'
import { BLIND_BOX_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { listCart, updateCart, delCart, batchDelCart, clearCart, batchSelectCart } from '@/api/system/cart'
import { createOrderFromCart, payOrder } from '@/api/system/orderInfo'
import { addFavorite, checkFavorite } from '@/api/system/favorite'
import { isBlindBoxProduct } from '@/utils/product'
import { moveCartItemToFavorite } from '@/utils/cartFavorite.mjs'
import { formatProductPrice } from '@/utils/productDetail.mjs'
import PurchaseDialog from '@/components/PurchaseDialog/index.vue'

const router = useRouter()
const { restoreScroll } = useListReturn()
const store = useStore()
const loading = ref(false)
const loadError = ref('')
let cartLoadRequestId = 0
const batchDeleting = ref(false)
const clearingCart = ref(false)
const selectionSavingIds = ref(new Set())
const selectionBatchSaving = ref(false)
const quantitySavingIds = ref(new Set())
const deletingCartIds = ref(new Set())
const favoriteSavingIds = ref(new Set())

// 购物车数据
const cartItems = ref([])

// 购买弹窗相关
const purchaseDialogVisible = ref(false)
const checkoutInFlight = ref(false)
const purchaseProducts = ref([])
const purchaseOrder = ref({})
const cartInteractionLocked = computed(() => purchaseDialogVisible.value || checkoutInFlight.value)
const cartMutationInFlight = computed(() => selectionBatchSaving.value || selectionSavingIds.value.size > 0
  || quantitySavingIds.value.size > 0 || batchDeleting.value || clearingCart.value
  || deletingCartIds.value.size > 0 || favoriteSavingIds.value.size > 0)

// 计算属性
const selectedItems = computed(() => {
  return cartItems.value.filter(item => item.selected)
})

const selectedCount = computed(() => {
  return selectedItems.value.length
})

const selectedQuantity = computed(() => selectedItems.value.reduce((sum, item) => sum + Number(item.quantity), 0))
const invalidSelection = computed(() => selectedItems.value.some(cartItemIssue))

const hasMultipleSelectedShops = computed(() => {
  const shopIds = new Set(selectedItems.value.map(item => item.product?.shopId ?? null))
  return shopIds.size > 1
})

const isAllSelected = computed({
  get: () => cartItems.value.length > 0 && cartItems.value.every(item => item.selected),
  set: (value) => {
    cartItems.value.forEach(item => {
      item.selected = value
    })
  }
})

const isIndeterminate = computed(() => {
  return selectedCount.value > 0 && selectedCount.value < cartItems.value.length
})

const selectedTotalPrice = computed(() => {
  return selectedItems.value.reduce((total, item) => {
    return total + (item.productUnitPrice * item.quantity)
  }, 0)
})

const actualTotalPrice = computed(() => {
  return selectedTotalPrice.value
})

// 方法
const formatPrice = formatProductPrice

// 加载购物车数据
const loadCartData = async () => {
  const requestId = ++cartLoadRequestId
  loading.value = true
  loadError.value = ''
  try {
    const userId = store.state.user?.userId
    if (!userId) {
      ElMessage.warning('请先登录')
      router.push('/login')
      return
    }

    const response = await listCart()
    if (requestId !== cartLoadRequestId) return
    if (response.code === 200) {
      cartItems.value = Array.isArray(response.data) ? response.data : []
      // 计算小计并转换selected为布尔值
      cartItems.value.forEach(item => {
        // 后端返回的selected是数字(0/1)，需要转换为布尔值
        item.selected = item.selected === 1 || item.selected === true
        const currentPrice = item.product?.price
        item.priceChanged = currentPrice != null && Number(currentPrice) !== Number(item.productUnitPrice)
        if (currentPrice != null) {
          item.productUnitPrice = Number(currentPrice)
        }
        item.productTotalPrice = Number(item.productUnitPrice || 0) * Number(item.quantity || 0)
      })
    } else {
      loadError.value = response.msg || '获取购物车数据失败，请重试'
    }

  } catch (error) {
    if (requestId !== cartLoadRequestId) return
    console.error('加载购物车数据失败:', error)
    loadError.value = error.message || '加载购物车数据失败，请检查网络后重试'
  } finally {
    if (requestId === cartLoadRequestId) loading.value = false
  }
}

// 全选/取消全选
const handleSelectAll = async (selected) => {
  if (cartInteractionLocked.value || selectionBatchSaving.value || selectionSavingIds.value.size > 0) return
  selectionBatchSaving.value = true
  try {
    // 更新前端状态
    cartItems.value.forEach(item => {
      item.selected = selected
    })
    // 调用API更新后端状态
    const response = await batchSelectCart(selected ? 1 : 0)
    if (response.code !== 200) throw new Error(response.msg || '更新失败')
    // ElMessage.success('选择状态已更新')
  } catch (error) {
    console.error('更新全选状态失败:', error)
    ElMessage.error('更新失败')
    await loadCartData()
  } finally {
    selectionBatchSaving.value = false
  }
}

// 单个商品选择
const handleItemSelect = async (item) => {
  if (cartInteractionLocked.value || selectionBatchSaving.value || selectionSavingIds.value.has(item.id)) return
  selectionSavingIds.value = new Set([...selectionSavingIds.value, item.id])
  try {
    const response = await updateCart(item.id, {
      selected: item.selected ? 1 : 0
    })
    if (response.code !== 200) throw new Error(response.msg || '更新失败')
  } catch (error) {
    console.error('更新商品选择状态失败:', error)
    ElMessage.error(error.message || '更新失败，正在重新读取购物车状态')
    // 请求失败可能发生在服务端已写入、客户端未收到响应时，以服务端状态为准。
    await loadCartData()
  } finally {
    const savingIds = new Set(selectionSavingIds.value)
    savingIds.delete(item.id)
    selectionSavingIds.value = savingIds
  }
}

const updateQuantity = async (item, quantity) => {
  if (cartInteractionLocked.value || quantitySavingIds.value.has(item.id) || !Number.isSafeInteger(quantity)) return
  item.quantity = quantity
  await updateCartItem(item)
}

// 更新购物车商品
const updateCartItem = async (item) => {
  if (cartInteractionLocked.value || quantitySavingIds.value.has(item.id)) return
  quantitySavingIds.value.add(item.id)
  try {
    // 重新计算小计
    item.productTotalPrice = item.productUnitPrice * item.quantity

    // 调用API更新数据库
    const response = await updateCart(item.id, {
      quantity: item.quantity,
      productTotalPrice: item.productTotalPrice
    })

    if (response.code === 200) {
      return
    }
    throw new Error(response.msg || '更新失败')
  } catch (error) {
    console.error('更新购物车失败:', error)
    ElMessage.error(error.message || '更新失败')
    await loadCartData()
  } finally {
    quantitySavingIds.value.delete(item.id)
  }
}

// 删除单个商品
const handleDeleteItem = async (itemId) => {
  if (cartInteractionLocked.value || deletingCartIds.value.has(itemId) || favoriteSavingIds.value.has(itemId)) return
  deletingCartIds.value.add(itemId)
  try {
    await ElMessageBox.confirm('确定要删除这个商品吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const response = await delCart(itemId)
    if (response.code === 200) {
      cartItems.value = cartItems.value.filter(item => item.id !== itemId)
      ElMessage.success('删除成功')
    } else {
      ElMessage.error(response.msg || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除商品失败:', error)
      ElMessage.error('删除失败')
    }
  } finally {
    deletingCartIds.value.delete(itemId)
  }
}

// 批量删除
const handleBatchDelete = async () => {
  if (cartInteractionLocked.value || batchDeleting.value) return
  if (favoriteSavingIds.value.size > 0) {
    ElMessage.warning('请等待移入收藏操作完成后再删除')
    return
  }
  if (selectedCount.value === 0) {
    ElMessage.warning('请先选择要删除的商品')
    return
  }

  batchDeleting.value = true
  const selectedIds = selectedItems.value.map(item => item.id)
  try {
    await ElMessageBox.confirm(`确定要删除选中的 ${selectedIds.length} 件商品吗？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const response = await batchDelCart(selectedIds)
    if (response.code !== 200) throw new Error(response.msg || '删除失败')
    cartItems.value = cartItems.value.filter(item => !selectedIds.includes(item.id))
    ElMessage.success('删除成功')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      console.error('批量删除失败:', error)
    }
  } finally {
    batchDeleting.value = false
  }
}

// 清空购物车
const handleClearCart = async () => {
  if (cartInteractionLocked.value || clearingCart.value) return
  if (favoriteSavingIds.value.size > 0) {
    ElMessage.warning('请等待移入收藏操作完成后再清空')
    return
  }
  if (cartItems.value.length === 0) {
    ElMessage.warning('购物车已经是空的')
    return
  }

  clearingCart.value = true
  try {
    await ElMessageBox.confirm('确定要清空购物车吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    const response = await clearCart()
    if (response.code === 200) {
      cartItems.value = []
      ElMessage.success('购物车已清空')
    } else {
      ElMessage.error(response.msg || '清空失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('清空购物车失败:', error)
      ElMessage.error('清空失败')
    }
  } finally {
    clearingCart.value = false
  }
}

// 去结算
const handleCheckout = async () => {
  if (loading.value || cartInteractionLocked.value) return
  if (cartMutationInFlight.value) {
    ElMessage.warning('请等待购物车更新完成后再结算')
    return
  }
  const selected = selectedItems.value
  if (selected.length === 0) {
    ElMessage.warning('请先选择要结算的商品')
    return
  }
  if (hasMultipleSelectedShops.value) {
    ElMessage.warning('所选商品来自多个店铺，请按店铺分开选择并结算')
    return
  }
  if (invalidSelection.value || loadError.value) return

  purchaseProducts.value = selected.map(item => ({
    name: item.productName,
    mainImage: item.productMainImage,
    price: item.productUnitPrice,
    quantity: item.quantity
  }))
  purchaseOrder.value = {
    cartIds: selected.map(item => item.id),
    requestId: crypto.randomUUID(),
    payment: actualTotalPrice.value
  }
  purchaseDialogVisible.value = true
}

const createCartOrder = async (addressId) => {
  const { cartIds, payment, requestId } = purchaseOrder.value
  try {
    const response = await createOrderFromCart(addressId, cartIds, payment.toFixed(2), requestId)
    return response.data
  } catch (error) {
    if (error.code === 500) {
      purchaseDialogVisible.value = false
      await loadCartData()
    }
    throw error
  }
}

const handlePayLater = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  try {
    await createCartOrder(orderData.addressId)
    ElMessage.success('订单已创建，请尽快完成支付')
    purchaseDialogVisible.value = false
    await loadCartData()
    router.push('/user/orders')
  } catch (error) {
    if (error.code !== 500) ElMessage.warning('未收到下单结果，可重试本次提交或查看我的订单')
  } finally {
    checkoutInFlight.value = false
  }
}

const handlePayNow = async (orderData) => {
  if (checkoutInFlight.value) return
  checkoutInFlight.value = true
  let createdOrder = null
  try {
    createdOrder = await createCartOrder(orderData.addressId)
    const response = await payOrder(createdOrder.orderNo, orderData.paymentType)
    if (response.code !== 200) throw new Error(response.msg || '支付失败，订单已保留待支付')
    ElMessage.success('支付成功')
    purchaseDialogVisible.value = false
    await loadCartData()
    router.push('/user/orders')
  } catch (error) {
    if (createdOrder) {
      ElMessage.warning('订单已创建，支付结果需确认；请前往订单页面查看订单状态')
      purchaseDialogVisible.value = false
      await loadCartData()
      router.push('/user/orders')
    } else {
      if (error.code !== 500) ElMessage.warning('未收到下单结果，可重试本次提交或查看我的订单')
    }
  } finally {
    checkoutInFlight.value = false
  }
}

// 移入收藏：收藏确认成功后再从购物车删除，避免失败时丢失商品。
const moveToFavorites = async (item) => {
  if (cartInteractionLocked.value || favoriteSavingIds.value.has(item.id) || deletingCartIds.value.has(item.id)
    || batchDeleting.value || clearingCart.value) return
  favoriteSavingIds.value.add(item.id)
  try {
    const result = await moveCartItemToFavorite({
      productId: item.productId,
      cartItemId: item.id,
      checkFavorite,
      addFavorite,
      removeCartItem: delCart
    })
    cartItems.value = cartItems.value.filter(cartItem => cartItem.id !== item.id)
    ElMessage.success(result.alreadyFavorite ? '商品已在收藏中，并已从购物车移除' : '已移入收藏')
  } catch (error) {
    console.error('移入收藏失败:', error)
    if (error.favoriteSaved) {
      await loadCartData()
      if (!cartItems.value.some(cartItem => cartItem.id === item.id)) {
        ElMessage.success(error.alreadyFavorite ? '商品已在收藏中，并已从购物车移除' : '已移入收藏')
      } else {
        ElMessage.warning(error.alreadyFavorite
          ? '商品已在收藏中，但未能从购物车移除，请重试'
          : '商品已加入收藏，但未能从购物车移除，请重试')
      }
    } else {
      ElMessage.error(error.message || '移入收藏失败')
    }
  } finally {
    favoriteSavingIds.value.delete(item.id)
  }
}

const isBlindBoxCartItem = (item) => isBlindBoxProduct(item.product || {
  productId: item.productId,
  isBlindBox: item.isBlindBox
})

const cartItemStock = (item) => {
  const stock = item.product?.stock ?? item.stock
  return stock == null ? null : Number(stock)
}

function cartItemIssue(item) {
  if (isBlindBoxCartItem(item)) return '盲盒需在盲盒页面购买'
  if (Number(item.product?.status) !== 1) return '商品已下架'
  const stock = cartItemStock(item)
  if (stock === 0) return '暂时缺货'
  if (stock != null && item.quantity > stock) return `仅剩 ${stock} 件，请调整数量`
  return ''
}

const productDetailLocation = (item) => ({
  path: isBlindBoxCartItem(item) ? '/product/blind-box' : '/product/detail',
  query: { id: item.productId }
})

// 去购物
const goShopping = () => {
  router.push('/products')
}

onMounted(async () => {
  await loadCartData()
  await restoreScroll()
})
</script>

<style scoped>
.cart-content { min-height: 180px; }
.cart-load-error, .cart-toolbar, .toolbar-left, .toolbar-right, .cart-store, .item-actions, .price-row, .security-tips {
  display: flex; align-items: center; gap: 10px;
}
.cart-load-error { padding: 14px; margin-bottom: 10px; border-radius: 12px; background: #fff0ef; color: #ae3226; }
.cart-container { display: grid; grid-template-columns: minmax(0,1fr) minmax(245px,27%); gap: var(--market-gap); align-items: start; }
.cart-toolbar, .cart-item, .checkout-panel { border: 1px solid var(--shop-line); border-radius: var(--shop-radius); background: white; }
.cart-toolbar { padding: 10px 18px; flex-wrap: wrap; justify-content: space-between; margin-bottom: 12px; }
.toolbar-left, .toolbar-right { gap: 14px; }
.toolbar-right .el-button, .item-actions .el-button { margin-left: 0; min-height: 36px; }
.selected-count, .product-subtitle, .product-spec, .item-stock, .security-tips { color: var(--shop-muted); font-size: 13px; }
.cart-items { display: grid; gap: 12px; }
.cart-item { display: flex; gap: 14px; align-items: center; padding: 18px; transition: border-color .18s, background-color .18s; }
.cart-item.selected { border-color: var(--shop-accent-line); background: #fffcfa; }
.cart-content :deep(.el-checkbox__inner) { width: 18px; height: 18px; border-radius: 5px; }
.cart-content :deep(.el-checkbox__inner::after) { left: 6px; top: 2px; height: 9px; }
.cart-content :deep(.is-indeterminate .el-checkbox__inner::before) { top: 7px; }
.item-content {
  display: grid; grid-template-columns: clamp(92px,12cqi,130px) minmax(0,1fr) auto; gap: 10px 16px; align-items: center;
  grid-template-areas: "photo info controls" "photo actions actions"; flex: 1; min-width: 0; overflow-wrap: anywhere;
}
.item-image { grid-area: photo; background: #f7f7f7; border-radius: 10px; aspect-ratio: 1; overflow: hidden; align-self: start; }
.item-image img { width: 100%; height: 100%; object-fit: contain; padding: 6px; mix-blend-mode: multiply; transition: transform .3s var(--shop-ease); }
.item-info { grid-area: info; align-self: stretch; }
.item-info p { margin: 5px 0 0; }
.cart-store { gap: 5px; width: fit-content; font-size: 13px; color: var(--shop-muted); }
.product-name { margin: 6px 0 0; font-size: 15px; font-weight: 650; line-height: 1.55; }
.product-name-link, .product-subtitle { display: -webkit-box; overflow: hidden; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.product-subtitle { -webkit-line-clamp: 1; }
.price-change, .stock-warning { color: #ab3515; font-size: 13px; font-weight: 600; }
.item-controls { grid-area: controls; display: grid; text-align: right; gap: 10px; }
.current-price { font-size: 18px; font-weight: 700; }
.quantity-control .el-input-number { width: 118px; }
.quantity-control :deep(.el-input__wrapper) { height: 36px; padding-inline: 34px; }
.total-price { color: var(--shop-accent); font-size: 14px; font-weight: 600; }
.item-actions { grid-area: actions; justify-content: flex-end; gap: 4px; }
.item-actions .el-button { padding: 8px 12px; }
.checkout-section { position: sticky; top: 0; }
.checkout-panel { padding: clamp(16px,2cqi,24px); }
.panel-header h3 { font-size: 18px; margin: 0 0 18px; }
.checkout-panel .el-alert { margin-bottom: 12px; padding: 10px; }
.price-row { justify-content: space-between; margin-bottom: 14px; color: var(--shop-muted); }
.price-row.total { border-top: 1px solid var(--shop-line); padding-top: 14px; font-weight: 600; color: var(--shop-ink); }
.total-amount { font-size: 23px; color: var(--shop-accent); overflow-wrap: anywhere; }
.checkout-btn { width: 100%; height: 46px; font-size: 16px; font-weight: 650; }
.security-tips { justify-content: center; margin-top: 12px; gap: 5px; }
@media (hover:hover) {
  .cart-store:hover, .product-name-link:hover { color: var(--shop-accent-strong); }
  .item-image:hover img { transform: scale(1.05); }
}
@container (max-width: 790px) {
  .cart-container { display: flex; flex-direction: column; align-items: stretch; }
  .checkout-section { top: auto; bottom: 0; z-index: 3; }
  .checkout-panel { display: grid; grid-template-columns: 1fr auto; gap: 8px; align-items: center; padding: 12px; box-shadow: 0 -6px 22px rgb(32 36 45 / .07); }
  .checkout-panel .el-alert { grid-column: 1/-1; margin: 0; padding: 6px 10px; }
  .panel-header, .price-row:not(.total), .security-tips { display: none; }
  .price-row.total { flex-wrap: wrap; justify-content: flex-start; gap: 4px 8px; font-size: 12px; border: 0; padding: 0; margin: 0; }
  .total-amount { font-size: 21px; }
  .checkout-btn { font-size: 14px; padding: 0 18px; height: 44px; }
}
@container (max-width: 540px) {
  .cart-toolbar { padding: 7px 12px; gap: 2px; }
  .toolbar-left, .toolbar-right { gap: 8px; }
  .toolbar-right .el-button { font-size: 13px; }
  .cart-item { align-items: flex-start; gap: 10px; padding: 14px 12px 8px; scroll-margin-bottom: 140px; }
  .item-content { grid-template-columns: clamp(68px,22cqi,102px) minmax(0,1fr); gap: 10px; grid-template-areas: "photo info" "controls controls" "actions actions"; }
  .product-name { font-size: 14px; }
  .product-subtitle { display: none; }
  .item-controls { grid-template-columns: 1fr auto; align-items: center; gap: 4px; text-align: left; }
  .quantity-control { grid-area: 1/2/3/3; }
  .total-price { font-size: 13px; }
  .item-actions { padding-top: 5px; border-top: 1px solid var(--shop-line); }
  .item-actions .el-button { padding-inline: 8px; }
  .cart-content :deep(.el-checkbox__label) { padding-left: 5px; }
  .checkout-btn { padding: 0 14px; }
}
@container (max-width: 350px) {
  .selected-count { display: none; }
  .quantity-control .el-input-number { width: 104px; }
  .quantity-control :deep(.el-input__wrapper) { padding-inline: 28px; }
  .quantity-control :deep(.el-input-number__decrease), .quantity-control :deep(.el-input-number__increase) { width: 28px; }
  .current-price { font-size: 16px; }
}
</style>
