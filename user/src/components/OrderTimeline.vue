<template>
  <ol class="order-timeline" :class="{ expanded }" aria-label="订单进度">
    <li v-for="step in steps" :key="step.label" :class="{ done: step.done }"
      :aria-current="step === current ? 'step' : undefined" :title="formatOrderTime(step.time)">
      <span>{{ step.label }}</span>
      <time v-if="expanded && step.time">{{ formatOrderTime(step.time) }}</time>
    </li>
  </ol>
</template>

<script setup>
import { computed } from 'vue'
import { formatOrderTime, getOrderTimeline } from '@/utils/orderDisplay.mjs'

const props = defineProps({ order: { type: Object, required: true }, expanded: Boolean })
const steps = computed(() => getOrderTimeline(props.order))
const current = computed(() => steps.value.findLast(step => step.done))
</script>

<style scoped>
.order-timeline { display: flex; padding: 0; margin: 0; list-style: none; font-size: 13px; color: var(--shop-muted); }
li { position: relative; flex: 1; text-align: center; padding-top: 20px; }
li::before, li:not(:first-child)::after { content: ''; position: absolute; top: 5px; background: var(--shop-line); }
li::before { z-index: 1; left: 50%; width: 9px; height: 9px; margin: -4px 0 0 -4px; border-radius: 50%; }
li:not(:first-child)::after { left: -50%; width: 100%; height: 2px; }
.done { color: var(--shop-accent-strong); }
.done::before, .done:not(:first-child)::after { background: var(--shop-accent); }
li[aria-current] { font-weight: 650; }
li[aria-current]::before { box-shadow: 0 0 0 4px var(--shop-accent-soft); animation: shop-pop .26s var(--shop-ease); }
.expanded { display: grid; gap: 0; }
.expanded li { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 8px 0 8px 26px; }
.expanded li::before { left: 8px; top: 50%; }
.expanded li:not(:first-child)::after { left: 8px; top: -50%; height: 100%; width: 2px; }
time { font-size: 12px; color: var(--shop-muted); font-weight: 400; }
@media (max-width: 480px) {
  .order-timeline { font-size: 12px; }
  .order-timeline:not(.expanded) li:last-child { min-width: 48px; }
}
</style>
