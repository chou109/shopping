<template>
  <div class="user-message">
    <nav class="consult-options" aria-label="发起咨询">
      <RouterLink to="/chat">
        <el-icon><ChatDotRound /></el-icon>
        <span><b>问逛逛</b><small>智能选购 · 查订单</small></span>
      </RouterLink>
      <RouterLink to="/customer-service">
        <el-icon><Service /></el-icon>
        <span><b>平台客服</b><small>人工咨询 · 平台售后</small></span>
      </RouterLink>
      <RouterLink to="/search?type=shop">
        <el-icon><Shop /></el-icon>
        <span><b>店铺客服</b><small>选择店铺发起咨询</small></span>
      </RouterLink>
    </nav>
    <h2>最近会话</h2>
    <div class="message-list" v-loading="loading">
      <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
        <template #default><el-button link type="primary" :disabled="loading" @click="loadSessions">重试</el-button></template>
      </el-alert>
      <!-- 空状态 -->
      <div v-if="!loading && !loadError && sessionList.length === 0" class="empty-state">
        <el-icon class="empty-icon">
          <ChatDotRound />
        </el-icon>
        <p>暂无消息</p>
        <p class="sub-text">从上方选择客服，或在商品、订单页发起咨询。</p>
      </div>

      <!-- 会话列表 -->
      <div v-if="sessionList.length > 0" class="session-list">
        <div v-for="session in sessionList" :key="session.sessionId" class="session-item" :class="{ unread: session.unreadCount > 0 }" role="button"
          tabindex="0" :aria-label="`打开与${sessionTitle(session)}的消息`" @click="openChat(session)"
          @keydown.enter.prevent="openChat(session)" @keydown.space.prevent="openChat(session)">
          <div class="session-avatar">
            <el-icon v-if="!session.shopLogo" class="default-avatar">
              <Shop v-if="session.shopId" />
              <Service v-else />
            </el-icon>
            <img v-else :src="getImageUrl(session.shopLogo)" alt="店铺头像" @error="handleImageError" />
          </div>
          <div class="session-content">
            <div class="session-header">
              <span class="session-name">{{ sessionTitle(session) }}</span>
              <span class="session-time">{{ formatTime(session.lastMessageTime) }}</span>
            </div>
            <div class="session-message">
              <span class="last-message">{{ session.lastMessage || '暂无消息' }}</span>
              <span v-if="session.unreadCount > 0" class="unread-badge">
                {{ session.unreadCount > 99 ? '99+' : session.unreadCount }}
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ChatDotRound, Shop, Service } from '@element-plus/icons-vue'
import { getUserSessions } from '@/api/system/customerMessage'
import { shopSupportLabels } from '@/utils/customerMessageData.mjs'
import { getProductImageUrl } from '@/utils/image'

const router = useRouter()

// 响应式数据
const loading = ref(false)
const loadError = ref('')
const sessionList = ref([])
let sessionsRequestId = 0

// 获取图片URL
const getImageUrl = (url) => {
  return getProductImageUrl(url)
}

// 图片加载失败处理
const handleImageError = (e) => {
  e.target.style.display = 'none'
}

// 格式化时间
const formatTime = (timeStr) => {
  if (!timeStr) return ''
  const date = new Date(timeStr)
  if (!Number.isFinite(date.getTime())) return '时间未知'
  const now = new Date()
  const diff = now - date

  // 今天
  if (date.toDateString() === now.toDateString()) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }

  // 昨天
  const yesterday = new Date(now)
  yesterday.setDate(yesterday.getDate() - 1)
  if (date.toDateString() === yesterday.toDateString()) {
    return '昨天'
  }

  // 一周内
  if (diff < 7 * 24 * 60 * 60 * 1000) {
    const days = ['日', '一', '二', '三', '四', '五', '六']
    return '周' + days[date.getDay()]
  }

  // 其他
  return `${date.getMonth() + 1}/${date.getDate()}`
}

