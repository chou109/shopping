<template>
  <main class="support-page gogo-page" :class="{ 'is-compact': compactViewport }" :style="viewportStyle">
    <SupportHeader title="逛逛">
      <template #icon><el-icon><ChatDotRound /></el-icon></template>
      <template #status><span class="connection" :class="{ online: isConnected }">{{ connectionLabel }}</span></template>
      <template #actions>
        <button type="button" class="quiet-button" :disabled="isRequestInFlight || isRestoringConversation" @click="clearChat">清空会话</button>
        <button type="button" class="quiet-button" @click="goToHumanService()">人工客服</button>
      </template>
    </SupportHeader>

    <div class="workspace">
      <section class="conversation support-surface" aria-label="逛逛对话">
        <div v-if="selectedProduct" class="product-context">
          <RouterLink :to="{ path: '/product/detail', query: { id: selectedProduct.id } }">
            <img :src="getProductImageUrl(selectedProduct.mainImage || '')" alt="" @error="useFallback">
            <span><small>正在咨询</small><strong>{{ selectedProduct.name }}</strong></span>
          </RouterLink>
          <button type="button" class="quiet-button" aria-label="移除咨询商品" :disabled="isRequestInFlight" @click="clearProductContext">移除</button>
        </div>
        <div ref="chatHistory" class="chat-history support-thread" @scroll.passive="trackScroll">
          <div class="support-body">
            <section v-if="!chatList.length" class="welcome">
              <span class="brand-icon"><el-icon><ChatDotRound /></el-icon></span>
              <h2>{{ selectedProduct ? '想了解这件商品的什么？' : '想买什么，问逛逛' }}</h2>
              <p>查商品、比较价格和库存，或了解商城配送与售后。</p>
              <div class="quick-questions">
                <button v-for="question in exampleQuestions" :key="question" type="button" @click="useExample(question)">{{ question }}</button>
              </div>
            </section>
            <article v-for="(message, index) in chatList" :key="index" class="message" :class="message.type">
              <div class="message-meta"><b>{{ message.type === 'user' ? '你' : '逛逛' }}</b><time>{{ formatTime(message.time) }}</time></div>
              <div v-if="message.type === 'user'" class="user-text">{{ message.content }}</div>
              <template v-else>
                <button v-if="hasFacts(message)" type="button" class="message-action mobile-jump" @click="openMobileFacts($event)">跳到商品与资料 ↓</button>
                <div v-if="message.content" class="assistant-text" v-html="formatAssistantMessage(message.content, message.sources)"></div>
              </template>
              <button v-if="hasFacts(message)" type="button" class="message-action desktop-result"
                :aria-pressed="(selectedFactIndex ?? latestFactIndex) === index" @click="selectedFactIndex = index">查看本轮结果与资料 →</button>
              <details v-if="hasFacts(message)" class="mobile-result">
                <summary>查看本轮结果与资料</summary>
                <ChatFacts :message="message" />
              </details>
              <div v-if="message.interrupted || message.handoff" class="message-actions">
                <button v-if="message.interrupted" type="button" class="message-action" @click="restoreDraft(message.question)">恢复问题草稿</button>
                <button type="button" class="message-action" @click="goToHumanService(message)">联系人工客服</button>
              </div>
            </article>
          </div>
        </div>

        <footer class="composer">
          <button v-if="!followLatest" type="button" class="jump-button" @click="jumpToLatest">↓ 回到最新</button>
          <div v-if="chatList.length && showQuestions" class="quick-questions">
            <button v-for="question in exampleQuestions" :key="question" type="button" :disabled="isRequestInFlight" @click="useExample(question)">{{ question }}</button>
          </div>
          <div v-if="notice" class="composer-notice" role="status">{{ notice }}</div>
          <form class="composer-form" @submit.prevent="sendMessage">
            <textarea ref="chatInput" v-model="inputMsg" rows="2" maxlength="1000" aria-label="咨询问题"
              placeholder="输入商品、预算或你想了解的问题" @keydown="handleComposerKey" />
            <button type="submit" class="support-send" :disabled="!canSend || !inputMsg.trim()">发送 <span aria-hidden="true">↑</span></button>
          </form>
          <div class="composer-meta">
            <button v-if="chatList.length" type="button" class="message-action" :aria-expanded="showQuestions" @click="showQuestions = !showQuestions">{{ showQuestions ? '收起常见问题' : '常见问题' }}</button>
            <span v-if="isRequestInFlight" role="status">{{ requestLabel }}</span>
            <span v-else>Enter 发送 · Shift + Enter 换行</span>
          </div>
        </footer>
      </section>

      <aside v-if="selectedFacts" class="facts-panel support-surface" aria-label="查询结果与参考资料">
        <header><h2>本轮查询</h2><button v-if="selectedFactIndex !== latestFactIndex" class="message-action" type="button" @click="selectedFactIndex = null">回到最新结果</button></header>
        <ChatFacts :key="selectedFactIndex ?? latestFactIndex" :message="selectedFacts" />
      </aside>
    </div>
  </main>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useStore } from 'vuex'
