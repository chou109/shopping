<template>
  <div class="user-orders">
    <!-- 订单状态标签页 -->
    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane v-for="(label, name) in tabs" :key="name" :label="label" :name="name">
        <template #label>
          {{ label }}
          <el-badge v-if="orderCounts[name]" :value="orderCounts[name]" :max="99" class="tab-badge" />
        </template>
      </el-tab-pane>
    </el-tabs>
    <el-alert v-if="orderCountsError" :title="orderCountsError" type="warning" :closable="false" show-icon>
      <template #default>
        <el-button link type="primary" :disabled="orderCountsLoading" @click="loadOrderCounts">重试</el-button>
      </template>
    </el-alert>

    <!-- 订单列表 -->
    <div class="orders-container" v-loading="loading">
      <div v-if="loadError" class="empty-orders">
        <el-empty :description="loadError">
          <el-button type="primary" @click="loadOrders">重试</el-button>
        </el-empty>
      </div>

      <el-skeleton v-else-if="loading && !orderList.length" :rows="5" animated />
      <div v-else-if="orderList.length === 0" class="empty-orders">
        <el-empty description="暂无订单">
          <el-button type="primary" @click="goShopping">去购物</el-button>
        </el-empty>
      </div>

      <div v-else class="order-list">
        <div v-for="order in orderList" :key="order.id" class="order-card">
          <!-- 订单头部 -->
          <div class="order-header">
            <div class="order-info">
              <span class="order-no">订单号：{{ order.orderNo }}</span>
              <span class="order-time">{{ formatTime(order.createTime) }}</span>
            </div>
            <div class="order-status" :class="getStatusClass(order.status)">
              {{ order.statusDesc }}
            </div>
          </div>

          <OrderTimeline :order="order" />
          <div v-if="order.status === 10 && order.expireTime" class="pay-until">
            请在 {{ formatTime(order.expireTime) }} 前付款
          </div>
          <div v-if="order.cancelReason && !order.refundTime" class="cancel-reason">取消原因 {{ order.cancelReason }}</div>
          <div v-if="order.refund" class="order-after-sales">
            <el-tag :type="order.refund.refundStatus === 3 ? 'success' : 'warning'">{{ order.refund.refundStatusDesc }}</el-tag>
            <span v-if="order.refund.platformRequestedAt">平台售后</span>
            <span v-if="order.refund.refundReason">申请原因 {{ order.refund.refundReason }}</span>
            <span v-if="order.refund.merchantOpinion">商家原意见 {{ order.refund.merchantOpinion }}</span>
            <span v-if="order.refund.auditOpinion && (!order.refund.merchantOpinion || ![1, 2].includes(order.refund.refundStatus))">
              {{ order.refund.platformRequestedAt ? '平台处理说明' : '商家处理说明' }} {{ order.refund.auditOpinion }}
            </span>
            <span v-if="order.refund.returnInstructions" class="order-return-note">退货地址与说明：{{ order.refund.returnInstructions }}</span>
            <span v-if="order.refund.returnTrackingNo">退货物流：{{ order.refund.returnCarrier }} {{ order.refund.returnTrackingNo }}</span>
            <el-button v-if="order.refund.returnInstructions && [1, 2].includes(order.refund.refundStatus)"
              link type="primary" @click="openReturnShipment(order)">
              {{ order.refund.returnTrackingNo ? '修改退货物流' : '填写退货物流' }}
            </el-button>
          </div>

          <!-- 订单商品列表 -->
          <div class="order-products">
            <router-link v-for="(detail, index) in order.orderDetails" :key="index" class="product-item"
              :to="{ path: '/product/detail', query: { id: detail.productId } }"
              :aria-label="`查看商品：${detail.productName || '商品详情'}`">
              <div class="product-image">
                <img :src="getProductImageUrl(detail.productMainImage)" :alt="detail.productName"
                  @error="handleImageError" />
              </div>
              <div class="product-info">
                <div class="product-name">
                  <el-tag v-if="isBlindBoxOrder(order)" type="warning" size="small"
                    class="blind-box-tag">盲盒</el-tag>
                  {{ detail.productName ? detail.productName.replace('【盲盒】', '') : '' }}
                </div>
                <div class="product-spec" v-if="detail.specifications">{{ detail.specifications }}</div>
              </div>
              <div class="product-price">
                <span class="price">¥{{ formatPrice(detail.currentUnitPrice) }}</span>
                <span class="quantity">×{{ detail.quantity }}</span>
              </div>
              <div class="product-subtotal">
                ¥{{ formatPrice(detail.totalPrice) }}
              </div>
            </router-link>
          </div>

          <!-- 订单底部 -->
          <div class="order-footer">
            <div class="order-address" v-if="order.receiveName">
              <el-icon>
                <Location />
              </el-icon>
              <span>{{ order.receiveName }} {{ order.receivePhone }}</span>
              <span class="address-detail">{{ order.province }}{{ order.city }}{{ order.area }}{{ order.street }}</span>
            </div>
            <div class="order-summary">
              <div class="total-info">
                共 <span class="count">{{ getTotalQuantity(order) }}</span> 件商品，
                {{ orderAmountLabel(order) }} <span class="total-price">¥{{ formatPrice(order.payment) }}</span>
              </div>
              <OrderActions
                :order="order"
                :receipt-action-order-no="receiptActionOrderNo"
                :receipt-submitting="receiptSubmitting"
                :deleting-order-ids="deletingOrderIds"
                @cancel="handleCancelOrder"
                @pay="handlePayOrder"
                @refund="handleRefund"
                @request-platform="handlePlatformReview"
                @confirm-receipt="handleConfirmReceipt"
                @logistics="viewLogistics"
                @review="handleReview"
                @detail="viewOrderDetail"
                @delete="handleDeleteOrder"
              />
            </div>
            <div class="order-help">
              <RouterLink v-if="order.shopId"
                :to="{ path: '/customer-service', query: { shopId: order.shopId, consultOrder: order.orderNo } }">联系店铺客服</RouterLink>
              <RouterLink :to="{ path: '/customer-service', query: { consultOrder: order.orderNo } }">联系平台客服</RouterLink>
            </div>
          </div>
        </div>
      </div>

      <!-- 分页 -->
      <div class="pagination-container" v-if="total > pageSize">
        <el-pagination size="small" v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
          :page-sizes="[10, 20, 50]" layout="prev, pager, next, total" :pager-count="5" @size-change="handleSizeChange"
          @current-change="handleCurrentChange" />
      </div>
    </div>

    <OrderLifecycleDialogs
      v-model:pay-visible="payDialogVisible"
      v-model:cancel-visible="cancelDialogVisible"
      v-model:logistics-visible="logisticsDialogVisible"
      v-model:cancel-reason="cancelReason"
      :order="currentOrder"
      :logistics-order="logisticsOrder"
      :paying="paying"
      :cancelling="cancelling"
      @confirm-pay="confirmPay"
      @confirm-cancel="confirmCancel"
    />
    <OrderRefundDialog v-model="refundDialogVisible" :order="currentOrder" :loading="refunding" @submit="submitRefund" />

    <el-dialog v-model="returnShipmentVisible" class="shop-workflow-dialog" title="退货物流" width="480px" align-center append-to-body
      :show-close="!savingReturnShipment" :close-on-press-escape="!savingReturnShipment" :close-on-click-modal="false">
      <el-form label-position="top" :disabled="savingReturnShipment" @submit.prevent="saveReturnShipment">
        <p class="order-return-note">{{ returnOrder?.refund?.returnInstructions }}</p>
        <el-form-item label="物流公司">
          <el-input v-model="returnShipment.carrier" aria-label="退货物流公司" maxlength="60" />
        </el-form-item>
        <el-form-item label="物流单号">
          <el-input v-model="returnShipment.trackingNo" aria-label="退货物流单号" maxlength="80" />
        </el-form-item>
        <el-button class="return-submit" type="primary" native-type="submit" :loading="savingReturnShipment">提交退货物流</el-button>
      </el-form>
    </el-dialog>

    <OrderDetailDialog v-model="detailDialogVisible" :order="detailOrder" />

    <OrderReviewDialog v-model="reviewDialogVisible" :order="reviewingOrder" :loading="submittingReview" @submit="submitReviewHandler" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useListReturn } from '@/composables/useListReturn.mjs'
