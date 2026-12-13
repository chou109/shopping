<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="字典数据" :count="loading || listError ? undefined : total" unit="个" :description="queryParams.dictType || '管理字典标签、键值和排序。'"><el-button icon="Back" @click="handleClose">返回字典</el-button></WorkspaceHeading>
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
         <el-form-item label="字典名称" prop="dictType">
            <el-select v-model="queryParams.dictType" filterable :disabled="!defaultDictType" @change="handleQuery">
               <el-option
                  v-for="item in typeOptions"
                  :key="item.dictId"
                  :label="item.dictName"
                  :value="item.dictType"
               />
            </el-select>
         </el-form-item>
         <el-form-item label="字典标签" prop="dictLabel">
            <el-input
               v-model="queryParams.dictLabel"
               placeholder="请输入字典标签"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="数据状态" clearable style="width: 200px">
               <el-option
                  v-for="dict in sys_normal_disable"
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
               :disabled="loading || !queryParams.dictType"
               @click="handleAdd"
               v-hasPermi="['system:dict:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               plain
               icon="Edit"
               :disabled="loading || Boolean(listError) || single"
               @click="handleUpdate"
               v-hasPermi="['system:dict:edit']"
            >修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="loading || Boolean(listError) || multiple"
               @click="handleDelete"
               v-hasPermi="['system:dict:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Download"
               :disabled="loading || !queryParams.dictType"
               @click="handleExport"
               v-hasPermi="['system:dict:export']"
            >导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''" v-else v-loading="loading" :data="dataList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 36 : 46" align="center" />
         <el-table-column label="标签 / 键值" prop="dictLabel" min-width="140">
            <template #default="{ row }">
               <span v-if="!row.listClass || row.listClass === 'default'" class="record-main">{{ row.dictLabel }}</span>
               <el-tag v-else :type="row.listClass">{{ row.dictLabel }}</el-tag>
               <span class="record-note">键值 {{ row.dictValue }}</span>
               <span class="record-note">
                  编码 {{ row.dictCode }} · 排序 {{ row.dictSort }}
                  <span v-if="compact" :class="{ 'record-signal': row.status === '1' }"> · {{ row.status === '1' ? '停用' : '正常' }}</span>
               </span>
               <span v-if="compact" class="record-note">{{ row.remark }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="状态" prop="status" width="92">
            <template #default="{ row }">
               <dict-tag :options="sys_normal_disable" :value="row.status" />
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="备注" prop="remark" min-width="110">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
         </el-table-column>
         <el-table-column v-if="!compact" label="创建时间" prop="createTime" width="132">
            <template #default="{ row }">{{ parseTime(row.createTime) || '—' }}</template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 84 : 156">
            <template #default="scope">
               <div class="record-actions">
                  <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:dict:edit']">修改</el-button>
                  <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:dict:remove']">删除</el-button>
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
         <el-form ref="dataRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-form-item label="字典类型">
               <el-input v-model="form.dictType" :disabled="true" />
            </el-form-item>
            <el-form-item label="数据标签" prop="dictLabel">
               <el-input v-model="form.dictLabel" placeholder="请输入数据标签" />
            </el-form-item>
            <el-form-item label="数据键值" prop="dictValue">
               <el-input v-model="form.dictValue" placeholder="请输入数据键值" />
            </el-form-item>
            <el-form-item label="样式属性" prop="cssClass">
               <el-input v-model="form.cssClass" placeholder="请输入样式属性" />
            </el-form-item>
            <el-form-item label="显示排序" prop="dictSort">
               <el-input-number v-model="form.dictSort" controls-position="right" :min="0" />
            </el-form-item>
            <el-form-item label="回显样式" prop="listClass">
               <el-select v-model="form.listClass">
                  <el-option
                     v-for="item in listClassOptions"
                     :key="item.value"
                     :label="item.label + '(' + item.value + ')'"
                     :value="item.value"
                  ></el-option>
               </el-select>
            </el-form-item>
            <el-form-item label="状态" prop="status">
               <el-radio-group v-model="form.status">
                  <el-radio
                     v-for="dict in sys_normal_disable"
                     :key="dict.value"
                     :value="dict.value"
                  >{{ dict.label }}</el-radio>
               </el-radio-group>
            </el-form-item>
            <el-form-item label="备注" prop="remark">
               <el-input v-model="form.remark" type="textarea" placeholder="请输入内容"></el-input>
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

<script setup name="Data">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import useDictStore from '@/store/modules/dict'
import { optionselect as getDictOptionselect, getType } from "@/api/system/dict/type";
import { listData, getData, delData, addData, updateData } from "@/api/system/dict/data";

const compact = useMediaQuery('(max-width: 950px)');
const { proxy } = getCurrentInstance();
const { sys_normal_disable } = proxy.useDict("sys_normal_disable");

const dataList = ref([]);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
const defaultDictType = ref("");
const typeOptions = ref([]);
const route = useRoute();
let typeRequestId = 0;
let dataListRequestId = 0;
// 数据标签回显样式
const listClassOptions = ref([
  { value: "default", label: "默认" },
  { value: "primary", label: "主要" },
  { value: "success", label: "成功" },
  { value: "info", label: "信息" },
  { value: "warning", label: "警告" },
  { value: "danger", label: "危险" }
]);

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    dictLabel: undefined,
    dictType: undefined,
    status: undefined
  },
  rules: {
    dictLabel: [{ required: true, message: "数据标签不能为空", trigger: "blur" }],
    dictValue: [{ required: true, message: "数据键值不能为空", trigger: "blur" }],
    dictSort: [{ required: true, message: "数据顺序不能为空", trigger: "blur" }]
  }
});

