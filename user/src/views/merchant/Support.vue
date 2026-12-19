<template>
  <section class="store-support merchant-panel" :class="{ 'has-conversation': active }" :style="viewportStyle" aria-label="店铺客服">
    <aside class="support-inbox" aria-label="店铺会话">
      <div class="inbox-header">
        <h2>会话 <small>{{ visibleSessions.length }}</small></h2>
        <el-button size="small" :loading="loadingSessions" @click="refresh">刷新</el-button>
      </div>
      <div class="inbox-filters">
        <el-input v-model="keyword" placeholder="搜索买家或最近消息" aria-label="搜索店铺会话" clearable :prefix-icon="Search" />
        <div>
          <RouterLink v-for="(label, key) in filters" :key="key" :to="filterLink(key)" :class="{ current: filter === key }">{{ label }}</RouterLink>
        </div>
      </div>
      <div class="inbox-list" :aria-busy="loadingSessions">
        <p v-if="sessionError" role="alert">{{ sessionError }}</p>
        <el-empty v-else-if="!visibleSessions.length && !loadingSessions" :description="keyword || filter !== 'all' ? '没有匹配的会话' : '暂无店铺咨询'" :image-size="72" />
        <button v-for="session in visibleSessions" :key="session.sessionId" type="button" class="inbox-session"
          :aria-pressed="active?.sessionId === session.sessionId" :disabled="sending" @click="openConversation(session)">
          <span class="inbox-avatar" aria-hidden="true">{{ (session.userName || '买家').slice(0, 1).toUpperCase() }}</span>
          <strong>{{ session.userName || '买家' }}</strong>
          <span v-if="session.unreadCount" class="inbox-unread" :aria-label="`${session.unreadCount} 条未读`">{{ session.unreadCount }}</span>
          <span class="inbox-preview"><b :class="session.shopState">{{ shopSupportLabels[session.shopState] }}</b> · {{ session.lastMessage }}</span>
        </button>
      </div>
    </aside>
    <section class="support-conversation" aria-label="咨询详情">
      <el-empty v-if="!active" description="选择一条咨询后回复买家" :image-size="88" />
      <template v-else>
        <header class="thread-header">
          <el-button class="back-to-inbox" link type="primary" :disabled="sending" @click="closeConversation">返回会话</el-button>
          <h3>{{ active.userName || '买家' }}</h3>
          <span role="status" :class="state">{{ shopSupportLabels[state] }}</span>
          <el-button v-if="state === 'replied'" size="small" :disabled="sending || loadingMessages || Boolean(messageError)"
            @click="resolve">标记已解决</el-button>
        </header>
        <div ref="thread" class="inbox-thread" role="log" aria-label="咨询记录" :aria-busy="loadingMessages" @scroll.passive="trackThread">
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
          <button v-if="!followLatest" type="button" class="inbox-jump" @click="jumpLatest">↓ 回到最新</button>
          <SupportAssistant v-if="state === 'pending' && !messageError && !loadingMessages && !sending"
            :key="active.sessionId + ':' + messages.at(-1).id" :session-id="active.sessionId"
            :through-id="messages.at(-1).id" :load="assistShopSupport" :draft="draft" @apply="draft = $event" />
          <textarea v-model="draft" rows="2" maxlength="500" aria-label="回复买家" placeholder="输入回复"
            @keydown="handleReplyKey" />
          <el-button native-type="submit" type="primary" :loading="sending"
            :disabled="loadingMessages || Boolean(messageError) || !draft.trim()">发送回复</el-button>
          <div class="reply-help"><span>Ctrl 或 ⌘ + Enter 发送</span>{{ draft.length }}/500</div>
        </form>
      </template>
    </section>
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import SupportAssistant from '../../../../ui/SupportAssistant.vue'
import { useSupportViewport } from '@/composables/useSupportViewport'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  listShopSupportSessions, getShopSupportMessages, replyToShopSupport, markShopSupportRead, resolveShopSupport,
  assistShopSupport
} from '@/api/system/merchant'
import { readCustomerMessageList, shopSupportLabels, shopSupportState } from '@/utils/customerMessageData.mjs'

