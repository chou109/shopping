<template>
   <!-- 授权用户 -->
   <el-dialog :title="'选择用户 · ' + (roleName || '#' + roleId)" v-model="visible" width="840px" destroy-on-close align-center append-to-body :close-on-click-modal="false" :show-close="!saving" :close-on-press-escape="!saving">
      <el-form :model="queryParams" ref="queryRef" class="member-search" :inline="true" :disabled="saving">
         <el-form-item label="用户名称" prop="userName">
            <el-input
               v-model="queryParams.userName"
               placeholder="请输入用户名称"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="手机号码" prop="phonenumber">
            <el-input
               v-model="queryParams.phonenumber"
               placeholder="请输入手机号码"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
         </el-form-item>
      </el-form>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default><el-button link type="primary" :disabled="loading" @click="getList">重试</el-button></template>
      </el-alert>
      <MemberTable v-else v-loading="loading" :rows="userList" picker @selection-change="handleSelectionChange" />
      <pagination
            v-show="total > 0"
            :total="total"
            v-model:page="queryParams.pageNum"
            v-model:limit="queryParams.pageSize"
            @pagination="getList"
         />
      <template #footer>
         <div class="dialog-footer">
            <el-button type="primary" :disabled="loading || !!listError || !userIds.length" :loading="saving" @click="handleSelectUser">确认添加（{{ userIds.length }}）</el-button>
            <el-button :disabled="saving" @click="visible = false">取消</el-button>
         </div>
      </template>
   </el-dialog>
</template>

<script setup name="SelectUser">
import MemberTable from './MemberTable.vue'
import { authUserSelectAll, unallocatedUserList } from "@/api/system/role";

const props = defineProps({
  roleName: String,
  roleId: {
    type: [Number, String]
  }
});

const { proxy } = getCurrentInstance();
const saving = ref(false);

const userList = ref([]);
const visible = ref(false);
const loading = ref(false);
const listError = ref("");
const total = ref(0);
const userIds = ref([]);
let userListRequestId = 0;

const queryParams = reactive({
  pageNum: 1,
  pageSize: 10,
  roleId: undefined,
  userName: undefined,
  phonenumber: undefined
});

// 显示弹框
function show() {
  queryParams.roleId = props.roleId;
  queryParams.userName = queryParams.phonenumber = undefined;
  queryParams.pageNum = 1;
  getList();
  visible.value = true;
}
// 多选框选中数据
function handleSelectionChange(selection) {
  userIds.value = selection.map(item => item.userId);
}
// 查询表数据
async function getList() {
  const requestId = ++userListRequestId;
  loading.value = true;
  userIds.value = [];
  listError.value = "";
  try {
    const res = await unallocatedUserList(queryParams);
    if (requestId !== userListRequestId) return;
    if (!Array.isArray(res.rows)) throw new Error("待授权用户列表数据格式异常");
    userList.value = res.rows;
    total.value = Number(res.total) || 0;
  } catch (error) {
    if (requestId === userListRequestId) {
      console.error("获取待授权用户列表失败:", error);
      listError.value = "待授权用户列表加载失败，请重试";
    }
  } finally {
    if (requestId === userListRequestId) loading.value = false;
  }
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
const emit = defineEmits(["ok"]);
/** 选择授权用户操作 */
async function handleSelectUser() {
  if (saving.value || loading.value || listError.value || !userIds.value.length) return;
  saving.value = true;
  try {
    await authUserSelectAll({ roleId: queryParams.roleId, userIds: userIds.value.join(",") });
    proxy.$modal.msgSuccess("已添加 " + userIds.value.length + " 个账号");
    visible.value = false;
    emit("ok");
  } catch {
    // 请求失败时保留选中账号。
  } finally {
    saving.value = false;
  }
}

defineExpose({
  show,
});
onBeforeUnmount(() => {
  userListRequestId += 1;
});
</script>

<style scoped>
.member-search { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.member-search .el-form-item { margin: 0; max-width: 100%; }
.member-search :deep(.el-input) { max-width: 100%; }
@media (max-width: 700px) {
  .member-search .el-form-item { width: 100%; }
}
</style>
