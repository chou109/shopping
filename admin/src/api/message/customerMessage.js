import request from '@/utils/request'

export const assistPlatformSupport = (id, data) => request({
  url: `/platform/support/sessions/${encodeURIComponent(id)}/assistant`, method: 'post', data, timeout: 65000
})

/**
 * 平台人工客服消息 API
 */

// 获取会话列表
export function getSessionList() {
  return request({
    url: '/system/customerMessage/admin/sessions',
    method: 'get'
  })
}

// 获取指定会话的消息列表
export function getSessionMessages(sessionId) {
  return request({
    url: `/system/customerMessage/admin/session/${sessionId}`,
    method: 'get'
  })
}

export function updateHandoff(sessionId, requestId, state, throughId, resolution) {
  return request({
    url: `/system/customerMessage/admin/session/${encodeURIComponent(sessionId)}/handoff/${encodeURIComponent(requestId)}`,
    method: 'put',
    data: { state, throughId, resolution }
  })
}

// 回复消息给用户
export function replyMessage(sessionId, content, messageType = 1, requestId) {
  return request({
    url: '/system/customerMessage/admin/reply',
    method: 'post',
    data: { sessionId, content, messageType, requestId }
  })
}

// 获取商家未读消息数量
export function getUnreadCount() {
  return request({
    url: '/system/customerMessage/admin/unread/count',
    method: 'get'
  })
}

// 标记会话消息为已读
export function markAsRead(sessionId, throughId) {
  return request({
    url: `/system/customerMessage/admin/read/${sessionId}`,
    method: 'put',
    params: { throughId }
  })
}

// 查询消息列表（分页）
export function listCustomerMessage(query) {
  return request({
    url: '/system/customerMessage/list',
    method: 'get',
    params: query
  })
}

// 删除消息
export function delCustomerMessage(ids) {
  return request({
    url: `/system/customerMessage/${ids}`,
    method: 'delete'
  })
}
