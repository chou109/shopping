<template>
  <el-config-provider :locale="zhCn" :size="appStore.size">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import useAppStore from '@/store/modules/app'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

const appStore = useAppStore()

</script>
