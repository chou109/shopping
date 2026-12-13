<template>
  <section class="store-support merchant-panel" :class="{ 'has-conversation': active }" aria-label="店铺客服">
    <aside class="support-inbox" aria-label="店铺会话">
      <div class="inbox-header">
        <h2>店铺客服</h2>
        <el-button size="small" :loading="loadingSessions" @click="refresh">刷新</el-button>
      </div>
      <RouterLink v-if="pendingOnly" to="/merchant/support" class="pending-reset">待回复 · 查看全部</RouterLink>
      <p v-if="sessionError" role="alert">{{ sessionError }}</p>
      <el-empty v-else-if="!visibleSessions.length && !loadingSessions" :description="pendingOnly ? '暂无待回复咨询' : '暂无店铺咨询'" :image-size="72" />
      <button v-for="session in visibleSessions" :key="session.sessionId" type="button" class="inbox-session"
        :aria-pressed="active?.sessionId === session.sessionId" :disabled="sending" @click="openConversation(session)">
        <strong>{{ session.userName || '买家' }}</strong>
        <span v-if="session.unreadCount" class="inbox-unread" :aria-label="`${session.unreadCount} 条未读`">{{ session.unreadCount }}</span>
        <span class="inbox-preview">{{ shopSupportLabels[session.shopState] }} · {{ session.lastMessage }}</span>
      </button>
    </aside>
    <section class="support-conversation" aria-label="咨询详情">
      <el-empty v-if="!active" description="选择一条咨询后回复买家" :image-size="88" />
      <template v-else>
        <header class="thread-header">
          <el-button class="back-to-inbox" link type="primary" :disabled="sending" @click="closeConversation">返回会话</el-button>
          <h3>{{ active.userName || '买家' }}</h3>
          <span role="status">{{ shopSupportLabels[state] }}</span>
          <el-button v-if="state === 'replied'" size="small" :disabled="sending || loadingMessages || Boolean(messageError)"
            @click="resolve">标记已解决</el-button>
        </header>
        <div ref="thread" class="inbox-thread" :aria-busy="loadingMessages">
          <p v-if="messageError" role="alert">
            {{ messageError }}
            <el-button link type="primary" @click="loadMessages()">重试</el-button>
          </p>
          <article v-for="message in messages" :key="message.id" class="inbox-message"
            :class="{ 'is-reply': message.senderType === 2 }">
            <div>
              <strong>{{ message.senderType === 2 ? '店铺客服' : active.userName || '买家' }}</strong>
              <time>{{ formatTime(message.createTime) }}</time>
              <p>{{ message.content }}</p>
              <div v-if="message.orderNo || message.productId" class="inbox-context">
                <span v-if="message.orderNo">订单 {{ message.orderNo }}</span>
                <RouterLink v-if="message.orderNo" :to="{ path: '/merchant/orders', query: { orderNo: message.orderNo } }">查看订单</RouterLink>
                <RouterLink v-if="message.orderNo" :to="{ path: '/merchant/refunds', query: { orderNo: message.orderNo } }">查看售后</RouterLink>
                <RouterLink v-if="message.productId" :to="{ path: '/merchant/products', query: { productId: message.productId } }">查看商品</RouterLink>
              </div>
            </div>
          </article>
        </div>
        <form class="inbox-reply" @submit.prevent="sendReply">
          <textarea v-model="draft" rows="2" maxlength="500" aria-label="回复买家" placeholder="输入回复"
            @keydown="handleReplyKey" />
          <el-button native-type="submit" type="primary" :loading="sending"
            :disabled="loadingMessages || Boolean(messageError) || !draft.trim()">发送回复</el-button>
        </form>
      </template>
    </section>
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  listShopSupportSessions, getShopSupportMessages, replyToShopSupport, markShopSupportRead, resolveShopSupport
} from '@/api/system/merchant'
import { readCustomerMessageList, shopSupportLabels, shopSupportState } from '@/utils/customerMessageData.mjs'

defineProps({ shop: { type: Object, required: true } })

