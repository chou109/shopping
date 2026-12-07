<template>
  <header class="support-header">
    <RouterLink to="/index" class="mall-link">← 商城首页</RouterLink>
    <div class="support-brand">
      <span v-if="$slots.icon" class="support-icon" aria-hidden="true"><slot name="icon" /></span>
      <div class="support-title">
        <h1>{{ title }}</h1>
        <div v-if="$slots.status" class="subtitle"><slot name="status" /></div>
      </div>
    </div>
    <div v-if="$slots.actions" class="support-actions"><slot name="actions" /></div>
  </header>
</template>

<script setup>
defineProps({ title: { type: String, required: true } })
</script>

<style scoped>
.support-header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px 16px;
  padding: 10px 14px;
  border: 1px solid var(--shop-line);
  border-radius: var(--shop-radius);
  background: var(--shop-surface);
}
.mall-link { color: var(--shop-accent-strong); white-space: nowrap; font-size: 13px; font-weight: 600; }
.support-brand { display: flex; flex: 1; align-items: center; min-width: 0; gap: 9px; padding-left: 14px; border-left: 1px solid var(--shop-line); }
.support-icon { display: grid; place-items: center; flex: none; width: 36px; height: 36px; border-radius: 9px; color: var(--shop-accent-strong); background: var(--shop-accent-soft); font-size: 20px; }
.support-title { min-width: 0; }
h1 { margin: 0; font-size: 19px; line-height: 1.25; overflow-wrap: anywhere; }
.subtitle { color: var(--shop-muted); font-size: 12px; overflow-wrap: anywhere; }
.support-actions { display: flex; align-items: center; gap: 12px; white-space: nowrap; }
@media (max-width: 580px) {
  .support-header { gap: 8px; padding: 8px 10px; }
  .support-brand { gap: 5px; padding-left: 8px; }
  .support-icon { display: none; }
  h1 { font-size: 16px; }
  .mall-link, .subtitle { font-size: 11px; }
  .support-actions { gap: 8px; font-size: 12px; }
}
</style>
