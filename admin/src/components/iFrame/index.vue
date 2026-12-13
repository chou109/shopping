<template>
  <div class="app-container service-page">
    <WorkspaceHeading :title="title" :description="description">
      <a v-if="ready" :href="src" target="_blank" rel="noopener noreferrer">
        <el-icon><TopRight /></el-icon>新窗口打开
      </a>
      <el-button v-if="ready || loading" icon="Refresh" :loading="loading" @click="openFrame">刷新</el-button>
    </WorkspaceHeading>
    <section v-if="(!loading && !attempt) || failed" class="service-message" role="status">
      <div class="service-mark"><el-icon><Connection /></el-icon></div>
      <h2>{{ failed ? '服务暂不可用' : '按需打开控制台' }}</h2>
      <p>{{ failed ? unavailable : '此入口取决于当前环境的配置，检查入口不会开启服务。' }}</p>
      <el-button type="primary" @click="openFrame">{{ failed ? '重试' : '检查并打开' }}</el-button>
    </section>
    <div v-else class="service-body" v-loading="loading">
      <iframe v-if="!loading" :key="attempt" :title="title" :src="src" @error="showError" />
    </div>
  </div>
</template>

<script setup>
import WorkspaceHeading from '@/components/WorkspaceHeading'

const props = defineProps({
  title: { type: String, required: true },
  src: { type: String, required: true },
  description: { type: String, required: true },
  unavailable: { type: String, required: true },
  onDemand: Boolean
})

const attempt = ref(0)
const failed = ref(false)
const loading = ref(false)
const ready = computed(() => attempt.value > 0 && !loading.value && !failed.value)
let check

async function openFrame() {
  if (loading.value) return
  failed.value = false
  loading.value = true
  check = new AbortController()
  const timeout = window.setTimeout(() => check.abort(), 12000)
  try {
    // 错误页面也会触发 iframe 的 load，先核对同源入口是否返回正常 HTML。
    const result = await fetch(props.src, { signal: check.signal, headers: { Accept: 'text/html' } })
    if (!result.ok || !result.headers.get('content-type')?.includes('text/html')) {
      failed.value = true
      return
    }
    attempt.value++
  } catch {
    failed.value = true
  } finally {
    window.clearTimeout(timeout)
    loading.value = false
  }
}

function showError() {
  failed.value = true
}

onMounted(() => { if (!props.onDemand) openFrame() })
onBeforeUnmount(() => check?.abort())
</script>

<style scoped>
.service-page a { display: inline-flex; align-items: center; gap: 4px; color: var(--shop-accent-strong); font-size: 14px; }
.service-message, .service-body { border: 1px solid var(--shop-line); border-radius: 16px; overflow: hidden; }
.service-message {
  padding: clamp(30px, 9vh, 100px) 16px;
  text-align: center;
  background: var(--shop-page);
  animation: var(--shop-enter);
}
.service-mark { display: inline-grid; place-items: center; width: 58px; height: 58px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-size: 28px; border-radius: 18px; }
.service-message h2 { color: var(--shop-ink); font-size: 18px; margin: 16px 0 6px; }
.service-message p { margin: 0 auto 18px; font-size: 14px; line-height: 1.7; color: var(--shop-muted); max-width: 30em; }
.service-body { min-height: 320px; }
.service-body iframe { display: block; height: max(420px, calc(100dvh - var(--platform-top, 94px) - 184px)); width: 100%; border: 0; }
</style>
