<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="定时任务" :count="loading || listError ? undefined : total" unit="个" description="按分组检查调度规则。任务暂停后仍可查看以往的执行日志。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
         <el-form-item label="任务名称" prop="jobName">
            <el-input
               v-model="queryParams.jobName"
               placeholder="请输入任务名称"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="任务组名" prop="jobGroup">
            <el-select v-model="queryParams.jobGroup" placeholder="请选择任务组名" clearable style="width: 200px">
               <el-option
                  v-for="dict in sys_job_group"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
         </el-form-item>
         <el-form-item label="任务状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="请选择任务状态" clearable style="width: 200px">
               <el-option
                  v-for="dict in sys_job_status"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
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
               @click="handleAdd"
               v-hasPermi="['monitor:job:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               plain
               icon="Edit"
               :disabled="single || loading || Boolean(listError)"
               @click="handleUpdate"
               v-hasPermi="['monitor:job:edit']"
            >修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="loading || Boolean(listError) || multiple || deletingJobIds.size > 0 || statusUpdatingIds.size > 0"
               :loading="deletingJobIds.size > 0"
               @click="handleDelete"
               v-hasPermi="['monitor:job:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               @click="handleExport"
               v-hasPermi="['monitor:job:export']"
            >导出</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="info"
               plain
               icon="Operation"
               @click="handleJobLog"
               v-hasPermi="['monitor:job:query']"
            >日志</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table v-else :row-class-name="({ row }) => Number(row.status) === 1 ? 'is-inactive' : ''" v-loading="loading" :data="jobList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 34 : 46" align="center" />
         <el-table-column label="任务 / 分组" prop="jobName" min-width="140">
            <template #default="{ row }">
               <span class="record-main">{{ row.jobName }}</span>
               <span class="record-note">编号 {{ row.jobId }} · {{ jobGroupFormat(row) || row.jobGroup }}</span>
               <span v-if="compact" class="record-note">{{ row.cronExpression }}</span>
               <div class="job-switch">
                  <el-switch :model-value="row.status" active-value="0" inactive-value="1"
                     :aria-label="'切换任务状态 ' + row.jobName"
                     :loading="statusUpdatingIds.has(row.jobId)" :disabled="deletingJobIds.has(row.jobId)"
                     @change="handleStatusChange(row, $event)" v-hasPermi="['monitor:job:changeStatus']" />
                  <dict-tag :options="sys_job_status" :value="row.status" />
               </div>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="Cron 表达式 / 调用目标" min-width="156">
            <template #default="{ row }">
               <span class="record-main">{{ row.cronExpression }}</span>
               <span class="record-note">{{ row.invokeTarget }}</span>
            </template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 92 : 236">
            <template #default="{ row }">
               <div class="record-actions">
                  <el-button link type="primary" @click="handleView(row)" v-hasPermi="['monitor:job:query']">详情</el-button>
                  <el-button link type="primary" @click="handleJobLog(row)" v-hasPermi="['monitor:job:query']">日志</el-button>
                  <el-button link type="primary" @click="handleUpdate(row)" v-hasPermi="['monitor:job:edit']">修改</el-button>
                  <el-button link type="primary" @click="handleRun(row)" v-hasPermi="['monitor:job:changeStatus']">执行一次</el-button>
                  <el-button link type="danger" @click="handleDelete(row)" :loading="deletingJobIds.has(row.jobId)"
                     :disabled="deletingJobIds.size > 0 || statusUpdatingIds.size > 0" v-hasPermi="['monitor:job:remove']">删除</el-button>
               </div>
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

      <!-- 添加或修改定时任务对话框 -->
      <el-dialog :title="title" v-model="open" width="800px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
         <el-form ref="jobRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-row :gutter="16">
               <el-col :span="12">
                  <el-form-item label="任务名称" prop="jobName">
                     <el-input v-model="form.jobName" placeholder="请输入任务名称" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="任务分组" prop="jobGroup">
                     <el-select v-model="form.jobGroup" placeholder="请选择">
                        <el-option
                           v-for="dict in sys_job_group"
                           :key="dict.value"
                           :label="dict.label"
                           :value="dict.value"
                        ></el-option>
                     </el-select>
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item prop="invokeTarget">
                     <template #label>
                        <span>
                           调用方法
                           <el-tooltip placement="top">
                              <template #content>
                                 <div>
                                    Bean调用示例：ryTask.ryParams('ry')
                                    <br />Class类调用示例：com.neuedu.quartz.task.RyTask.ryParams('ry')
                                    <br />参数说明：支持字符串，布尔类型，长整型，浮点型，整型
                                 </div>
                              </template>
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                        </span>
                     </template>
                     <el-input v-model="form.invokeTarget" placeholder="请输入调用目标字符串" />
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item label="cron表达式" prop="cronExpression">
                     <el-input v-model="form.cronExpression" placeholder="请输入cron执行表达式">
                        <template #append>
                           <el-button @click="handleShowCron">
                              生成表达式
                              <el-icon class="el-icon--right"><Clock /></el-icon>
                           </el-button>
                        </template>
                     </el-input>
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item label="执行策略" prop="misfirePolicy">
                     <el-radio-group v-model="form.misfirePolicy" :size="compact ? 'small' : 'default'">
                        <el-radio-button value="1">立即执行</el-radio-button>
                        <el-radio-button value="2">执行一次</el-radio-button>
                        <el-radio-button value="3">放弃执行</el-radio-button>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="是否并发" prop="concurrent">
                     <el-radio-group v-model="form.concurrent">
                        <el-radio-button value="0">允许</el-radio-button>
                        <el-radio-button value="1">禁止</el-radio-button>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="状态">
                     <el-radio-group v-model="form.status">
                        <el-radio
                           v-for="dict in sys_job_status"
                           :key="dict.value"
                           :value="dict.value"
                        >{{ dict.label }}</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
            </el-row>
         </el-form>
         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
               <el-button :disabled="saving" @click="cancel">取消</el-button>
            </div>
         </template>
      </el-dialog>

     <el-dialog title="生成 Cron 表达式" width="820px" v-model="openCron" append-to-body align-center destroy-on-close>
       <crontab ref="crontabRef" @hide="openCron=false" @fill="crontabFill" :expression="expression"></crontab>
     </el-dialog>

      <!-- 任务日志详细 -->
      <el-dialog title="任务详情" v-model="openView" width="620px" append-to-body align-center destroy-on-close>
         <div class="audit-summary">
            <strong>{{ form.jobName }}</strong>
            <dict-tag :options="sys_job_status" :value="form.status" />
         </div>
         <dl class="audit-detail">
            <dt>任务编号</dt><dd>{{ form.jobId }}</dd>
            <dt>任务分组</dt><dd>{{ jobGroupFormat(form) }}</dd>
            <dt>创建时间</dt><dd>{{ parseTime(form.createTime) }}</dd>
            <dt>Cron 表达式</dt><dd>{{ form.cronExpression }}</dd>
            <dt>下次执行</dt><dd>{{ form.status === '1' ? '已暂停' : parseTime(form.nextValidTime) || '—' }}</dd>
            <dt>调用方法</dt><dd>{{ form.invokeTarget }}</dd>
            <dt>允许并发</dt><dd>{{ form.concurrent === '0' ? '是' : '否' }}</dd>
            <dt>执行策略</dt><dd>{{ ['默认策略', '立即执行', '执行一次', '放弃执行'][form.misfirePolicy] }}</dd>
         </dl>
         <template #footer>
            <el-button @click="openView = false">关闭</el-button>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="Job">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listJob, getJob, delJob, addJob, updateJob, runJob, changeJobStatus } from "@/api/monitor/job";
