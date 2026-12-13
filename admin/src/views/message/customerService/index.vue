<template>
  <div class="app-container customer-service-admin" :class="{ 'has-session': currentSession }">
    <!-- 左侧会话列表 -->
    <div class="session-list-panel">
      <div class="panel-header">
        <h3>
          <el-icon>
            <ChatLineRound />
          </el-icon>
          平台客服
        </h3>
        <el-badge :value="totalUnreadCount" :hidden="totalUnreadCount === 0" class="unread-total">
          <el-button type="primary" size="small" aria-label="刷新会话" @click="refreshSessions" :loading="loadingSession">
            <el-icon>
              <Refresh />
            </el-icon>
          </el-button>
        </el-badge>
      </div>

      <RouterLink v-if="pendingOnly" to="/platform/support" class="pending-back">待受理 · 查看全部会话</RouterLink>
      <div class="session-list" v-loading="loadingSession">
        <button v-for="session in visibleSessions" :key="session.sessionId" type="button" :disabled="sending"
          :class="['session-item', { active: currentSession?.sessionId === session.sessionId }]"
          :aria-pressed="currentSession?.sessionId === session.sessionId"
          :aria-label="`打开与${session.userName || '用户'}的会话，未读${session.unreadCount || 0}条`"
          @click="selectSession(session)">
          <div class="session-avatar">
            <el-avatar :size="45" :src="session.userAvatar">
              <el-icon>
                <User />
              </el-icon>
            </el-avatar>
            <el-badge v-if="session.unreadCount > 0" :value="session.unreadCount" class="unread-badge" />
          </div>
          <div class="session-info">
            <div class="session-header">
              <span class="user-name">{{ session.userName || '用户' + session.sessionId.replace('CS_', '') }}</span>
              <span class="last-time">{{ formatTime(session.lastMessageTime) }}</span>
            </div>
            <div class="last-message">{{ session.lastMessage || '暂无消息' }}</div>
            <el-tag v-if="session.handoff" size="small" :type="handoffTypes[session.handoff.state]">
              {{ sources[session.handoff.source] }} · {{ handoffLabels[session.handoff.state] }}
            </el-tag>
          </div>
        </button>

        <div class="data-error" v-if="sessionError" role="alert">
          <span>{{ sessionError }}</span>
          <el-button link type="primary" :disabled="loadingSession" @click="loadSessions()">重试</el-button>
        </div>
        <div class="empty-session" v-if="visibleSessions.length === 0 && !loadingSession && !sessionError">
          <el-empty description="暂无会话" :image-size="100" />
        </div>
      </div>
    </div>

    <!-- 右侧聊天区域 -->
    <div class="chat-panel">
      <!-- 未选中会话时 -->
      <div class="no-session-selected" v-if="!currentSession">
        <el-empty description="请选择一个会话开始回复">
          <template #image>
            <el-icon class="empty-icon">
              <ChatDotRound />
            </el-icon>
          </template>
        </el-empty>
      </div>

      <!-- 选中会话时 -->
      <template v-else>
        <!-- 聊天头部 -->
        <div class="chat-header">
          <el-button class="back-to-sessions" link type="primary" :disabled="sending" @click="currentSession = null">← 会话列表</el-button>
          <div class="chat-user-info">
            <el-avatar :size="40" :src="currentSession.userAvatar">
              <el-icon>
                <User />
              </el-icon>
            </el-avatar>
            <div class="user-detail">
              <span class="name">{{ currentSession.userName || '用户' + currentSession.sessionId.replace('CS_', '')
                }}</span>
              <span class="session-id">会话ID: {{ currentSession.sessionId }}</span>
            </div>
          </div>
        </div>

        <div v-if="currentSession.handoff" class="handoff-actions">
          <span role="status">{{ sources[currentSession.handoff.source] }} · {{ handoffLabels[currentSession.handoff.state] }}</span>
          <span v-if="currentSession.handoff.acceptedBy">受理人 #{{ currentSession.handoff.acceptedBy }}</span>
          <el-button v-if="currentSession.handoff.state === 'pending'" type="primary" size="small"
            :loading="updatingHandoff" @click="changeHandoff('in_progress')">受理咨询</el-button>
          <el-button v-if="canReply" type="primary" size="small" :disabled="sending || loadingMessages || Boolean(messageError)"
            :loading="updatingHandoff" @click="changeHandoff('resolved')">标记已处理</el-button>
        </div>

        <!-- 消息列表 -->
        <div class="message-list" ref="messageListRef" v-loading="loadingMessages">
          <div v-for="(msg, index) in messageList" :key="msg.id || index"
            :class="['message-item', msg.senderType === 2 ? 'admin-message' : 'user-message']">
            <!-- 时间分隔 -->
            <div class="time-divider" v-if="shouldShowTime(index)">
              <span>{{ formatFullTime(msg.createTime) }}</span>
            </div>

            <!-- 消息内容 -->
            <div class="message-content">
              <div class="avatar">
                <el-avatar v-if="msg.senderType === 1" :size="36" :src="currentSession.userAvatar">
                  <el-icon>
                    <User />
                  </el-icon>
                </el-avatar>
                <el-avatar v-else :size="36" class="admin-avatar">
                  <el-icon>
                    <Service />
                  </el-icon>
                </el-avatar>
              </div>
              <div class="bubble">
                <div class="sender-info">
                  <span class="sender-name">{{ msg.senderType === 2 ? (msg.senderName || '客服') :
                    (currentSession.userName || '用户') }}</span>
                  <span class="send-time">{{ formatMsgTime(msg.createTime) }}</span>
                </div>
                <div class="text">{{ msg.content }}</div>
                <RouterLink v-if="msg.orderNo" class="order-context-link"
                  :to="{ path: '/platform/refunds', query: { orderNo: msg.orderNo } }">
                  查看订单 {{ msg.orderNo }} 的平台售后
                </RouterLink>
              </div>
            </div>
          </div>

          <div v-if="messageError" class="data-error" role="alert">
            <span>{{ messageError }}</span>
            <el-button link type="primary" :disabled="loadingMessages"
              @click="loadMessages(currentSession.sessionId)">重试</el-button>
          </div>
          <div ref="scrollAnchor"></div>
        </div>

        <!-- 输入区域 -->
        <div v-if="canReply" class="input-area">
          <div class="quick-replies">
            <span class="quick-label">快捷回复：</span>
            <button v-for="(reply, index) in quickReplies" :key="index" type="button" class="quick-tag"
              :aria-label="`填入快捷回复：${reply}`" @click="useQuickReply(reply)">
              {{ reply }}
            </button>
          </div>
          <div class="input-wrapper">
            <el-input v-model="inputMessage" type="textarea" :rows="3" :maxlength="500"
              label="回复客服会话的消息" placeholder="输入回复内容..."
              @keyup.ctrl.enter="sendReply" resize="none" />
            <div class="input-actions">
              <span class="char-count">{{ inputMessage.length }}/500</span>
              <el-button type="primary" :disabled="!inputMessage.trim() || sending" :loading="sending"
                @click="sendReply">
                发送回复
              </el-button>
            </div>
          </div>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup name="CustomerServiceAdmin">
