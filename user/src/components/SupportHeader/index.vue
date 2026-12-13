<template>
  <header class="support-header">
    <RouterLink to="/index" class="mall-link market-brand" aria-label="商城首页"><span class="eshop-mark" aria-hidden="true"></span><span>ESHOP</span></RouterLink>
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
.support-header, .support-brand, .support-actions { display: flex; align-items: center; gap: 18px; }
.support-header { flex: none; padding: 4px 4px 12px; }
.mall-link { font-size: 21px; }
.mall-link .eshop-mark { width: 33px; }
.support-brand { flex: 1; min-width: 0; padding-left: 20px; gap: 12px; border-left: 1px solid var(--shop-line); }
.support-icon { display: grid; place-items: center; flex: none; width: 42px; height: 42px; border-radius: 14px; background: var(--support-soft); color: var(--support-ink); font-size: 22px; }
.support-title { min-width: 0; }
h1 { font-size: 20px; line-height: 1.35; margin: 0; }
.subtitle { margin-top: 3px; color: var(--shop-muted); font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.support-actions { gap: 10px; white-space: nowrap; }
.support-actions :slotted(a), .support-actions :slotted(button) {
  display: inline-flex; align-items: center; min-height: 38px; padding: 0 14px; font: 550 14px var(--shop-font);
  background: white; color: var(--support-ink); border-radius: 22px; border: 1px solid var(--shop-line); cursor: pointer;
}
.support-actions :slotted(a:hover), .support-actions :slotted(button:enabled:hover) { background: var(--support-soft); }
@media (max-width: 670px) {
  .support-header { gap: 10px; padding: 4px 2px; }
  .support-icon, .mall-link span:last-child { display: none; }
  .mall-link .eshop-mark { width: 28px; }
  .support-brand { padding-left: 10px; }
  .support-actions { gap: 6px; }
  .support-actions :slotted(a), .support-actions :slotted(button) { padding-inline: 10px; font-size: 13px; }
  h1 { font-size: 16px; }
}
@media (max-width: 380px) {
  .support-header { gap: 6px; }
  .support-actions :slotted(a), .support-actions :slotted(button) { padding-inline: 7px; font-size: 12px; }
  .support-brand { padding-left: 6px; }
}
</style>
