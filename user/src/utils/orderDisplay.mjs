const ORDER_STATUS_CLASSES = Object.freeze({
  10: 'status-wait-pay',
  20: 'status-wait-ship',
  30: 'status-wait-receive',
  40: 'status-wait-review',
  50: 'status-completed',
  60: 'status-cancelled'
})

export function formatOrderPrice(price) {
  if (!price) return '0.00'

  const amount = Number.parseFloat(price)
  return Number.isFinite(amount) ? amount.toFixed(2) : '0.00'
}

export function formatOrderTime(time) {
  if (!time) return ''

  const date = new Date(time)
  return Number.isNaN(date.getTime()) ? String(time) : date.toLocaleString('zh-CN')
}

export function getOrderStatusClass(status) {
  return ORDER_STATUS_CLASSES[status] || ''
}

export function getOrderTotalQuantity(order) {
  if (!Array.isArray(order?.orderDetails)) return 0

  return order.orderDetails.reduce((sum, item) => {
    const quantity = Number(item?.quantity)
    return sum + (Number.isFinite(quantity) ? quantity : 0)
  }, 0)
}

function refunded(order) {
  return Boolean(order.refundTime || order.refund?.refundStatus === 3 || order.statusDesc === '已退款')
}

export function orderAmountLabel(order) {
  if (refunded(order)) return '原实付'
  if (order.status === 10) return '应付'
  return order.status === 60 ? '订单金额' : '实付'
}

export function getOrderTimeline(order) {
  const { status, refund } = order
  const steps = [{ label: '下单', time: order.createTime, done: true }]
  const paidBack = refunded(order)
  // 取消和退款都使用状态 60，不能按状态大小推断发货和收货。
  if (status === 60 && !paidBack) {
    return [...steps, { label: '取消', time: order.cancelTime, done: true }]
  }
  const afterSales = paidBack || [1, 2].includes(refund?.refundStatus)
  for (const [label, time, milestone] of [
    ['付款', order.paymentTime, 20],
    ['发货', order.shipTime, 30],
    ['收货', order.receiveTime, 40],
    ['完成', null, 50]
  ]) {
    const done = Boolean(time) || (status !== 60 && status >= milestone) || (paidBack && milestone === 20)
    if (!afterSales || done) steps.push({ label, time, done })
  }
  if (afterSales) {
    steps.push({ label: '售后', time: refund?.createTime, done: true })
    if (refund?.platformRequestedAt) steps.push({ label: '平台介入', time: refund.platformRequestedAt, done: true })
    if (paidBack) steps.push({ label: '退款', time: order.refundTime || refund?.refundTime, done: true })
  }
  return steps
}
