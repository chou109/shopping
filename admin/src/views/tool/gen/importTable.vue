<template>
  <!-- 导入表 -->
  <el-dialog title="导入表" v-model="visible" width="800px" align-center append-to-body :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
    <el-form :model="queryParams" ref="queryRef" :inline="true" label-position="top" :disabled="saving" class="import-filter">
      <el-form-item label="表名称" prop="tableName">
        <el-input
          v-model="queryParams.tableName"
          placeholder="请输入表名称"
          clearable
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="表描述" prop="tableComment">
        <el-input
          v-model="queryParams.tableComment"
          placeholder="请输入表描述"
          clearable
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
    <el-table v-else v-loading="loading" @row-click="clickRow" ref="table" :data="dbTableList"
      @selection-change="handleSelectionChange" max-height="40vh">
      <el-table-column type="selection" width="42" :selectable="() => !saving" />
      <el-table-column prop="tableName" label="数据表 / 描述">
        <template #default="{ row }">
          <strong>{{ row.tableName }}</strong>
          <span class="import-note">{{ row.tableComment || '暂无描述' }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" prop="createTime" label="创建时间" width="170" />
      <el-table-column v-if="!compact" prop="updateTime" label="更新时间" width="170" />
    </el-table>
    <pagination v-show="total > 0 && !listError" :total="total" :disabled="saving"
      v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="saving" :disabled="loading || !!listError || !tables.length" @click="handleImportTable">导入（{{ tables.length }}）</el-button>
        <el-button :disabled="saving" @click="visible = false">取消</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { listDbTable, importTable } from "@/api/tool/gen";
import { useMediaQuery } from '@vueuse/core';

const compact = useMediaQuery('(max-width: 760px)');
const saving = ref(false);
const total = ref(0);
const visible = ref(false);
const loading = ref(false);
const listError = ref("");
const tables = ref([]);
const dbTableList = ref([]);
const { proxy } = getCurrentInstance();
let dbTableListRequestId = 0;

const queryParams = reactive({
  pageNum: 1,
  pageSize: 10,
  tableName: undefined,
  tableComment: undefined
});

const emit = defineEmits(["ok"]);

/** 查询参数列表 */
function show() {
  getList();
  visible.value = true;
}
/** 单击选择行 */
function clickRow(row) {
  if (!saving.value) proxy.$refs.table.toggleRowSelection(row);
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  tables.value = selection.map(item => item.tableName);
}
/** 查询表数据 */
async function getList() {
  if (saving.value) return;
  const requestId = ++dbTableListRequestId;
  tables.value = [];
  dbTableList.value = [];
  loading.value = true;
  listError.value = "";
  try {
    const res = await listDbTable(queryParams);
    if (requestId !== dbTableListRequestId) return;
    if (!Array.isArray(res.rows)) throw new Error("待导入数据表列表格式异常");
    dbTableList.value = res.rows;
    total.value = Number(res.total) || 0;
  } catch (error) {
    if (requestId === dbTableListRequestId) {
      console.error("获取待导入数据表列表失败:", error);
      listError.value = "待导入数据表列表加载失败，请重试";
    }
  } finally {
    if (requestId === dbTableListRequestId) loading.value = false;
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
/** 导入按钮操作 */
async function handleImportTable() {
  if (!tables.value.length || saving.value || loading.value || listError.value) return;
  saving.value = true;
  try {
    const res = await importTable({ tables: tables.value.join(",") });
    proxy.$modal.msgSuccess(res.msg);
    visible.value = false;
    emit("ok");
  } catch {
    // 请求层提示失败，保留本次选择。
  } finally {
    saving.value = false;
  }
}

defineExpose({
  show,
});
onBeforeUnmount(() => {
  dbTableListRequestId += 1;
});
</script>

<style scoped>
.import-filter { display: flex; align-items: end; gap: 10px; flex-wrap: wrap; margin-bottom: 14px; }
.import-filter :deep(.el-form-item) { margin: 0; }
.import-note { display: block; color: var(--shop-muted); font-size: 12px; }
@media (max-width: 760px) {
  .import-filter :deep(.el-form-item), .import-filter :deep(.el-input) { width: 100%; }
}
</style>
