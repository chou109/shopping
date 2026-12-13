<template>
  <div class="order-actions">
    <template v-for="action in actions" :key="action.id">
      <span v-if="action.id === 'blind-box-refund-not-allowed'" class="no-refund-tip">
        {{ action.label }}
      </span>
      <el-button
        v-else
        :plain="action.type === 'warning'"
        :text="action.type === 'danger'"
        :type="action.type"
        :loading="(action.id === 'delete' && deletingOrderIds.has(order.id)) || (action.id === 'confirm-receipt' && receiptSubmitting && receiptActionOrderNo === order.orderNo)"
        :disabled="action.id === 'confirm-receipt' && receiptActionOrderNo !== null && receiptActionOrderNo !== order.orderNo"
        @click="emit(action.event, order)"
      >
        {{ action.label }}
      </el-button>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { getOrderActions } from '@/utils/orderActions.mjs'

const props = defineProps({
  order: {
    type: Object,
    required: true
  },
  receiptActionOrderNo: {
    type: [String, Number],
    default: null
  },
  receiptSubmitting: {
    type: Boolean,
    default: false
  },
  deletingOrderIds: {
    type: Set,
    default: () => new Set()
  }
})

const emit = defineEmits([
  'cancel', 'pay', 'refund', 'request-platform', 'confirm-receipt', 'logistics', 'review', 'detail', 'delete'
])
const actions = computed(() => getOrderActions(props.order))
</script>

<style scoped>
.order-actions { display: flex; align-items: center; justify-content: flex-end; gap: 8px; flex-wrap: wrap; }
.order-actions .el-button { margin: 0; min-height: 38px; padding: 0 14px; }
.no-refund-tip { color: var(--shop-muted); font-size: 13px; }
@container (max-width: 540px) {
  .order-actions { gap: 6px; }
  .order-actions .el-button { font-size: 13px; padding-inline: 10px; }
}
</style>