import { useRoute } from 'vue-router'
import { ref, computed, onMounted, nextTick, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import useUserStore from '@/store/modules/user'
import { ChatLineRound, Refresh, User, ChatDotRound, Service } from '@element-plus/icons-vue'
import {
  getSessionList,
  getSessionMessages,
  updateHandoff,
  replyMessage,
  markAsRead
} from '@/api/message/customerMessage'
import { CustomerMessageDataError, readCustomerMessageList } from '@/utils/customerMessageData.mjs'

// 响应式数据
const route = useRoute()
const pendingOnly = computed(() => route.query.state === 'pending')
const sessionList = ref([])
const visibleSessions = computed(() => pendingOnly.value ? sessionList.value.filter(item => item.handoff?.state === 'pending') : sessionList.value)
const currentSession = ref(null)
const messageList = ref([])
const inputMessage = ref('')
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
const totalUnreadCount = ref(0)
const sessionError = ref('')
const messageError = ref('')

const messageListRef = ref(null)
const scrollAnchor = ref(null)
let messageLoadVersion = 0
let sessionLoadVersion = 0
let componentActive = false

// 快捷回复
const quickReplies = ref([
  '您好，请问有什么可以帮您？',
  '好的，我马上为您处理。',
  '感谢您的咨询，祝您购物愉快！',
  '您的问题已收到，正在核实中。',
  '请稍等，我为您查询一下。'
])

// 加载会话列表
const loadSessions = async (quiet = false) => {
  const requestVersion = ++sessionLoadVersion
  if (!quiet) loadingSession.value = true
  if (!quiet) sessionError.value = ''
  try {
    const response = await getSessionList()
    const sessions = readCustomerMessageList(response, '会话列表')
    if (response.code === 200 && componentActive && requestVersion === sessionLoadVersion) {
      sessionList.value = sessions
      sessionError.value = ''
      // 计算总未读数
      totalUnreadCount.value = sessionList.value.reduce((sum, s) => sum + (s.unreadCount || 0), 0)
      if (currentSession.value) {
        const updatedSession = sessionList.value.find(session => session.sessionId === currentSession.value.sessionId)
        if (updatedSession) currentSession.value = updatedSession
      }
    }
  } catch (error) {
    if (componentActive && requestVersion === sessionLoadVersion) {
      console.error('加载会话列表失败:', error)
      sessionError.value = error instanceof CustomerMessageDataError
        ? error.message
        : '加载会话列表失败，请检查网络后重试'
    }
  } finally {
    if (componentActive && requestVersion === sessionLoadVersion) loadingSession.value = false
  }
}

// 刷新会话列表
const refreshSessions = () => {
  loadSessions()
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
    if (state === 'resolved') inputMessage.value = ''
  } catch {
    // The request interceptor shows the error, then the list reloads the current state.
  } finally {
    await loadSessions(true)
    if (currentSession.value?.sessionId === session.sessionId) await loadMessages(session.sessionId)
    updatingHandoff.value = false
  }
}

