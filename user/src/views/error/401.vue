<template>
  <main class="auth-page status-page">
    <section class="auth-card">
      <span class="auth-brand">ESHOP</span>
      <strong class="status-code">401</strong>
      <h1 class="auth-title">访问受限</h1>
      <p>当前账号没有访问此页面的权限。</p>
      <RouterLink :to="homePath">{{ isStorefront ? '返回商城首页' : '返回商家工作台' }}</RouterLink>
    </section>
  </main>
</template>

<script setup>
import { homePath, isStorefront } from '@/utils/workspaceNavigation'
</script>