defineProps({ shop: { type: Object, required: true } })

const active = ref(null)
const emit = defineEmits(['tasks-changed'])
const route = useRoute()
const sessions = ref([])
const keyword = ref('')
const filters = { all: '全部', ...shopSupportLabels }
const filter = computed(() => {
  if (route.query.pending === '1') return 'pending'
  return ['replied', 'resolved'].includes(route.query.state) ? route.query.state : 'all'
})
function filterLink(key) {
  const query = key === 'pending' ? { pending: '1' } : key === 'all' ? {} : { state: key }
  return { path: '/merchant/support', query }
}
const visibleSessions = computed(() => {
  const value = keyword.value.trim().toLowerCase()
  return sessions.value.filter(item =>
    (filter.value === 'all' || item.shopState === filter.value) &&
    (!value || [item.userName, item.lastMessage].some(text => text?.toLowerCase().includes(value)))
  )
})
const messages = ref([])
const state = computed(() => shopSupportState(messages.value.at(-1)))
const thread = ref(null)
const followLatest = ref(true)
const { viewportStyle } = useSupportViewport(() => {
  if (followLatest.value) nextTick(jumpLatest)
})
function trackThread() {
  const list = thread.value
  if (list) followLatest.value = list.scrollHeight - list.scrollTop - list.clientHeight < 64
}
function jumpLatest() {
  if (thread.value) thread.value.scrollTop = thread.value.scrollHeight
  followLatest.value = true
}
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
  followLatest.value = true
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
    const nearBottom = !quiet || followLatest.value
    messages.value = list
    messageError.value = ''
    await nextTick()
    if (!isCurrent(id, version)) return
    if (nearBottom) jumpLatest()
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
.store-support {
  display: grid;
  grid-template-columns: minmax(278px, 30%) minmax(0, 1fr);
  height: max(460px, calc(var(--viewport-height) - 170px));
  padding: 0;
  overflow: hidden;
}
.support-inbox, .support-conversation { min-width: 0; min-height: 0; display: flex; flex-direction: column; }
.support-inbox { padding: 0; margin: 0; background: white; border-right: 1px solid var(--shop-line); color: inherit; font: inherit; }
.inbox-header, .thread-header { display: flex; align-items: center; gap: 10px; padding: 14px 18px; min-height: 58px; }
.inbox-header { justify-content: space-between; }
.inbox-header h2, .thread-header h3 { margin: 0; font-size: 17px; }
.inbox-header small { font-size: 13px; font-weight: 400; color: var(--shop-muted); }
.inbox-filters { padding: 0 14px 12px; border-bottom: 1px solid var(--shop-line); }
.inbox-filters > div:last-child { display: flex; gap: 4px; margin-top: 10px; }
.inbox-filters a { flex: 1; color: var(--shop-muted); border-radius: 8px; padding: 7px 0; font-size: 13px; text-align: center; }
.inbox-filters a.current { color: var(--shop-accent-strong); background: var(--shop-accent-soft); font-weight: 600; }
.inbox-list, .inbox-thread { flex: 1; min-height: 0; overflow-y: auto; overscroll-behavior: contain; }
.inbox-list { padding: 8px; }
.inbox-session {
  display: grid;
  width: 100%;
  grid-template-columns: 38px minmax(0, 1fr) auto;
  align-items: center;
  gap: 6px 10px;
  padding: 14px 10px;
  border: 0;
  border-radius: 12px;
  background: white;
  color: var(--shop-ink);
  text-align: left;
  font: inherit;
  cursor: pointer;
  transition: background-color .17s;
}
.inbox-session:hover { background: var(--shop-page); }
.inbox-session[aria-pressed="true"] { background: var(--shop-accent-soft); }
.inbox-avatar {
  grid-row: span 2;
  display: grid;
  place-items: center;
  width: 38px;
  aspect-ratio: 1;
  background: #e3eeeb;
  color: var(--shop-accent-strong);
  border-radius: 50%;
  font-size: 16px;
  font-weight: 600;
}
.inbox-session[aria-pressed="true"] .inbox-avatar { color: white; background: var(--shop-accent); }
.inbox-session strong, .inbox-preview, .thread-header h3 { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.inbox-session strong { font-size: 15px; }
.inbox-unread { border-radius: 14px; color: white; background: #c34029; font-size: 11px; padding: 1px 6px; }
.inbox-preview { grid-column: 2 / -1; color: var(--shop-muted); font-size: 12px; }
.pending { color: #a54d0c; }
.replied { color: var(--shop-accent-strong); }
.support-conversation > .el-empty { margin: auto; }
.thread-header { flex-wrap: wrap; border-bottom: 1px solid var(--shop-line); }
.thread-header h3 { min-width: 0; flex: 1; }
.thread-header span { font-size: 13px; }
.back-to-inbox { display: none; }
.inbox-thread { padding: 20px; background: var(--shop-page); }
.inbox-message { display: flex; margin-bottom: 18px; font-size: 14px; line-height: 1.7; }
.inbox-message > div { max-width: min(92%, 600px); overflow-wrap: anywhere; animation: var(--shop-enter); }
.inbox-message.is-reply { justify-content: flex-end; }
.inbox-message strong { font-weight: 600; font-size: 13px; }
.inbox-message time { margin-left: 10px; font-size: 11px; color: var(--shop-muted); }
.inbox-message p { padding: 10px 14px; margin: 4px 0 0; border-radius: 4px 14px 14px 14px; background: white; white-space: pre-wrap; }
.is-reply p { color: white; background: var(--shop-accent); border-radius: 14px 4px 14px 14px; }
.inbox-context { display: flex; flex-wrap: wrap; gap: 6px 14px; padding: 10px 12px; margin-top: 6px; border-radius: 10px; font-size: 13px; background: var(--shop-accent-soft); }
.inbox-context span { flex-basis: 100%; }
.inbox-context a { color: var(--shop-accent-strong); font-weight: 600; }
.inbox-reply { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 6px 12px; align-items: center; padding: 12px 16px; position: relative; }
.inbox-reply textarea {
  width: 100%;
  padding: 10px 12px;
  font: inherit;
  font-size: 14px;
  line-height: 1.5;
  resize: none;
  border: 1px solid var(--shop-line);
  border-radius: 12px;
  color: var(--shop-ink);
}
.inbox-jump { position: absolute; bottom: calc(100% + 10px); left: 50%; transform: translateX(-50%); background: white; border: 1px solid var(--shop-line); color: var(--shop-accent-strong); padding: 7px 14px; cursor: pointer; border-radius: 16px; box-shadow: var(--shop-shadow); }
.reply-help { display: flex; justify-content: space-between; color: var(--shop-muted); font-size: 12px; }
.store-support [role="alert"] { color: #a83227; }
@media (max-width: 960px) {
  .store-support { height: max(430px, calc(var(--viewport-height) - 240px)); }
}
@media (max-width: 700px) {
  .store-support { grid-template-columns: minmax(0, 1fr); height: max(390px, calc(var(--viewport-height) - 254px)); }
  .store-support:not(.has-conversation) .support-conversation, .store-support.has-conversation .support-inbox { display: none; }
  .store-support.has-conversation {
    position: fixed;
    inset-inline: 0;
    z-index: 25;
    top: var(--viewport-top);
    height: var(--viewport-height);
    border: 0;
    border-radius: 0;
  }
  .support-inbox { border: 0; }
  .back-to-inbox { display: inline-flex; }
  .thread-header { padding: 7px 10px; gap: 5px; min-height: 48px; }
  .thread-header h3 { font-size: 14px; }
  .thread-header .el-button { padding-inline: 4px; }
  .inbox-thread { padding: 12px; }
  .inbox-reply { padding: 10px 10px max(10px, env(safe-area-inset-bottom)); gap: 6px; }
  .inbox-reply textarea { padding: 6px 10px; font-size: 16px; }
  .inbox-reply .el-button { padding-inline: 10px; }
  .reply-help { display: none; }
}
</style>
