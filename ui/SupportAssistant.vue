<template>
  <button class="assist-open" type="button" aria-haspopup="dialog" @click="open">逛逛帮我回复</button>
  <Teleport to="body">
    <dialog ref="panel" class="support-assistant" aria-label="逛逛回复助手" @close="reset">
      <header>
        <h3>{{ suggestion ? '回复建议' : '核对咨询内容' }}</h3>
        <button type="button" aria-label="关闭回复助手" @click="panel.close()">×</button>
      </header>
      <main :aria-busy="busy">
        <template v-if="!suggestion">
          <p>仅使用本次咨询最近 6 条以内的文字。已尝试隐藏联系方式和编号。请核对下方内容，如仍含隐私，请关闭助手并手动回复。</p>
          <ol v-if="lines.length">
            <li v-for="(line, index) in lines" :key="index">{{ line }}</li>
          </ol>
        </template>
        <template v-else>
          <h4>买家诉求</h4><p>{{ suggestion.summary }}</p>
          <h4>待核实</h4><p>{{ suggestion.check }}</p>
          <h4>回复草稿</h4><p class="answer">{{ suggestion.reply }}</p>
          <p>请核实 AI 建议。填入后可继续编辑，需要你手动发送。</p>
          <p v-if="!nextDraft" class="warning" role="alert">追加后将超过 500 字，请先精简已有草稿。</p>
        </template>
        <p v-if="busy" role="status">{{ lines.length ? '逛逛正在整理诉求与回复…' : '正在核对当前会话…' }}</p>
        <p v-if="problem" class="warning" role="alert">{{ problem }}</p>
      </main>
      <footer>
        <button type="button" @click="panel.close()">返回会话</button>
        <button v-if="suggestion" type="button" class="apply" :disabled="!nextDraft" @click="apply">
          {{ draft.trim() ? '追加到回复框' : '填入回复框' }}
        </button>
        <button v-else type="button" class="apply" :disabled="busy" @click="loadDraft(!!lines.length)">
          {{ lines.length ? '发送给逛逛并生成' : '重新核对' }}
        </button>
      </footer>
    </dialog>
  </Teleport>
</template>

<script setup>
import { computed, onBeforeUnmount, onDeactivated, ref } from 'vue'
import { appendReply } from './supportReply.mjs'

const props = defineProps({
  load: { type: Function, required: true },
  sessionId: { type: String, required: true },
  throughId: { type: [Number, String], required: true },
  requestId: { type: [Number, String], default: undefined },
  draft: { type: String, required: true }
})
const emit = defineEmits(['apply'])
const panel = ref(null)
const busy = ref(false)
const lines = ref([])
const suggestion = ref(null)
const problem = ref('')
const nextDraft = computed(() => appendReply(props.draft, suggestion.value?.reply))
let version = 0

function reset() {
  version++
  busy.value = false
  problem.value = ''
  lines.value = []
  suggestion.value = null
}
function open() {
  panel.value.showModal()
  loadDraft(false)
}
async function loadDraft(generate) {
  if (busy.value) return
  const current = ++version
  busy.value = true
  problem.value = ''
  try {
    const { data } = await props.load(props.sessionId, {
      throughId: props.throughId, requestId: props.requestId, generate
    })
    if (current !== version) return
    if (generate) suggestion.value = data
    else lines.value = data
  } catch (err) {
    if (current === version) problem.value = err?.code === 500 ? err.message : '暂时无法获取建议，可以直接手动回复。'
  } finally {
    if (current === version) busy.value = false
  }
}
function apply() {
  if (!nextDraft.value) return
  emit('apply', nextDraft.value)
  panel.value.close()
}
onDeactivated(() => panel.value?.close())
onBeforeUnmount(() => { reset(); panel.value?.close() })
</script>

<style scoped>
.assist-open { justify-self: start; grid-column: 1 / -1; flex: none; padding: 6px 12px; min-height: 32px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); border: 1px solid var(--shop-accent-line); font: inherit; font-weight: 600; font-size: 13px; cursor: pointer; border-radius: 16px; }
.support-assistant { width: min(500px, 94vw); max-height: 88dvh; padding: 0; margin: auto; border-radius: 18px; border: none; background: white; color: var(--shop-ink); box-shadow: var(--shop-shadow); font-size: 14px; }
.support-assistant[open] { display: flex; flex-direction: column; animation: var(--shop-enter); }
.support-assistant::backdrop { background: #14213473; }
.support-assistant header, .support-assistant footer { display: flex; align-items: center; justify-content: space-between; padding: 12px 18px; gap: 8px; }
.support-assistant header { border-bottom: 1px solid var(--shop-line); }
.support-assistant h3 { font-size: 18px; margin: 0; }
.support-assistant button { background: var(--shop-page); color: var(--shop-ink); border-radius: 12px; padding: 10px 14px; border: none; cursor: pointer; font: inherit; }
.support-assistant header button { padding: 5px 11px; font-size: 20px; }
.support-assistant main { overflow-y: auto; min-height: 0; padding: 8px 18px; overscroll-behavior: contain; }
.support-assistant p, .support-assistant li { margin: 8px 0; line-height: 1.7; overflow-wrap: anywhere; white-space: pre-line; }
.support-assistant h4 { margin: 10px 0 0; color: var(--shop-accent-strong); }
.support-assistant ol { list-style: none; padding: 0; margin: 0; }
.support-assistant li { background: var(--shop-page); border-radius: 12px; padding: 10px; }
.support-assistant .answer { border-radius: 12px; padding: 12px; background: var(--shop-accent-soft); }
.support-assistant .warning { color: var(--el-color-danger); }
.support-assistant .apply { background: var(--shop-accent-strong); color: white; font-weight: 600; }
.support-assistant button:disabled { opacity: .55; cursor: default; }
@media (max-width: 420px) {
  .support-assistant footer { padding: 10px; flex-wrap: wrap; }
  .support-assistant footer button { font-size: 13px; padding: 10px; }
}
</style>
