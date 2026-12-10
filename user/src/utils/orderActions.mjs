import { isBlindBoxOrder } from './order.mjs'

const ACTIONS_BY_STATUS = Object.freeze({
  10: [
    { id: 'cancel', label: '取消订单', event: 'cancel' },
    { id: 'pay', label: '立即付款', event: 'pay', type: 'primary' },
    { id: 'delete', label: '删除订单', event: 'delete', type: 'danger' }
  ],
  20: [],
  30: [
    { id: 'confirm-receipt', label: '确认收货', event: 'confirm-receipt', type: 'primary' },
    { id: 'logistics', label: '查看物流', event: 'logistics' }
  ],
  40: [
    { id: 'review', label: '去评价', event: 'review', type: 'primary' }
  ],
  50: [
    { id: 'detail', label: '查看详情', event: 'detail' },
    { id: 'delete', label: '删除订单', event: 'delete', type: 'danger' }
  ],
  60: [
    { id: 'delete', label: '删除订单', event: 'delete', type: 'danger' }
  ]
})

const REFUND_ACTION = { id: 'refund', label: '申请退款', event: 'refund', type: 'warning' }
const DETAIL_ACTION = { id: 'detail', label: '查看详情', event: 'detail' }

export function canApplyOrderRefund(order) {
  return [20, 30, 40, 50].includes(order?.status) && order.paymentType === 4 &&
    !order.refund && !order.refundTime && !isBlindBoxOrder(order)
}

export function getOrderActions(order) {
  const status = order?.status
  if (typeof status !== 'number') return [DETAIL_ACTION]
  const refund = order?.refund
  const pending = [1, 2].includes(refund?.refundStatus)
  const actions = (ACTIONS_BY_STATUS[status] || [DETAIL_ACTION])
    .filter(action => !pending || !['confirm-receipt', 'review', 'delete'].includes(action.id))
    .map(action => action.id === 'pay' && isBlindBoxOrder(order) ? { ...action, label: '继续付款' } : action)

  if (!actions.some(action => action.id === 'detail')) actions.push(DETAIL_ACTION)
  if (canApplyOrderRefund(order)) actions.push(REFUND_ACTION)
  if (status === 20 && isBlindBoxOrder(order)) {
    actions.push({ id: 'blind-box-refund-not-allowed', label: '盲盒订单不支持退款' })
  }
  if (refund && !refund.platformRequestedAt && [1, 2, 4, 5].includes(refund.refundStatus)) {
    actions.push({ id: 'request-platform', label: '申请平台介入', event: 'request-platform' })
  }
  return actions
}