const { queryParams, form, rules } = toRefs(data);

/** 查询字典类型详细 */
async function getTypes(dictId) {
  const requestId = ++typeRequestId;
  dataListRequestId += 1;
  defaultDictType.value = "";
  queryParams.value.dictType = undefined;
  dataList.value = [];
  total.value = 0;
  loading.value = true;
  listError.value = "";
  try {
    if (dictId == null || dictId === "") throw new Error("缺少字典类型编号");
    const [response, types] = await Promise.all([getType(dictId), getDictOptionselect()]);
    if (requestId !== typeRequestId) return;
    if (!response.data?.dictType || !Array.isArray(types.data)) throw new Error("字典类型数据格式异常");
    typeOptions.value = types.data;
    queryParams.value.dictType = response.data.dictType;
    defaultDictType.value = response.data.dictType;
    queryParams.value.pageNum = 1;
    await getList();
  } catch (error) {
    if (requestId === typeRequestId) {
      console.error("获取字典类型失败:", error);
      listError.value = "字典类型加载失败，请重试";
      loading.value = false;
    }
  }
}

/** 查询字典数据列表 */
async function getList() {
  if (!queryParams.value.dictType) return getTypes(route.params.dictId);
  const requestId = ++dataListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listData(queryParams.value);
    if (requestId !== dataListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("字典数据列表格式异常");
    dataList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === dataListRequestId) {
      console.error("获取字典数据列表失败:", error);
      listError.value = "字典数据列表加载失败，请重试";
    }
  } finally {
    if (requestId === dataListRequestId) loading.value = false;
  }
}
/** 取消按钮 */
function cancel() {
  open.value = false;
  reset();
}
/** 表单重置 */
function reset() {
  form.value = {
    dictCode: undefined,
    dictLabel: undefined,
    dictValue: undefined,
    cssClass: undefined,
    listClass: "default",
    dictSort: 0,
    status: "0",
    remark: undefined
  };
  proxy.resetForm("dataRef");
}
/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1;
  getList();
}
/** 返回按钮操作 */
function handleClose() {
  const obj = { path: "/system/dict" };
  proxy.$tab.closeOpenPage(obj);
}
/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm("queryRef");
  queryParams.value.dictType = defaultDictType.value;
  handleQuery();
}
/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加字典数据";
  form.value.dictType = queryParams.value.dictType;
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.dictCode);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 修改按钮操作 */
function handleUpdate(row) {
  reset();
  const dictCode = row.dictCode || ids.value;
  getData(dictCode).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改字典数据";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.dataRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.dataRef.validate().catch(() => false)) return;
    const editing = form.value.dictCode != null;
    if (editing) await updateData(form.value);
    else await addData(form.value);
    useDictStore().removeDict(form.value.dictType);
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
  const dictCodes = row.dictCode || ids.value;
  proxy.$modal.confirm('是否确认删除字典编码为"' + dictCodes + '"的数据项？').then(function() {
    return delData(dictCodes);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
    useDictStore().removeDict(queryParams.value.dictType);
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("system/dict/data/export", {
    ...queryParams.value
  }, `dict_data_${new Date().getTime()}.xlsx`);
}

watch(() => route.params.dictId, dictId => {
  if (dictId) getTypes(dictId);
}, { immediate: true });
onBeforeUnmount(() => {
  typeRequestId += 1;
  dataListRequestId += 1;
});
</script>
