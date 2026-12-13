<template>
  <el-dialog
    :model-value="payVisible"
    class="shop-workflow-dialog"
    title="订单支付"
    width="400px" align-center append-to-body
    :show-close="!paying" :close-on-click-modal="false" :close-on-press-escape="!paying"
    @update:model-value="emit('update:payVisible', $event)"
  >
    <div class="pay-dialog-content">
      <span>订单金额</span>
      <strong>¥{{ formatPrice(order?.payment) }}</strong>
      <p>将从账户余额支付</p>
      <span>订单号 {{ order?.orderNo }}</span>
    </div>
    <template #footer>
      <el-button :disabled="paying" @click="emit('update:payVisible', false)">取消</el-button>
      <el-button type="primary" :loading="paying" @click="emit('confirm-pay')">确认支付</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="cancelVisible"
    class="shop-workflow-dialog"
    title="取消订单"
    width="400px" align-center append-to-body
    :show-close="!cancelling" :close-on-click-modal="false" :close-on-press-escape="!cancelling"
    @update:model-value="emit('update:cancelVisible', $event)"
  >
    <el-form label-position="top">
      <p class="cancel-order">订单号 {{ order?.orderNo }}</p>
      <el-form-item label="取消原因">
        <el-input
          :model-value="cancelReason"
          type="textarea"
          :rows="3"
          placeholder="请输入取消原因"
          @update:model-value="emit('update:cancelReason', $event)"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="cancelling" @click="emit('update:cancelVisible', false)">返回</el-button>
      <el-button type="danger" :loading="cancelling" @click="emit('confirm-cancel')">确认取消</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="logisticsVisible"
    class="shop-workflow-dialog"
    title="物流信息"
    width="480px" align-center append-to-body
    @update:model-value="emit('update:logisticsVisible', $event)"
  >
    <OrderTimeline v-if="logisticsOrder" :order="logisticsOrder" />
    <el-descriptions v-if="logisticsOrder" class="shipment" :column="1" border>
      <el-descriptions-item label="订单编号">{{ logisticsOrder.orderNo }}</el-descriptions-item>
      <el-descriptions-item label="订单状态">{{ logisticsOrder.statusDesc }}</el-descriptions-item>
      <el-descriptions-item label="发货时间">
        {{ logisticsOrder.shipTime ? formatTime(logisticsOrder.shipTime) : '暂无发货记录' }}
      </el-descriptions-item>
      <el-descriptions-item v-if="logisticsOrder.trackingNo" label="物流公司">{{ logisticsOrder.shippingCompany }}</el-descriptions-item>
      <el-descriptions-item v-if="logisticsOrder.trackingNo" :label="logisticsOrder.trackingNo.startsWith('SIM-') ? '模拟运单号' : '物流单号'">
        <span class="tracking-number">{{ logisticsOrder.trackingNo }}</span>
      </el-descriptions-item>
    </el-descriptions>
    <el-alert
      v-if="!logisticsOrder?.trackingNo"
      title="商家尚未提供运单号。"
      type="info"
      :closable="false"
      show-icon
      style="margin-top: 16px"
    />
    <template #footer>
      <el-button @click="emit('update:logisticsVisible', false)">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import OrderTimeline from './OrderTimeline.vue'
import {
  formatOrderPrice as formatPrice,
  formatOrderTime as formatTime
} from '@/utils/orderDisplay.mjs'

defineProps({
  payVisible: Boolean,
  cancelVisible: Boolean,
  logisticsVisible: Boolean,
  order: {
    type: Object,
    default: null
  },
  logisticsOrder: {
    type: Object,
    default: null
  },
  cancelReason: {
    type: String,
    default: ''
  },
  paying: Boolean,
  cancelling: Boolean
})

const emit = defineEmits([
  'update:payVisible', 'update:cancelVisible', 'update:logisticsVisible',
  'update:cancelReason', 'confirm-pay', 'confirm-cancel'
])
</script>

<style scoped>
.pay-dialog-content { text-align: center; background: var(--shop-accent-soft); padding: 24px 12px; border-radius: 12px; }
.pay-dialog-content strong { display: block; color: var(--shop-accent-strong); font-size: 30px; margin: 6px auto; }
.pay-dialog-content p { margin: 8px auto; font-weight: 600; }
.pay-dialog-content span, .cancel-order { font-size: 13px; color: var(--shop-muted); }
.cancel-order { margin: 0 0 16px; }
.order-timeline { margin: 12px auto 22px; }
.shipment :deep(.el-descriptions__label) { width: 92px; }
.tracking-number { font-weight: 650; overflow-wrap: anywhere; user-select: all; }
</style>
