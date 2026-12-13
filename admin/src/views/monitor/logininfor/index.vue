<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="登录日志" :count="loading || listError ? undefined : total" unit="条" description="按账号、地址或时间排查登录失败。选中一条记录可以解锁对应账号。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="登录地址" prop="ipaddr">
            <el-input
               v-model="queryParams.ipaddr"
               placeholder="请输入登录地址"
               clearable
               style="width: 240px;"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="用户名称" prop="userName">
            <el-input
               v-model="queryParams.userName"
               placeholder="请输入用户名称"
               clearable
               style="width: 240px;"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select
               v-model="queryParams.status"
               placeholder="登录状态"
               clearable
               style="width: 240px"
            >
               <el-option
                  v-for="dict in sys_common_status"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
         </el-form-item>
         <el-form-item label="登录时间">
            <el-date-picker
               v-model="dateRange"
               value-format="YYYY-MM-DD"
               type="daterange"
               range-separator="-"
               start-placeholder="开始日期"
               end-placeholder="结束日期"
            ></el-date-picker>
         </el-form-item>
         <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
         </el-form-item>
      </el-form>

      <el-row :gutter="10" class="mb8">
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="multiple || loading || Boolean(listError)"
               @click="handleDelete"
               v-hasPermi="['monitor:logininfor:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="DeleteFilled"
               @click="handleClean"
               v-hasPermi="['monitor:logininfor:remove']"
            >全部清空</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="primary"
               plain
               icon="Unlock"
               :disabled="single || loading || Boolean(listError)"
               @click="handleUnlock"
               v-hasPermi="['monitor:logininfor:unlock']"
            >解锁</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               @click="handleExport"
               v-hasPermi="['monitor:logininfor:export']"
            >导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table v-else :row-class-name="({ row }) => Number(row.status) === 1 ? 'is-inactive' : ''" ref="logininforRef" v-loading="loading" :data="logininforList" @selection-change="handleSelectionChange" :default-sort="defaultSort" @sort-change="handleSortChange">
         <el-table-column type="selection" :width="compact ? 34 : 46" align="center" />
         <el-table-column label="账号" prop="userName" min-width="118" sortable="custom" :sort-orders="['descending', 'ascending']">
            <template #default="{ row }">
               <span class="record-main">{{ row.userName || '—' }}</span>
               <span class="record-note">记录 {{ row.infoId }}</span>
               <template v-if="compact">
                  <span class="record-note">{{ row.ipaddr }} {{ row.loginLocation }}</span>
                  <span class="record-note">{{ row.browser }} · {{ row.os }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="地址 / 设备" min-width="172">
            <template #default="{ row }">
               <span class="record-main">{{ row.ipaddr }} {{ row.loginLocation }}</span>
               <span class="record-note">{{ row.browser }} · {{ row.os }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="登录结果" prop="status" min-width="152">
            <template #default="{ row }">
               <dict-tag :options="sys_common_status" :value="row.status" />
               <span class="record-note">{{ row.msg }}</span>
            </template>
         </el-table-column>
         <el-table-column :label="compact ? '时间' : '访问时间'" prop="loginTime" sortable="custom" :sort-orders="['descending', 'ascending']" :width="compact ? 112 : 150">
            <template #default="{ row }">
               <template v-if="compact">
                  <dict-tag :options="sys_common_status" :value="row.status" />
                  <span class="record-note">{{ row.msg }}</span>
               </template>
               <span :class="{ 'record-note': compact }">{{ parseTime(row.loginTime) }}</span>
            </template>
         </el-table-column>
      </el-table>

      <pagination
         v-show="total > 0 && !listError"
         :total="total"
         v-model:page="queryParams.pageNum"
         v-model:limit="queryParams.pageSize"
         @pagination="getList"
      />
   </div>
</template>

<script setup name="Logininfor">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { list, delLogininfor, cleanLogininfor, unlockLogininfor } from "@/api/monitor/logininfor";

const compact = useMediaQuery('(max-width: 1000px)');
const { proxy } = getCurrentInstance();
const { sys_common_status } = proxy.useDict("sys_common_status");

const logininforList = ref([]);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const selectName = ref("");
const total = ref(0);
const dateRange = ref([]);
const defaultSort = ref({ prop: "loginTime", order: "descending" });
let logininforRequestId = 0;

// 查询参数
const queryParams = ref({
  pageNum: 1,
  pageSize: 10,
  ipaddr: undefined,
  userName: undefined,
  status: undefined,
  orderByColumn: undefined,
  isAsc: undefined
});

/** 查询登录日志列表 */
async function getList() {
  const requestId = ++logininforRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await list(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== logininforRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("登录日志数据格式异常");
    logininforList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === logininforRequestId) {
      console.error("获取登录日志失败:", error);
      listError.value = "登录日志加载失败，请重试";
    }
  } finally {
    if (requestId === logininforRequestId) loading.value = false;
  }
}
/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}
/** 重置按钮操作 */
function resetQuery() {
  dateRange.value = [];
  proxy.resetForm("queryRef");
  queryParams.value.pageNum = 1;
  const table = proxy.$refs.logininforRef;
  if (table) table.sort(defaultSort.value.prop, defaultSort.value.order);
  else handleSortChange(defaultSort.value);
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.infoId);
  multiple.value = !selection.length;
  single.value = selection.length != 1;
  selectName.value = selection.map(item => item.userName);
}
/** 排序触发事件 */
function handleSortChange(column) {
  queryParams.value.pageNum = 1;
  queryParams.value.orderByColumn = column.prop;
  queryParams.value.isAsc = column.order;
  getList();
}
/** 删除按钮操作 */
function handleDelete(row) {
  const infoIds = row.infoId || ids.value;
  proxy.$modal.confirm('是否确认删除访问编号为"' + infoIds + '"的数据项?').then(function () {
    return delLogininfor(infoIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}
/** 清空按钮操作 */
function handleClean() {
  proxy.$modal.confirm("是否确认清空所有登录日志数据项?").then(function () {
    return cleanLogininfor();
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("清空成功");
  }).catch(() => {});
}
/** 解锁按钮操作 */
function handleUnlock() {
  const username = selectName.value;
  proxy.$modal.confirm('是否确认解锁用户"' + username + '"数据项?').then(function () {
    return unlockLogininfor(username);
  }).then(() => {
    proxy.$modal.msgSuccess("用户" + username + "解锁成功");
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("monitor/logininfor/export", {
    ...queryParams.value,
  }, `logininfor_${new Date().getTime()}.xlsx`);
}

getList();
onBeforeUnmount(() => {
  logininforRequestId += 1;
});
</script>