import { useRoute, useRouter } from 'vue-router'
import { ChatDotRound } from '@element-plus/icons-vue'
import { DEFAULT_PRODUCT_IMAGE, getProductImageUrl } from '@/utils/image'
import { formatAssistantMessage } from '@/utils/chat'
import { getWebSocketUrl } from '@/utils/request'
import { getChatReconnectDelay, restoredHistoryContainsCompletedQuestion } from '@/utils/chatConnection.mjs'
import { createGogoHandoffContext, GOGO_HANDOFF_STORAGE_KEY } from '@/utils/gogoHandoff.mjs'
import { getToken } from '@/utils/auth'
import { getProduct } from '@/api/system/product'
import ChatFacts from './ChatFacts.vue'
import SupportHeader from '@/components/SupportHeader/index.vue'
import { useSupportViewport } from '@/composables/useSupportViewport'

const store = useStore()
const router = useRouter()
const route = useRoute()
const chatList = ref([])
const chatHistory = ref(null)
const chatInput = ref(null)
const inputMsg = ref('')
const notice = ref('')
const requestLabel = ref('')
const showQuestions = ref(true)
const followLatest = ref(true)
const selectedFactIndex = ref(null)
const selectedProduct = ref(null)
const productContextLoading = ref(false)
const conversationId = ref('')
const isConnected = ref(false)
const isRestoringConversation = ref(false)
const isRequestInFlight = ref(false)
const reconnectAttempts = ref(0)
let productContextRequestId = 0
let socket
let reconnectTimer
let active = null
let interrupted = null
let historySnapshot = []
let unmounted = false

const tools = new Set(['search_products', 'get_product_offer', 'get_my_order_status'])
const hasFacts = message => Boolean(message?.sources?.length || message?.toolResults?.length)
const latestFactIndex = computed(() => chatList.value.map(hasFacts).lastIndexOf(true))
const selectedFacts = computed(() => chatList.value[selectedFactIndex.value ?? latestFactIndex.value])
const canSend = computed(() => isConnected.value && !isRestoringConversation.value && !productContextLoading.value && !isRequestInFlight.value)
const connectionLabel = computed(() => {
  if (isRestoringConversation.value) return '正在恢复会话'
  if (isConnected.value) return '已连接'
  return reconnectAttempts.value ? '连接中断 · 正在重连' : '正在连接'
})
const exampleQuestions = computed(() => selectedProduct.value
  ? ['这件商品有什么特点？', '这件商品现在有货吗？', '配送和售后规则是什么？']
  : ['推荐一款手机', '1000 元以内有哪些手机？', '如何申请退换货？'])

