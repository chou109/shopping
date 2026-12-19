<template>
  <button v-if="product && product.id && !isBlindBoxProduct(product)" type="button" class="pick-compare"
    :aria-label="(selected ? '移出对比 ' : '加入对比 ') + product.name"
    :aria-pressed="selected" @click="toggleProduct(product.id)">
    <span aria-hidden="true">{{ selected ? '✓' : '＋' }}</span>{{ selected ? '已选' : '对比' }}
  </button>
</template>

<script setup>
import { computed } from 'vue'
import { isBlindBoxProduct } from '@/utils/product'
import { selectedIds, toggleProduct } from '@/composables/productComparison'
const props = defineProps({ product: { type: Object, required: true } })
const selected = computed(() => selectedIds.value.includes(Number(props.product.id)))
</script>

<style scoped>
.pick-compare {
  display: inline-flex; align-items: center; justify-content: center; gap: 3px; padding: 6px 10px;
  min-height: 34px; flex: none; color: var(--shop-ink, #20252c); background: white; font-size: 13px;
  border: 1px solid var(--shop-line); border-radius: 18px; cursor: pointer; transition: .18s;
}
.pick-compare:hover, .pick-compare[aria-pressed=true] { border-color: var(--shop-accent); color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
</style>
