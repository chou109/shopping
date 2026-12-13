<template>
  <main class="support-page customer-service-page" :class="{ 'is-compact': compactViewport }" :style="viewportStyle">
    <SupportHeader :title="channelTitle">
      <template #icon><el-icon><Service /></el-icon></template>
      <template #status>{{ shopId ? shopName : historicalConversation ? '历史会话' : '人工咨询与售后' }}</template>
      <template #actions>
        <RouterLink to="/user/message" class="support-link">我的消息<span v-if="unreadCount">（{{ unreadCount }}）</span></RouterLink>
        <RouterLink v-if="shopId" :to="platformLink" class="support-link">平台客服</RouterLink>
        <RouterLink v-else to="/chat" class="support-link">问逛逛</RouterLink>
      </template>
    </SupportHeader>

    <section class="human-conversation support-surface" aria-label="人工客服对话">
      <p v-if="shopId && shopState" class="handoff-status" :class="`is-${shopState}`" role="status">
        {{ shopSupportLabels[shopState] }}<template v-if="shopState === 'resolved'"> · 继续发送消息可重新咨询</template>
      </p>
      <p v-else-if="gogoHandoffStatus" class="handoff-status" :class="`is-${gogoHandoffStatus}`" role="status">
        {{ handoffLabels[gogoHandoffStatus] }}
        <template v-if="gogoHandoffStatus === 'resolved'"> 再次发送可发起新咨询。</template>
      </p>
      <div ref="messageListRef" class="support-thread" @scroll.passive="trackScroll">
        <div class="support-body">
          <section v-if="!readOnly && !messages.length && !loading && !messageError" class="human-welcome">
            <span class="human-icon" aria-hidden="true"><el-icon><Service /></el-icon></span>
            <h2>需要客服帮您处理什么？</h2>
            <p>可以先选一个常见问题，也可以直接描述遇到的情况。</p>
            <div class="human-questions">
              <button v-for="question in quickQuestions" :key="question" type="button" @click="useQuickQuestion(question)">
                {{ question }}
              </button>
            </div>
          </section>

          <article v-for="(msg, index) in messages" :key="msg.id || index" class="human-message" :class="{ outgoing: msg.senderType === 1 }">
            <div v-if="shouldShowTime(index)" class="message-time">{{ formatTime(msg.createTime) }}</div>
            <div class="message-row">
              <img v-if="msg.senderType === 1" class="human-avatar" :src="userAvatar" alt=""
                @error="handleImageError($event, DEFAULT_AVATAR_IMAGE)" />
              <span v-else class="human-icon" aria-hidden="true"><el-icon><Service /></el-icon></span>
              <div class="bubble">
                <strong class="sender-name">{{ msg.senderType === 1 ? '你' : channelTitle }}</strong>
                <div>{{ msg.content }}</div>
                <div v-if="msg.orderNo || msg.productId" class="message-reference">
                  <span v-if="msg.orderNo">关联订单 {{ msg.orderNo }}</span>
                  <RouterLink v-if="msg.productId" class="support-link"
                    :to="{ path: '/product/detail', query: { id: msg.productId } }">查看关联商品</RouterLink>
                </div>
              </div>
            </div>
          </article>

          <p v-if="loading && !messages.length" class="loading-tip" role="status">正在加载消息…</p>
          <div v-if="messageError" class="message-load-error" role="alert">
            <span>{{ messageError }}</span>
            <el-button link type="primary" :disabled="loading" @click="loadMessages">重试</el-button>
          </div>
        </div>
      </div>

      <footer v-if="readOnly" class="human-composer">
        <p v-if="shopId" class="handoff-context-note">这家店铺的客服暂不可用。</p>
        <RouterLink :to="platformLink" class="support-link">前往平台客服继续咨询</RouterLink>
      </footer>
      <footer v-else class="human-composer">
        <button v-if="!followLatest" type="button" class="jump-button" @click="scrollToBottom(true)">↓ 回到最新</button>
        <p v-if="gogoHandoffPrefilled" class="handoff-context-note">逛逛的咨询摘要已填入，可修改后再发送。</p>
        <p v-else-if="handoffDraft" class="handoff-context-note">发送后将向平台客服提交人工咨询。</p>
        <div v-if="attachedOrderNo || attachedProductId" class="handoff-context-note">
          本条消息将附上{{ attachedOrderNo ? `订单 ${attachedOrderNo}` : '当前商品' }}
          <el-button link type="primary" :disabled="sending" @click="clearAttachment">移除关联</el-button>
        </div>
        <form class="human-form" @submit.prevent="sendMessage">
          <textarea ref="composerInput" v-model="inputMessage" rows="2" maxlength="500" aria-label="发给人工客服的消息"
            placeholder="描述问题或补充订单信息" @keydown="handleComposerKey" />
          <button type="submit" class="support-send" :disabled="!inputMessage.trim() || sending || loading || Boolean(messageError)">
            {{ sending ? '发送中…' : '发送' }}
          </button>
        </form>
        <div class="composer-meta"><span class="shortcut">Ctrl 或 ⌘ + Enter 发送</span><span>{{ inputMessage.length }}/500</span></div>
      </footer>
    </section>
  </main>