const storageKey = () => `gogo-chat-conversation:${store.state.user?.userId || (getToken() ? 'authenticated' : 'guest')}`
const saveConversationId = value => {
  conversationId.value = value || ''
  try {
    if (value) localStorage.setItem(storageKey(), value)
    else localStorage.removeItem(storageKey())
  } catch { /* The WebSocket can continue with in-memory history. */ }
}
const formatTime = time => time ? new Date(time).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) : ''
const useFallback = event => {
  if (event.target.getAttribute('src') !== DEFAULT_PRODUCT_IMAGE) event.target.src = DEFAULT_PRODUCT_IMAGE
}

const loadProductContext = async rawId => {
  const requestId = ++productContextRequestId
  const id = Number(rawId)
  selectedProduct.value = null
  productContextLoading.value = Number.isSafeInteger(id) && id > 0
  if (!productContextLoading.value) return
  try {
    const response = await getProduct(id)
    if (requestId === productContextRequestId && response?.code === 200 && response.data?.id) selectedProduct.value = response.data
  } catch {
    if (requestId === productContextRequestId) notice.value = '这件商品暂时无法加载，你仍可按名称咨询。'
  } finally {
    if (requestId === productContextRequestId) productContextLoading.value = false
  }
}
const clearProductContext = () => {
  const query = { ...route.query }
  delete query.productId
  router.replace({ path: route.path, query })
}
watch(() => route.query.productId, loadProductContext, { immediate: true })

const trackScroll = () => {
  const { scrollTop, scrollHeight, clientHeight } = chatHistory.value
  followLatest.value = scrollHeight - scrollTop - clientHeight < 56
}
const followResponse = () => nextTick(() => {
  const history = chatHistory.value
  if (history && followLatest.value) history.scrollTop = history.scrollHeight
})
const jumpToLatest = () => { followLatest.value = true; followResponse() }
const openMobileFacts = event => {
  const details = event.currentTarget.closest('.message')?.querySelector('details.mobile-result')
  if (!details) return
  details.open = true
  const summary = details.querySelector('summary')
  summary?.focus({ preventScroll: true })
  summary?.scrollIntoView({ block: 'start' })
}
const { viewportStyle, compactViewport } = useSupportViewport(followResponse)