import Crontab from '@/components/Crontab'
const router = useRouter();
const compact = useMediaQuery('(max-width: 1000px)');
const { proxy } = getCurrentInstance();
const { sys_job_group, sys_job_status } = proxy.useDict("sys_job_group", "sys_job_status");

const jobList = ref([]);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const statusUpdatingIds = ref(new Set());
const deletingJobIds = ref(new Set());
let jobListRequestId = 0;
const title = ref("");
const openView = ref(false);
const openCron = ref(false);
const expression = ref("");

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    jobName: undefined,
    jobGroup: undefined,
    status: undefined
  },
  rules: {
    jobName: [{ required: true, message: "任务名称不能为空", trigger: "blur" }],
    invokeTarget: [{ required: true, message: "调用目标字符串不能为空", trigger: "blur" }],
    cronExpression: [{ required: true, message: "cron执行表达式不能为空", trigger: "change" }]
  }
});

const { queryParams, form, rules } = toRefs(data);

/** 查询定时任务列表 */
async function getList() {
  const requestId = ++jobListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listJob(queryParams.value);
    if (requestId !== jobListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("定时任务列表数据格式异常");
    jobList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === jobListRequestId) {
      console.error("获取定时任务列表失败:", error);
      listError.value = "定时任务列表加载失败，请重试";
    }
  } finally {
    if (requestId === jobListRequestId) loading.value = false;
  }
}
/** 任务组名字典翻译 */
function jobGroupFormat(row, column) {
  return proxy.selectDictLabel(sys_job_group.value, row.jobGroup);
}
/** 取消按钮 */
function cancel() {
  open.value = false;
  reset();
}
/** 表单重置 */
function reset() {
  form.value = {
    jobId: undefined,
    jobName: undefined,
    jobGroup: undefined,
    invokeTarget: undefined,
    cronExpression: undefined,
    misfirePolicy: "1",
    concurrent: "1",
    status: "0"
  };
  proxy.resetForm("jobRef");
}
/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}
/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm("queryRef");
  handleQuery();
}
// 多选框选中数据
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.jobId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
// 更多操作触发
function handleCommand(command, row) {
  switch (command) {
    case "handleRun":
      handleRun(row);
      break;
    case "handleView":
      handleView(row);
      break;
    case "handleJobLog":
      handleJobLog(row);
      break;
    default:
      break;
  }
}
// 任务状态修改
async function handleStatusChange(row, requestedStatus) {
  if (statusUpdatingIds.value.has(row.jobId) || deletingJobIds.value.has(row.jobId)) return;
  const text = requestedStatus === "0" ? "启用" : "停用";
  statusUpdatingIds.value = new Set([...statusUpdatingIds.value, row.jobId]);
  try {
    await proxy.$modal.confirm(`确定${text}任务“${row.jobName}”吗？`);
    const response = await changeJobStatus(row.jobId, requestedStatus);
    if (response.code !== 200) throw new Error(response.msg || `${text}失败`);
    row.status = requestedStatus;
    proxy.$modal.msgSuccess(text + "成功");
  } catch (error) {
    if (error !== "cancel" && error !== "close") console.error(`${text}任务失败:`, error);
  } finally {
    const pendingIds = new Set(statusUpdatingIds.value);
    pendingIds.delete(row.jobId);
    statusUpdatingIds.value = pendingIds;
  }
}
/* 立即执行一次 */
function handleRun(row) {
  proxy.$modal.confirm('确认要立即执行一次"' + row.jobName + '"任务吗?').then(function () {
    return runJob(row.jobId, row.jobGroup);
  }).then(() => {
    proxy.$modal.msgSuccess("已提交执行请求");
  })
  .catch(() => {});
}
/** 任务详细信息 */
function handleView(row) {
  getJob(row.jobId).then(response => {
    form.value = response.data;
    openView.value = true;
  });
}
/** cron表达式按钮操作 */
function handleShowCron() {
  expression.value = form.value.cronExpression;
  openCron.value = true;
}
/** 确定后回传值 */
function crontabFill(value) {
  form.value.cronExpression = value;
}
/** 任务日志列表查询 */
function handleJobLog(row) {
  const jobId = row.jobId || 0;
  router.push('/monitor/job-log/index/' + jobId)
}
/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加任务";
}
/** 修改按钮操作 */
function handleUpdate(row) {
  reset();
  const jobId = row.jobId || ids.value;
  getJob(jobId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改任务";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.jobRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.jobRef.validate().catch(() => false)) return;
    const editing = form.value.jobId != null;
    if (editing) await updateJob(form.value);
    else await addJob(form.value);
    proxy.$modal.msgSuccess(editing ? "修改成功" : "新增成功");
    open.value = false;
    await getList();
  } catch {
    // 请求失败时保留表单以便重试。
  } finally {
    saving.value = false;
  }
}
/** 删除按钮操作 */
async function handleDelete(row) {
  if (deletingJobIds.value.size > 0) return;
  const jobIds = row?.jobId != null ? [row.jobId] : [...ids.value];
  if (jobIds.length === 0 || jobIds.some(jobId => statusUpdatingIds.value.has(jobId))) return;
  deletingJobIds.value = new Set(jobIds);
  try {
    await proxy.$modal.confirm('是否确认删除定时任务编号为"' + jobIds.join(",") + '"的数据项?');
    const response = await delJob(jobIds);
    if (response.code !== 200) throw new Error(response.msg || "删除失败");
    await getList();
    proxy.$modal.msgSuccess("删除成功");
  } catch (error) {
    if (error !== "cancel" && error !== "close") console.error("删除定时任务失败:", error);
  } finally {
    deletingJobIds.value = new Set();
  }
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("monitor/job/export", {
    ...queryParams.value,
  }, `job_${new Date().getTime()}.xlsx`);
}

getList();
onBeforeUnmount(() => {
  jobListRequestId += 1;
});
</script>

<style scoped>
.job-switch { display: flex; align-items: center; gap: 6px; margin-top: 2px; }
.job-switch :deep(.el-switch) { margin: 0; }
</style>
