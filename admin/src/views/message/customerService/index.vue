<template>
  <div class="app-container customer-service-admin" :class="{ 'has-session': currentSession }" :style="viewport">
    <aside class="session-list-panel">
      <header class="panel-header">
        <h1>平台客服 <small>{{ totalUnreadCount ? totalUnreadCount + ' 条未读' : sessionList.length + ' 个会话' }}</small></h1>
        <el-button circle :icon="Refresh" aria-label="刷新会话" @click="refreshSessions()" :loading="loadingSession" />
      </header>
      <div class="inbox-filter">
        <el-input v-model="search" placeholder="搜索用户或最近消息" aria-label="搜索平台会话" :prefix-icon="Search" clearable />
        <nav aria-label="处理状态">
          <button v-for="(label, state) in filters" :key="state" type="button" :aria-pressed="filter === state" @click="changeFilter(state)">{{ label }}</button>
        </nav>
      </div>
      <div class="session-list" v-loading="loadingSession">
        <div v-if="sessionError" class="data-error" role="alert">
          {{ sessionError }} <el-button link type="primary" :disabled="loadingSession" @click="loadSessions()">重试</el-button>
        </div>
        <button v-for="session in visibleSessions" :key="session.sessionId" type="button" :disabled="busy"
          :class="['session-item', { active: currentSession?.sessionId === session.sessionId }]"
          :aria-pressed="currentSession?.sessionId === session.sessionId"
          :aria-label="`打开与${userName(session)}的会话，未读${session.unreadCount || 0}条`" @click="selectSession(session)">
          <el-badge :value="session.unreadCount" :hidden="!session.unreadCount" :max="99">
            <el-avatar :size="38" :src="session.userAvatar" :icon="User" />
          </el-badge>
          <span class="session-info">
            <span class="session-header"><b>{{ userName(session) }}</b><time>{{ formatTime(session.lastMessageTime) }}</time></span>
            <span class="last-message">{{ session.lastMessage || '暂无消息' }}</span>
            <span class="session-status">
              <el-tag v-if="session.handoff" size="small" :type="handoffTypes[session.handoff.state]">{{ sources[session.handoff.source] }} · {{ handoffLabels[session.handoff.state] }}</el-tag>
              <small v-if="drafts.get(draftKey(session))">草稿</small>
            </span>
          </span>
        </button>
        <el-empty v-if="!visibleSessions.length && !loadingSession && !sessionError" :description="search || filter ? '暂无匹配会话' : '暂无会话'" :image-size="78" />
      </div>
    </aside>

    <section class="chat-panel">
      <div v-if="!currentSession" class="no-session-selected">
        <el-icon><ChatDotRound /></el-icon>
        <h2>{{ pendingCount ? pendingCount + ' 个咨询待受理' : '选择左侧会话查看消息' }}</h2>
        <p>直接咨询、订单咨询和逛逛转人工统一在这里处理。</p>
        <el-button v-if="pendingCount && filter !== 'pending'" type="primary" plain @click="changeFilter('pending')">查看待受理</el-button>
      </div>
      <template v-else>
        <header class="chat-header">
          <div class="chat-user-info">
            <el-button class="back-to-sessions" link type="primary" aria-label="返回会话" :disabled="busy" :icon="ArrowLeft" @click="leaveSession" />
            <div class="user-detail">
              <strong>{{ userName(currentSession) }}</strong>
              <small>{{ currentSession.sessionId }}</small>
            </div>
          </div>
          <div v-if="currentSession.handoff" class="handoff-actions">
            <div>
              <span role="status">{{ sources[currentSession.handoff.source] }} · {{ handoffLabels[currentSession.handoff.state] }}</span>
              <small v-if="currentSession.handoff.acceptedBy">受理人 #{{ currentSession.handoff.acceptedBy }}</small>
            </div>
            <el-button v-if="currentSession.handoff.state === 'pending'" type="primary"
              :loading="updatingHandoff" @click="changeHandoff('in_progress')">受理咨询</el-button>
            <el-button v-if="canReply" type="primary" plain :disabled="sending || loadingMessages || Boolean(messageError) || !messageList.length"
              :loading="updatingHandoff" @click="changeHandoff('resolved')">标记已处理</el-button>
          </div>
        </header>
        <div ref="messageListRef" class="message-list" role="log" aria-label="平台聊天记录" v-loading="loadingMessages" @scroll.passive="trackThread">
          <div v-for="(msg, index) in messageList" :key="msg.id" :class="['message-item', msg.senderType === 2 ? 'admin-message' : 'user-message']">
            <div class="time-divider" v-if="shouldShowTime(index)">{{ formatFullTime(msg.createTime) }}</div>
            <div class="message-content">
              <el-avatar v-if="msg.senderType === 1" :size="32" :src="currentSession.userAvatar" :icon="User" />
              <el-avatar v-else :size="32" class="admin-avatar" :icon="Service" />
              <div class="message-body">
                <div class="sender-info">{{ msg.senderType === 2 ? (msg.senderName || '客服') : userName(currentSession) }} · {{ formatMsgTime(msg.createTime) }}</div>
                <div class="bubble">
                  <div>{{ msg.content }}</div>
                  <RouterLink v-if="msg.orderNo" class="order-context-link" :to="{ path: '/platform/refunds', query: { orderNo: msg.orderNo } }">
                    查看订单 {{ msg.orderNo }} 的平台售后
                  </RouterLink>
                </div>
              </div>
            </div>
          </div>
          <div v-if="messageError" class="data-error" role="alert">
            {{ messageError }}
            <el-button link type="primary" :disabled="loadingMessages" @click="loadMessages(currentSession.sessionId)">重试</el-button>
          </div>
        </div>
        <footer class="reply-panel">
          <button v-if="!followLatest" class="jump-latest" type="button" @click="jumpLatest">↓ 回到最新</button>
          <div v-if="canReply" class="input-area">
            <div class="quick-replies">
              <SupportAssistant v-if="currentSession.handoff?.requestId && messageList.at(-1)?.senderType === 1 && !messageError && !loadingMessages && !busy"
                :key="draftKey(currentSession) + ':' + messageList.at(-1).id" :session-id="currentSession.sessionId"
                :request-id="currentSession.handoff.requestId" :through-id="messageList.at(-1).id"
                :load="assistPlatformSupport" :draft="inputMessage" @apply="inputMessage = $event" />
              <button v-for="reply in quickReplies" :key="reply" type="button" class="quick-tag"
                :aria-label="'填入快捷回复：' + reply" @click="inputMessage = reply">{{ reply }}</button>
            </div>
            <div class="input-wrapper">
              <textarea v-model="inputMessage" rows="2" maxlength="500" aria-label="回复客服会话的消息"
                placeholder="输入回复内容..." @keydown="handleReplyKey" />
              <el-button type="primary" :disabled="!inputMessage.trim() || busy || loadingMessages || Boolean(messageError)"
                :loading="sending" @click="sendReply">发送回复</el-button>
            </div>
            <div class="input-help"><span>Ctrl 或 ⌘ + Enter 发送</span>{{ inputMessage.length }}/500</div>
          </div>
          <p v-else class="reply-note">{{ replyNote }}</p>
        </footer>
      </template>
    </section>
  </div>
