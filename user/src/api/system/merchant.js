import request from '@/utils/request'

export const getMerchantPending = () => request({ url: '/merchant/pending' })
export const getMerchantShop = () => request({ url: '/merchant/shop' })
export const getMerchantShopCatalog = () => request({ url: '/merchant/shop/catalog' })
export const saveMerchantShopProfile = data => request({ url: '/merchant/shop/profile', method: 'put', data })
const categoryUrl = '/merchant/shop/categories'
export const getMerchantShopCategories = () => request({ url: categoryUrl })
export const saveMerchantShopCategory = (id, data) => request({
  url: id ? `${categoryUrl}/${id}` : categoryUrl, method: id ? 'put' : 'post', data
})
export const deleteMerchantShopCategory = id => request({ url: `${categoryUrl}/${id}`, method: 'delete' })
export const listMerchantProducts = params => request({ url: '/merchant/products', params })
export const getMerchantProduct = id => request({ url: `/merchant/products/${id}` })
export const suggestProductCopy = data => request({
  url: '/merchant/ai/product-copy', method: 'post', data, timeout: 65000
})
export const saveMerchantProduct = (id, data) => request({
  url: id ? `/merchant/products/${id}` : '/merchant/products', method: id ? 'put' : 'post', data
})
export const changeMerchantProductStatus = (id, status) => request({
  url: `/merchant/products/${id}/status`, method: 'put', params: { status }
})
export const adjustMerchantStock = (id, quantity, expectedStock) => request({
  url: `/merchant/products/${id}/stock`, method: 'put', params: { quantity, expectedStock }
})
export const archiveMerchantProduct = id => request({ url: `/merchant/products/${id}`, method: 'delete' })
function uploadMerchantImage(url, file) {
  const data = new FormData()
  data.append('file', file)
  return request({
    url, method: 'post', data, headers: { 'Content-Type': 'multipart/form-data', repeatSubmit: false }
  })
}
export const uploadMerchantProductImage = file => uploadMerchantImage('/merchant/products/images', file)
export const uploadMerchantShopImage = file => uploadMerchantImage('/merchant/shop/images', file)

export const listMerchantOrders = params => request({ url: '/merchant/orders', params })
export const getMerchantOrder = orderNo => request({ url: `/merchant/orders/${encodeURIComponent(orderNo)}` })
export const getMerchantShippingCarriers = () => request({ url: '/merchant/shipping-carriers' })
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
export const assistShopSupport = (id, data) => request({
  url: `${supportSessionUrl(id)}/assistant`, method: 'post', data, timeout: 65000
})
export const replyToShopSupport = (id, content) => request({
  url: `${supportSessionUrl(id)}/reply`, method: 'post', data: { content }
})
export const markShopSupportRead = (id, throughId) => request({
  url: `${supportSessionUrl(id)}/read`, method: 'put', params: { throughId }
})
export const resolveShopSupport = (id, messageId) => request({
  url: `${supportSessionUrl(id)}/resolve`, method: 'put', data: { messageId }
})
