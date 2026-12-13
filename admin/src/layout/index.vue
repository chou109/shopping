<template>
  <div :class="classObj" class="app-wrapper" @keydown.esc="closeDrawer">
    <div v-if="drawerOpen" class="drawer-bg" @click="closeDrawer"/>
    <sidebar v-if="!hideSidebar" class="sidebar-container" :inert="device === 'mobile' && !drawerOpen" @close="closeDrawer" />
    <div :class="{ hasTagsView: needTagsView, sidebarHide: hideSidebar }" class="main-container" :inert="drawerOpen">
      <div :class="{ 'fixed-header': fixedHeader }">
        <navbar @setLayout="setLayout" />
        <tags-view v-if="needTagsView" />
      </div>
      <app-main />
      <settings ref="settingRef" />
    </div>
  </div>
</template>

<script setup>
import { useWindowSize } from '@vueuse/core'
import Sidebar from './components/Sidebar/index.vue'
import { AppMain, Navbar, Settings, TagsView } from './components'

import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'

const settingsStore = useSettingsStore()
const sidebar = computed(() => useAppStore().sidebar);
const device = computed(() => useAppStore().device);
const drawerOpen = computed(() => device.value === 'mobile' && sidebar.value.opened)
const hideSidebar = computed(() => device.value !== 'mobile' && sidebar.value.hide)
const needTagsView = computed(() => settingsStore.tagsView);
const fixedHeader = computed(() => settingsStore.fixedHeader);

const classObj = computed(() => ({
  hideSidebar: !sidebar.value.opened,
  openSidebar: sidebar.value.opened,
  withoutAnimation: sidebar.value.withoutAnimation,
  mobile: device.value === 'mobile'
}))

const { width } = useWindowSize()
const route = useRoute()
watch(() => width.value < 993, mobile => {
  useAppStore().toggleDevice(mobile ? 'mobile' : 'desktop')
  if (mobile) useAppStore().closeSideBar({ withoutAnimation: true })
}, { immediate: true })
watch(() => route.path, () => {
  if (device.value === 'mobile') handleClickOutside()
})

watch(drawerOpen, open => {
  if (open) nextTick(() => document.querySelector('.sidebar-dismiss')?.focus())
})
function closeDrawer() {
  if (!drawerOpen.value) return
  handleClickOutside()
  nextTick(() => document.getElementById('hamburger-container')?.focus())
}

function handleClickOutside() {
  useAppStore().closeSideBar({ withoutAnimation: false })
}

const settingRef = ref(null);
function setLayout() {
  settingRef.value.openSetting();
}
</script>

<style lang="scss" scoped>
  @use "@/assets/styles/mixin" as *;
  @use "@/assets/styles/variables.module" as *;

.app-wrapper {
  @include clearfix;
  position: relative;
  height: 100%;
  width: 100%;

  --platform-header: 56px;
  --platform-tabs: 40px;

  .main-container { --platform-top: var(--platform-header); }
  .main-container.hasTagsView { --platform-top: calc(var(--platform-header) + var(--platform-tabs)); }
}

.drawer-bg {
  background: #101e39a1;
  backdrop-filter: blur(3px);
  width: 100%;
  top: 0;
  height: 100%;
  position: fixed;
  z-index: 999;
}

.fixed-header {
  position: fixed;
  top: 0;
  right: 0;
  z-index: 9;
  width: calc(100% - #{$base-sidebar-width});
  transition: width 0.28s;
}

.hideSidebar .fixed-header {
  width: calc(100% - 54px);
}

.sidebarHide .fixed-header {
  width: 100%;
}

.mobile .fixed-header {
  width: 100%;
}
</style>