</template>

<script setup name="CustomerServiceAdmin">
import { useRoute, useRouter } from 'vue-router'
import { ref, computed, reactive, onMounted, onActivated, onDeactivated, nextTick, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import useUserStore from '@/store/modules/user'
import { ArrowLeft, Refresh, Search, User, ChatDotRound, Service } from '@element-plus/icons-vue'
import { getSessionList, getSessionMessages, updateHandoff, replyMessage, markAsRead, assistPlatformSupport } from '@/api/message/customerMessage'
import SupportAssistant from '../../../../../ui/SupportAssistant.vue'
import { CustomerMessageDataError, draftKey, filterSessions, readCustomerMessageList } from '@/utils/customerMessageData.mjs'

const route = useRoute()
const router = useRouter()
const search = ref('')
const sessionList = ref([])
const currentSession = ref(null)
const messageList = ref([])
const drafts = reactive(new Map())
const inputMessage = computed({
  get: () => drafts.get(draftKey(currentSession.value)) || '',
  set: value => {
    const key = draftKey(currentSession.value)
    if (value) drafts.set(key, value)
    else drafts.delete(key)
  }
})
const loadingSession = ref(false)
const loadingMessages = ref(false)
const sending = ref(false)
const updatingHandoff = ref(false)
const userStore = useUserStore()
const sources = { direct: '直接咨询', order: '订单咨询', gogo: '逛逛转人工' }
const canReply = computed(() => {
  const session = currentSession.value
  if (!session?.handoff) return Boolean(session && !session.sessionId.endsWith('_TO_1'))
  return session.handoff.state === 'in_progress' && Number(session.handoff.acceptedBy) === Number(userStore.userId)
})
const handoffLabels = { pending: '待受理', in_progress: '处理中', resolved: '已处理' }
const handoffTypes = { pending: 'warning', in_progress: 'primary', resolved: 'success' }
const filters = { '': '全部', ...handoffLabels }
const filter = computed(() => Object.hasOwn(filters, route.query.state) ? route.query.state : '')
const visibleSessions = computed(() => filterSessions(sessionList.value, filter.value, search.value))
const pendingCount = computed(() => sessionList.value.filter(s => s.handoff?.state === 'pending').length)
const totalUnreadCount = computed(() => sessionList.value.reduce((sum, s) => sum + (s.unreadCount || 0), 0))
const busy = computed(() => sending.value || updatingHandoff.value)
const userName = s => s.userName || '用户' + s.sessionId.replace('CS_', '')
const replyNote = computed(() => ({
  pending: '受理后即可回复买家',
  in_progress: '其他客服已受理，你可以查看处理记录',
  resolved: '本次咨询已办结，买家可继续追问'
})[currentSession.value?.handoff?.state] || '历史会话，仅供查阅')
const sessionError = ref('')
const messageError = ref('')
const messageListRef = ref(null)
const followLatest = ref(true)
const viewport = reactive({})
let messageLoadVersion = 0
let sessionLoadVersion = 0
let componentActive = false
const quickReplies = [
  '您好，请问有什么可以帮您？', '好的，我马上为您处理。', '感谢您的咨询，祝您购物愉快！',
  '您的问题已收到，正在核实中。', '请稍等，我为您查询一下。'
]

function changeFilter(state) {
  search.value = ''
  router.replace({ path: route.path, query: { ...route.query, state: state || undefined } })
}

async function loadSessions(quiet = false) {
  const version = ++sessionLoadVersion
  if (!quiet) loadingSession.value = true
  try {
    const sessions = readCustomerMessageList(await getSessionList(), '会话列表')
    if (!componentActive || version !== sessionLoadVersion) return
    sessionList.value = sessions
    sessionError.value = ''
    if (currentSession.value) {
      const updated = sessions.find(item => item.sessionId === currentSession.value.sessionId)
      if (!updated) leaveSession()
      else currentSession.value = updated
    }
  } catch (error) {
    if (componentActive && version === sessionLoadVersion) {
      sessionError.value = error instanceof CustomerMessageDataError ? error.message : '会话加载失败，请重试'
    }
  } finally {
    if (version === sessionLoadVersion) loadingSession.value = false
  }
}

function leaveSession() {
  ++messageLoadVersion
  currentSession.value = null
  messageList.value = []
  loadingMessages.value = false
  followLatest.value = true
}

async function selectSession(session) {
  if (busy.value) return
  if (currentSession.value?.sessionId !== session.sessionId) leaveSession()
  currentSession.value = session
  await loadMessages(session.sessionId)
}

function trackThread() {
  const el = messageListRef.value
  if (el) followLatest.value = el.scrollHeight - el.scrollTop - el.clientHeight < 60
}

function jumpLatest() {
  const el = messageListRef.value
  if (el) el.scrollTop = el.scrollHeight
  followLatest.value = true
}

async function loadMessages(sessionId, quiet = false) {
  const version = ++messageLoadVersion
  if (!quiet) loadingMessages.value = true
  try {
    const messages = readCustomerMessageList(await getSessionMessages(sessionId))
    if (!componentActive || version !== messageLoadVersion || currentSession.value?.sessionId !== sessionId) return
    const follow = !quiet || followLatest.value
    messageError.value = ''
    messageList.value = messages
    await nextTick()
    if (!componentActive || version !== messageLoadVersion || !follow) return
    jumpLatest()
    const current = currentSession.value
    if (current?.unreadCount > 0 && messages.length && !document.hidden) {
      await markAsRead(sessionId, messages.at(-1).id)
      if (current === currentSession.value && version === messageLoadVersion) current.unreadCount = 0
    }
  } catch (error) {
    if (componentActive && version === messageLoadVersion) {
      messageError.value = error instanceof CustomerMessageDataError ? error.message : '消息同步失败，请重试'
    }
  } finally {
    if (version === messageLoadVersion) loadingMessages.value = false
  }
}

async function refreshSessions(quiet = false) {
  await loadSessions(quiet)
  const id = currentSession.value?.sessionId
  if (id && componentActive && !busy.value && !loadingMessages.value) await loadMessages(id, true)
}

const changeHandoff = async state => {
  const session = currentSession.value
  if (!session?.handoff || updatingHandoff.value || sending.value) return
  const throughId = messageList.value.at(-1)?.id
  let resolution
  if (state === 'resolved') {
    if (!canReply.value || !throughId) return
    try {
      const { value } = await ElMessageBox.prompt('处理结果会发送给买家，仅办结本次咨询。', '确认办结', {
        inputType: 'textarea', inputPlaceholder: '填写处理结果', confirmButtonText: '发送并办结',
        inputValidator: text => Boolean(text?.trim() && text.trim().length <= 500) || '请填写 1 至 500 字的处理结果'
      })
      resolution = value.trim()
    } catch { return }
  }
  updatingHandoff.value = true
  try {
    await updateHandoff(session.sessionId, session.handoff.requestId, state, throughId, resolution)
    if (state === 'resolved') drafts.delete(draftKey(session))
  } catch {
    // 受理或办结发生冲突时重新核对后端的处理人和会话状态。
  } finally {
    await loadSessions(true)
    if (currentSession.value?.sessionId === session.sessionId) await loadMessages(session.sessionId)
    updatingHandoff.value = false
  }
}

function handleReplyKey(event) {
  if (event.key === 'Enter' && (event.ctrlKey || event.metaKey) && !event.isComposing && !event.repeat) {
    event.preventDefault()
    sendReply()
  }
}

async function sendReply() {
  const content = inputMessage.value.trim()
  if (!content || !canReply.value || busy.value || loadingMessages.value || messageError.value) return
  const session = currentSession.value
  const key = draftKey(session)
  ++messageLoadVersion
  sending.value = true
  try {
    const response = await replyMessage(session.sessionId, content, 1, session.handoff?.requestId)
    if (drafts.get(key)?.trim() === content) drafts.delete(key)
    if (currentSession.value?.sessionId !== session.sessionId) return
    if (response.data) {
      if (!messageList.value.some(item => item.id === response.data.id)) messageList.value.push(response.data)
      await nextTick()
      jumpLatest()
    } else {
      await loadMessages(session.sessionId)
    }
    await loadSessions(true)
  } catch {
    if (componentActive && currentSession.value?.sessionId === session.sessionId) {
      await loadMessages(session.sessionId)
      ElMessage.warning('回复结果暂不确定，草稿已保留。请先检查消息记录，确认未发送后再重试')
    }
  } finally {
    sending.value = false
  }
}

const shouldShowTime = (index) => {
  if (index === 0) return true
  const current = new Date(messageList.value[index].createTime).getTime()
  const prev = new Date(messageList.value[index - 1].createTime).getTime()
  if (!Number.isFinite(current) || !Number.isFinite(prev)) return true
  return current - prev > 5 * 60 * 1000
}

// 格式化时间（会话列表）
const formatTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  const now = new Date()
  const isToday = date.toDateString() === now.toDateString()

  if (isToday) {
    return `${date.getHours().toString().padStart(2, '0')}:${date.getMinutes().toString().padStart(2, '0')}`
  }

  const diffDays = Math.round((now.setHours(0, 0, 0, 0) - date.setHours(0, 0, 0, 0)) / 86400000)
  if (diffDays === 1) return '昨天'
  if (diffDays < 7) return `${diffDays}天前`

  return `${date.getMonth() + 1}-${date.getDate()}`
}