import OrderTimeline from '@/components/OrderTimeline.vue'
import OrderRefundDialog from '@/components/OrderRefundDialog.vue'
import OrderReviewDialog from '@/components/OrderReviewDialog.vue'
import OrderActions from '@/components/OrderActions.vue'
import OrderDetailDialog from '@/components/OrderDetailDialog.vue'
import OrderLifecycleDialogs from '@/components/OrderLifecycleDialogs.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Location } from '@element-plus/icons-vue'
import {
  getMyOrders, payOrder, cancelOrder, confirmReceipt, delInfo, applyRefund, requestPlatformReview, submitOrderReturnShipment
} from '@/api/system/orderInfo'
import { canApplyOrderRefund } from '@/utils/orderActions.mjs'
import { isBlindBoxOrder } from '@/utils/order.mjs'
import { submitReview, completeOrder } from '@/api/comment'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { submitOrderReviewBatch } from '@/utils/orderReview.mjs'
import { useOrderList } from '@/composables/useOrderList.mjs'
import {
  orderAmountLabel,
  formatOrderPrice as formatPrice,
  formatOrderTime as formatTime,
  getOrderStatusClass as getStatusClass,
  getOrderTotalQuantity as getTotalQuantity
} from '@/utils/orderDisplay.mjs'

