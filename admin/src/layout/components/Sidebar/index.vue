<template>
  <div :class="[{ 'has-logo': showLogo }, sideTheme]" role="navigation" aria-label="平台功能" :style="{ backgroundColor: sideTheme === 'theme-dark' ? variables.menuBackground : variables.menuLightBackground }">
    <button v-if="appStore.device === 'mobile'" class="sidebar-dismiss" type="button" aria-label="关闭导航" @click="$emit('close')">
      <el-icon><Close /></el-icon>
    </button>
    <logo v-if="showLogo" :collapse="isCollapse" />
    <el-scrollbar :class="sideTheme" wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        :background-color="sideTheme === 'theme-dark' ? variables.menuBackground : variables.menuLightBackground"
        :text-color="sideTheme === 'theme-dark' ? variables.menuColor : variables.menuLightColor"
        :unique-opened="true"
        active-text-color="var(--shop-accent-strong)"
        :collapse-transition="false"
        mode="vertical"
      >
        <sidebar-item
          v-for="(route, index) in sidebarRouters"
          :key="route.path + index"
          :item="route"
          :base-path="route.path"
        />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import Logo from './Logo'
import SidebarItem from './SidebarItem'
import variables from '@/assets/styles/variables.module.scss'
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'

import { Close } from '@element-plus/icons-vue'

defineEmits(['close'])
const route = useRoute();
const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()

const sidebarRouters = computed(() => appStore.device === 'mobile' ? permissionStore.defaultRoutes : permissionStore.sidebarRouters)
const showLogo = computed(() => settingsStore.sidebarLogo || appStore.device === 'mobile')
const sideTheme = computed(() => settingsStore.sideTheme);
const isCollapse = computed(() => appStore.device !== 'mobile' && !appStore.sidebar.opened)

const activeMenu = computed(() => {
  const { meta, path } = route;
  // if set path, the sidebar will highlight the path you set
  if (meta.activeMenu) {
    return meta.activeMenu;
  }
  return path;
})

</script>
