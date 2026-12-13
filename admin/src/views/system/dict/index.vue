<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="数据字典" :count="loading || listError ? undefined : total" unit="个" description="点击类型标识查看对应的标签、键值和显示顺序。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="字典名称" prop="dictName">
            <el-input
               v-model="queryParams.dictName"
               placeholder="请输入字典名称"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="字典类型" prop="dictType">
            <el-input
               v-model="queryParams.dictType"
               placeholder="请输入字典类型"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select
               v-model="queryParams.status"
               placeholder="字典状态"
               clearable
               style="width: 240px"
            >
               <el-option
                  v-for="dict in sys_normal_disable"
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
               @click="handleExport"
               v-hasPermi="['system:dict:export']"
            >导出</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               icon="Refresh"
               @click="handleRefreshCache"
               v-hasPermi="['system:dict:remove']"
            >刷新缓存</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''" v-else v-loading="loading" :data="typeList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 36 : 46" align="center" />
         <el-table-column label="字典名称 / 类型" prop="dictName" min-width="140">
            <template #default="{ row }">
               <span class="record-main">{{ row.dictName }}</span>
               <router-link :to="'/system/dict-data/index/' + row.dictId" class="link-type">
                  {{ row.dictType }} <el-icon><ArrowRight /></el-icon>
               </router-link>
               <span class="record-note">
                  编号 {{ row.dictId }}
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
         <el-form ref="dictRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-form-item label="字典名称" prop="dictName">
               <el-input v-model="form.dictName" placeholder="请输入字典名称" />
            </el-form-item>
            <el-form-item label="字典类型" prop="dictType">
               <el-input v-model="form.dictType" placeholder="请输入字典类型" />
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

<script setup name="Dict">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import useDictStore from '@/store/modules/dict'
import { listType, getType, delType, addType, updateType, refreshCache } from "@/api/system/dict/type";

const compact = useMediaQuery('(max-width: 950px)');
const { proxy } = getCurrentInstance();
const { sys_normal_disable } = proxy.useDict("sys_normal_disable");

const typeList = ref([]);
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
let typeListRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    dictName: undefined,
    dictType: undefined,
    status: undefined
  },
  rules: {
    dictName: [{ required: true, message: "字典名称不能为空", trigger: "blur" }],
    dictType: [{ required: true, message: "字典类型不能为空", trigger: "blur" }]
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询字典类型列表 */
async function getList() {
  const requestId = ++typeListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listType(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== typeListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("字典类型列表数据格式异常");
    typeList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === typeListRequestId) {
      console.error("获取字典类型列表失败:", error);
      listError.value = "字典类型列表加载失败，请重试";
    }
  } finally {
    if (requestId === typeListRequestId) loading.value = false;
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
    dictId: undefined,
    dictName: undefined,
    dictType: undefined,
    status: "0",
    remark: undefined
  };
  proxy.resetForm("dictRef");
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
/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加字典类型";
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.dictId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 修改按钮操作 */
function handleUpdate(row) {
  reset();
  const dictId = row.dictId || ids.value;
  getType(dictId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改字典类型";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.dictRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.dictRef.validate().catch(() => false)) return;
    const editing = form.value.dictId != null;
    if (editing) await updateType(form.value);
    else await addType(form.value);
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
  const dictIds = row.dictId || ids.value;
  proxy.$modal.confirm('是否确认删除字典编号为"' + dictIds + '"的数据项？').then(function() {
    return delType(dictIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("system/dict/type/export", {
    ...queryParams.value
  }, `dict_${new Date().getTime()}.xlsx`);
}
/** 刷新缓存按钮操作 */
function handleRefreshCache() {
  refreshCache().then(() => {
    proxy.$modal.msgSuccess("刷新成功");
    useDictStore().cleanDict();
  });
}

getList();
onBeforeUnmount(() => {
  typeListRequestId += 1;
});
</script>
