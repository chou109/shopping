<template>
  <div class="app-container">
    <WorkspaceHeading title="个人中心" description="查看当前管理员的组织与角色，管理头像、联系方式和登录密码。" />
    <el-skeleton v-if="loading" :rows="7" animated />
    <el-alert v-else-if="!profile" title="个人资料加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="getUser">重试</el-button>
    </el-alert>
    <div v-else class="profile-grid">
      <section class="profile-overview">
        <div class="profile-identity">
          <UserAvatar />
          <div>
            <h2>{{ profile.nickName }}</h2>
            <span>{{ profile.userName }} · #{{ profile.userId }}</span>
          </div>
        </div>
        <dl>
          <dt>手机号码</dt><dd>{{ profile.phonenumber || '未填写' }}</dd>
          <dt>邮箱</dt><dd>{{ profile.email || '未填写' }}</dd>
          <dt>部门</dt><dd>{{ profile.dept?.deptName || '未分配' }}</dd>
          <dt>岗位</dt><dd>{{ postGroup || '未分配' }}</dd>
          <dt>角色</dt><dd>{{ roleGroup || '未分配' }}</dd>
          <dt>创建时间</dt><dd>{{ profile.createTime }}</dd>
        </dl>
      </section>
      <el-tabs v-model="activeTab" class="profile-editor">
        <el-tab-pane label="基本资料" name="userinfo">
          <UserInfo :user="profile" @saved="values => Object.assign(profile, values)" />
        </el-tab-pane>
        <el-tab-pane label="修改密码" name="resetPwd">
          <ResetPwd v-if="activeTab === 'resetPwd'" />
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup name="Profile">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import UserAvatar from './userAvatar'
import UserInfo from './userInfo'
import ResetPwd from './resetPwd'
import { getUserProfile } from '@/api/system/user'

const activeTab = ref('userinfo')
const profile = ref()
const postGroup = ref('')
const roleGroup = ref('')
const loading = ref(false)

async function getUser() {
  loading.value = true
  try {
    const response = await getUserProfile()
    profile.value = response.data
    postGroup.value = response.postGroup
    roleGroup.value = response.roleGroup
  } catch {
    profile.value = undefined
  } finally {
    loading.value = false
  }
}

getUser()
onDeactivated(() => { activeTab.value = 'userinfo' })
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: minmax(288px, 34%) minmax(0, 620px); gap: clamp(18px, 4vw, 64px); }
.profile-overview { align-self: start; padding: clamp(14px, 2vw, 24px); background: var(--shop-page); border-radius: 16px; overflow-wrap: anywhere; }
.profile-identity { display: flex; gap: 16px; align-items: center; }
.profile-identity h2 { margin: 0 0 4px; font-size: 19px; font-weight: 700; color: var(--shop-ink); }
.profile-identity span, dt { font-size: 13px; color: var(--shop-muted); }
dl { border-top: 1px solid var(--shop-line); padding-top: 16px; margin: 16px 0 0; display: grid; grid-template-columns: 5em minmax(0, 1fr); gap: 14px 8px; }
dd { margin: 0; }
.profile-editor { min-width: 0; }
.profile-editor :deep(.el-form) { padding: 6px 3px; }
.profile-editor :deep(.el-input__wrapper) { min-height: 40px; }
.profile-editor :deep(.el-form-item) { margin-bottom: 22px; }
@media (max-width: 790px) {
  .profile-grid { grid-template-columns: minmax(0, 1fr); }
  .profile-identity { gap: 10px; }
  dl { gap: 8px 6px; }
}
</style>