</template>

<script setup>
import { DEFAULT_AVATAR_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { ref, onMounted, onUnmounted, nextTick, computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useStore } from 'vuex'
import { ElMessage } from 'element-plus'
import { Service } from '@element-plus/icons-vue'
import {
  sendMessage as sendMessageApi, getMessages, getUnreadCount, markAsRead,
  getShopConversation, sendShopMessage, markShopConversationRead
} from '@/api/system/customerMessage'
import SupportHeader from '@/components/SupportHeader/index.vue'
import { useSupportViewport } from '@/composables/useSupportViewport'
import { CustomerMessageDataError, readCustomerMessageList, readCustomerUnreadCount, shopSupportLabels } from '@/utils/customerMessageData.mjs'
import { formatGogoHandoffDraft, GOGO_HANDOFF_STORAGE_KEY, getGogoHandoffReplyStatus } from '@/utils/gogoHandoff.mjs'

const store = useStore()
const route = useRoute()

// 响应式数据
const messages = ref([])
const inputMessage = ref('')
const loading = ref(false)
const sending = ref(false)
const unreadCount = ref(0)
const messageError = ref('')
const gogoHandoffPrefilled = ref(false)
const gogoHandoffStatus = ref('')
const handoffDraft = ref(false)
const handoffLabels = {
  pending: '待受理 · 人工咨询已提交。',
  in_progress: '处理中 · 客服已受理。',
  resolved: '已处理 · 客服已办结。',
  waiting: '咨询摘要已发送，等待客服回复。',
  replied: '客服已在此会话回复。'
}
const messageListRef = ref(null)
const composerInput = ref(null)
const followLatest = ref(true)
const shopName = ref('')
const shopState = ref('')
const shopAvailable = ref(null)
const attachedProductId = ref(null)
const attachedOrderNo = ref('')
let messageLoadVersion = 0
let conversationVersion = 0
let componentActive = false

function positiveId(value) {
  const id = typeof value === 'string' ? Number(value) : NaN
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

const shopId = computed(() => positiveId(route.query.shopId))
const receiverId = computed(() => {
  if (shopId.value) return null
  const id = positiveId(route.query.receiverId)
  if (id) return id
  return typeof route.query.sessionId === 'string' && /^CS_\d+$/.test(route.query.sessionId) ? null : 1
})
const historicalConversation = computed(() => !shopId.value && receiverId.value !== 1)
const readOnly = computed(() => historicalConversation.value || (shopId.value && shopAvailable.value === false))
const channelTitle = computed(() => shopId.value ? '店铺客服' : historicalConversation.value ? '历史会话' : '平台客服')
const orderContext = computed(() => typeof route.query.consultOrder === 'string' ? route.query.consultOrder.trim().slice(0, 60) : '')
const productContext = computed(() => shopId.value ? positiveId(route.query.productId) : null)
const platformLink = computed(() => ({
  path: '/customer-service',
  query: orderContext.value ? { consultOrder: orderContext.value } : {}
}))
const consultationDraft = computed(() => {
  const fields = [
    ['consultOrder', '订单'],
    ['consultShop', '店铺'],
    ['consultProduct', '商品']
  ]
  const context = fields.flatMap(([key, label]) => {
    const value = route.query[key]
    return typeof value === 'string' && value.trim() ? [`${label}：${value.trim().slice(0, 80)}`] : []
  })
  return context.length ? `${context.join('\n')}\n我想咨询：` : ''
})

// 快捷问题
const quickQuestions = [
  '如何退款？',
  '订单什么时候发货？',
  '商品质量问题怎么处理？',
  '如何修改收货地址？'
]

function clearAttachment() {
  attachedOrderNo.value = ''
  attachedProductId.value = null
}

function restoreConversationDraft() {
  inputMessage.value = historicalConversation.value ? '' : consultationDraft.value
  attachedOrderNo.value = historicalConversation.value ? '' : orderContext.value
  attachedProductId.value = productContext.value
  restoreGogoHandoffDraft()
}

const restoreGogoHandoffDraft = () => {
  handoffDraft.value = route.query.source === 'gogo' && receiverId.value === 1
  if (!handoffDraft.value) return
  try {
    const raw = sessionStorage.getItem(GOGO_HANDOFF_STORAGE_KEY)
    sessionStorage.removeItem(GOGO_HANDOFF_STORAGE_KEY)
    if (!raw) return
    const context = JSON.parse(raw)
    const draft = formatGogoHandoffDraft(context)
    if (!draft) return
    inputMessage.value = draft
    gogoHandoffPrefilled.value = true
  } catch (error) {
    sessionStorage.removeItem(GOGO_HANDOFF_STORAGE_KEY)
  }
}

const updateHandoffStatus = (response, messageList) => {
  if (shopId.value || historicalConversation.value) return
  gogoHandoffStatus.value = response.handoff?.state ||
    (route.query.source === 'gogo' ? getGogoHandoffReplyStatus(messageList) : '')
}

function loadConversation(shop, receiver) {
  return shop ? getShopConversation(shop) : getMessages(receiver)
}

function markConversationRead(shop, receiver) {
  if (!messages.value.length) return
  const throughId = messages.value.at(-1).id
  return shop ? markShopConversationRead(shop, throughId) : markAsRead(receiver, throughId)
}

function updateConversationInfo(response, list) {
  if (shopId.value) {
    shopName.value = response.shopName || ''
    shopState.value = response.shopState || ''
    shopAvailable.value = response.available === true
  } else {
    updateHandoffStatus(response, list)
  }
}

// 用户头像
const userAvatar = computed(() => {
  const avatar = store.state.user?.avatar
  if (avatar) {
    return getProductImageUrl(avatar)
  }
  return DEFAULT_AVATAR_IMAGE
})

// 加载消息列表
const loadMessages = async () => {
  const requestReceiverId = receiverId.value
  const requestShopId = shopId.value
  const requestVersion = ++messageLoadVersion
  loading.value = true
  messageError.value = ''
  try {
    const response = await loadConversation(requestShopId, requestReceiverId)
    const messageList = readCustomerMessageList(response)
    if (componentActive && requestVersion === messageLoadVersion && requestReceiverId === receiverId.value && requestShopId === shopId.value) {
      messages.value = messageList
      updateConversationInfo(response, messageList)
      await nextTick()
      if (!componentActive || requestVersion !== messageLoadVersion) return
      scrollToBottom()
      // 标记已读，传递receiverId
      try {
        await markConversationRead(requestShopId, requestReceiverId)
        if (!componentActive || requestVersion !== messageLoadVersion) return
        await loadUnreadCount()
      } catch (error) {
        console.warn('标记消息已读失败:', error)
      }
    }
  } catch (error) {
    if (componentActive && requestVersion === messageLoadVersion) {
      console.error('加载消息失败:', error)
      messageError.value = error instanceof CustomerMessageDataError
        ? error.message
        : '加载消息失败，请检查网络后重试'
    }
  } finally {
    if (componentActive && requestVersion === messageLoadVersion) loading.value = false
  }
}

// 加载未读数量
const loadUnreadCount = async () => {
  try {
    const response = await getUnreadCount()
    if (response.code === 200 && componentActive) {
      unreadCount.value = readCustomerUnreadCount(response)
    }
  } catch (error) {
    console.error('获取未读数量失败:', error)
  }
}

// 发送消息
const sendMessage = async () => {
  if (readOnly.value || !inputMessage.value.trim() || sending.value || loading.value || messageError.value) return

  const content = inputMessage.value.trim()
  const requestReceiverId = receiverId.value
  const requestShopId = shopId.value
  const orderNo = attachedOrderNo.value || undefined
  const productId = attachedProductId.value || undefined
  const version = conversationVersion
  const handoff = handoffDraft.value
  messageLoadVersion += 1
  sending.value = true

  // 先在界面上显示用户消息
  const tempMessage = {
    id: 'temp_' + Date.now(),
    content: content,
    senderType: 1,
    senderName: store.state.user?.name || '我',
    createTime: new Date().toISOString()
  }
  messages.value.push(tempMessage)
  inputMessage.value = ''
  await nextTick()
  scrollToBottom(true)

  try {
    const response = requestShopId
      ? await sendShopMessage(requestShopId, { content, orderNo, productId })
      : await sendMessageApi(content, 1, requestReceiverId, handoff, orderNo)
    if (!componentActive || version !== conversationVersion) return
    if (response.code === 200) {
      handoffDraft.value = false
      if (requestShopId) shopState.value = 'pending'
      clearAttachment()
      gogoHandoffPrefilled.value = false
      // 替换临时消息
      const index = messages.value.findIndex(m => m.id === tempMessage.id)
      if (index !== -1 && response.data) {
        messages.value[index] = response.data
      } else if (!response.data) {
        await loadMessages()
      }
      if (!requestShopId && response.data) await loadMessages()
    } else {
      // 发送失败，移除临时消息
      messages.value = messages.value.filter(m => m.id !== tempMessage.id)
      if (!inputMessage.value) inputMessage.value = content
      ElMessage.error(response.msg || '发送失败')
    }
  } catch (error) {
    console.error('发送消息失败:', error)
    if (componentActive && version === conversationVersion) {
      messages.value = messages.value.filter(m => m.id !== tempMessage.id)
      if (!inputMessage.value) inputMessage.value = content
      await loadMessages()
      if (componentActive && version === conversationVersion) {
        ElMessage.warning('发送结果暂不确定，已保留草稿。请先检查消息列表，确认未发送后再重试')
      }
    }
  } finally {
    if (componentActive && version === conversationVersion) sending.value = false
  }
}

const useQuickQuestion = question => {
  if (!inputMessage.value.trim()) inputMessage.value = question
  composerInput.value?.focus()
}

const handleComposerKey = event => {
  if (event.key === 'Enter' && (event.ctrlKey || event.metaKey) && !event.isComposing && event.keyCode !== 229) {
    event.preventDefault()
    sendMessage()
  }
}

const trackScroll = () => {
  const list = messageListRef.value
  if (list) followLatest.value = list.scrollHeight - list.scrollTop - list.clientHeight < 64
}

const scrollToBottom = (force = false) => {
  if (force) followLatest.value = true
  const list = messageListRef.value
  if (list && followLatest.value) list.scrollTop = list.scrollHeight
}
const { viewportStyle, compactViewport } = useSupportViewport(() => nextTick(() => scrollToBottom()))

// 判断是否显示时间
const shouldShowTime = (index) => {
  if (index === 0) return true
  const current = new Date(messages.value[index].createTime).getTime()
  const prev = new Date(messages.value[index - 1].createTime).getTime()
  if (!Number.isFinite(current) || !Number.isFinite(prev)) return true
  // 超过5分钟显示时间
  return current - prev > 5 * 60 * 1000
}

// 格式化时间
const formatTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  const now = new Date()
  const isToday = date.toDateString() === now.toDateString()

  const hours = date.getHours().toString().padStart(2, '0')
  const minutes = date.getMinutes().toString().padStart(2, '0')

  if (isToday) {
    return `${hours}:${minutes}`
  }

  const month = (date.getMonth() + 1).toString().padStart(2, '0')
  const day = date.getDate().toString().padStart(2, '0')
  return `${month}-${day} ${hours}:${minutes}`
}

// 定时刷新消息
let refreshTimer = null
let refreshInFlight = false
const startRefresh = () => {
  refreshTimer = setInterval(async () => {
    if (refreshInFlight || loading.value || sending.value) return
    refreshInFlight = true
    const requestReceiverId = receiverId.value
    const requestShopId = shopId.value
    const version = messageLoadVersion
    try {
      const response = await loadConversation(requestShopId, requestReceiverId)
      if (!componentActive || requestReceiverId !== receiverId.value || requestShopId !== shopId.value || version !== messageLoadVersion || sending.value) return
      if (response.code === 200) {
        const newMessages = readCustomerMessageList(response)
        updateConversationInfo(response, newMessages)
        const oldIds = messages.value.map(message => message.id)
        const newIds = newMessages.map(message => message.id)
        if (oldIds.length !== newIds.length || oldIds.some((id, index) => id !== newIds[index])) {
          messages.value = newMessages
          await nextTick()
          if (!componentActive || version !== messageLoadVersion) return
          scrollToBottom()
          try {
            await markConversationRead(requestShopId, requestReceiverId)
            if (!componentActive || version !== messageLoadVersion) return
            await loadUnreadCount()
          } catch (error) {
            console.warn('标记消息已读失败:', error)
          }
        }
      }
    } catch (error) {
      console.error('刷新消息失败:', error)
    } finally {
      refreshInFlight = false
    }
  }, 5000) // 每5秒刷新一次
}

const stopRefresh = () => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

onMounted(() => {
  componentActive = true
  restoreConversationDraft()
  loadMessages()
  loadUnreadCount()
  startRefresh()
})

watch([receiverId, shopId, () => route.query.source, consultationDraft, productContext], () => {
  conversationVersion += 1
  messages.value = []
  shopName.value = ''
  shopState.value = ''
  shopAvailable.value = null
  sending.value = false
  gogoHandoffPrefilled.value = false
  followLatest.value = true
  restoreConversationDraft()
  messageError.value = ''
  gogoHandoffStatus.value = ''
  loadMessages()
})

// 组件卸载时停止刷新
onUnmounted(() => {
  componentActive = false
  messageLoadVersion += 1
  stopRefresh()
})
</script>

<style scoped>
.support-link { color: var(--shop-accent-strong); font-weight: 600; }
.message-reference { display: grid; gap: 3px; margin-top: 6px; font-size: 12px; color: var(--shop-muted); }
.human-conversation { display: flex; flex: 1; flex-direction: column; overflow: hidden; }
.handoff-status { flex: none; margin: 0; padding: 8px 14px; border-bottom: 1px solid var(--shop-accent-line); background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-size: 13px; }
.handoff-status:is(.is-resolved, .is-replied) { color: var(--el-color-success-dark-2); background: var(--el-color-success-light-9); border-color: var(--el-color-success-light-7); }
.human-welcome { max-width: 520px; padding-top: clamp(12px, 6vh, 56px); }
.human-icon { display: grid; place-items: center; width: 34px; height: 34px; flex: none; border-radius: 9px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-size: 18px; }
.human-welcome h2 { margin: 10px 0 4px; font-size: clamp(20px, 2.5vw, 28px); }
.human-welcome p { margin: 0; color: var(--shop-muted); }
.human-questions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.human-questions button, .jump-button { border: 1px solid var(--shop-accent-line); border-radius: 8px; padding: 6px 10px; background: var(--shop-surface); color: var(--shop-accent-strong); font: inherit; font-size: 13px; cursor: pointer; }
.human-questions button:hover, .jump-button:hover { background: var(--shop-accent-soft); }
.human-message { margin: 0 0 14px; }
.message-time { text-align: center; color: var(--shop-muted); font-size: 12px; margin-bottom: 8px; }
.message-row { display: flex; gap: 9px; align-items: start; }
.outgoing .message-row { flex-direction: row-reverse; }
.human-avatar { width: 34px; height: 34px; flex: none; border-radius: 9px; object-fit: cover; }
.bubble { min-width: 0; max-width: min(80%, 620px); padding: 8px 11px; border-radius: 2px 11px 11px; background: var(--shop-page); white-space: pre-wrap; overflow-wrap: anywhere; }
.outgoing .bubble { border-radius: 11px 2px 11px 11px; background: var(--shop-accent-soft); }
.sender-name { display: block; margin-bottom: 2px; font-size: 12px; color: var(--shop-muted); }
.loading-tip { color: var(--shop-muted); }
.message-load-error { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; color: var(--el-color-danger-dark-2); }
.human-composer { position: relative; flex: none; padding: 10px clamp(10px, 2vw, 24px) 8px; border-top: 1px solid var(--shop-line); }
.human-composer > :not(.jump-button) { max-width: 820px; margin-inline: auto; }
.jump-button { position: absolute; bottom: calc(100% + 8px); right: 12px; }
.handoff-context-note { margin: 0 0 6px; padding: 6px 9px; border-radius: 7px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-size: 12px; }
.human-form { display: flex; align-items: end; gap: 7px; padding: 5px; border: 1px solid var(--shop-line); border-radius: 10px; }
.human-form:focus-within { border-color: var(--shop-accent); }
.human-form textarea { flex: 1; min-width: 0; max-height: 120px; padding: 5px 7px; border: 0; background: transparent; color: inherit; font: inherit; resize: vertical; outline: 0; }
.composer-meta { display: flex; justify-content: space-between; margin-top: 4px; color: var(--shop-muted); font-size: 11px; }
@media (max-width: 580px) {
  .human-form textarea { font-size: 16px; }
  .composer-meta { justify-content: end; }
  .shortcut { display: none; }
}
.is-compact :is(.handoff-context-note, .composer-meta) { display: none; }
.is-compact .human-composer { padding: 2px 5px; }
.is-compact .human-form { padding: 2px; }
.is-compact .human-form textarea { box-sizing: border-box; height: 36px; font-size: 16px; }
</style>
