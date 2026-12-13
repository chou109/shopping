<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="组织与部门" :count="loading || listError ? undefined : total" unit="个" description="按层级维护部门、负责人和显示顺序。点击部门行中的新增可直接添加下级。"><RouterLink to="/system/post">管理岗位 →</RouterLink></WorkspaceHeading>
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
         <el-form-item label="部门名称" prop="deptName">
            <el-input
               v-model="queryParams.deptName"
               placeholder="请输入部门名称"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="部门状态" clearable style="width: 200px">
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
               @click="handleAdd"
               v-hasPermi="['system:dept:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="info"
               plain
               icon="Sort"
               @click="toggleExpandAll"
            >展开/折叠</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <el-table :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''"
         v-if="refreshTable && !listError"
         v-loading="loading"
         :data="deptList"
         row-key="deptId"
         :default-expand-all="isExpandAll"
         :indent="compact ? 8 : 18"
         :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
         <el-table-column label="部门与负责人" prop="deptName" min-width="156">
            <template #default="{ row }">
               <b>{{ row.deptName }}</b>
               <span class="record-note">{{ row.leader || '未设置负责人' }} · #{{ row.deptId }}</span>
               <template v-if="compact">
                  <span class="record-note">顺序 {{ row.orderNum }} · {{ parseTime(row.createTime) }}</span>
                  <dict-tag :options="sys_normal_disable" :value="row.status" />
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="排序" prop="orderNum" width="76" />
         <el-table-column v-if="!compact" label="状态" width="88">
            <template #default="{ row }"><dict-tag :options="sys_normal_disable" :value="row.status" /></template>
         </el-table-column>
         <el-table-column v-if="!compact" label="创建时间" prop="createTime" width="178" />
         <el-table-column label="操作" align="center" :width="compact ? 84 : 235">
            <template #default="scope">
               <div class="record-actions">
                  <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:dept:edit']">修改</el-button>
                  <el-button link type="primary" icon="Plus" @click="handleAdd(scope.row)" v-hasPermi="['system:dept:add']">新增</el-button>
                  <el-button v-if="scope.row.parentId != 0" link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:dept:remove']">删除</el-button>
               </div>
            </template>
         </el-table-column>
      </el-table>

      <!-- 添加或修改部门对话框 -->
      <el-dialog :title="title" v-model="open" width="600px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
         <el-form ref="deptRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-row>
               <el-col :span="24" v-if="form.parentId !== 0">
                  <el-form-item label="上级部门" prop="parentId">
                     <el-tree-select
                        v-model="form.parentId"
                        :data="deptOptions"
                        :props="{ value: 'deptId', label: 'deptName', children: 'children' }"
                        value-key="deptId"
                        placeholder="选择上级部门" filterable
                        check-strictly
                     />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="部门名称" prop="deptName">
                     <el-input v-model="form.deptName" placeholder="请输入部门名称" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="显示排序" prop="orderNum">
                     <el-input-number v-model="form.orderNum" controls-position="right" :min="0" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="负责人" prop="leader">
                     <el-input v-model="form.leader" placeholder="请输入负责人" maxlength="20" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="联系电话" prop="phone">
                     <el-input v-model="form.phone" placeholder="请输入联系电话" maxlength="11" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="邮箱" prop="email">
                     <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="50" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="部门状态">
                     <el-radio-group v-model="form.status">
                        <el-radio
                           v-for="dict in sys_normal_disable"
                           :key="dict.value"
                           :label="dict.value"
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
   </div>
</template>

<script setup name="Dept">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listDept, getDept, delDept, addDept, updateDept, listDeptExcludeChild } from "@/api/system/dept";

const compact = useMediaQuery('(max-width: 950px)');
const { proxy } = getCurrentInstance();
const { sys_normal_disable } = proxy.useDict("sys_normal_disable");

const deptList = ref([]);
const total = ref(0);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const title = ref("");
const deptOptions = ref([]);
const isExpandAll = ref(true);
const refreshTable = ref(true);
let deptListRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    deptName: undefined,
    status: undefined
  },
  rules: {
    parentId: [{ required: true, message: "上级部门不能为空", trigger: "blur" }],
    deptName: [{ required: true, message: "部门名称不能为空", trigger: "blur" }],
    orderNum: [{ required: true, message: "显示排序不能为空", trigger: "blur" }],
    email: [{ type: "email", message: "请输入正确的邮箱地址", trigger: ["blur", "change"] }],
    phone: [{ pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/, message: "请输入正确的手机号码", trigger: "blur" }]
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询部门列表 */
async function getList() {
  const requestId = ++deptListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listDept(queryParams.value);
    if (requestId !== deptListRequestId) return;
    if (!Array.isArray(response.data)) throw new Error("部门列表数据格式异常");
    total.value = response.data.length;
    deptList.value = proxy.handleTree(response.data, "deptId");
  } catch (error) {
    if (requestId === deptListRequestId) {
      console.error("获取部门列表失败:", error);
      listError.value = "部门列表加载失败，请重试";
    }
  } finally {
    if (requestId === deptListRequestId) loading.value = false;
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
    deptId: undefined,
    parentId: undefined,
    deptName: undefined,
    orderNum: 0,
    leader: undefined,
    phone: undefined,
    email: undefined,
    status: "0"
  };
  proxy.resetForm("deptRef");
}
/** 搜索按钮操作 */
function handleQuery() {
  getList();
}
/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm("queryRef");
  handleQuery();
}
/** 新增按钮操作 */
function handleAdd(row) {
  openDepartment(row, false);
}

async function openDepartment(row, editing) {
  if (loading.value) return;
  reset();
  loading.value = true;
  try {
    const [tree, detail] = await Promise.all(editing
      ? [listDeptExcludeChild(row.deptId), getDept(row.deptId)]
      : [listDept(), null]);
    deptOptions.value = proxy.handleTree(tree.data, "deptId");
    if (editing) form.value = detail.data;
    else form.value.parentId = row?.deptId;
    title.value = editing ? "修改部门" : "添加部门";
    open.value = true;
  } catch {
    proxy.$modal.msgError("部门资料加载失败，请重试");
  } finally {
    loading.value = false;
  }
}
/** 展开/折叠操作 */
function toggleExpandAll() {
  refreshTable.value = false;
  isExpandAll.value = !isExpandAll.value;
  nextTick(() => {
    refreshTable.value = true;
  });
}
/** 修改按钮操作 */
function handleUpdate(row) {
  openDepartment(row, true);
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.deptRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.deptRef.validate().catch(() => false)) return;
    const editing = form.value.deptId != null;
    if (editing) await updateDept(form.value);
    else await addDept(form.value);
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
  proxy.$modal.confirm('是否确认删除名称为"' + row.deptName + '"的数据项?').then(function() {
    return delDept(row.deptId);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  deptListRequestId += 1;
});
</script>