const router = useRouter()
const tabs = {
  all: '全部订单', waitPay: '待付款', waitShip: '待发货', waitReceive: '待收货',
  waitReview: '待评价', completed: '已完成', cancelled: '取消与退款'
}

const {
  activeTab,
  loading,
  loadError,
  orderList,
  total,
  pageNum,
  pageSize,
  orderCounts,
  orderCountsLoading,
  orderCountsError,
  loadOrders,
  loadOrderCounts,
  handleTabChange,
  handleSizeChange,
  handleCurrentChange
} = useOrderList(getMyOrders)
const { saved, restoreScroll } = useListReturn(() => ({ tab: activeTab.value, page: pageNum.value }))
if (saved) {
  activeTab.value = saved.tab
  pageNum.value = saved.page
}

const refreshOrderState = async () => {
  await Promise.all([loadOrders(), loadOrderCounts()])
}

// 支付相关
const payDialogVisible = ref(false)
const currentOrder = ref(null)
const paying = ref(false)

// 取消订单相关
const cancelDialogVisible = ref(false)
const cancelReason = ref('')
const cancelling = ref(false)
const receiptActionOrderNo = ref(null)
const receiptSubmitting = ref(false)

// 退款相关
const refundDialogVisible = ref(false)
const refunding = ref(false)
const returnShipmentVisible = ref(false)
const returnOrder = ref(null)
const returnShipment = ref({ carrier: '', trackingNo: '' })
const savingReturnShipment = ref(false)

// 评价相关
const reviewDialogVisible = ref(false)
const submittingReview = ref(false)
const reviewingOrder = ref(null)
const deletingOrderIds = ref(new Set())

// 去购物
const goShopping = () => {
  router.push('/index')
}

// 查看订单详情
const detailDialogVisible = ref(false)
const detailOrder = ref(null)
const logisticsDialogVisible = ref(false)
const logisticsOrder = ref(null)

const viewOrderDetail = (order) => {
  detailOrder.value = order
  detailDialogVisible.value = true
}

// 查看物流
const viewLogistics = (order) => {
  logisticsOrder.value = order
  logisticsDialogVisible.value = true
}

// 立即付款
const handlePayOrder = (order) => {
  currentOrder.value = order
  payDialogVisible.value = true
}

// 确认支付
const confirmPay = async () => {
  if (!currentOrder.value || paying.value) return

  paying.value = true
  try {
    const res = await payOrder(currentOrder.value.orderNo, 4) // 4=余额支付
    if (res.code === 200) {
      ElMessage.success('支付成功')
      payDialogVisible.value = false
      loadOrders()
      loadOrderCounts()
    } else {
      ElMessage.error(res.msg || '支付失败')
    }
  } catch (e) {
    await refreshOrderState()
    ElMessage.warning('支付结果暂未确认，已重新查询订单状态；请核对后再操作')
  } finally {
    paying.value = false
  }
}

// 取消订单
const handleCancelOrder = (order) => {
  currentOrder.value = order
  cancelReason.value = ''
  cancelDialogVisible.value = true
}

// 确认取消订单
const confirmCancel = async () => {
  if (!currentOrder.value || cancelling.value) return

  cancelling.value = true
  try {
    const res = await cancelOrder(currentOrder.value.orderNo, cancelReason.value || '用户主动取消')
    if (res.code === 200) {
      ElMessage.success('订单已取消')
      cancelDialogVisible.value = false
      loadOrders()
      loadOrderCounts()
    } else {
      ElMessage.error(res.msg || '取消失败')
    }
  } catch (e) {
    await refreshOrderState()
    ElMessage.warning('取消结果暂未确认，已重新查询订单状态；请核对后再操作')
  } finally {
    cancelling.value = false
  }
}