const ensureAnswer = () => {
  if (active.answerIndex == null) {
    active.answerIndex = chatList.value.length
    chatList.value.push({ type: 'ai', time: Date.now(), content: '', sources: [], toolResults: [] })
  }
  return chatList.value[active.answerIndex]
}
const interrupt = text => {
  if (active) {
    const message = ensureAnswer()
    message.interrupted = true
    message.question = active.question
    interrupted = active
    if (!inputMsg.value) inputMsg.value = active.question
  }
  active = null
  isRequestInFlight.value = false
  notice.value = text
  followResponse()
}
const restoreHistory = content => {
  const restored = Array.isArray(content) ? content.filter(message => ['user', 'assistant'].includes(message.role) && typeof message.content === 'string') : []
  const completed = interrupted && restoredHistoryContainsCompletedQuestion(restored, interrupted.question, interrupted.snapshot)
  if (completed && inputMsg.value === interrupted.question) inputMsg.value = ''
  const pending = interrupted && !completed && chatList.value.slice(interrupted.userIndex)
    .filter(message => message.interrupted || message.type === 'user')
  historySnapshot = restored.map(({ role, content: text }) => ({ role, content: text }))
  chatList.value = restored.map(message => ({ ...message, type: message.role === 'user' ? 'user' : 'ai', restored: true }))
  if (pending?.length) chatList.value.push(...pending)
  showQuestions.value = !chatList.value.length
  selectedFactIndex.value = null
  isRestoringConversation.value = false
  interrupted = null
  jumpToLatest()
}
const processMessage = event => {
  try {
    const { type, content } = JSON.parse(event.data)
    if (type === 'conversation') saveConversationId(content)
    else if (type === 'history') restoreHistory(content)
    else if (type === 'error') {
      isRestoringConversation.value = false
      interrupt(typeof content === 'string' ? content : '请求失败，请重试。')
    } else if (active) {
      if (type === 'stream') {
        ensureAnswer().content += content
        requestLabel.value = '正在生成回复…'
      } else if (type === 'sources') {
        if (Array.isArray(content) && content.length) ensureAnswer().sources = content
      } else if (type === 'tool_result' && tools.has(content?.tool) && Array.isArray(content.items)) {
        ensureAnswer().toolResults.push(content)
        requestLabel.value = '已收到查询结果，正在整理回复…'
      } else if (type === 'model_error') {
        const message = ensureAnswer()
        message.content = ''
        message.interrupted = true
        message.question = active.question
        notice.value = '模型服务暂时无法完成回复，你可以重试或联系人工客服。'
        if (!inputMsg.value) inputMsg.value = active.question
      } else if (type === 'handoff') ensureAnswer().handoff = true
      else if (type === 'end') {
        const answer = chatList.value[active.answerIndex]
        if (answer && !answer.interrupted) {
          historySnapshot = [...historySnapshot, { role: 'user', content: active.question }, { role: 'assistant', content: answer.content }].slice(-12)
        }
        active = null
        isRequestInFlight.value = false
      }
      followResponse()
    }
  } catch {
    interrupt('回复格式异常，请重试。')
  }
}
const reconnect = () => {
  if (unmounted || reconnectTimer) return
  reconnectAttempts.value += 1
  reconnectTimer = window.setTimeout(() => { reconnectTimer = null; connect() }, getChatReconnectDelay(reconnectAttempts.value))
}
const connect = () => {
  try {
    socket = new WebSocket(getWebSocketUrl())
    socket.onopen = () => {
      isConnected.value = true
      reconnectAttempts.value = 0
      if (conversationId.value) {
        isRestoringConversation.value = true
        socket.send(JSON.stringify({ action: 'resume', conversationId: conversationId.value, token: getToken() || '' }))
      }
    }
    socket.onmessage = processMessage
    socket.onclose = () => {
      isConnected.value = false
      isRestoringConversation.value = false
      if (active) interrupt('回复中断，问题已保留，可在连接恢复后重试。')
      reconnect()
    }
  } catch { reconnect() }
}
const sendMessage = () => {
  const text = inputMsg.value.trim()
  if (!text || !canSend.value || socket?.readyState !== WebSocket.OPEN) return
  try {
    socket.send(JSON.stringify({ question: text, productId: selectedProduct.value?.id || null, token: getToken() || '', conversationId: conversationId.value || null }))
    active = { question: text, userIndex: chatList.value.length, snapshot: historySnapshot.slice(-12) }
    interrupted = null
    isRequestInFlight.value = true
    requestLabel.value = '正在查找资料并准备回复…'
    notice.value = ''
    inputMsg.value = ''
    showQuestions.value = false
    selectedFactIndex.value = null
    chatList.value.push({ type: 'user', content: text, time: Date.now(), productName: selectedProduct.value?.name })
    jumpToLatest()
  } catch { notice.value = '消息发送失败，请稍后重试。' }
}
const restoreDraft = text => {
  if (text && (!inputMsg.value.trim() || inputMsg.value === text)) inputMsg.value = text
  chatInput.value?.focus()
}
const useExample = text => { restoreDraft(text) }
const handleComposerKey = event => {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing && event.keyCode !== 229) {
    event.preventDefault()
    sendMessage()
  }
}
const goToHumanService = answer => {
  const context = createGogoHandoffContext(chatList.value, answer, selectedProduct.value)
  if (context) {
    try { sessionStorage.setItem(GOGO_HANDOFF_STORAGE_KEY, JSON.stringify(context)) } catch { /* Keep the support link available. */ }
  }
  router.push({ path: '/customer-service', query: { receiverId: 1, shopName: '平台客服', source: 'gogo' } })
}
const clearChat = () => {
  if (!chatList.value.length && !conversationId.value) return
  if (!window.confirm('确定要清空聊天记录吗？')) return
  if (!isConnected.value || socket?.readyState !== WebSocket.OPEN) {
    notice.value = '连接恢复后才能清空会话。'
    return
  }
  try {
    socket.send(JSON.stringify({ action: 'clear', conversationId: conversationId.value || null, token: getToken() || '' }))
    interrupted = null
    isRestoringConversation.value = true
    inputMsg.value = ''
    notice.value = ''
  } catch { notice.value = '暂时无法清空会话，请重试。' }
}

