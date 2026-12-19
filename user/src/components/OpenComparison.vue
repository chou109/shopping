<template>
  <button v-if="selectedIds.length" class="open-comparison" type="button" @click="comparing = true">
    查看对比 <b>{{ selectedIds.length }}/3</b>
  </button>
</template>

<script setup>
import { comparing, selectedIds } from '@/composables/productComparison'
</script>

<style scoped>
.open-comparison {
  display: inline-flex; align-items: center; gap: 7px; min-height: 36px; padding: 6px 13px; border: 0;
  background: var(--shop-ink); border-radius: 20px; color: white; cursor: pointer; font-size: 13px;
  animation: var(--shop-enter);
}
.open-comparison b { color: #ffd4b8; font-variant-numeric: tabular-nums; }
</style>
