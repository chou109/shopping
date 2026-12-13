import request from '@/utils/request'

export const listPlatformShops = params => request({ url: '/platform/shops', params })
export const findMerchantAccounts = keyword => request({ url: '/platform/merchants', params: { keyword } })
export const bindPlatformShop = (shopId, data) => request({ url: `/platform/shops/${shopId}/owner`, method: 'put', data })
export const changePlatformShopStatus = (shopId, status) => request({ url: `/platform/shops/${shopId}/status`, method: 'put', params: { status } })
export const listRecommendedProducts = params => request({ url: '/platform/recommendations/products', params })
export const saveProductRecommendation = (id, params) => request({ url: `/platform/recommendations/products/${id}`, method: 'put', params })
export const saveShopRecommendation = (id, rank) => request({ url: `/platform/recommendations/shops/${id}`, method: 'put', params: { rank } })
export const listPlatformRefunds = params => request({ url: '/platform/refunds', params })
export const getPlatformRefundOrder = refundNo => request({ url: `/platform/refunds/${encodeURIComponent(refundNo)}/order` })
export const reviewPlatformRefund = (refundNo, data) => request({ url: `/platform/refunds/${encodeURIComponent(refundNo)}/review`, method: 'put', data })
export const sendPlatformReturnInstructions = (refundNo, instructions) => request({
  url: `/platform/refunds/${encodeURIComponent(refundNo)}/return-instructions`, method: 'put', data: { instructions }
})
export const listUnassignedPaidOrders = params => request({ url: '/platform/refunds/unassigned-orders', params })
export const openUnassignedRefund = (orderNo, reason) => request({
  url: `/platform/refunds/unassigned-orders/${encodeURIComponent(orderNo)}`, method: 'post', data: { reason }
})
