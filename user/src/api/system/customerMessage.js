import request from '@/utils/request'

/**
 * 用户端客服消息API
 */

// 平台客服发送入口。旧会话的 receiverId 仅用于读取历史。
export function sendMessage(content, messageType = 1, receiverId = null, handoff = false, orderNo) {
  return request({
    url: '/system/customerMessage/user/send',
    method: 'post',
    data: { content, messageType, receiverId, handoff, orderNo }
  })
}

// 获取用户的消息列表
// receiverId: 可选，指定接收者ID后只获取与该接收者的对话
export function getMessages(receiverId = null) {
  return request({
    url: '/system/customerMessage/user/messages',
    method: 'get',
    params: { receiverId }
  })
}

// 获取用户未读消息数量
export function getUnreadCount() {
  return request({
    url: '/system/customerMessage/user/unread/count',
    method: 'get'
  })
}

// 标记消息为已读
export function markAsRead(receiverId = null, throughId) {
  return request({
    url: '/system/customerMessage/user/read',
    method: 'put',
    params: { receiverId, throughId }
  })
}

// 获取用户的会话列表
export function getUserSessions() {
  return request({
    url: '/system/customerMessage/user/sessions',
    method: 'get'
  })
}

const shopConversationUrl = shopId => `/system/customerMessage/user/shops/${shopId}`

export async function getShopConversation(shopId, options = {}) {
  const response = await request({ url: shopConversationUrl(shopId), ...options })
  return { ...response, data: response.data?.messages, shopName: response.data?.shopName,
    shopState: response.data?.shopState, available: response.data?.available }
}

export function sendShopMessage(shopId, draft) {
  return request({ url: shopConversationUrl(shopId), method: 'post', data: draft })
}

export function markShopConversationRead(shopId, throughId) {
  return request({ url: `${shopConversationUrl(shopId)}/read`, method: 'put', params: { throughId } })
}