// 确认收货
const handleConfirmReceipt = async (order) => {
  if (receiptActionOrderNo.value !== null) return
  receiptActionOrderNo.value = order.orderNo
  try {
    await ElMessageBox.confirm('确认已收到商品？', '确认收货', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'info'
    })

    receiptSubmitting.value = true
    const res = await confirmReceipt(order.orderNo)
    if (res.code === 200) {
      ElMessage.success('已确认收货')
      loadOrders()
      loadOrderCounts()
    } else {
      ElMessage.error(res.msg || '操作失败')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      await refreshOrderState()
      ElMessage.warning('收货结果暂未确认，已重新查询订单状态；请核对后再操作')
    }
  } finally {
    receiptSubmitting.value = false
    receiptActionOrderNo.value = null
  }
}

// 申请退款
const handleRefund = (order) => {
  if (!canApplyOrderRefund(order)) {
    ElMessage.warning('当前订单无法申请退款')
    return
  }
  currentOrder.value = order
  refundDialogVisible.value = true
}

// 提交退款申请
const submitRefund = async (refund) => {
  if (!currentOrder.value || refunding.value) return
  refunding.value = true
  try {
    const res = await applyRefund({ orderNo: currentOrder.value.orderNo, ...refund })
    if (res.code === 200) {
      ElMessage.success('退款申请已提交，可在订单中查看处理进度')
      refundDialogVisible.value = false
      loadOrders()
      loadOrderCounts()
    } else {
      ElMessage.error(res.msg || '退款申请提交失败')
    }
  } catch (e) {
    await refreshOrderState()
    ElMessage.warning('退款结果暂未确认，已重新查询订单状态；请核对后再操作')
  } finally {
    refunding.value = false
  }
}

const handlePlatformReview = async order => {
  try {
    await ElMessageBox.confirm('提交后由平台接手这笔售后申请。', '申请平台介入', { type: 'warning' })
    await requestPlatformReview(order.orderNo)
    ElMessage.success('已提交平台处理')
    await refreshOrderState()
  } catch { /* 取消或请求层已显示错误。 */ }
}

function openReturnShipment(order) {
  returnOrder.value = order
  returnShipment.value = { carrier: order.refund.returnCarrier || '', trackingNo: order.refund.returnTrackingNo || '' }
  returnShipmentVisible.value = true
}

async function saveReturnShipment() {
  if (savingReturnShipment.value || !returnOrder.value) return
  const { carrier, trackingNo } = returnShipment.value
  if (!carrier.trim() || !/^[A-Za-z0-9-]{1,80}$/.test(trackingNo.trim())) {
    ElMessage.warning('请填写物流公司和有效的退货物流单号')
    return
  }
  savingReturnShipment.value = true
  try {
    await submitOrderReturnShipment(returnOrder.value.orderNo, { carrier: carrier.trim(), trackingNo: trackingNo.trim() })
    returnShipmentVisible.value = false
    ElMessage.success('退货物流已提交')
    await refreshOrderState()
  } catch { /* 请求层展示错误。 */ }
  finally { savingReturnShipment.value = false }
}

// 去评价
const handleReview = (order) => {
  reviewingOrder.value = order
  reviewDialogVisible.value = true
}

// 提交评价
const submitReviewHandler = async (reviewItems) => {
  if (!reviewingOrder.value || submittingReview.value) return

  submittingReview.value = true
  try {
    await submitOrderReviewBatch(reviewingOrder.value, reviewItems, submitReview, completeOrder)

    ElMessage.success('评价成功')
    reviewDialogVisible.value = false
    loadOrders()
  } catch (e) {
    await refreshOrderState()
    ElMessage.error('评价失败：' + (e.message || '未知错误'))
  } finally {
    submittingReview.value = false
  }
}

// 删除订单
const handleDeleteOrder = async (order) => {
  if (deletingOrderIds.value.has(order.id)) return
  deletingOrderIds.value.add(order.id)
  try {
    await ElMessageBox.confirm('确定要删除该订单吗？删除后不可恢复！', '删除订单', { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'warning' })

    const res = await delInfo(order.id)
    if (res.code === 200) {
      ElMessage.success('订单已删除')
      loadOrders()
      loadOrderCounts()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      await refreshOrderState()
      ElMessage.warning('删除结果暂未确认，已重新查询订单状态；请核对后再操作')
    }
  } finally {
    deletingOrderIds.value.delete(order.id)
  }
}

onMounted(async () => {
  loadOrderCounts()
  await loadOrders()
  await restoreScroll()
})
</script>