const active = ref(null)
const emit = defineEmits(['tasks-changed'])
const route = useRoute()
const sessions = ref([])
const pendingOnly = computed(() => route.query.pending === '1')
const visibleSessions = computed(() => pendingOnly.value ? sessions.value.filter(item => item.shopState === 'pending') : sessions.value)
const messages = ref([])
const state = computed(() => shopSupportState(messages.value.at(-1)))
const thread = ref(null)
const draft = ref('')
const loadingSessions = ref(false)
const loadingMessages = ref(false)
const sessionError = ref('')
const messageError = ref('')
const sending = ref(false)
const savedDrafts = new Map()
let refreshTimer
let conversationVersion = 0
let checkingThread = false
let disposed = false

const isCurrent = (id, version) => !disposed && id === active.value?.sessionId && version === conversationVersion

async function loadSessions() {
  if (loadingSessions.value || disposed) return
  loadingSessions.value = true
  try {
    const list = readCustomerMessageList(await listShopSupportSessions())
    const waiting = items => items.filter(item => item.shopState === 'pending').length
    if (waiting(sessions.value) !== waiting(list)) emit('tasks-changed')
    sessions.value = list
    sessionError.value = ''
  } catch {
    if (!disposed) sessionError.value = '会话加载失败，请刷新重试'
  } finally {
    loadingSessions.value = false
  }
}

function openConversation(session) {
  if (active.value) savedDrafts.set(active.value.sessionId, draft.value)
  active.value = session
  conversationVersion += 1
  draft.value = savedDrafts.get(session.sessionId) || ''
  messages.value = []
  messageError.value = ''
  loadMessages()
}

function closeConversation() {
  savedDrafts.set(active.value.sessionId, draft.value)
  active.value = null
  conversationVersion += 1
  loadingMessages.value = false
}

async function loadMessages(quiet = false) {
  const id = active.value?.sessionId
  const version = conversationVersion
  if (!id || disposed) return
  if (!quiet) loadingMessages.value = true
  try {
    const list = readCustomerMessageList(await getShopSupportMessages(id))
    if (!isCurrent(id, version) || (quiet && sending.value)) return
    const container = thread.value
    const nearBottom = !quiet || !container || container.scrollHeight - container.scrollTop - container.clientHeight < 64
    messages.value = list
    messageError.value = ''
    await nextTick()
    if (!isCurrent(id, version)) return
    if (nearBottom && thread.value) thread.value.scrollTop = thread.value.scrollHeight
    if (list.some(message => message.senderType === 1 && Number(message.isRead) === 0)) {
      await markShopSupportRead(id, list.at(-1).id)
      if (isCurrent(id, version)) {
        sessions.value = sessions.value.map(session => session.sessionId === id ? { ...session, unreadCount: 0 } : session)
      }
    }
  } catch {
    if (isCurrent(id, version) && !quiet) messageError.value = '消息加载失败，请重试'
  } finally {
    if (isCurrent(id, version) && !quiet) loadingMessages.value = false
  }
}

async function refresh() {
  if (checkingThread || loadingMessages.value || sending.value || disposed || document.hidden) return
  checkingThread = true
  try {
    await loadSessions()
    await loadMessages(true)
  } finally {
    checkingThread = false
  }
}

async function resolve() {
  if (sending.value || state.value !== 'replied') return
  const id = active.value.sessionId
  const version = ++conversationVersion
  sending.value = true
  try {
    await resolveShopSupport(id, messages.value.at(-1).id)
    if (isCurrent(id, version)) ElMessage.success('已解决，买家追问后会重新进入待回复')
  } catch { /* 请求层提示会话变化，重新读取最新消息。 */ }
  finally {
    if (isCurrent(id, version)) {
      sending.value = false
      await loadMessages()
      await loadSessions()
    }
  }
}