// 加载会话列表
const loadSessions = async () => {
  const requestId = ++sessionsRequestId
  loading.value = true
  loadError.value = ''
  try {
    const response = await getUserSessions()
    if (requestId !== sessionsRequestId) return
    if (response.code !== 200 || !Array.isArray(response.data)) throw new Error(response.msg || '消息数据格式异常')
    sessionList.value = response.data
  } catch (error) {
    if (requestId === sessionsRequestId) {
      console.error('加载会话列表失败:', error)
      loadError.value = '消息加载失败，请重试'
    }
  } finally {
    if (requestId === sessionsRequestId) loading.value = false
  }
}

// 打开聊天
function sessionTitle(session) {
  if (session.shopId) return [session.shopName || '店铺', '店铺客服', shopSupportLabels[session.shopState]].filter(Boolean).join(' · ')
  if (Number(session.receiverId) === 1) {
    const state = { pending: '待受理', in_progress: '处理中', resolved: '已处理' }[session.handoff?.state]
    return state ? `平台客服 · ${state}` : '平台客服'
  }
  return session.shopName ? `${session.shopName} · 历史会话` : '历史客服会话'
}

const openChat = (session) => {
  router.push({
    path: '/customer-service',
    query: session.shopId ? { shopId: session.shopId } : {
      sessionId: session.sessionId,
      receiverId: session.receiverId,
      shopName: session.shopName || '客服'
    }
  })
}

onMounted(() => {
  loadSessions()
})

onBeforeUnmount(() => {
  sessionsRequestId++
})
</script>

<style scoped>
.consult-options { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: var(--market-gap); }
.consult-options a, .session-item { display: flex; align-items: center; gap: 14px; padding: 20px; background: white; border: 1px solid var(--shop-line); border-radius: var(--shop-radius); transition: border-color .2s, transform .2s var(--shop-ease), box-shadow .2s; }
.consult-options a { color: var(--shop-ink); }
.consult-options .el-icon, .session-avatar { display: grid; place-items: center; width: 46px; height: 46px; border-radius: 15px; flex: none; background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-size: 22px; }
.consult-options a:nth-child(2) .el-icon { background: #eaf0ff; color: #244aa8; }
.consult-options a:nth-child(3) .el-icon { background: #e8f6f0; color: #096050; }
.consult-options b { font-size: 16px; }
.consult-options small { display: block; color: var(--shop-muted); font-size: 12px; margin-top: 4px; }
h2 { margin: 24px 0 14px; font-size: 18px; }
.message-list { min-height: 180px; }
.empty-state { text-align: center; background: white; border-radius: var(--shop-radius); padding: clamp(28px,6cqi,60px) 18px; }
.empty-state p { margin: 10px 0 0; }
.empty-icon { font-size: 42px; color: var(--shop-accent); }
.session-list { display: grid; gap: 10px; }
.session-item { cursor: pointer; }
.session-avatar img { width: 100%; height: 100%; background: white; border-radius: inherit; object-fit: contain; }
.session-content { flex: 1; min-width: 0; }
.session-header, .session-message { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.session-name { font-weight: 600; font-size: 15px; overflow-wrap: anywhere; }
.session-time, .sub-text, .last-message { font-size: 13px; color: var(--shop-muted); }
.session-time, .unread-badge { flex: none; }
.session-message { margin-top: 5px; }
.last-message { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.unread .last-message { color: var(--shop-ink); font-weight: 550; }
.unread-badge { font-size: 12px; line-height: 20px; text-align: center; padding: 0 6px; min-width: 20px; border-radius: 10px; color: white; background: var(--shop-accent); }
@media (hover:hover) {
  .consult-options a:hover, .session-item:hover { border-color: var(--shop-accent-line); transform: translateY(-2px); box-shadow: var(--shop-shadow); }
}
@container (max-width: 750px) {
  .consult-options { gap: 8px; }
  .consult-options a { flex-direction: column; padding: 14px 6px; text-align: center; gap: 8px; }
  .consult-options b, .session-name { font-size: 14px; }
  .session-item { padding: 14px; gap: 10px; }
  .session-avatar, .consult-options .el-icon { width: 38px; height: 38px; font-size: 19px; border-radius: 12px; }
  .session-time { font-size: 12px; }
}
@container (max-width: 490px) {
  .consult-options small { display: none; }
  .session-header { align-items: baseline; }
}
</style>
