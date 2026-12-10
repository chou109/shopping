import request from '@/utils/request'

export const getMerchantShop = () => request({ url: '/merchant/shop' })
export const listMerchantProducts = params => request({ url: '/merchant/products', params })
export const getMerchantProduct = id => request({ url: `/merchant/products/${id}` })
export const saveMerchantProduct = (id, data) => request({
  url: id ? `/merchant/products/${id}` : '/merchant/products', method: id ? 'put' : 'post', data
})
export const changeMerchantProductStatus = (id, status) => request({
  url: `/merchant/products/${id}/status`, method: 'put', params: { status }
})
export const adjustMerchantStock = (id, quantity) => request({
  url: `/merchant/products/${id}/stock`, method: 'put', params: { quantity }
})
export const archiveMerchantProduct = id => request({ url: `/merchant/products/${id}`, method: 'delete' })
export function uploadMerchantProductImage(file) {
  const data = new FormData()
  data.append('file', file)
  return request({
    url: '/merchant/products/images', method: 'post', data, headers: { repeatSubmit: false }
  })
}

export const listMerchantOrders = params => request({ url: '/merchant/orders', params })
export const getMerchantOrder = orderNo => request({ url: `/merchant/orders/${encodeURIComponent(orderNo)}` })
export const shipMerchantOrder = (orderNo, data) => request({
  url: `/merchant/orders/${encodeURIComponent(orderNo)}/ship`, method: 'put', data
})
export const listMerchantRefunds = params => request({ url: '/merchant/refunds', params })
export const reviewMerchantRefund = (refundNo, data) => request({
  url: `/merchant/refunds/${encodeURIComponent(refundNo)}/review`, method: 'put', data
})
export const sendMerchantReturnInstructions = (refundNo, instructions) => request({
  url: `/merchant/refunds/${encodeURIComponent(refundNo)}/return-instructions`, method: 'put', data: { instructions }
})

const supportSessionsUrl = '/merchant/support/sessions'
const supportSessionUrl = id => `${supportSessionsUrl}/${encodeURIComponent(id)}`
export const listShopSupportSessions = () => request({ url: supportSessionsUrl })
export const getShopSupportMessages = id => request({ url: supportSessionUrl(id) })
export const replyToShopSupport = (id, content) => request({
  url: `${supportSessionUrl(id)}/reply`, method: 'post', data: { content }
})
export const markShopSupportRead = id => request({ url: `${supportSessionUrl(id)}/read`, method: 'put' })
