import request from '@/utils/request'

// 查询我的订单列表
export function getMyOrders(status, pageNum = 1, pageSize = 10) {
  return request({
    url: '/system/orderInfo',
    method: 'get',
    params: { status, pageNum, pageSize }
  })
}

// 查询订单列表
export function listInfo(query) {
  return request({
    url: '/system/orderInfo/list',
    method: 'get',
    params: query
  })
}

// 查询订单详细
export function getInfo(id) {
  return request({
    url: '/system/orderInfo/' + id,
    method: 'get'
  })
}

// 根据订单号查询订单
export function getOrderByNo(orderNo) {
  return request({
    url: '/system/orderInfo/detail/' + orderNo,
    method: 'get'
  })
}

// 新增订单
export function addInfo(data) {
  return request({
    url: '/system/orderInfo',
    method: 'post',
    data: data
  })
}

// 从购物车创建订单
export function createOrderFromCart(addressId, cartIds, expectedPayment, requestId) {
  return request({
    url: '/system/orderInfo',
    method: 'post',
    params: { addressId, cartIds: cartIds.join(','), expectedPayment, requestId }
  })
}

// 直接购买创建订单（单个商品）
export function createDirectOrder(data) {
  return request({
    url: '/system/orderInfo/direct',
    method: 'post',
    data: data
  })
}

// 服务端抽取奖品并创建盲盒订单，客户端只传收货地址
export function createBlindBoxOrder(addressId) {
  return request({
    url: '/system/orderInfo/blind-box/create',
    method: 'post',
    params: { addressId }
  })
}

// 支付订单
export function payOrder(orderNo, paymentType) {
  return request({
    url: '/system/orderInfo/' + orderNo + '/pay',
    method: 'put',
    params: { paymentType }
  })
}

// 余额支付订单
export function payOrderByBalance(orderNo) {
  return request({
    url: '/system/orderInfo/' + orderNo + '/pay',
    method: 'put',
    params: { paymentType: 4 }  // 4为余额支付
  })
}

// 取消订单
export function cancelOrder(orderNo, cancelReason) {
  return request({
    url: '/system/orderInfo/' + orderNo + '/cancel',
    method: 'put',
    params: { cancelReason }
  })
}

// 确认收货
export function confirmReceipt(orderNo) {
  return request({
    url: '/system/orderInfo/' + orderNo + '/confirm-receipt',
    method: 'put'
  })
}

// 修改订单
export function updateInfo(data) {
  return request({
    url: '/system/orderInfo',
    method: 'put',
    data: data
  })
}

// 删除订单（用户端）
export function delInfo(id) {
  return request({
    url: '/system/orderInfo/delete-my-order',
    method: 'post',
    params: { id }
  })
}

// 获取用户余额
export function getUserBalance() {
  return request({
    url: '/system/user/current',
    method: 'get'
  })
}

// 申请退款
export function applyRefund(data) {
  return request({
    url: '/system/orderInfo/apply-refund',
    method: 'post',
    data: data
  })
}

// 检查盲盒购买资格
export function checkBlindBoxPurchase() {
  return request({
    url: '/system/orderInfo/blind-box/check',
    method: 'get'
  })
}

export function requestPlatformReview(orderNo) {
  return request({ url: `/system/orderInfo/${encodeURIComponent(orderNo)}/refund/platform`, method: 'put' })
}

export function submitOrderReturnShipment(orderNo, data) {
  return request({ url: `/system/orderInfo/${encodeURIComponent(orderNo)}/refund/return-shipment`, method: 'put', data })
}