// 选择会话
const selectSession = async (session) => {
  if (currentSession.value?.sessionId !== session.sessionId) {
    inputMessage.value = ''
    messageList.value = []
  }
  currentSession.value = session
  const loaded = await loadMessages(session.sessionId)
  // 标记为已读
  if (loaded && componentActive && currentSession.value?.sessionId === session.sessionId && session.unreadCount > 0) {
    try {
      await markAsRead(session.sessionId, messageList.value.at(-1)?.id)
      if (!componentActive || currentSession.value?.sessionId !== session.sessionId) return
      session.unreadCount = 0
      totalUnreadCount.value = sessionList.value.reduce((sum, s) => sum + (s.unreadCount || 0), 0)
    } catch (error) {
      console.error('标记会话已读失败:', error)
    }
  }
}

// 加载消息列表
const loadMessages = async (sessionId) => {
  const requestVersion = ++messageLoadVersion
  loadingMessages.value = true
  messageError.value = ''
  try {
    const response = await getSessionMessages(sessionId)
    const messages = readCustomerMessageList(response)
    if (response.code === 200 && componentActive && requestVersion === messageLoadVersion && currentSession.value?.sessionId === sessionId) {
      messageList.value = messages
      await nextTick()
      if (!componentActive || requestVersion !== messageLoadVersion || currentSession.value?.sessionId !== sessionId) return false
      scrollToBottom()
      return true
    }
  } catch (error) {
    if (componentActive && requestVersion === messageLoadVersion) {
      console.error('加载消息失败:', error)
      messageError.value = error instanceof CustomerMessageDataError
        ? error.message
        : '加载消息失败，请检查网络后重试'
    }
  } finally {
    if (componentActive && requestVersion === messageLoadVersion) loadingMessages.value = false
  }
  return false
}

// 发送回复
const sendReply = async () => {
  if (!inputMessage.value.trim() || !canReply.value || sending.value || loadingMessages.value || updatingHandoff.value) return

  const content = inputMessage.value.trim()
  const sessionId = currentSession.value.sessionId
  sending.value = true

  try {
    const response = await replyMessage(sessionId, content, 1, currentSession.value.handoff?.requestId)
    if (response.code === 200) {
      if (currentSession.value?.sessionId === sessionId && inputMessage.value === content) inputMessage.value = ''
      if (currentSession.value?.sessionId === sessionId) {
        if (response.data) {
          messageList.value.push(response.data)
          await nextTick()
          scrollToBottom()
        } else {
          await loadMessages(sessionId)
        }
      }
      const session = sessionList.value.find(item => item.sessionId === sessionId)
      if (session) {
        session.lastMessage = content
        session.lastMessageTime = new Date().toISOString()
      }

      ElMessage.success('回复成功')
    } else {
      ElMessage.error(response.msg || '回复失败')
    }
  } catch (error) {
    console.error('发送回复失败:', error)
    if (componentActive && currentSession.value?.sessionId === sessionId) {
      await loadMessages(sessionId)
      ElMessage.warning('回复结果暂不确定，草稿已保留。请先检查消息记录，确认未发送后再重试')
    }
  } finally {
    sending.value = false
  }
}

