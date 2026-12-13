<template>
  <div class="app-container directory-page">
    <WorkspaceHeading title="代码生成" :count="loading || listError ? undefined : total" unit="张表" description="从数据表配置实体与字段，预览文件后下载或生成代码。" />
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
      <el-form-item label="表名称" prop="tableName">
        <el-input
          v-model="queryParams.tableName"
          placeholder="请输入表名称"
          clearable
          style="width: 200px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="表描述" prop="tableComment">
        <el-input
          v-model="queryParams.tableComment"
          placeholder="请输入表描述"
          clearable
          style="width: 200px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="创建时间">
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
        <el-button v-hasPermi="['tool:gen:code']" type="primary" icon="Download" :disabled="multiple" @click="handleGenTable">生成</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasRole="['admin']" icon="Plus" @click="openCreateTable">创建</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:import']" icon="Upload" @click="openImportTable">导入</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:edit']" icon="Edit" :disabled="single" @click="handleEditTable">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button v-hasPermi="['tool:gen:remove']" type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
      <template #default><el-button link type="primary" :disabled="loading" @click="getList">重试</el-button></template>
    </el-alert>

    <el-table v-else v-loading="loading" :data="tableList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" align="center" :width="compact ? 34 : 46" />
      <el-table-column label="数据表 / 实体" prop="tableName" min-width="128">
        <template #default="{ row }">
          <span class="record-main">{{ row.tableName }}</span>
          <span class="record-note">{{ row.tableComment || '暂无描述' }} · {{ row.className }}</span>
          <span class="record-note" v-if="compact">{{ row.genType === '1' ? '自定义路径' : 'ZIP 压缩包' }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" label="生成方式" width="126">
        <template #default="{ row }">
          <el-tag effect="light" :type="row.genType === '1' ? 'warning' : 'primary'">
            {{ row.genType === '1' ? '自定义路径' : 'ZIP 压缩包' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" label="时间" width="201">
        <template #default="{ row }">
          <span class="record-note">创建 {{ row.createTime || '—' }}</span>
          <span class="record-note">更新 {{ row.updateTime || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" :width="compact ? 104 : 333">
        <template #default="{ row }">
          <div class="record-actions">
            <el-button v-hasPermi="['tool:gen:preview']" link type="primary" icon="View" @click="handlePreview(row)">预览</el-button>
            <el-button v-hasPermi="['tool:gen:edit']" link type="primary" icon="Edit" @click="handleEditTable(row)">编辑</el-button>
            <el-button v-hasPermi="['tool:gen:edit']" link type="primary" icon="Refresh" @click="handleSynchDb(row)">同步</el-button>
            <el-button v-hasPermi="['tool:gen:code']" link type="primary" icon="Download" @click="handleGenTable(row)">生成</el-button>
            <el-button v-hasPermi="['tool:gen:remove']" link type="danger" icon="Delete" @click="handleDelete(row)">删除</el-button>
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
    <el-dialog :title="preview.title" v-model="preview.open" width="1050px" append-to-body align-center destroy-on-close>
      <el-tabs v-model="preview.activeName">
        <el-tab-pane v-for="(_, key) in preview.data" :key="key" :label="key.split('/').pop().replace(/\.vm$/, '')" :name="key" />
      </el-tabs>
      <div class="preview-heading">
        <span>{{ preview.activeName }}</span>
        <el-button v-copyText="preview.data[preview.activeName]" v-copyText:callback="copyTextSuccess" link type="primary" icon="DocumentCopy">复制</el-button>
      </div>
      <pre class="preview-source" tabindex="0">{{ preview.data[preview.activeName] }}</pre>
    </el-dialog>
    <import-table ref="importRef" @ok="handleQuery" />
    <create-table ref="create" @ok="handleQuery" />
  </div>
</template>

<script setup name="Gen">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listTable, previewTable, delTable, genCode, synchDb } from "@/api/tool/gen";
import router from "@/router";
import importTable from "./importTable";
import createTable from "./createTable";

const route = useRoute();
const compact = useMediaQuery('(max-width: 1030px)');
const { proxy } = getCurrentInstance();

const tableList = ref([]);
const loading = ref(true);
const listError = ref("");
let tableListRequestId = 0;
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const tableNames = ref([]);
const dateRange = ref([]);
const uniqueId = ref("");

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    tableName: undefined,
    tableComment: undefined
  },
  preview: {
    open: false,
    title: "代码预览",
    data: {},
    activeName: ""
  }
});

const { queryParams, preview } = toRefs(data);

onActivated(() => {
  const time = route.query.t;
  if (time != null && time != uniqueId.value) {
    uniqueId.value = time;
    queryParams.value.pageNum = Number(route.query.pageNum) || 1;
    getList();
  }
})

/** 查询表集合 */
async function getList() {
  const requestId = ++tableListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listTable(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== tableListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("数据表列表格式异常");
    tableList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === tableListRequestId) {
      console.error("获取数据表列表失败:", error);
      handleSelectionChange([]);
      tableList.value = [];
      listError.value = "数据表列表加载失败，请重试";
    }
  } finally {
    if (requestId === tableListRequestId) loading.value = false;
  }
}
/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}
/** 生成代码操作 */
function handleGenTable(row) {
  const tbNames = row.tableName || tableNames.value;
  if (tbNames == "") {
    proxy.$modal.msgError("请选择要生成的数据");
    return;
  }
  if (row.genType === "1") {
    proxy.$modal.confirm(`即将生成到 ${row.genPath || '默认路径'}，可能覆盖已有文件。继续生成吗？`).then(() =>
      genCode(row.tableName)
    ).then(() => {
      proxy.$modal.msgSuccess("成功生成到自定义路径：" + row.genPath);
    }).catch(() => {});
  } else {
    proxy.$download.zip("/tool/gen/batchGenCode?tables=" + tbNames, "neuedu.zip");
  }
}
/** 同步数据库操作 */
function handleSynchDb(row) {
  const tableName = row.tableName;
  proxy.$modal.confirm('确认要强制同步"' + tableName + '"表结构吗？').then(function () {
    return synchDb(tableName);
  }).then(() => {
    proxy.$modal.msgSuccess("同步成功");
    getList();
  }).catch(() => {});
}
/** 打开导入表弹窗 */
function openImportTable() {
  proxy.$refs["importRef"].show();
}
function openCreateTable() {
  proxy.$refs["create"].show();
}
/** 重置按钮操作 */
function resetQuery() {
  dateRange.value = [];
  proxy.resetForm("queryRef");
  handleQuery();
}
/** 预览按钮 */
let previewRequestId = 0;
async function handlePreview(row) {
  const requestId = ++previewRequestId;
  try {
    const response = await previewTable(row.tableId);
    if (requestId !== previewRequestId) return;
    const files = Object.keys(response.data || {});
    if (!files.length) return proxy.$modal.msgWarning("没有可预览的文件");
    preview.value.data = response.data;
    preview.value.title = row.tableName + " · 代码预览";
    preview.value.activeName = files.find(key => key.endsWith("/domain.java.vm")) || files[0];
    preview.value.open = true;
  } catch {
    if (requestId === previewRequestId) proxy.$modal.msgError("预览加载失败，请重试");
  }
}
/** 复制代码成功 */
function copyTextSuccess() {
  proxy.$modal.msgSuccess("复制成功");
}
// 多选框选中数据
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.tableId);
  tableNames.value = selection.map(item => item.tableName);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 修改按钮操作 */
function handleEditTable(row) {
  const tableId = row.tableId || ids.value[0];
  router.push({ path: "/tool/gen-edit/index/" + tableId, query: { pageNum: queryParams.value.pageNum } });
}
/** 删除按钮操作 */
function handleDelete(row) {
  const tableIds = row.tableId || ids.value;
  proxy.$modal.confirm('是否确认删除表编号为"' + tableIds + '"的数据项？').then(function () {
    return delTable(tableIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  tableListRequestId += 1;
  previewRequestId += 1;
});
</script>

<style scoped>
.preview-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--shop-muted);
  font-size: 13px;
  overflow-wrap: anywhere;
}
.preview-source {
  margin: 10px 0 0;
  padding: 16px;
  overflow: auto;
  max-height: 60vh;
  line-height: 1.65;
  border-radius: 10px;
  background: var(--shop-page);
  color: var(--shop-ink);
}
@media (max-width: 1030px) {
  .record-actions :deep(.el-button) { font-size: 13px; }
  .record-actions :deep(.el-icon) { display: none; }
  .record-actions :deep(.el-button span) { margin-left: 0; }
}
</style>