async function sendReply() {
  const id = active.value?.sessionId
  const content = draft.value.trim()
  if (!id || !content || sending.value || loadingMessages.value || messageError.value) return
  const version = ++conversationVersion
  sending.value = true
  try {
    await replyToShopSupport(id, content)
    if (!isCurrent(id, version)) return
    if (draft.value.trim() === content) draft.value = ''
    savedDrafts.delete(id)
  } catch {
    if (isCurrent(id, version)) ElMessage.warning('草稿已保留，请核对消息后再重试')
  } finally {
    if (isCurrent(id, version)) {
      sending.value = false
      await loadMessages()
      await loadSessions()
    }
  }
}

function handleReplyKey(event) {
  if (event.key === 'Enter' && (event.ctrlKey || event.metaKey) && !event.isComposing && event.keyCode !== 229) {
    event.preventDefault()
    sendReply()
  }
}

function formatTime(value) {
  const date = new Date(value)
  return Number.isFinite(date.getTime()) ? date.toLocaleString('zh-CN', { hour12: false }) : ''
}

defineExpose({ refreshTasks: refresh })

onMounted(() => {
  loadSessions()
  refreshTimer = window.setInterval(refresh, 5000)
})

onBeforeUnmount(() => {
  disposed = true
  window.clearInterval(refreshTimer)
})
</script>

<style scoped>
.store-support { display: grid; grid-template-columns: minmax(180px, 250px) minmax(0, 1fr); gap: 14px; }
.support-inbox, .support-conversation { min-width: 0; border: 1px solid var(--shop-line); border-radius: var(--shop-radius); background: var(--shop-surface); }
.support-inbox { align-self: start; max-height: 64vh; overflow: auto; }
.inbox-header, .thread-header { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 12px; border-bottom: 1px solid var(--shop-line); }
.inbox-header h2, .thread-header h3 { margin: 0; font-size: 15px; overflow-wrap: anywhere; }
.inbox-session { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 4px 8px; width: 100%; border: 0; border-bottom: 1px solid var(--shop-line); padding: 12px; background: transparent; color: var(--shop-text); text-align: left; font: inherit; cursor: pointer; }
.inbox-session:hover, .inbox-session[aria-pressed="true"] { background: var(--shop-accent-soft); }
.inbox-session:focus-visible { outline: 2px solid var(--shop-accent); outline-offset: -2px; }
.inbox-preview { grid-column: 1 / -1; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; color: var(--shop-muted); }
.inbox-unread { border-radius: 12px; padding: 0 6px; background: var(--shop-accent); color: #fff; font-size: 12px; }
.inbox-thread { min-height: 180px; height: min(48vh, 560px); overflow: auto; padding: 12px; background: var(--shop-page); }
.inbox-message { display: flex; margin-bottom: 10px; }
.inbox-message.is-reply { justify-content: flex-end; }
.inbox-message > div { max-width: min(90%, 620px); padding: 8px 12px; border-radius: 9px; background: var(--shop-surface); overflow-wrap: anywhere; }
.inbox-message.is-reply > div { background: var(--shop-accent-soft); }
.inbox-message p { margin: 4px 0 0; white-space: pre-wrap; }
.inbox-message time { margin-left: 8px; color: var(--shop-muted); font-size: 11px; }
.inbox-context { display: flex; flex-wrap: wrap; gap: 3px 10px; margin-top: 6px; color: var(--shop-muted); font-size: 12px; }
.inbox-context a, .thread-header a { color: var(--shop-accent-strong); }
.inbox-reply { display: flex; align-items: end; gap: 8px; padding: 12px; }
.inbox-reply textarea { flex: 1; min-width: 0; resize: vertical; padding: 8px; border: 1px solid var(--shop-line); border-radius: 8px; color: var(--shop-text); font: inherit; }
.store-support [role="alert"] { color: var(--el-color-danger-dark-2); padding-inline: 12px; }
.back-to-inbox { display: none; }
@media (max-width: 640px) {
  .store-support { grid-template-columns: minmax(0, 1fr); padding: 8px; }
  .store-support:not(.has-conversation) .support-conversation, .store-support.has-conversation .support-inbox { display: none; }
  .back-to-inbox { display: inline-flex; }
  .inbox-reply textarea { font-size: 16px; }
}
</style>
