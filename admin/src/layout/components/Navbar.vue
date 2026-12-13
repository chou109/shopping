<template>
  <div class="navbar">
    <hamburger id="hamburger-container" :is-active="appStore.sidebar.opened" class="hamburger-container" @toggleClick="toggleSideBar" />
    <span v-if="appStore.device === 'mobile'" class="mobile-title">{{ route.meta.title || '平台管理' }}</span>
    <breadcrumb v-else-if="!settingsStore.topNav" id="breadcrumb-container" class="breadcrumb-container" />
    <top-nav id="topmenu-container" class="topmenu-container" v-else />

    <div class="right-menu">
      <template v-if="appStore.device !== 'mobile'">
        <header-search id="header-search" class="right-menu-item" />

        <el-tooltip content="源码地址" effect="dark" placement="bottom">
          <neuedu-git id="neuedu-git" class="right-menu-item hover-effect" />
        </el-tooltip>

        <el-tooltip content="文档地址" effect="dark" placement="bottom">
          <neuedu-doc id="neuedu-doc" class="right-menu-item hover-effect" />
        </el-tooltip>

        <screenfull id="screenfull" class="right-menu-item hover-effect" />

        <el-tooltip content="布局大小" effect="dark" placement="bottom">
          <size-select id="size-select" class="right-menu-item hover-effect" />
        </el-tooltip>
      </template>
      <div class="avatar-container">
        <el-dropdown @command="handleCommand" class="right-menu-item hover-effect" trigger="click">
          <div class="avatar-wrapper" aria-label="账号与布局设置">
            <img :src="userStore.avatar" class="user-avatar" alt="用户头像" />
            <span v-if="appStore.device !== 'mobile'">{{ userStore.name }}</span>
            <el-icon><caret-bottom /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <router-link to="/user/profile">
                <el-dropdown-item>个人中心</el-dropdown-item>
              </router-link>
              <el-dropdown-item command="setLayout">
                <span>布局设置</span>
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">
                <span>退出登录</span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ElMessage, ElMessageBox } from 'element-plus'
import Breadcrumb from '@/components/Breadcrumb'
import TopNav from '@/components/TopNav'
import Hamburger from '@/components/Hamburger'
import Screenfull from '@/components/Screenfull'
import SizeSelect from '@/components/SizeSelect'
import HeaderSearch from '@/components/HeaderSearch'
import neueduGit from '@/components/neuedu/Git'
import neueduDoc from '@/components/neuedu/Doc'
import useAppStore from '@/store/modules/app'
import useUserStore from '@/store/modules/user'
import useSettingsStore from '@/store/modules/settings'
import router from '@/router'
import { useRoute } from 'vue-router'

const route = useRoute()

const appStore = useAppStore()
const userStore = useUserStore()
const settingsStore = useSettingsStore()

function toggleSideBar() {
  appStore.toggleSideBar()
}

function handleCommand(command) {
  switch (command) {
    case "setLayout":
      setLayout();
      break;
    case "logout":
      logout();
      break;
    default:
      break;
  }
}

function logout() {
  ElMessageBox.confirm('确定注销并退出系统吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    userStore.logOut().catch(() => {
      ElMessage.warning('服务端未确认注销，本机登录状态已清除')
    }).finally(() => {
      location.href = router.resolve('/index').href;
    })
  }).catch(() => { });
}

const emits = defineEmits(['setLayout'])
function setLayout() {
  emits('setLayout');
}
</script>

<style scoped>
.navbar {
  height: var(--platform-header);
  padding-inline: 8px 16px;
  background: white;
  color: var(--shop-ink);
  overflow: hidden;
}
.hamburger-container { height: 40px; border-radius: 10px; }
.mobile-title { flex: 1; min-width: 0; font-size: 17px; font-weight: 650; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.topmenu-container { min-width: 0; flex: 1; }
.right-menu { align-items: center; gap: 4px; }
.right-menu-item, .avatar-wrapper { display: flex; align-items: center; gap: 8px; }
.right-menu-item { height: 38px; padding: 0 9px; border-radius: 10px; font-size: 17px; color: var(--shop-muted); transition: color .18s, background-color .18s; }
.right-menu-item:hover, .hamburger-container:hover { color: var(--shop-accent); background: var(--shop-accent-soft); }
.avatar-container { margin-left: 8px; }
.avatar-wrapper { cursor: pointer; font-size: 14px; color: var(--shop-ink); }
.avatar-wrapper span { max-width: 132px; text-overflow: ellipsis; white-space: nowrap; overflow: hidden; }
.user-avatar { width: 32px; height: 32px; border-radius: 50%; object-fit: cover; }
.mobile-title + .right-menu .right-menu-item { padding-inline: 2px; }
</style>
