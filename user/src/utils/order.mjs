const LEGACY_BLIND_BOX_PRODUCT_ID = 9999

export function isBlindBoxOrder(order) {
  if (!order || typeof order !== 'object') return false

  const hasBlindBoxFlag = order.isBlindBox === true
    || order.isBlindBox === 1
    || order.isBlindBox === 'true'

  if (hasBlindBoxFlag) return true

  return Array.isArray(order.orderDetails)
    && order.orderDetails.some(detail => Number(detail?.productId) === LEGACY_BLIND_BOX_PRODUCT_ID)
}