// 格式化完整时间
const formatFullTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  const month = (date.getMonth() + 1).toString().padStart(2, '0')
  const day = date.getDate().toString().padStart(2, '0')
  const hours = date.getHours().toString().padStart(2, '0')
  const minutes = date.getMinutes().toString().padStart(2, '0')
  return `${month}-${day} ${hours}:${minutes}`
}

// 格式化消息时间
const formatMsgTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  return `${date.getHours().toString().padStart(2, '0')}:${date.getMinutes().toString().padStart(2, '0')}`
}

let timer
let polling = false
function updateViewport() {
  const view = window.visualViewport
  if (view?.scale !== 1) return
  viewport['--chat-height'] = Math.floor(view.height) + 'px'
  viewport['--chat-top'] = Math.max(0, view.offsetTop) + 'px'
  if (followLatest.value) nextTick(jumpLatest)
}

function start() {
  if (componentActive) return
  componentActive = true
  updateViewport()
  window.visualViewport?.addEventListener('resize', updateViewport)
  window.visualViewport?.addEventListener('scroll', updateViewport)
  refreshSessions()
  timer = setInterval(async () => {
    if (polling || busy.value || loadingSession.value || loadingMessages.value || document.hidden) return
    polling = true
    try { await refreshSessions(true) } finally { polling = false }
  }, 5000)
}