onMounted(() => {
  try { conversationId.value = localStorage.getItem(storageKey()) || '' } catch { /* Start a new chat. */ }
  connect()
})
onUnmounted(() => {
  unmounted = true
  productContextRequestId += 1
  clearTimeout(reconnectTimer)
  if (socket) { socket.onclose = null; socket.onmessage = null; socket.onopen = null; socket.close() }
})
</script>

<style scoped>
.quiet-button, .message-action { color: var(--shop-accent-strong); font: inherit; font-weight: 600; background: transparent; border: 0; cursor: pointer; padding: 5px 0; }
.quiet-button:disabled, .quick-questions button:disabled { opacity: .55; cursor: default; }
.brand-icon { display: inline-grid; place-items: center; width: 36px; height: 36px; border-radius: 9px; color: var(--shop-accent-strong); background: var(--shop-accent-soft); font-size: 20px; }
.connection { white-space: nowrap; }
.connection::before { display: inline-block; vertical-align: 1px; content: ''; width: 6px; height: 6px; margin-right: 5px; border-radius: 50%; background: var(--el-color-warning); }
.connection.online::before { background: var(--el-color-success); }
.workspace { display: grid; grid-template-columns: minmax(0, 1fr) clamp(278px, 30vw, 360px); gap: 12px; min-height: 0; flex: 1; }
.conversation { display: flex; flex-direction: column; overflow: hidden; grid-column: 1 / -1; }
.workspace:has(.facts-panel) .conversation { grid-column: auto; }
.product-context { display: flex; flex: none; align-items: center; justify-content: space-between; gap: 12px; background: var(--shop-accent-soft); border-bottom: 1px solid var(--shop-line); padding: 8px 14px; }
.product-context a { display: flex; align-items: center; gap: 9px; min-width: 0; color: var(--shop-ink); text-decoration: none; }
.product-context a span { min-width: 0; }
.product-context img { width: 38px; height: 38px; object-fit: contain; border-radius: 6px; background: var(--shop-page); }
.product-context small, .product-context strong { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.product-context small { color: var(--shop-muted); font-size: 11px; }
.product-context button { flex: none; }
.chat-history { min-height: 0; flex: 1; overflow-y: auto; overscroll-behavior: contain; scroll-behavior: auto; }
.welcome { max-width: 480px; padding-top: clamp(12px, 6vh, 56px); }
.welcome h2 { margin: 10px 0 3px; font-size: clamp(20px, 2.5vw, 28px); line-height: 1.2; }
.welcome p { color: var(--shop-muted); margin: 0; }
.message { margin: 0 0 22px; min-width: 0; overflow-wrap: anywhere; }
.message:last-child { margin-bottom: 0; }
.message.user { display: flex; flex-direction: column; align-items: flex-end; }
.message-meta { display: flex; align-items: center; gap: 8px; margin-bottom: 5px; }
.message-meta time { font-size: 11px; color: var(--shop-muted); }
.user-text { white-space: pre-wrap; border-radius: 11px 2px 11px 11px; background: var(--shop-accent-soft); color: var(--shop-ink); padding: 8px 13px; max-width: 90%; }
.assistant-text { line-height: 1.72; }
.assistant-text :deep(p), .assistant-text :deep(h3) { margin: 0 0 8px; }
.assistant-text :deep(h3) { font-size: 15px; }
.assistant-text :deep(.assistant-table) { overflow-x: auto; margin-bottom: 10px; }
.assistant-text :deep(table) { border-collapse: collapse; }
.assistant-text :deep(th), .assistant-text :deep(td) { border: 1px solid var(--shop-line); padding: 4px 8px; text-align: left; }
.assistant-text :deep(th) { background: var(--shop-page); }
.assistant-text :deep(ul), .assistant-text :deep(ol) { margin: 2px 0 10px; padding-left: 22px; }
.message-actions { display: flex; gap: 14px; flex-wrap: wrap; }
.message-action { font-size: 12px; }
.desktop-result[aria-pressed='true'] { text-decoration: underline; }
.mobile-jump, .mobile-result { display: none; }
.facts-panel { overflow-y: auto; overscroll-behavior: contain; padding: 15px; background: var(--shop-surface); }
.facts-panel > header { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin: 0 0 13px; padding-bottom: 9px; border-bottom: 1px solid var(--shop-line); }
.facts-panel h2 { margin: 0; font-size: 16px; }
.composer { position: relative; flex: none; border-top: 1px solid var(--shop-line); padding: 10px clamp(10px, 2vw, 24px) 6px; }
.composer > *:not(.jump-button) { max-width: 800px; margin-inline: auto; }
.jump-button { position: absolute; z-index: 1; bottom: calc(100% + 8px); right: 14px; border-radius: 8px; border: 1px solid var(--shop-line); color: var(--shop-accent-strong); background: #fff; padding: 5px 10px; cursor: pointer; }
.quick-questions { display: flex; gap: 6px; overflow-x: auto; padding: 2px 0 7px; }
.quick-questions button { flex: none; border-radius: 7px; border: 1px solid var(--shop-line); color: var(--shop-accent-strong); background: var(--shop-accent-soft); padding: 4px 9px; font: inherit; font-size: 12px; cursor: pointer; }
.welcome .quick-questions { flex-wrap: wrap; margin-top: 14px; }
.composer-notice { color: var(--shop-accent-strong); font-size: 12px; margin-bottom: 5px; }
.composer-form { display: flex; align-items: flex-end; gap: 6px; border: 1px solid var(--shop-line); border-radius: 11px; padding: 5px; }
.composer-form:focus-within { border-color: var(--shop-accent); }
.composer-form textarea { flex: 1; min-width: 0; min-height: 43px; max-height: 120px; resize: vertical; box-sizing: border-box; padding: 5px 8px; color: inherit; background: transparent; font: inherit; border: 0; outline: 0; }
.composer-meta { display: flex; align-items: center; gap: 6px; color: var(--shop-muted); font-size: 11px; }
.composer-meta > span { margin-inline-start: auto; }
@media (max-width: 880px) {
  .workspace { grid-template-columns: minmax(0, 1fr); }
  .facts-panel, .desktop-result { display: none; }
  .mobile-jump { display: inline-block; margin-bottom: 5px; }
  .mobile-result { display: block; margin-top: 7px; padding: 8px 10px; border: 1px solid var(--shop-line); border-radius: 9px; background: var(--shop-surface); }
  .mobile-result > summary { color: var(--shop-accent-strong); cursor: pointer; font-size: 13px; font-weight: 600; }
  .mobile-result[open] > summary { margin-bottom: 12px; }
}
@media (max-width: 520px) {
  .composer-form textarea { font-size: 16px; }
  .composer-meta > span:not([role]) { display: none; }
}
.is-compact :is(.product-context, .composer > .quick-questions, .composer-notice, .composer-meta, .facts-panel) { display: none; }
.is-compact .workspace { grid-template-columns: minmax(0, 1fr); }
.is-compact .composer { padding: 2px 5px; }
.is-compact .composer-form { padding: 2px; }
.is-compact .composer-form textarea { height: 36px; min-height: 0; font-size: 16px; }
</style>
