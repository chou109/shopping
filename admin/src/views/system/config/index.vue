<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="系统参数" :count="loading || listError ? undefined : total" unit="个" description="按名称或键名查找。系统内置项不可删除，敏感键值和备注默认隐藏。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="参数名称" prop="configName">
            <el-input
               v-model="queryParams.configName"
               placeholder="请输入参数名称"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="参数键名" prop="configKey">
            <el-input
               v-model="queryParams.configKey"
               placeholder="请输入参数键名"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="系统内置" prop="configType">
            <el-select v-model="queryParams.configType" placeholder="系统内置" clearable>
               <el-option
                  v-for="dict in sys_yes_no"
                  :key="dict.value"
                  :label="dict.label"
                  :value="dict.value"
               />
            </el-select>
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
            <el-button
               type="primary"
               icon="Plus"
               @click="handleAdd"
               v-hasPermi="['system:config:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               plain
               icon="Edit"
               :disabled="loading || Boolean(listError) || single"
               @click="handleUpdate"
               v-hasPermi="['system:config:edit']"
            >修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="loading || Boolean(listError) || multiple || includesBuiltIn"
               @click="handleDelete"
               v-hasPermi="['system:config:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               @click="handleExport"
               v-hasPermi="['system:config:export']"
            >导出</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               icon="Refresh"
               @click="handleRefreshCache"
               v-hasPermi="['system:config:remove']"
            >刷新缓存</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table v-else v-loading="loading" :data="configList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 36 : 46" align="center" />
         <el-table-column label="参数名称 / 键名" prop="configName" min-width="140">
            <template #default="{ row }">
               <span class="record-main">{{ row.configName }}</span>
               <span class="record-note">{{ row.configKey }}</span>
               <span class="record-note">编号 {{ row.configId }} · {{ row.configType === 'Y' ? '系统内置' : '自定义' }}</span>
               <template v-if="compact">
                  <span class="record-note">键值 {{ isSensitive(row.configKey) ? '已隐藏' : row.configValue }}</span>
                  <span v-if="!isSensitive(row.configKey)" class="record-note">{{ row.remark }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="键值 / 备注" min-width="174">
            <template #default="{ row }">
               <span v-if="isSensitive(row.configKey)" class="record-note"><el-icon><Lock /></el-icon> 已隐藏</span>
               <template v-else>
                  <span class="record-main">{{ row.configValue }}</span>
                  <span class="record-note">{{ row.remark }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="创建时间" prop="createTime" width="138">
            <template #default="{ row }">{{ parseTime(row.createTime) || '—' }}</template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 84 : 156">
            <template #default="scope">
               <div class="record-actions">
                  <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:config:edit']" >修改</el-button>
                  <el-button link type="danger" icon="Delete" :disabled="scope.row.configType === 'Y'" @click="handleDelete(scope.row)" v-hasPermi="['system:config:remove']">删除</el-button>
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

      <!-- 添加或修改参数配置对话框 -->
      <el-dialog :title="title" v-model="open" width="500px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
         <el-form ref="configRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-form-item label="参数名称" prop="configName">
               <el-input v-model="form.configName" placeholder="请输入参数名称" />
            </el-form-item>
            <el-form-item label="参数键名" prop="configKey">
               <el-input v-model="form.configKey" placeholder="请输入参数键名" />
            </el-form-item>
            <el-form-item label="参数键值" prop="configValue">
               <el-input v-model="form.configValue" placeholder="请输入参数键值" autocomplete="off"
                  :type="sensitiveForm ? 'password' : 'text'" :show-password="sensitiveForm" />
            </el-form-item>
            <el-form-item label="系统内置" prop="configType">
               <el-radio-group v-model="form.configType">
                  <el-radio
                     v-for="dict in sys_yes_no"
                     :key="dict.value"
                     :value="dict.value"
                  >{{ dict.label }}</el-radio>
               </el-radio-group>
            </el-form-item>
            <el-form-item label="备注" prop="remark">
               <el-button v-if="sensitiveForm && !showRemark" icon="View" @click="showRemark = true">查看并编辑备注</el-button>
               <el-input v-else v-model="form.remark" type="textarea" placeholder="请输入内容" />
            </el-form-item>
         </el-form>
         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
               <el-button :disabled="saving" @click="cancel">取消</el-button>
            </div>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="Config">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listConfig, getConfig, delConfig, addConfig, updateConfig, refreshCache } from "@/api/system/config";

const compact = useMediaQuery('(max-width: 950px)');
const { proxy } = getCurrentInstance();
const { sys_yes_no } = proxy.useDict("sys_yes_no");

const configList = ref([]);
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
let configListRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    configName: undefined,
    configKey: undefined,
    configType: undefined
  },
  rules: {
    configName: [{ required: true, message: "参数名称不能为空", trigger: "blur" }],
    configKey: [{ required: true, message: "参数键名不能为空", trigger: "blur" }],
    configValue: [{ required: true, message: "参数键值不能为空", trigger: "blur" }]
  }
});

const { queryParams, form, rules } = toRefs(data);
const includesBuiltIn = computed(() => configList.value.some(row => row.configType === "Y" && ids.value.includes(row.configId)));
const showRemark = ref(false);
const isSensitive = key => /password|passwd|secret|token|api[._-]?key|private[._-]?key|密码|密钥/i.test(key);
const sensitiveForm = computed(() => isSensitive(form.value.configKey)
  || isSensitive(configList.value.find(row => row.configId === form.value.configId)?.configKey));

/** 查询参数列表 */
async function getList() {
  const requestId = ++configListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listConfig(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== configListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("参数列表数据格式异常");
    configList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === configListRequestId) {
      console.error("获取参数列表失败:", error);
      listError.value = "参数列表加载失败，请重试";
    }
  } finally {
    if (requestId === configListRequestId) loading.value = false;
  }
}
/** 取消按钮 */
function cancel() {
  open.value = false;
  reset();
}
/** 表单重置 */
function reset() {
  showRemark.value = false;
  form.value = {
    configId: undefined,
    configName: undefined,
    configKey: undefined,
    configValue: undefined,
    configType: "Y",
    remark: undefined
  };
  proxy.resetForm("configRef");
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
  handleQuery();
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.configId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加参数";
}
/** 修改按钮操作 */
function handleUpdate(row) {
  reset();
  const configId = row.configId || ids.value;
  getConfig(configId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改参数";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.configRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.configRef.validate().catch(() => false)) return;
    const editing = form.value.configId != null;
    if (editing) await updateConfig(form.value);
    else await addConfig(form.value);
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
function handleDelete(row) {
  const configIds = row.configId || ids.value;
  proxy.$modal.confirm('是否确认删除参数编号为"' + configIds + '"的数据项？').then(function () {
    return delConfig(configIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("system/config/export", {
    ...queryParams.value
  }, `config_${new Date().getTime()}.xlsx`);
}
/** 刷新缓存按钮操作 */
function handleRefreshCache() {
  refreshCache().then(() => {
    proxy.$modal.msgSuccess("刷新缓存成功");
  });
}

getList();
onBeforeUnmount(() => {
  configListRequestId += 1;
});
</script>
