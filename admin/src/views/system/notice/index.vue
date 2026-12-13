<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="通知与公告" :count="loading || listError ? undefined : total" unit="个" description="按标题、创建人或类型查找。关闭的内容可继续编辑与预览。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
         <el-form-item label="公告标题" prop="noticeTitle">
            <el-input
               v-model="queryParams.noticeTitle"
               placeholder="请输入公告标题"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="操作人员" prop="createBy">
            <el-input
               v-model="queryParams.createBy"
               placeholder="请输入操作人员"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="类型" prop="noticeType">
            <el-select v-model="queryParams.noticeType" placeholder="公告类型" clearable style="width: 200px">
               <el-option
                  v-for="dict in sys_notice_type"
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
               v-hasPermi="['system:notice:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               plain
               icon="Edit"
               :disabled="loading || Boolean(listError) || single"
               @click="handleUpdate"
               v-hasPermi="['system:notice:edit']"
            >修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="loading || Boolean(listError) || multiple"
               @click="handleDelete"
               v-hasPermi="['system:notice:remove']"
            >删除</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''" v-else v-loading="loading" :data="noticeList" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :width="compact ? 36 : 46" align="center" />
         <el-table-column label="标题 / 创建人" prop="noticeTitle" min-width="140">
            <template #default="{ row }">
               <span class="record-main">{{ row.noticeTitle }}</span>
               <span class="record-note">编号 {{ row.noticeId }} · {{ row.createBy || '—' }}</span>
               <template v-if="compact">
                  <span class="record-note">{{ parseTime(row.createTime, '{y}-{m}-{d}') }}</span>
                  <span class="record-note">{{ row.noticeType === '1' ? '通知' : '公告' }} · {{ row.status === '1' ? '已关闭' : '正常' }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="类型" prop="noticeType" width="92">
            <template #default="{ row }"><dict-tag :options="sys_notice_type" :value="row.noticeType" /></template>
         </el-table-column>
         <el-table-column v-if="!compact" label="状态" prop="status" width="92">
            <template #default="{ row }"><dict-tag :options="sys_notice_status" :value="row.status" /></template>
         </el-table-column>
         <el-table-column v-if="!compact" label="创建时间" prop="createTime" width="134">
            <template #default="{ row }">{{ parseTime(row.createTime) || '—' }}</template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 84 : 156">
            <template #default="scope">
               <div class="record-actions">
                  <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:notice:edit']">修改</el-button>
                  <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:notice:remove']" >删除</el-button>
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

      <!-- 添加或修改公告对话框 -->
      <el-dialog :title="title" v-model="open" width="780px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
         <el-form ref="noticeRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-row :gutter="16">
               <el-col :span="12">
                  <el-form-item label="公告标题" prop="noticeTitle">
                     <el-input v-model="form.noticeTitle" placeholder="请输入公告标题" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="公告类型" prop="noticeType">
                     <el-select v-model="form.noticeType" placeholder="请选择">
                        <el-option
                           v-for="dict in sys_notice_type"
                           :key="dict.value"
                           :label="dict.label"
                           :value="dict.value"
                        ></el-option>
                     </el-select>
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item label="状态">
                     <el-radio-group v-model="form.status">
                        <el-radio
                           v-for="dict in sys_notice_status"
                           :key="dict.value"
                           :value="dict.value"
                        >{{ dict.label }}</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item label="内容">
                     <!-- <el-input
                        :rows="6"
                        type="textarea"
                        placeholder="请输入内容"
                        v-model="form.noticeContent"
                     /> -->
                     <div class="notice-editor" :class="{ previewing }">
                        <el-button text type="primary" :aria-pressed="previewing" @click="previewing = !previewing">
                           {{ previewing ? '继续编辑' : '预览正文' }}
                        </el-button>
                        <Editor v-if="previewing" :model-value="form.noticeContent" read-only :min-height="192" />
                        <Editor v-else v-model="form.noticeContent" :min-height="192" />
                     </div>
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
   </div>
</template>

<script setup name="Notice">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listNotice, getNotice, delNotice, addNotice, updateNotice } from "@/api/system/notice";
import Editor from "@/components/Editor";

const compact = useMediaQuery('(max-width: 950px)');
const { proxy } = getCurrentInstance();
const { sys_notice_status, sys_notice_type } = proxy.useDict("sys_notice_status", "sys_notice_type");

const noticeList = ref([]);
const previewing = ref(false);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
let noticeListRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    noticeTitle: undefined,
    createBy: undefined,
    noticeType: undefined
  },
  rules: {
    noticeTitle: [{ required: true, message: "公告标题不能为空", trigger: "blur" }],
    noticeType: [{ required: true, message: "公告类型不能为空", trigger: "change" }]
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询公告列表 */
async function getList() {
  const requestId = ++noticeListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listNotice(queryParams.value);
    if (requestId !== noticeListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("公告列表数据格式异常");
    noticeList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === noticeListRequestId) {
      console.error("获取公告列表失败:", error);
      listError.value = "公告列表加载失败，请重试";
    }
  } finally {
    if (requestId === noticeListRequestId) loading.value = false;
  }
}
/** 取消按钮 */
function cancel() {
  open.value = false;
  reset();
}
/** 表单重置 */
function reset() {
  previewing.value = false;
  form.value = {
    noticeId: undefined,
    noticeTitle: undefined,
    noticeType: undefined,
    noticeContent: undefined,
    status: "0"
  };
  proxy.resetForm("noticeRef");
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
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.noticeId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加公告";
}
/**修改按钮操作 */
function handleUpdate(row) {
  reset();
  const noticeId = row.noticeId || ids.value;
  getNotice(noticeId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改公告";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.noticeRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.noticeRef.validate().catch(() => false)) return;
    const editing = form.value.noticeId != null;
    if (editing) await updateNotice(form.value);
    else await addNotice(form.value);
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
  const noticeIds = row.noticeId || ids.value
  proxy.$modal.confirm('是否确认删除公告编号为"' + noticeIds + '"的数据项？').then(function() {
    return delNotice(noticeIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  noticeListRequestId += 1;
});
</script>

<style scoped>
.notice-editor { width: 100%; min-width: 0; }
.notice-editor > .el-button { margin: 0 0 6px auto; display: flex; }
.notice-editor :deep(.ql-toolbar) { border-radius: 10px 10px 0 0; background: var(--shop-page); }
.notice-editor :deep(.ql-container) { border-radius: 0 0 10px 10px; font-size: 15px; }
.notice-editor.previewing :deep(.ql-toolbar) { display: none; }
.notice-editor.previewing :deep(.ql-container) { border: 1px solid var(--shop-line); border-radius: 10px; }
@media (max-width: 560px) {
   .notice-editor :deep(.ql-toolbar .ql-formats) { margin-right: 4px; }
   .notice-editor :deep(.ql-toolbar button) { width: 32px; height: 32px; }
   .notice-editor :deep(.ql-tooltip) { left: 0 !important; white-space: normal; max-width: 100%; }
}
</style>
