<template>
  <router-view v-slot="{ Component }">
    <KeepAlive include="StoreHome">
      <component :is="Component" />
    </KeepAlive>
  </router-view>
</template>