<style scoped>
.user-orders > :deep(.el-tabs) {
  padding: 0 18px; margin-bottom: 16px; background: white; border: 1px solid var(--shop-line); border-radius: 14px;
}
.user-orders :deep(.el-tabs__header) { margin: 0; }
.user-orders :deep(.el-tabs__item) { height: 52px; padding-inline: 16px; }
.user-orders :deep(.el-tabs__nav-wrap::after) { display: none; }
.user-orders :deep(.el-tabs__nav-prev), .user-orders :deep(.el-tabs__nav-next) { line-height: 52px; }
.tab-badge { margin-left: 6px; }
.tab-badge :deep(.el-badge__content) { background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 650; }
.orders-container { min-height: 200px; }
.order-list { display: grid; gap: 18px; }
.order-card { border-radius: var(--shop-radius); border: 1px solid var(--shop-line); padding: 0 clamp(14px,2.4cqi,28px); background: white; overflow-wrap: anywhere; animation: var(--shop-enter); }
.order-header, .order-info, .order-address, .order-summary, .order-help { display: flex; align-items: center; gap: 8px 18px; }
.order-header, .order-summary { justify-content: space-between; }
.order-header { border-bottom: 1px solid var(--shop-line); padding: 15px 0; }
.order-info, .order-address, .order-summary { flex-wrap: wrap; }
.order-no { font-weight: 600; }
.order-time, .product-spec, .quantity, .order-address, .cancel-reason { color: var(--shop-muted); font-size: 13px; }
.order-status { flex: none; border-radius: 18px; padding: 5px 12px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 650; font-size: 13px; }
.status-completed { color: #0c6a58; background: #e9f6f1; }
.status-cancelled { color: var(--shop-muted); background: var(--shop-page); }
.order-timeline { margin: 18px auto; max-width: 650px; }
.pay-until { font-size: 13px; color: var(--shop-accent-strong); }
.order-after-sales { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding: 14px; background: #fffaef; border: 1px solid #f7e5bf; color: #67471b; border-radius: 10px; line-height: 1.65; }
.order-after-sales span:not(.el-tag) { flex-basis: 100%; }
.order-return-note { white-space: pre-line; }
.return-submit { width: 100%; min-height: 42px; }
.product-item { display: grid; grid-template-columns: 84px minmax(0,1fr) auto auto; align-items: center; gap: 16px; padding: 14px 0; }
.product-item + .product-item { border-top: 1px solid var(--shop-line); }
.product-image { width: 100%; aspect-ratio: 1; overflow: hidden; background: var(--shop-page); border-radius: 10px; }
.product-image img { width: 100%; height: 100%; object-fit: contain; mix-blend-mode: multiply; padding: 5px; transition: transform .3s var(--shop-ease); }
.product-item:hover img { transform: scale(1.05); }
.product-name { font-size: 15px; font-weight: 600; line-height: 1.55; }
.product-price { white-space: nowrap; }
.quantity { margin-left: 6px; }
.product-subtotal { text-align: right; font-weight: 650; min-width: 88px; }
.order-footer { border-top: 1px solid var(--shop-line); padding: 14px 0 18px; }
.order-address { gap: 4px 8px; margin-bottom: 12px; }
.order-summary { gap: 12px; }
.total-info { font-size: 14px; }
.total-price { color: var(--shop-accent); font-weight: 700; font-size: 21px; }
.order-help { margin-top: 14px; justify-content: flex-end; }
.order-help a { font-size: 13px; color: var(--shop-muted); }
.order-help a:hover { text-decoration: underline; color: var(--shop-accent); }
.pagination-container { display: flex; justify-content: center; padding: 18px 0; }
.pagination-container :deep(.el-pagination) { flex-wrap: wrap; }
@container (max-width: 640px) {
  .user-orders > :deep(.el-tabs) { padding-inline: 8px; margin-bottom: 12px; }
  .user-orders :deep(.el-tabs__item) { padding-inline: 10px; }
  .order-header { gap: 6px; padding: 12px 0; }
  .order-info { gap: 4px; }
  .order-time { width: 100%; }
  .order-status { padding: 4px 8px; }
  .order-no, .order-time { font-size: 12px; }
  .order-card { padding-inline: 12px; }
  .order-timeline { margin: 16px auto 8px; }
  .product-item { grid-template-columns: 62px minmax(0,1fr) auto; gap: 4px 10px; }
  .product-image { grid-row: 1/3; }
  .product-info { grid-column: 2/-1; }
  .product-name { font-size: 14px; }
  .product-price, .quantity { font-size: 12px; }
  .product-subtotal { min-width: auto; }
  .order-summary { justify-content: flex-end; }
  .order-help a { padding-block: 5px; }
  .order-after-sales { margin-top: 12px; font-size: 13px; }
}
</style>
