<template>
  <section class="business-review" aria-label="经营对比">
    <header>
      <div>
        <h2>经营对比</h2>
        <p>与前一等长时段比较。逛逛仅接收四项指标的变化方向。</p>
      </div>
      <div class="review-controls">
        <div class="period-switch" role="group" aria-label="经营对比周期">
          <button v-for="n in [7, 30]" :key="n" type="button" :aria-pressed="days === n"
            @click="changePeriod(n)">近 {{ n }} 天</button>
        </div>
        <el-button type="primary" :loading="busy" @click="load">{{ busy ? '解读中' : result ? '重新解读' : '逛逛解读' }}</el-button>
      </div>
    </header>
    <p v-if="error" role="alert" class="review-error">经营对比加载失败，请重试。</p>
    <div v-if="result" class="review-result">
      <div class="period-dates">
        <span v-for="(label, key) in periods" :key="key">{{ label }}　{{ dates(result[key]) }}</span>
      </div>
      <div class="period-grid">
        <article v-for="metric in metrics" :key="metric.key">
          <h3>{{ metric.name }}</h3>
          <button v-for="(label, key) in periods" :key="key" type="button"
            :aria-label="label + metric.name + '明细'" @click="open(metric, result[key])">
            {{ label }}<b>{{ format(result[key][metric.key], metric.key) }}</b><span aria-hidden="true">›</span>
          </button>
          <small>较上期 {{ difference(metric.key) }}</small>
        </article>
      </div>
      <div class="review-note" role="status">
        <b>{{ result.note ? '逛逛建议 · 请核实' : '提示' }}</b>
        <p>{{ result.note || result.notice }}</p>
      </div>
      <p>按下单日期统计，今天尚未结束。成交剔除未付款、取消和退款订单。退款指该时段下单且目前已退款的订单。点击数值可核对明细。</p>
    </div>
  </section>
</template>

<script setup>
import { ref, onBeforeUnmount, onDeactivated } from 'vue'
import { reviewBusiness } from '@/api/system/dashboard'
import { readBusinessReview } from '@/utils/dashboardData.mjs'

const emit = defineEmits(['details'])
const days = ref(7)
const busy = ref(false)
const result = ref(null)
const error = ref(false)
const periods = { current: '本期', previous: '上期' }
const metrics = [
  { key: 'sales', name: '销售额', group: 'sales' },
  { key: 'orders', name: '全部订单', group: 'all' },
  { key: 'paidOrders', name: '成交订单', group: 'sales' },
  { key: 'refunds', name: '已退款订单', group: 'refunded' }
]
const dates = period => period.start + ' 至 ' + period.end
const format = (value, key) => key === 'sales'
  ? '¥' + value.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  : value.toLocaleString('zh-CN') + ' 笔'
let version = 0

function difference(key) {
  const gap = result.value.current[key] - result.value.previous[key]
  return gap === 0 ? '持平' : (gap > 0 ? '增加 ' : '减少 ') + format(Math.abs(gap), key)
}
function open(metric, period) {
  emit('details', metric.name + ' · ' + dates(period), { group: metric.group, day: period.start, endDay: period.end })
}
function clear() {
  version++
  busy.value = error.value = false
  result.value = null
}
function changePeriod(n) {
  if (days.value === n) return
  days.value = n
  clear()
}
async function load() {
  if (busy.value) return
  clear()
  const current = version
  busy.value = true
  try {
    const data = readBusinessReview(await reviewBusiness(days.value))
    if (current === version) result.value = data
  } catch {
    if (current === version) error.value = true
  } finally {
    if (current === version) busy.value = false
  }
}
onBeforeUnmount(clear)
onDeactivated(clear)
</script>

<style scoped>
.business-review { padding: 18px 20px; background: white; border-radius: 14px; border: 1px solid var(--shop-line); }
header, .review-controls, .period-switch, .period-dates, article button { display: flex; align-items: center; gap: 10px; }
header, .period-dates { flex-wrap: wrap; justify-content: space-between; }
h2, h3, p { margin: 0; }
h2 { font-size: 17px; }
h3 { font-size: 14px; }
p, small, .period-dates { color: var(--shop-muted); line-height: 1.65; font-size: 13px; }
header p { margin-top: 4px; }
.period-switch button, article button { cursor: pointer; border: 0; background: transparent; font: inherit; color: inherit; }
.period-switch { background: #f2f5f9; padding: 3px; gap: 2px; border-radius: 9px; }
.period-switch button { padding: 7px 10px; font-size: 13px; border-radius: 7px; white-space: nowrap; }
.period-switch button[aria-pressed="true"] { color: var(--shop-accent-strong); font-weight: 600; background: white; box-shadow: 0 1px 4px #172b5014; }
.review-result { display: grid; gap: 12px; margin-top: 16px; }
.period-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
article { padding: 14px; border-radius: 12px; border: 1px solid var(--shop-line); }
article button { padding: 7px 0; color: var(--shop-muted); width: 100%; font-size: 13px; }
article button b { margin-left: auto; font-size: 15px; color: var(--shop-ink); min-width: 0; overflow-wrap: anywhere; font-variant-numeric: tabular-nums; }
article button:first-of-type b, article button span, .review-note b { color: var(--shop-accent-strong); }
article button:hover b { text-decoration: underline; }
article small { display: block; border-top: 1px solid var(--shop-line); padding-top: 7px; overflow-wrap: anywhere; }
.review-note { border-radius: 10px; padding: 14px; background: var(--shop-accent-soft); }
.review-note p { color: var(--shop-ink); margin-top: 6px; font-size: 14px; white-space: pre-line; overflow-wrap: anywhere; }
.review-error { margin-top: 12px; color: var(--el-color-danger); }
@media (max-width: 1120px) { .period-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 600px) {
  .business-review { padding: 14px; }
  .review-controls { width: 100%; flex-wrap: wrap; justify-content: space-between; gap: 6px; }
  .period-switch button { padding: 7px; }
  .period-dates { gap: 2px; }
  .period-grid { grid-template-columns: minmax(0, 1fr); gap: 8px; }
  article { padding: 10px 14px; }
}
</style>
