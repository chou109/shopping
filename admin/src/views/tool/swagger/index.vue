<template>
  <ServiceFrame title="接口文档" :src="url"
    description="浏览类目、商品和店铺的公开查询，展开接口可查看参数与响应。"
    unavailable="当前环境未提供 Swagger 文档或连接失败，请稍后重试。" />
</template>

<script setup name="Swagger">
import ServiceFrame from '@/components/iFrame'

const url = import.meta.env.VITE_APP_BASE_API + '/swagger-ui/index.html'
</script>
