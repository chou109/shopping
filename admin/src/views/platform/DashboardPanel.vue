<template>
  <section class="dashboard-panel" :aria-label="report.title" :aria-busy="report.loading">
    <header>
      <h2>{{ report.title }}</h2>
      <slot name="actions" />
    </header>
    <div v-if="report.error" class="panel-error" role="alert">
      {{ report.error }}
      <el-button type="primary" link @click="report.load">重试</el-button>
    </div>
    <el-skeleton v-else-if="!report.data" animated :rows="4" />
    <el-empty v-else-if="report.data.length === 0" :description="`暂无${report.title}`" :image-size="68" />
    <div v-else v-loading="report.loading"><slot /></div>
  </section>
</template>

<script setup>
defineProps({ report: { type: Object, required: true } })
</script>

<style scoped>
.dashboard-panel {
  min-width: 0;
  padding: clamp(14px, 1.6vw, 22px);
  border: 1px solid var(--shop-line);
  border-radius: 16px;
  background: white;
  box-shadow: var(--shop-shadow);
}
header, .panel-error { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; justify-content: space-between; }
header { margin-bottom: 16px; }
h2 { margin: 0; font-size: 17px; }
.panel-error { padding: 12px; color: #b42318; background: #fff2f0; border-radius: 10px; }
</style>