function stop() {
  componentActive = false
  ++sessionLoadVersion
  ++messageLoadVersion
  loadingSession.value = false
  loadingMessages.value = false
  clearInterval(timer)
  window.visualViewport?.removeEventListener('resize', updateViewport)
  window.visualViewport?.removeEventListener('scroll', updateViewport)
}

onMounted(start)
onActivated(start)
onDeactivated(stop)
onUnmounted(stop)
</script>

<style scoped>
.app-container.customer-service-admin {
  padding: 0;
  display: grid;
  grid-template-columns: clamp(300px, 29%, 380px) minmax(0, 1fr);
  height: max(470px, calc(100dvh - var(--platform-top) - 2 * var(--platform-gap)));
  overflow: hidden;
  color: var(--shop-ink);
}
.session-list-panel, .chat-panel { display: flex; flex-direction: column; min-height: 0; min-width: 0; }
.session-list-panel { margin: 0; padding: 0; color: inherit; background: white; font: inherit; border-right: 1px solid var(--shop-line); }
.panel-header, .chat-header, .session-header, .session-status, .input-help, .handoff-actions, .chat-user-info {
  display: flex; align-items: center; gap: 8px; justify-content: space-between;
}
.panel-header { padding: 16px 16px 12px; }
h1, h2 { font-size: 19px; color: var(--shop-ink); font-weight: 700; margin: 0; }
small, time, .input-help, .sender-info, .time-divider { color: var(--shop-muted); font-size: 12px; font-weight: normal; }
:where(.session-item, nav button, .quick-tag, .jump-latest) { background: none; border: none; cursor: pointer; font: inherit; }
.inbox-filter { padding: 0 14px 8px; border-bottom: 1px solid var(--shop-line); }
nav { display: flex; gap: 3px; padding-top: 8px; }
nav button { flex: 1; padding: 8px 1px; border-radius: 8px; font-size: 13px; color: var(--shop-muted); }
nav button[aria-pressed=true] { background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 600; }
.session-list, .message-list { overflow-y: auto; min-height: 0; flex: 1; overscroll-behavior: contain; }
.session-item {
  display: flex; align-items: center; gap: 14px; padding: 14px 16px; width: 100%;
  border-bottom: 1px solid var(--shop-line); text-align: left; color: inherit; transition: background .18s;
}
.session-item.active, .session-item:hover { background: var(--shop-accent-soft); }
.session-item.active { box-shadow: inset 3px 0 var(--shop-accent); }
.session-info { display: grid; min-width: 0; flex: 1; gap: 4px; }
.session-header b, .last-message, .user-detail { min-width: 0; text-overflow: ellipsis; white-space: nowrap; overflow: hidden; }
.last-message { color: var(--shop-muted); font-size: 13px; }
time { flex: none; }
.no-session-selected { text-align: center; margin: auto; padding: 20px; }
.no-session-selected .el-icon { font-size: 40px; color: var(--shop-accent); margin-bottom: 12px; }
.no-session-selected p, .reply-note { color: var(--shop-muted); }
.chat-header { padding: 14px 18px; border-bottom: 1px solid var(--shop-line); }
.chat-header small { display: block; }
.chat-user-info { min-width: 0; }
.handoff-actions { flex: none; gap: 14px; font-size: 13px; }
.back-to-sessions { display: none; }
.message-list { padding: 18px 4%; background: var(--shop-page); overflow-anchor: none; }
.time-divider { text-align: center; margin: 0 auto 12px; }
.message-content { display: flex; gap: 10px; margin-bottom: 14px; }
.message-body { display: flex; flex-direction: column; align-items: flex-start; min-width: 0; max-width: min(78%, 610px); overflow-wrap: anywhere; }
.bubble { padding: 10px 14px; line-height: 1.65; margin-top: 4px; background: white; border-radius: 3px 15px 15px; white-space: pre-wrap; box-shadow: 0 2px 6px #10255608; }
.admin-message .message-content { flex-direction: row-reverse; }
.admin-message .message-body { align-items: flex-end; }
.admin-avatar, .admin-message .bubble { color: white; background: var(--shop-accent-strong); }
.admin-message .bubble { border-radius: 15px 3px 15px 15px; animation: var(--shop-enter); }
.order-context-link { display: block; margin-top: 6px; font-weight: 600; text-decoration: underline; color: var(--shop-accent-strong); }
.admin-message .order-context-link { color: inherit; }
.data-error, .reply-note { margin: 0; padding: 12px; text-align: center; font-size: 13px; }
.reply-panel { position: relative; border-top: 1px solid var(--shop-line); }
.jump-latest { position: absolute; bottom: calc(100% + 8px); left: 50%; transform: translateX(-50%); padding: 7px 14px; border-radius: 18px; font-size: 13px; color: var(--shop-accent-strong); background: white; box-shadow: var(--shop-shadow); }
.input-area { padding: 10px 16px; }
.quick-replies { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 8px; scrollbar-width: thin; }
.quick-tag { flex: none; white-space: nowrap; border: 1px solid var(--shop-line); border-radius: 16px; padding: 5px 10px; font-size: 12px; color: var(--shop-muted); }
.quick-tag:hover { color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
.input-wrapper { display: flex; gap: 8px; align-items: center; }
textarea { font: inherit; line-height: 1.5; padding: 8px; border: 1px solid var(--shop-line); border-radius: 10px; min-width: 0; flex: 1; resize: none; }
.input-help { padding-top: 6px; }
@media (max-width: 960px) {
  .app-container.customer-service-admin { grid-template-columns: minmax(0, 1fr); }
  .session-list-panel { border-right: none; }
  .has-session .session-list-panel, .customer-service-admin:not(.has-session) .chat-panel { display: none; }
  .back-to-sessions { display: inline-flex; width: 32px; min-height: 32px; font-size: 20px; }
  .has-session .chat-panel {
    position: fixed; inset: var(--chat-top, 0) 0 auto; z-index: 1050;
    height: var(--chat-height, 100dvh); background: white;
  }
  .input-area { padding: 8px 10px max(8px, env(safe-area-inset-bottom)); }
  .chat-header { padding: 8px 12px; }
  .message-list { padding: 12px; }
  .input-help span { visibility: hidden; }
  .input-wrapper .el-button { padding: 10px; min-height: 40px; }
}
@media (max-width: 530px) {
  .chat-header { align-items: stretch; flex-direction: column; }
  .chat-user-info { justify-content: flex-start; }
  .user-detail small { display: inline; margin-left: 6px; }
  .handoff-actions { gap: 6px; }
  .handoff-actions .el-button { margin-left: auto; }
  .handoff-actions small { display: inline; padding-left: 4px; }
  .message-content { gap: 7px; }
  .message-body { max-width: calc(100% - 40px); }
}
@media (max-height: 540px) {
  .quick-replies, .input-help, .handoff-actions small { display: none; }
  .chat-header { gap: 0; padding: 4px 10px; }
  textarea { height: 44px; }
}
</style>