// 使用快捷回复
const useQuickReply = (reply) => {
  inputMessage.value = reply
}

// 滚动到底部
const scrollToBottom = () => {
  if (scrollAnchor.value) {
    scrollAnchor.value.scrollIntoView({ behavior: 'smooth' })
  }
}

// 判断是否显示时间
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

  const diffDays = Math.floor((now - date) / (1000 * 60 * 60 * 24))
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

// 定时刷新
let refreshTimer = null
let refreshInFlight = false
const startRefresh = () => {
  refreshTimer = setInterval(async () => {
    if (refreshInFlight) return
    refreshInFlight = true
    try {
      // 刷新会话列表
      try {
        await loadSessions(true)
      } catch (error) {
        console.error('刷新会话失败:', error)
      }

      // 如果有选中的会话，刷新消息并将当前打开的会话保持为已读。
      const sessionId = currentSession.value?.sessionId
      if (sessionId && componentActive) {
        try {
          const response = await getSessionMessages(sessionId)
          if (response.code === 200 && componentActive && currentSession.value?.sessionId === sessionId) {
            const newMessages = readCustomerMessageList(response)
            const oldIds = messageList.value.map(message => message.id)
            const newIds = newMessages.map(message => message.id)
            if (oldIds.length !== newIds.length || oldIds.some((id, index) => id !== newIds[index])) {
              messageList.value = newMessages
              await nextTick()
              if (!componentActive || currentSession.value?.sessionId !== sessionId) return
              scrollToBottom()
            }
            const session = sessionList.value.find(item => item.sessionId === sessionId)
            if (session?.unreadCount > 0) {
              await markAsRead(sessionId, newMessages.at(-1)?.id)
              if (!componentActive || currentSession.value?.sessionId !== sessionId) return
              session.unreadCount = 0
              totalUnreadCount.value = sessionList.value.reduce((sum, item) => sum + (item.unreadCount || 0), 0)
            }
          }
        } catch (error) {
          console.error('刷新消息或标记已读失败:', error)
        }
      }
    } finally {
      refreshInFlight = false
    }
  }, 5000)
}

const stopRefresh = () => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

onMounted(() => {
  componentActive = true
  loadSessions()
  startRefresh()
})

onUnmounted(() => {
  componentActive = false
  messageLoadVersion += 1
  stopRefresh()
})
</script>

<style scoped lang="scss">
.pending-back { display: block; color: var(--shop-accent); padding: 12px 14px; }
.customer-service-admin {
  display: grid;
  grid-template-columns: minmax(200px, 28%) minmax(0, 1fr);
  min-height: 440px;
  height: calc(100dvh - 118px);
  overflow: hidden;
  padding: 0;
}

.session-list-panel, .chat-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  background: var(--shop-surface);
}

.session-list-panel {
  border-right: 1px solid var(--shop-line);
}

.panel-header {
  padding: 15px 20px;
  border-bottom: 1px solid #e8e8e8;
  display: flex;
  align-items: center;
  justify-content: space-between;

  h3 {
    margin: 0;
    font-size: 16px;
    display: flex;
    align-items: center;
    gap: 8px;
  }
}

.session-list {
  flex: 1;
  overflow-y: auto;
}

.session-item {
  width: 100%;
  display: flex;
  padding: 15px;
  cursor: pointer;
  border: 0;
  border-bottom: 1px solid #f0f0f0;
  background: white;
  color: inherit;
  font: inherit;
  text-align: left;
  transition: background 0.2s;

  &:hover {
    background: #f9f9f9;
  }

  &.active {
    background: var(--shop-accent-soft);
    border-left: 3px solid var(--shop-accent);
  }
}

