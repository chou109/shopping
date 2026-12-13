<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="操作日志" :count="loading || listError ? undefined : total" unit="条" description="按模块、操作人和时间追溯变更。展开记录可查看请求与处理结果。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="系统模块" prop="title">
            <el-input
               v-model="queryParams.title"
               placeholder="请输入系统模块"
               clearable
               style="width: 240px;"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="操作人员" prop="operName">
            <el-input
               v-model="queryParams.operName"
               placeholder="请输入操作人员"
               clearable
               style="width: 240px;"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="类型" prop="businessType">
            <el-select
               v-model="queryParams.businessType"
               placeholder="操作类型"
               clearable
               style="width: 240px"
            >
               <el-option
                  v-for="dict in sys_oper_type"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select
               v-model="queryParams.status"
               placeholder="操作状态"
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
         <el-form-item label="操作时间">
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
               v-hasPermi="['monitor:operlog:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="DeleteFilled"
               @click="handleClean"
               v-hasPermi="['monitor:operlog:remove']"
            >全部清空</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               @click="handleExport"
               v-hasPermi="['monitor:operlog:export']"
            >导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table v-else :row-class-name="({ row }) => Number(row.status) === 1 ? 'is-inactive' : ''" ref="operlogRef" v-loading="loading" :data="operlogList" @selection-change="handleSelectionChange" :default-sort="defaultSort" @sort-change="handleSortChange">
         <el-table-column type="selection" :width="compact ? 34 : 46" align="center" />
         <el-table-column v-if="!compact" label="操作模块" prop="title" min-width="146">
            <template #default="{ row }">
               <span class="record-main">{{ row.title }}</span>
               <span class="record-note">记录 {{ row.operId }} · {{ row.requestMethod }} · {{ typeFormat(row) }}</span>
            </template>
         </el-table-column>
         <el-table-column :label="compact ? '人员' : '操作人员'" prop="operName" min-width="88" sortable="custom" :sort-orders="['descending', 'ascending']">
            <template #default="{ row }">
               <span class="record-main">{{ row.operName || '—' }}</span>
               <span v-if="compact" class="record-note">{{ row.title }} · {{ typeFormat(row) }}</span>
               <span v-else class="record-note">{{ row.operIp }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="状态" prop="status" width="80">
            <template #default="{ row }"><dict-tag :options="sys_common_status" :value="row.status" /></template>
         </el-table-column>
         <el-table-column :label="compact ? '时间' : '操作时间'" prop="operTime" sortable="custom" :sort-orders="['descending', 'ascending']" :width="compact ? 90 : 154">
            <template #default="{ row }">
               <dict-tag v-if="compact" :options="sys_common_status" :value="row.status" />
               <span :class="{ 'record-note': compact }">{{ parseTime(row.operTime) }}</span>
            </template>
         </el-table-column>
         <el-table-column label="记录" align="center" :width="compact ? 58 : 92">
            <template #default="{ row }">
               <el-button link type="primary" @click="handleView(row)" v-hasPermi="['monitor:operlog:query']">详细</el-button>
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

      <!-- 操作日志详细 -->
      <el-dialog title="操作日志详情" v-model="open" width="700px" append-to-body align-center destroy-on-close>
         <div class="audit-summary">
            <strong>{{ form.title }} · {{ typeFormat(form) }}</strong>
            <dict-tag :options="sys_common_status" :value="form.status" />
         </div>
         <dl class="audit-detail">
            <dt>日志编号</dt><dd>{{ form.operId }}</dd>
            <dt>操作人员</dt><dd>{{ form.operName || '—' }}</dd>
            <dt>操作时间</dt><dd>{{ parseTime(form.operTime) }}</dd>
            <dt>来源地址</dt><dd>{{ form.operIp }} {{ form.operLocation }}</dd>
            <dt>请求地址</dt><dd>{{ form.requestMethod }} {{ form.operUrl }}</dd>
            <dt>操作方法</dt><dd>{{ form.method }}</dd>
            <template v-if="form.errorMsg">
               <dt>异常信息</dt><dd class="audit-error">{{ form.errorMsg }}</dd>
            </template>
         </dl>
         <details v-if="form.operParam || form.jsonResult" class="audit-data">
            <summary>请求与返回参数</summary>
            <p>请求参数</p>
            <pre>{{ form.operParam || '无记录' }}</pre>
            <p>返回参数</p>
            <pre>{{ form.jsonResult || '无记录' }}</pre>
         </details>
         <template #footer>
            <el-button @click="open = false">关闭</el-button>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="Operlog">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { list, delOperlog, cleanOperlog } from "@/api/monitor/operlog";

const compact = useMediaQuery('(max-width: 1000px)');
const { proxy } = getCurrentInstance();
const { sys_oper_type, sys_common_status } = proxy.useDict("sys_oper_type","sys_common_status");

const operlogList = ref([]);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
const dateRange = ref([]);
const defaultSort = ref({ prop: "operTime", order: "descending" });
let operlogRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    title: undefined,
    operName: undefined,
    businessType: undefined,
    status: undefined
  }
});

const { queryParams, form } = toRefs(data);

/** 查询操作日志 */
async function getList() {
  const requestId = ++operlogRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await list(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== operlogRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("操作日志数据格式异常");
    operlogList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === operlogRequestId) {
      console.error("获取操作日志失败:", error);
      listError.value = "操作日志加载失败，请重试";
    }
  } finally {
    if (requestId === operlogRequestId) loading.value = false;
  }
}
/** 操作日志类型字典翻译 */
function typeFormat(row) {
  return proxy.selectDictLabel(sys_oper_type.value, row.businessType);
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
  const table = proxy.$refs.operlogRef;
  if (table) table.sort(defaultSort.value.prop, defaultSort.value.order);
  else handleSortChange(defaultSort.value);
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.operId);
  multiple.value = !selection.length;
}
/** 排序触发事件 */
function handleSortChange(column) {
  queryParams.value.pageNum = 1;
  queryParams.value.orderByColumn = column.prop;
  queryParams.value.isAsc = column.order;
  getList();
}
/** 详细按钮操作 */
function handleView(row) {
  open.value = true;
  form.value = row;
}
/** 删除按钮操作 */
function handleDelete(row) {
  const operIds = row.operId || ids.value;
  proxy.$modal.confirm('是否确认删除日志编号为"' + operIds + '"的数据项?').then(function () {
    return delOperlog(operIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}
/** 清空按钮操作 */
function handleClean() {
  proxy.$modal.confirm("是否确认清空所有操作日志数据项?").then(function () {
    return cleanOperlog();
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("清空成功");
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("monitor/operlog/export",{
    ...queryParams.value,
  }, `operlog_${new Date().getTime()}.xlsx`);
}

getList();
onBeforeUnmount(() => {
  operlogRequestId += 1;
});
</script>
