<template>
  <el-dialog
    :model-value="modelValue"
    class="shop-workflow-dialog"
    title="订单详情"
    width="700px" align-center append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-if="order" class="order-detail-dialog">
      <div class="detail-section">
        <div class="detail-row">
          <span class="label">订单编号</span>
          <span class="value">{{ order.orderNo }}</span>
        </div>
        <div class="detail-row">
          <span class="label">订单状态</span>
          <span class="value status" :class="getStatusClass(order.status)">{{ order.statusDesc }}</span>
        </div>
        <OrderTimeline :order="order" expanded />
        <div v-if="order.cancelReason && !order.refundTime" class="detail-row">
          <span class="label">取消原因</span><span>{{ order.cancelReason }}</span>
        </div>
        <div v-if="order.paymentTypeDesc" class="detail-row">
          <span class="label">支付方式</span>
          <span class="value">{{ order.paymentTypeDesc }}</span>
        </div>
      </div>

      <div v-if="order.refund" class="detail-section">
        <div class="section-title">售后记录</div>
        <div class="detail-row"><span class="label">处理进度</span><span>{{ order.refund.refundStatusDesc }}</span></div>
        <div class="detail-row"><span class="label">申请原因</span><span>{{ order.refund.refundReason }}</span></div>
        <div v-if="order.refund.merchantOpinion" class="detail-row">
          <span class="label">商家意见</span><span>{{ order.refund.merchantOpinion }}</span>
        </div>
        <div v-if="order.refund.auditOpinion && order.refund.auditOpinion !== order.refund.merchantOpinion" class="detail-row">
          <span class="label">处理说明</span><span>{{ order.refund.auditOpinion }}</span>
        </div>
        <div v-if="order.refund.returnTrackingNo" class="detail-row">
          <span class="label">退货物流</span><span>{{ order.refund.returnCarrier }} {{ order.refund.returnTrackingNo }}</span>
        </div>
      </div>

      <div v-if="order.receiveName" class="detail-section">
        <div class="section-title">收货信息</div>
        <div class="detail-row">
          <span class="label">收货人</span>
          <span class="value">{{ order.receiveName }} {{ order.receivePhone }}</span>
        </div>
        <div class="detail-row">
          <span class="label">收货地址</span>
          <span class="value">{{ order.province }}{{ order.city }}{{ order.area }}{{ order.street }}</span>
        </div>
      </div>

      <div v-if="order.trackingNo" class="detail-section">
        <div class="section-title">发货物流</div>
        <div class="detail-row">
          <span class="label">物流公司</span>
          <span class="value">{{ order.shippingCompany }}</span>
        </div>
        <div class="detail-row">
          <span class="label">物流单号</span>
          <span class="value">{{ order.trackingNo }}</span>
        </div>
      </div>

      <div class="detail-section">
        <div class="section-title">商品信息</div>
        <div class="detail-products">
          <div v-for="(item, index) in order.orderDetails" :key="index" class="detail-product-item">
            <img
              :src="getProductImageUrl(item.productMainImage)"
              :alt="item.productName || '商品图片'"
              class="product-img" @error="handleImageError"
            />
            <div class="product-info">
              <div class="product-name">{{ item.productName }}</div>
              <div v-if="item.specifications" class="product-spec">{{ item.specifications }}</div>
            </div>
            <div class="product-price">¥{{ formatPrice(item.currentUnitPrice) }} x {{ item.quantity }}</div>
            <div class="product-total">¥{{ formatPrice(item.totalPrice) }}</div>
          </div>
        </div>
      </div>

      <div class="detail-section total-section">
        <div class="detail-row">
          <span class="label">商品总价</span>
          <span class="value">¥{{ formatPrice(order.payment - (order.postage || 0)) }}</span>
        </div>
        <div class="detail-row">
          <span class="label">运费</span>
          <span class="value">¥{{ formatPrice(order.postage || 0) }}</span>
        </div>
        <div class="detail-row total-row">
          <span class="label">{{ orderAmountLabel(order) }}</span>
          <span class="value total-price">¥{{ formatPrice(order.payment) }}</span>
        </div>
        <div v-if="order.refundTime" class="detail-row total-row">
          <span class="label">已退款</span>
          <span class="value">¥{{ formatPrice(order.refundAmount ?? order.refund?.refundAmount) }}</span>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import OrderTimeline from './OrderTimeline.vue'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import {
  formatOrderPrice as formatPrice,
  orderAmountLabel,
  getOrderStatusClass as getStatusClass
} from '@/utils/orderDisplay.mjs'

defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  order: {
    type: Object,
    default: null
  }
})

const emit = defineEmits(['update:modelValue'])
</script>

<style scoped>
.order-detail-dialog { color: var(--shop-ink); }
.detail-section { padding: 16px 0; }
.detail-section:first-child { background: var(--shop-page); padding: 14px 18px; border-radius: 12px; }
.detail-section + .detail-section:not(:nth-child(2)) { border-top: 1px solid var(--shop-line); }
.section-title { margin-bottom: 12px; font-size: 16px; font-weight: 650; }
.detail-row { display: grid; grid-template-columns: 72px minmax(0,1fr); gap: 8px; line-height: 1.65; }
.detail-row + .detail-row { margin-top: 6px; }
.label, .product-spec, .product-price { font-size: 13px; color: var(--shop-muted); }
.status { font-weight: 650; color: var(--shop-accent-strong); }
.order-timeline { margin: 10px 0; }
.detail-product-item { display: grid; grid-template-columns: 64px minmax(0,1fr) auto; align-items: center; gap: 5px 12px; }
.detail-product-item + .detail-product-item { margin-top: 16px; }
.product-img { grid-row: span 2; width: 64px; height: 64px; object-fit: contain; border-radius: 10px; }
.product-info { grid-column: 2/-1; }
.product-name, .product-total { font-weight: 600; }
.total-section { padding-bottom: 0; }
.total-section .detail-row { display: flex; align-items: center; justify-content: space-between; }
.total-price { font-weight: 700; font-size: 22px; color: var(--shop-accent); }
</style>
