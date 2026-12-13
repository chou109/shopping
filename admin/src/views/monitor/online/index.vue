<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="在线会话" :count="loading || listError ? undefined : total" unit="个" description="同一账号可在多台设备登录。结束会话前请核对尾号、设备和时间。"><el-button icon="Refresh" :loading="loading" @click="getList">刷新列表</el-button></WorkspaceHeading>
      <el-form :model="queryParams" ref="queryRef" :inline="true">
         <el-form-item label="登录地址" prop="ipaddr">
            <el-input
               v-model="queryParams.ipaddr"
               placeholder="请输入登录地址"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="用户名称" prop="userName">
            <el-input
               v-model="queryParams.userName"
               placeholder="请输入用户名称"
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
      <el-table v-else
         v-loading="loading"
         :data="onlineList.slice((pageNum - 1) * pageSize, pageNum * pageSize)"
         style="width: 100%;"
      >
         <el-table-column label="登录账号 / 会话" prop="userName" min-width="170">
            <template #default="{ row }">
               <span class="record-main">{{ row.userName || '未知账号' }}</span>
               <span class="record-note">{{ row.deptName || '无部门' }} · 尾号 {{ row.tokenId?.slice(-6) || '—' }}</span>
               <template v-if="compact">
                  <span class="record-note">{{ row.browser }} · {{ row.os }}</span>
                  <span class="record-note">{{ row.ipaddr }} {{ row.loginLocation }}</span>
                  <span class="record-note">{{ parseTime(row.loginTime) }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="来源" min-width="135">
            <template #default="{ row }">
               <span class="record-main">{{ row.ipaddr }}</span>
               <span class="record-note">{{ row.loginLocation }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="设备" min-width="125">
            <template #default="{ row }">
               <span class="record-main">{{ row.browser }}</span>
               <span class="record-note">{{ row.os }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="登录时间" prop="loginTime" width="145">
            <template #default="{ row }">{{ parseTime(row.loginTime) }}</template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 80 : 108">
            <template #default="{ row }">
               <el-button link type="danger" icon="SwitchButton" @click="handleForceLogout(row)" v-hasPermi="['monitor:online:forceLogout']">强退</el-button>
            </template>
         </el-table-column>
      </el-table>

      <pagination v-show="total > 0 && !listError" :total="total" v-model:page="pageNum" v-model:limit="pageSize" />
   </div>
</template>

<script setup name="Online">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { forceLogout, list as initData } from "@/api/monitor/online";

const compact = useMediaQuery('(max-width: 1000px)');
const { proxy } = getCurrentInstance();

const onlineList = ref([]);
const loading = ref(true);
const listError = ref("");
const total = ref(0);
const pageNum = ref(1);
const pageSize = ref(10);

const queryParams = ref({
  ipaddr: undefined,
  userName: undefined
});
let onlineListRequestId = 0;

/** 查询在线会话 */
async function getList() {
  const requestId = ++onlineListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await initData(queryParams.value);
    if (requestId !== onlineListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("在线会话列表数据格式异常");
    onlineList.value = response.rows;
    total.value = Number(response.total) || 0;
    if (pageNum.value > Math.max(1, Math.ceil(total.value / pageSize.value))) pageNum.value = 1;
  } catch (error) {
    if (requestId === onlineListRequestId) {
      console.error("获取在线会话列表失败:", error);
      listError.value = "在线会话列表加载失败，请重试";
    }
  } finally {
    if (requestId === onlineListRequestId) loading.value = false;
  }
}
/** 搜索按钮操作 */
function handleQuery() {
  pageNum.value = 1;
  getList();
}
/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm("queryRef");
  handleQuery();
}
/** 强退按钮操作 */
function handleForceLogout(row) {
  const tail = row.tokenId?.slice(-6) || "—";
  proxy.$modal.confirm(`确定结束 ${row.userName} 尾号 ${tail} 的会话？该设备需要重新登录。`).then(() => {
    return forceLogout(row.tokenId);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("已结束该会话");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  onlineListRequestId += 1;
});
</script>
