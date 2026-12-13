<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="调度日志" :count="loading || listError ? undefined : total" unit="条" description="按任务、分组和执行时间定位失败记录。"><el-button icon="Back" @click="handleClose">返回任务</el-button></WorkspaceHeading>
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="任务名称" prop="jobName">
            <el-input
               v-model="queryParams.jobName"
               placeholder="请输入任务名称"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="任务组名" prop="jobGroup">
            <el-select
               v-model="queryParams.jobGroup"
               placeholder="请选择任务组名"
               clearable
               style="width: 240px"
            >
               <el-option
                  v-for="dict in sys_job_group"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
         </el-form-item>
         <el-form-item label="执行状态" prop="status">
            <el-select
               v-model="queryParams.status"
               placeholder="请选择执行状态"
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
         <el-form-item label="执行时间">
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
               v-hasPermi="['monitor:job:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="DeleteFilled"
               @click="handleClean"
               v-hasPermi="['monitor:job:remove']"
            >全部清空</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               :disabled="loading || Boolean(listError)"
               @click="handleExport"
               v-hasPermi="['monitor:job:export']"
            >导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table v-else :row-class-name="({ row }) => Number(row.status) === 1 ? 'is-inactive' : ''" v-loading="loading" :data="jobLogList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 34 : 46" align="center" />
         <el-table-column label="任务 / 分组" prop="jobName" min-width="126">
            <template #default="{ row }">
               <span class="record-main">{{ row.jobName }}</span>
               <span class="record-note">日志 {{ row.jobLogId }}</span>
               <dict-tag :options="sys_job_group" :value="row.jobGroup" />
               <template v-if="compact">
                  <span class="record-note">{{ parseTime(row.createTime) }}</span>
                  <dict-tag :options="sys_common_status" :value="row.status" />
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="日志 / 调用目标" min-width="190">
            <template #default="{ row }">
               <span class="record-main">{{ row.jobMessage }}</span>
               <span class="record-note">{{ row.invokeTarget }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="结果 / 执行时间" min-width="122">
            <template #default="{ row }">
               <dict-tag :options="sys_common_status" :value="row.status" />
               <span class="record-note">{{ parseTime(row.createTime) }}</span>
            </template>
         </el-table-column>
         <el-table-column label="日志" align="center" width="82">
            <template #default="{ row }">
               <el-button link type="primary" icon="View" @click="handleView(row)" v-hasPermi="['monitor:job:query']">详细</el-button>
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

      <!-- 调度日志详细 -->
      <el-dialog title="调度日志详情" v-model="open" width="650px" append-to-body align-center destroy-on-close>
         <div class="audit-summary">
            <strong>{{ form.jobName }}</strong>
            <dict-tag :options="sys_common_status" :value="form.status" />
         </div>
         <dl class="audit-detail">
            <dt>日志编号</dt><dd>{{ form.jobLogId }}</dd>
            <dt>分组</dt><dd>{{ form.jobGroup }}</dd>
            <dt>执行时间</dt><dd>{{ parseTime(form.createTime) }}</dd>
            <dt>调用方法</dt><dd>{{ form.invokeTarget }}</dd>
            <dt>日志信息</dt><dd>{{ form.jobMessage }}</dd>
            <template v-if="form.exceptionInfo">
               <dt>异常信息</dt><dd class="audit-error">{{ form.exceptionInfo }}</dd>
            </template>
         </dl>
         <template #footer>
            <el-button @click="open = false">关闭</el-button>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="JobLog">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { getJob } from "@/api/monitor/job";
import { listJobLog, delJobLog, cleanJobLog } from "@/api/monitor/jobLog";

const compact = useMediaQuery('(max-width: 1000px)');
const { proxy } = getCurrentInstance();
const { sys_common_status, sys_job_group } = proxy.useDict("sys_common_status", "sys_job_group");

const jobLogList = ref([]);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const multiple = ref(true);
const total = ref(0);
const dateRange = ref([]);
const route = useRoute();
let jobLogListRequestId = 0;
let selectedJob = null;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    jobName: undefined,
    jobGroup: undefined,
    status: undefined
  }
});

const { queryParams, form, rules } = toRefs(data);

/** 查询调度日志列表 */
async function getList() {
  const requestId = ++jobLogListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const id = route.params.jobId;
    if (Number(id) > 0 && !selectedJob) {
      const { data } = await getJob(id);
      if (requestId !== jobLogListRequestId) return;
      if (!data?.jobName) throw new Error("找不到任务");
      selectedJob = { jobName: data.jobName, jobGroup: data.jobGroup };
      Object.assign(queryParams.value, selectedJob);
    }
    const response = await listJobLog(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== jobLogListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("调度日志列表数据格式异常");
    jobLogList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === jobLogListRequestId) {
      console.error("获取调度日志列表失败:", error);
      listError.value = Number(route.params.jobId) > 0 && !selectedJob
        ? "任务信息加载失败，请重试" : "调度日志加载失败，请重试";
    }
  } finally {
    if (requestId === jobLogListRequestId) loading.value = false;
  }
}
// 返回按钮
function handleClose() {
  const obj = { path: "/monitor/job" };
  proxy.$tab.closeOpenPage(obj);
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
  if (selectedJob) Object.assign(queryParams.value, selectedJob);
  handleQuery();
}
// 多选框选中数据
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.jobLogId);
  multiple.value = !selection.length;
}
/** 详细按钮操作 */
function handleView(row) {
  open.value = true;
  form.value = row;
}
/** 删除按钮操作 */
function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除调度日志编号为"' + ids.value + '"的数据项?').then(function () {
    return delJobLog(ids.value);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}
/** 清空按钮操作 */
function handleClean() {
  proxy.$modal.confirm("是否确认清空所有调度日志数据项?").then(function () {
    return cleanJobLog();
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("清空成功");
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("monitor/jobLog/export", {
    ...queryParams.value,
  }, `job_log_${new Date().getTime()}.xlsx`);
}

watch(() => route.params.jobId, id => {
  if (id == null) return;
  selectedJob = null;
  queryParams.value.jobName = undefined;
  queryParams.value.jobGroup = undefined;
  queryParams.value.pageNum = 1;
  getList();
}, { immediate: true });

onBeforeUnmount(() => {
  jobLogListRequestId += 1;
});
</script>
