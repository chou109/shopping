<template>
  <header class="workspace-heading">
    <div>
      <h1>{{ title }} <span v-if="count != null">{{ count }} {{ unit }}</span></h1>
      <p v-if="description">{{ description }}</p>
    </div>
    <div v-if="$slots.default" class="workspace-actions"><slot /></div>
  </header>
</template>

<script setup>
defineProps({
  title: { type: String, required: true },
  count: Number,
  unit: { type: String, default: '条' },
  description: String
})
</script>

<style scoped>
.workspace-heading, .workspace-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; }
.workspace-heading { justify-content: space-between; margin-bottom: 20px; }
.workspace-heading > div { min-width: 0; }
h1 { margin: 0; font-size: clamp(20px, 1.8vw, 25px); line-height: 1.4; font-weight: 700; color: var(--shop-ink); overflow-wrap: anywhere; }
h1 span { display: inline-block; padding: 3px 9px; font-size: 12px; font-weight: 600; line-height: 1.5; color: var(--shop-accent-strong); background: var(--shop-accent-soft); border-radius: 16px; vertical-align: middle; white-space: nowrap; }
p { color: var(--shop-muted); font-size: 13px; line-height: 1.6; margin: 5px 0 0; }
.workspace-actions :deep(.el-button + .el-button) { margin: 0; }
@media (max-width: 700px) {
  .workspace-heading { margin-bottom: 14px; }
  .workspace-actions { gap: 8px; }
  .workspace-actions :deep(.el-button) { min-height: 38px; }
}
</style>
