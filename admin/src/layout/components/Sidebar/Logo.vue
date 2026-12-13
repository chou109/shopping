<template>
  <router-link to="/" class="sidebar-logo-container" aria-label="平台管理首页" :class="{ collapse }">
    <i aria-hidden="true"></i>
    <span v-if="!collapse">平台管理</span>
  </router-link>
</template>

<script setup>
defineProps({ collapse: Boolean })
</script>

<style scoped>
.sidebar-logo-container {
  height: var(--platform-header);
  display: flex !important;
  justify-content: flex-start;
  align-items: center;
  gap: 12px;
  padding-inline: 20px;
  font-size: 18px;
  font-weight: 700;
  color: var(--shop-ink);
  white-space: nowrap;
}
.theme-dark .sidebar-logo-container { color: #fff; }
.sidebar-logo-container.collapse { padding: 0; justify-content: center; }
.sidebar-logo-container i {
  width: 30px;
  height: 30px;
  background: var(--shop-accent);
  mask: var(--shop-mark) center / contain no-repeat;
}
.theme-dark .sidebar-logo-container i { background: #a9c6ff; }
</style>