.session-item:focus-visible {
  outline: 2px solid var(--shop-accent);
  outline-offset: -2px;
}

.session-avatar {
  position: relative;
  margin-right: 12px;

  .unread-badge {
    position: absolute;
    top: -5px;
    right: -5px;
  }
}

.session-info {
  flex: 1;
  min-width: 0;
}

.session-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 5px;
}

.user-name {
  font-weight: 500;
  color: #333;
  font-size: 14px;
}

.last-time {
  font-size: 12px;
  color: #999;
}

.last-message {
  font-size: 13px;
  color: #666;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.empty-session {
  padding: 50px 20px;
}

.data-error {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 16px;
  color: #b42318;
  font-size: 13px;
}

/* 右侧聊天区域 */
.no-session-selected {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;

  .empty-icon {
    font-size: 80px;
    color: #ddd;
  }
}

.chat-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  border-bottom: 1px solid var(--shop-line);
}

.chat-header .back-to-sessions { display: none; }

.handoff-actions {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  gap: 8px 12px;
  align-items: center;
  justify-content: space-between;
  padding: 8px 16px;
  border-bottom: 1px solid var(--shop-line);
  color: var(--shop-accent-strong);
  font-size: 13px;
}

.chat-user-info {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-detail {
  display: flex;
  flex-direction: column;

  .name {
    font-weight: 500;
    font-size: 15px;
    color: #333;
  }

  .session-id {
    font-size: 12px;
    color: #999;
  }
}

/* 消息列表 */
.message-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 20px;
}

.time-divider {
  text-align: center;
  margin: 15px 0;

  span {
    background: #e8e8e8;
    color: #999;
    font-size: 12px;
    padding: 3px 10px;
    border-radius: 10px;
  }
}

.message-item {
  margin-bottom: 15px;
}

.message-content {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.admin-message .message-content {
  flex-direction: row-reverse;
}

.bubble {
  max-width: min(80%, 640px);
  min-width: 0;
  padding: 10px 15px;
  border-radius: 8px;
}

.user-message .bubble {
  background: #f5f5f5;
  border-bottom-left-radius: 2px;
}

.admin-message .bubble {
  background: var(--shop-accent-soft);
  color: var(--shop-ink);
  border-bottom-right-radius: 2px;
}

.sender-info {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 5px;
  font-size: 12px;
}

.user-message .sender-info {
  color: #999;
}

.admin-message .sender-info {
  color: var(--shop-accent-strong);
}

.text {
  font-size: 14px;
  line-height: 1.5;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.admin-avatar {
  background: var(--shop-accent);
}

/* 输入区域 */
.input-area {
  border-top: 1px solid #e8e8e8;
  padding: 15px 20px;
}

.quick-replies {
  margin-bottom: 10px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.quick-label {
  font-size: 12px;
  color: #999;
}

.quick-tag {
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  padding: 5px 9px;
  background: white;
  color: #606266;
  font: inherit;
  line-height: 1.2;
  cursor: pointer;

  &:hover {
    border-color: var(--shop-accent-line);
    color: var(--shop-accent);
    background: var(--shop-accent-soft);
  }

  &:focus-visible {
    outline: 2px solid var(--shop-accent);
    outline-offset: 2px;
  }
}

.input-wrapper {
  display: flex;
  gap: 10px;
  align-items: flex-end;
}

.input-wrapper .el-textarea {
  flex: 1;
}

.input-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 5px;
}

.char-count {
  font-size: 12px;
  color: #999;
}

@media (max-width: 900px) {
  .customer-service-admin { grid-template-columns: minmax(0, 1fr); }
  .session-list-panel { border-right: 0; }
  .customer-service-admin:not(.has-session) .chat-panel,
  .customer-service-admin.has-session .session-list-panel { display: none; }
  .chat-header .back-to-sessions { display: inline-flex; }
  .panel-header, .chat-header, .message-list, .input-area { padding: 10px; }
  .quick-replies { flex-wrap: nowrap; overflow-x: auto; padding: 4px; }
  .quick-replies > * { flex: none; }
  .input-wrapper :deep(textarea) { font-size: 16px; }
}
</style>
