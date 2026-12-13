<template>
  <ServiceFrame title="数据库连接池" :src="url" on-demand
    description="查看当前环境的 Druid 连接和运行情况。"
    unavailable="当前环境已关闭 Druid 控制台或服务无法访问，请核对服务状态后重试。" />
</template>

<script setup name="Druid">
import ServiceFrame from '@/components/iFrame'

const url = import.meta.env.VITE_APP_BASE_API + '/druid/login.html'
</script>
