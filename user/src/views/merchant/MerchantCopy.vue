<template>
  <section class="merchant-copy" aria-label="逛逛商品文案" :aria-busy="loading">
    <header>
      <div><b>逛逛帮写</b><span>生成简要描述和商品说明</span></div>
      <el-button text type="primary" :aria-expanded="expanded" @click="expanded = !expanded">
        {{ expanded ? '收起' : '写商品文案' }}
      </el-button>
    </header>
    <template v-if="expanded">
      <el-input v-model="notes" type="textarea" :rows="2" maxlength="300" show-word-limit
        aria-label="补充商品卖点" placeholder="可补充真实卖点，例如杯身 350ml，带防滑杯套。请勿填写联系方式。" />
      <div class="generate">
        <small>{{ ready ? '只发送商品名称、描述、规格和补充卖点。' : '填写商品名，并提供一项卖点、描述或规格。' }}</small>
        <el-button type="primary" :loading="loading" :disabled="!ready" @click="generate">
          {{ loading ? '正在撰写' : proposal ? '重新生成' : error ? '重试' : '生成文案' }}
        </el-button>
      </div>
      <p v-if="error" class="copy-error" role="alert">{{ error }}</p>
      <div v-if="proposal" class="copy-results" aria-live="polite">
        <article v-for="field in fields" :key="field.key">
          <header>
            <strong>{{ field.label }}</strong>
            <el-button text type="primary" :disabled="original[field.key] === proposal[field.key]"
              @click="toggle(field.key)">
              {{ applied[field.key] ? '撤回' : original[field.key] === proposal[field.key] ? '与原文相同' : '采用' }}
            </el-button>
          </header>
          <p>{{ proposal[field.key] }}</p>
        </article>
        <small>AI 草稿仅供参考，请核实规格和表述。采用后仍可编辑，点击商品保存按钮才生效。</small>
      </div>
    </template>
  </section>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { suggestProductCopy } from '@/api/system/merchant'

const props = defineProps({ draft: { type: Object, required: true } })
const emit = defineEmits(['apply'])
const fields = [{ key: 'subTitle', label: '简要描述' }, { key: 'detail', label: '详细说明' }]
const expanded = ref(false)
const notes = ref('')
const loading = ref(false)
const error = ref('')
const proposal = ref(null)
const applied = ref({})
const facts = computed(() => {
  const { name, subTitle, detail, specifications } = props.draft
  return { name, subTitle, detail, specifications, notes: notes.value }
})
const ready = computed(() => {
  const { name, subTitle, detail, specifications, notes } = facts.value
  return !!name.trim() && !!(subTitle + detail + specifications + notes).trim()
})
let original
let version = 0
let applying = false

watch(facts, () => {
  if (applying) return
  version++
  loading.value = false
  proposal.value = null
  error.value = ''
}, { flush: 'sync' })

async function generate() {
  if (!ready.value || loading.value) return
  const current = ++version
  original = facts.value
  loading.value = true
  proposal.value = null
  applied.value = {}
  error.value = ''
  try {
    const { data } = await suggestProductCopy(original)
    if (version === current) proposal.value = data
  } catch (err) {
    if (version === current) error.value = err?.code === 500 ? err.message : '文案生成失败，已保留你填写的内容。'
  } finally {
    if (version === current) loading.value = false
  }
}

function toggle(key) {
  applying = true
  applied.value[key] = !applied.value[key]
  emit('apply', key, applied.value[key] ? proposal.value[key] : original[key])
  applying = false
}
</script>

<style scoped>
.merchant-copy { margin: 0 0 18px; padding: 10px 14px; border: 1px solid var(--shop-accent-line); border-radius: 14px; background: var(--shop-accent-soft); color: var(--shop-ink); }
.merchant-copy header, .generate { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 6px; }
.merchant-copy header div { display: flex; gap: 6px 12px; flex-wrap: wrap; align-items: baseline; }
.merchant-copy b { font-size: 15px; }
.merchant-copy small, .merchant-copy header span { color: var(--shop-muted); font-size: 12px; line-height: 1.65; }
.merchant-copy :deep(.el-textarea), .generate { margin-top: 8px; }
.copy-results { display: grid; gap: 8px; margin-top: 12px; animation: var(--shop-enter); }
.copy-results article { padding: 8px 12px 12px; border-radius: 10px; background: white; }
.merchant-copy p { line-height: 1.75; margin: 4px 0; white-space: pre-line; overflow-wrap: anywhere; }
.copy-error { color: var(--el-color-danger); }
@media (max-width: 520px) {
  .merchant-copy header div { flex: 1; min-width: 110px; }
  .merchant-copy header div span { display: none; }
  .generate button { width: 100%; }
}
</style>
