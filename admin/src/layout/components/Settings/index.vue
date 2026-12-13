<template>
  <el-drawer v-model="showSettings" title="布局设置" direction="rtl" size="min(360px, 100%)">
    <div class="setting-drawer-title">
      <h3 class="drawer-title">侧栏配色</h3>
    </div>
    <div class="theme-options">
      <button v-for="item in ['dark', 'light']" :key="item" type="button"
        :aria-pressed="sideTheme === 'theme-' + item" @click="handleTheme('theme-' + item)">
        <img v-if="item === 'dark'" src="@/assets/images/dark.svg" alt="" />
        <img v-else src="@/assets/images/light.svg" alt="" />
        {{ item === 'dark' ? '深色主题' : '浅色主题' }}
      </button>
    </div>
    <h3 class="drawer-title">导航与标题</h3>

    <div class="drawer-item">
      <span>顶部导航</span>
      <span class="comp-style">
        <el-switch v-model="topNav" aria-label="顶部导航" class="drawer-switch" />
      </span>
    </div>

    <div class="drawer-item">
      <span>多页签</span>
      <span class="comp-style">
        <el-switch v-model="tagsView" aria-label="多页签" class="drawer-switch" />
      </span>
    </div>

    <div class="drawer-item">
      <span>固定顶部栏</span>
      <span class="comp-style">
        <el-switch v-model="fixedHeader" aria-label="固定顶部栏" class="drawer-switch" />
      </span>
    </div>

    <div class="drawer-item">
      <span>显示平台标志</span>
      <span class="comp-style">
        <el-switch v-model="sidebarLogo" aria-label="显示平台标志" class="drawer-switch" />
      </span>
    </div>

    <div class="drawer-item">
      <span>动态标题</span>
      <span class="comp-style">
        <el-switch v-model="dynamicTitle" aria-label="动态标题" class="drawer-switch" />
      </span>
    </div>

    <el-divider />

    <el-button type="primary" plain icon="DocumentAdd" @click="saveSetting">保存配置</el-button>
    <el-button plain icon="Refresh" @click="resetSetting">重置配置</el-button>
  </el-drawer>

</template>

<script setup>
import variables from '@/assets/styles/variables.module.scss'
// import originElementPlus from 'element-plus/theme-chalk/index.css'
import axios from 'axios'
import { ElLoading, ElMessage } from 'element-plus'
import { useDynamicTitle } from '@/utils/dynamicTitle'
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'

const { proxy } = getCurrentInstance();
const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()
const showSettings = ref(false);
const sideTheme = ref(settingsStore.sideTheme);
const storeSettings = computed(() => settingsStore);

/** 是否需要topnav */
const topNav = computed({
  get: () => storeSettings.value.topNav,
  set: (val) => {
    settingsStore.changeSetting({ key: 'topNav', value: val })
    if (!val) {
      appStore.toggleSideBarHide(false);
      permissionStore.setSidebarRouters(permissionStore.defaultRoutes);
    }
  }
})
/** 是否需要tagview */
const tagsView = computed({
  get: () => storeSettings.value.tagsView,
  set: (val) => {
    settingsStore.changeSetting({ key: 'tagsView', value: val })
  }
})
/**是否需要固定头部 */
const fixedHeader = computed({
  get: () => storeSettings.value.fixedHeader,
  set: (val) => {
    settingsStore.changeSetting({ key: 'fixedHeader', value: val })
  }
})
/**是否需要侧边栏的logo */
const sidebarLogo = computed({
  get: () => storeSettings.value.sidebarLogo,
  set: (val) => {
    settingsStore.changeSetting({ key: 'sidebarLogo', value: val })
  }
})
/**是否需要侧边栏的动态网页的title */
const dynamicTitle = computed({
  get: () => storeSettings.value.dynamicTitle,
  set: (val) => {
    settingsStore.changeSetting({ key: 'dynamicTitle', value: val })
    // 动态设置网页标题
    useDynamicTitle()
  }
})

function handleTheme(val) {
  settingsStore.changeSetting({ key: 'sideTheme', value: val })
  sideTheme.value = val;
}
function saveSetting() {
  proxy.$modal.loading("正在保存到本地，请稍候...");
  let layoutSetting = {
    "topNav": storeSettings.value.topNav,
    "tagsView": storeSettings.value.tagsView,
    "fixedHeader": storeSettings.value.fixedHeader,
    "sidebarLogo": storeSettings.value.sidebarLogo,
    "dynamicTitle": storeSettings.value.dynamicTitle,
    "sideTheme": storeSettings.value.sideTheme
  };
  localStorage.setItem("layout-setting", JSON.stringify(layoutSetting));
  window.setTimeout(() => proxy.$modal.closeLoading(), 1000)
}
function resetSetting() {
  proxy.$modal.loading("正在清除设置缓存并刷新，请稍候...");
  localStorage.removeItem("layout-setting")
  window.setTimeout(() => window.location.reload(), 1000)
}
function openSetting() {
  showSettings.value = true;
}

defineExpose({
  openSetting,
})
</script>

<style scoped>
.drawer-title { margin: 16px 0; color: var(--shop-ink); font-size: 16px; }
.theme-options { display: flex; gap: 12px; margin-bottom: 26px; }
.theme-options button {
  flex: 1;
  padding: 14px 8px;
  border: 1px solid var(--shop-line);
  border-radius: 12px;
  cursor: pointer;
  color: var(--shop-muted);
  background: #fff;
}
.theme-options button[aria-pressed="true"] { border-color: var(--shop-accent); background: var(--shop-accent-soft); color: var(--shop-accent-strong); }
.theme-options img { display: block; width: 56px; margin: auto auto 10px; }
.drawer-item { display: flex; align-items: center; justify-content: space-between; color: var(--shop-ink); padding: 8px 0; font-size: 14px; }
</style>
