<template>
  <main class="auth-page status-page">
    <section class="auth-card">
      <span class="auth-brand">ESHOP</span>
      <strong class="status-code">404</strong>
      <h1 class="auth-title">页面未找到</h1>
      <p>页面地址可能已变更，请从首页重新进入。</p>
      <RouterLink :to="homePath">{{ isStorefront ? '返回商城首页' : '返回商家工作台' }}</RouterLink>
    </section>
  </main>
</template>

<script setup>
import { homePath, isStorefront } from '@/utils/workspaceNavigation'
</script>
