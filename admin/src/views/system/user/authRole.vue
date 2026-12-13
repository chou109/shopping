<template>
  <div class="app-container directory-page">
    <WorkspaceHeading title="分配角色" :count="loading || loadError ? undefined : roleIds.length" unit="个已选"
      description="同一账号可有多个角色，登录时按平台、商家、用户的顺序确定入口。">
      <el-button :disabled="saving" @click="close">返回</el-button>
    </WorkspaceHeading>
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
      <el-button link type="primary" @click="loadUserRoles">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="loading" :rows="5" animated />
    <template v-else>
      <div class="assignment-overview">
        <div><span>登录账号</span><strong>{{ form.userName }} · #{{ form.userId }}</strong><small>{{ form.nickName }}</small></div>
        <div><span>当前入口</span><strong>{{ workspaceNames[before] }}</strong></div>
        <div role="status"><span>保存后</span><strong>{{ workspaceNames[after] }}</strong>
          <small v-if="form.status === '1'">该账号仍处于停用状态</small>
          <small v-else-if="after === 'none'">该账号将无法登录</small>
          <small v-else-if="after === 'merchant'">未绑定店铺时仅可查看待绑定提示</small>
        </div>
      </div>
      <el-checkbox-group v-model="roleIds" aria-label="可选角色" :disabled="saving || form.userId === 1">
        <el-checkbox v-for="role in roles.slice((pageNum - 1) * pageSize, pageNum * pageSize)" :key="role.roleId"
          :value="role.roleId" :disabled="role.status !== '0' && !role.flag" border>
          <b>{{ role.roleName }}</b>
          <span class="record-note">{{ role.roleKey }} · #{{ role.roleId }} · {{ role.status === '0' ? '启用' : '停用' }}</span>
          <span class="record-note">创建于 {{ parseTime(role.createTime) }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <pagination v-if="roles.length > pageSize" :total="roles.length" v-model:page="pageNum" v-model:limit="pageSize" />
      <footer>
        <span v-if="form.userId === 1">超级管理员受保护</span>
        <el-button v-else v-hasPermi="['system:user:edit']" type="primary" :loading="saving" @click="submitForm">提交</el-button>
      </footer>
    </template>
  </div>
</template>

<script setup name="AuthRole">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { getAuthRole, updateAuthRole } from '@/api/system/user'
import { workspaceNames, workspaceForRoles } from '@/utils/workspaceRoles.mjs'

const route = useRoute()
const { proxy } = getCurrentInstance()
const loading = ref(true)
const loadError = ref('')
const saving = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const roleIds = ref([])
const roles = ref([])
const form = ref({})
const before = computed(() => workspaceForRoles(roles.value, roles.value.filter(r => r.flag).map(r => r.roleId)))
const after = computed(() => workspaceForRoles(roles.value, roleIds.value))
let userRoleRequestId = 0

function close() {
  proxy.$tab.closeOpenPage({ path: '/system/user' })
}

async function submitForm() {
  if (saving.value || loading.value || loadError.value || form.value.userId === 1) return
  saving.value = true
  try {
    await updateAuthRole({ userId: form.value.userId, roleIds: roleIds.value.join(',') })
    proxy.$modal.msgSuccess('授权成功')
    close()
  } catch {
    // 保存失败时保留本次勾选，由请求层提示原因。
  } finally {
    saving.value = false
  }
}

async function loadUserRoles() {
  const requestId = ++userRoleRequestId
  loading.value = true
  loadError.value = ''
  try {
    const response = await getAuthRole(route.params.userId)
    if (requestId !== userRoleRequestId) return
    if (!response.user || !Array.isArray(response.roles)) throw new Error('无效的用户角色数据')
    form.value = response.user
    roles.value = response.roles
    roleIds.value = roles.value.filter(role => role.flag).map(role => role.roleId)
    pageNum.value = 1
  } catch {
    if (requestId === userRoleRequestId) loadError.value = '用户角色加载失败，请重试'
  } finally {
    if (requestId === userRoleRequestId) loading.value = false
  }
}

loadUserRoles()
onBeforeUnmount(() => { ++userRoleRequestId })
</script>

<style scoped>
.assignment-overview { display: grid; grid-template-columns: 1.4fr 1fr 1fr; gap: 8px; margin-bottom: 18px; }
.assignment-overview div { padding: 14px; background: var(--shop-page); border-radius: 12px; overflow-wrap: anywhere; }
.assignment-overview div:last-child { color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
.assignment-overview span, .assignment-overview small { display: block; color: var(--shop-muted); font-size: 13px; }
.assignment-overview strong { display: block; font-size: 16px; margin: 6px 0; }
.el-checkbox-group { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 254px), 1fr)); gap: 12px; }
.el-checkbox.is-bordered { height: auto; padding: 16px; margin: 0; border-radius: 12px; }
.el-checkbox.is-checked { background: var(--shop-accent-soft); }
.el-checkbox :deep(.el-checkbox__label) { white-space: normal; overflow-wrap: anywhere; min-width: 0; }
footer { margin-top: 20px; text-align: right; }
@media (max-width: 600px) {
  .assignment-overview { grid-template-columns: 1fr 1fr; }
  .assignment-overview div { padding: 10px; }
  .assignment-overview div:first-child { grid-column: 1 / -1; }
  footer .el-button { width: 100%; min-height: 40px; }
}
</style>
