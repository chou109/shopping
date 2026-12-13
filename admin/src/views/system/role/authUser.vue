
<template>
   <div class="app-container directory-page">
      <WorkspaceHeading :title="'授权成员 · ' + (roleName || '角色 #' + queryParams.roleId)" :count="loading || listError ? undefined : total" unit="人" description="选择需要加入角色的账号，撤销授权只移除本角色。" />
      <el-form :model="queryParams" ref="queryRef" v-show="showSearch" :inline="true">
         <el-form-item label="用户名称" prop="userName">
            <el-input
               v-model="queryParams.userName"
               placeholder="请输入用户名称"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="手机号码" prop="phonenumber">
            <el-input
               v-model="queryParams.phonenumber"
               placeholder="请输入手机号码"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
         </el-form-item>
      </el-form>

      <el-row :gutter="10" class="mb8">
         <el-col :span="1.5">
            <el-button
               type="primary"
               icon="Plus"
               @click="openSelectUser"
               v-hasPermi="['system:role:edit']"
            >添加用户</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="CircleClose"
               :disabled="multiple"
               @click="cancelAuthUserAll"
               v-hasPermi="['system:role:edit']"
            >批量取消授权</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button 
               type="warning" 
               plain 
               icon="Close"
               @click="handleClose"
            >关闭</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default><el-button link type="primary" :disabled="loading" @click="getList">重试</el-button></template>
      </el-alert>

      <MemberTable v-else v-loading="loading" :rows="userList" @selection-change="handleSelectionChange">
         <template #default="{ row }">
            <el-button link type="danger" @click="cancelAuthUser(row)" v-hasPermi="['system:role:edit']">取消授权</el-button>
         </template>
      </MemberTable>
      <pagination
         v-show="total > 0"
         :total="total"
         v-model:page="queryParams.pageNum"
         v-model:limit="queryParams.pageSize"
         @pagination="getList"
      />
      <select-user ref="selectRef" :role-name="roleName" :roleId="queryParams.roleId" @ok="handleQuery" />
   </div>
</template>

<script setup name="AuthUser">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import MemberTable from './MemberTable.vue'
import selectUser from "./selectUser";
import { getRole, allocatedUserList, authUserCancel, authUserCancelAll } from "@/api/system/role";

const route = useRoute();
const compact = useMediaQuery('(max-width: 760px)');
const { proxy } = getCurrentInstance();
const roleName = ref('');
getRole(route.params.roleId).then(res => { roleName.value = res.data.roleName; }).catch(() => {});

const userList = ref([]);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const multiple = ref(true);
const total = ref(0);
const userIds = ref([]);
let authorizedUserListRequestId = 0;

const queryParams = reactive({
  pageNum: 1,
  pageSize: 10,
  roleId: route.params.roleId,
  userName: undefined,
  phonenumber: undefined,
});

/** 查询授权用户列表 */
async function getList() {
  const requestId = ++authorizedUserListRequestId;
  loading.value = true;
  multiple.value = true;
  userIds.value = [];
  listError.value = "";
  try {
    const response = await allocatedUserList(queryParams);
    if (requestId !== authorizedUserListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("已授权用户列表数据格式异常");
    if (!response.rows.length && queryParams.pageNum > 1 && response.total <= (queryParams.pageNum - 1) * queryParams.pageSize) {
      queryParams.pageNum--;
      return getList();
    }
    userList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === authorizedUserListRequestId) {
      console.error("获取已授权用户列表失败:", error);
      listError.value = "已授权用户列表加载失败，请重试";
    }
  } finally {
    if (requestId === authorizedUserListRequestId) loading.value = false;
  }
}
// 返回按钮
function handleClose() {
  const obj = { path: "/system/role" };
  proxy.$tab.closeOpenPage(obj);
}
/** 搜索按钮操作 */
function handleQuery() {
  queryParams.pageNum = 1;
  getList();
}
/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm("queryRef");
  handleQuery();
}
// 多选框选中数据
function handleSelectionChange(selection) {
  userIds.value = selection.map(item => item.userId);
  multiple.value = !selection.length;
}
/** 打开授权用户表弹窗 */
function openSelectUser() {
  proxy.$refs["selectRef"].show();
}
/** 取消授权按钮操作 */
function cancelAuthUser(row) {
  proxy.$modal.confirm(`确认从角色“${roleName.value}”中移除账号“${row.userName}”吗？`).then(function () {
    return authUserCancel({ userId: row.userId, roleId: queryParams.roleId });
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("取消授权成功");
  }).catch(() => {});
}
/** 批量取消授权按钮操作 */
function cancelAuthUserAll(row) {
  const roleId = queryParams.roleId;
  const uIds = userIds.value.join(",");
  proxy.$modal.confirm(`确认从角色“${roleName.value}”中移除选中的 ${userIds.value.length} 个账号吗？`).then(function () {
    return authUserCancelAll({ roleId: roleId, userIds: uIds });
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("取消授权成功");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  authorizedUserListRequestId += 1;
});
</script>
