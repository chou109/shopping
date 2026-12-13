<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="角色与权限" :count="loading || listError ? undefined : total" unit="个" description="维护角色菜单、数据范围和成员。平台内置管理员角色受保护。" />
      <el-form :model="queryParams" ref="queryRef" v-show="showSearch" :inline="true" label-width="68px">
         <el-form-item label="角色名称" prop="roleName">
            <el-input
               v-model="queryParams.roleName"
               placeholder="请输入角色名称"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="权限字符" prop="roleKey">
            <el-input
               v-model="queryParams.roleKey"
               placeholder="请输入权限字符"
               clearable
               style="width: 240px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select
               v-model="queryParams.status"
               placeholder="角色状态"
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
         <el-form-item label="创建时间" style="width: 308px">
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
               v-hasPermi="['system:role:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="success"
               plain
               icon="Edit"
               :disabled="single"
               @click="handleUpdate"
               v-hasPermi="['system:role:edit']"
            >修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="danger"
               plain
               icon="Delete"
               :disabled="multiple || deletingRoleIds.size > 0 || statusUpdatingIds.size > 0"
               :loading="deletingRoleIds.size > 0"
               @click="handleDelete"
               v-hasPermi="['system:role:remove']"
            >删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="warning"
               plain
               icon="Download"
               @click="handleExport"
               v-hasPermi="['system:role:export']"
            >导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>
      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default>
            <el-button link type="primary" :disabled="loading" @click="getList">重试</el-button>
         </template>
      </el-alert>

      <!-- 表格数据 -->
      <el-table v-else v-loading="loading || loadingEditor" :data="roleList" :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''" @selection-change="handleSelectionChange">
         <el-table-column type="selection" :selectable="row => row.roleId !== 1" width="38" align="center" />
         <el-table-column label="角色与权限字符" min-width="128">
            <template #default="{ row }">
               <b class="record-main">{{ row.roleName }}</b>
               <span class="record-note">#{{ row.roleId }} · {{ row.roleKey }}</span>
               <span v-if="compact" class="record-note">{{ scopeLabel(row.dataScope) }} · 顺序 {{ row.roleSort }}</span>
               <span v-if="compact" class="record-note">{{ parseTime(row.createTime) }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="数据范围" min-width="146">
            <template #default="{ row }">{{ scopeLabel(row.dataScope) }}</template>
         </el-table-column>
         <el-table-column v-if="!compact" label="顺序" prop="roleSort" width="68" align="center" />
         <el-table-column v-if="!compact" label="创建时间" prop="createTime" width="180">
            <template #default="{ row }">{{ parseTime(row.createTime) }}</template>
         </el-table-column>
         <el-table-column label="状态与操作" align="center" :width="compact ? 108 : 334">
            <template #default="{ row }">
               <span v-if="row.roleId === 1" class="record-note">内置角色 · 受保护</span>
               <div v-else class="record-actions">
                  <el-switch :model-value="row.status" active-value="0" inactive-value="1" inline-prompt active-text="启用" inactive-text="停用"
                     :aria-label="'启用角色 ' + row.roleName" :loading="statusUpdatingIds.has(row.roleId)"
                     :disabled="deletingRoleIds.has(row.roleId)" @change="v => handleStatusChange(row, v)" />
                  <el-button link type="primary" @click="handleUpdate(row)" v-hasPermi="['system:role:edit']">修改</el-button>
                  <el-button link type="primary" @click="handleDataScope(row)" v-hasPermi="['system:role:edit']">数据权限</el-button>
                  <el-button link type="primary" @click="handleAuthUser(row)" v-hasPermi="['system:role:edit']">分配用户</el-button>
                  <el-button link type="danger" @click="handleDelete(row)" :loading="deletingRoleIds.has(row.roleId)"
                     :disabled="deletingRoleIds.size > 0 || statusUpdatingIds.size > 0" v-hasPermi="['system:role:remove']">删除</el-button>
               </div>
            </template>
         </el-table-column>
      </el-table>

      <pagination
         v-show="total > 0"
         :total="total"
         v-model:page="queryParams.pageNum"
         v-model:limit="queryParams.pageSize"
         @pagination="getList"
      />

      <!-- 添加或修改角色配置对话框 -->
      <el-dialog :title="title" v-model="open" width="590px" append-to-body align-center destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
         <el-form ref="roleRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-form-item label="角色名称" prop="roleName">
               <el-input v-model="form.roleName" placeholder="请输入角色名称" />
            </el-form-item>
            <el-form-item prop="roleKey">
               <template #label>
                  <span>
                     <el-tooltip content="控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasRole('admin')`)" placement="top">
                        <el-icon><question-filled /></el-icon>
                     </el-tooltip>
                     权限字符
                  </span>
               </template>
               <el-input v-model="form.roleKey" placeholder="请输入权限字符" />
            </el-form-item>
            <el-form-item label="角色顺序" prop="roleSort">
               <el-input-number v-model="form.roleSort" controls-position="right" :min="0" />
            </el-form-item>
            <el-form-item label="状态">
               <el-radio-group v-model="form.status">
                  <el-radio
                     v-for="dict in sys_normal_disable"
                     :key="dict.value"
                     :value="dict.value"
                  >{{ dict.label }}</el-radio>
               </el-radio-group>
            </el-form-item>
            <el-form-item label="菜单权限">
               <el-checkbox v-model="menuExpand" @change="handleCheckedTreeExpand($event, 'menu')">展开/折叠</el-checkbox>
               <el-checkbox v-model="menuNodeAll" @change="handleCheckedTreeNodeAll($event, 'menu')">全选/全不选</el-checkbox>
               <el-checkbox v-model="form.menuCheckStrictly" @change="handleCheckedTreeConnect($event, 'menu')">父子联动</el-checkbox>
               <el-tree
                  class="tree-border"
                  :data="menuOptions"
                  show-checkbox
                  ref="menuRef"
                  node-key="id"
                  :check-strictly="!form.menuCheckStrictly"
                  empty-text="加载中，请稍候"
                  :props="{ label: 'label', children: 'children' }"
               ></el-tree>
            </el-form-item>
            <el-form-item label="备注">
               <el-input v-model="form.remark" type="textarea" placeholder="请输入内容"></el-input>
            </el-form-item>
         </el-form>
         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="saving" @click="submitForm">确 定</el-button>
               <el-button :disabled="saving" @click="cancel">取 消</el-button>
            </div>
         </template>
      </el-dialog>

      <!-- 分配角色数据权限对话框 -->
      <el-dialog :title="title" v-model="openDataScope" width="590px" append-to-body align-center destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
         <div class="scope-preview" role="status">
            <span>当前 · {{ scopeLabel(originalScope) }}</span>
            <strong>保存后 · {{ scopeLabel(form.dataScope) }}</strong>
         </div>
         <el-form :model="form" label-position="top" :disabled="saving">
            <el-form-item label="角色名称">
               <el-input v-model="form.roleName" :disabled="true" />
            </el-form-item>
            <el-form-item label="权限字符">
               <el-input v-model="form.roleKey" :disabled="true" />
            </el-form-item>
            <el-form-item label="权限范围">
               <el-select v-model="form.dataScope" @change="dataScopeSelectChange">
                  <el-option
                     v-for="item in dataScopeOptions"
                     :key="item.value"
                     :label="item.label"
                     :value="item.value"
                  ></el-option>
               </el-select>
            </el-form-item>
            <el-form-item label="数据权限" v-show="form.dataScope == 2">
               <el-checkbox v-model="deptExpand" @change="handleCheckedTreeExpand($event, 'dept')">展开/折叠</el-checkbox>
               <el-checkbox v-model="deptNodeAll" @change="handleCheckedTreeNodeAll($event, 'dept')">全选/全不选</el-checkbox>
               <el-checkbox v-model="form.deptCheckStrictly" @change="handleCheckedTreeConnect($event, 'dept')">父子联动</el-checkbox>
               <el-tree
                  class="tree-border"
                  :data="deptOptions"
                  show-checkbox
                  default-expand-all
                  ref="deptRef"
                  node-key="id"
                  :check-strictly="!form.deptCheckStrictly"
                  empty-text="加载中，请稍候"
                  :props="{ label: 'label', children: 'children' }"
               ></el-tree>
            </el-form-item>
         </el-form>
         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="saving" @click="submitDataScope">确 定</el-button>
               <el-button :disabled="saving" @click="cancelDataScope">取 消</el-button>
            </div>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="Role">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { addRole, changeRoleStatus, dataScope, delRole, getRole, listRole, updateRole, deptTreeSelect } from "@/api/system/role";
import { roleMenuTreeselect, treeselect as menuTreeselect } from "@/api/system/menu";

const router = useRouter();
const compact = useMediaQuery('(max-width: 850px)');
const { proxy } = getCurrentInstance();
const { sys_normal_disable } = proxy.useDict("sys_normal_disable");

const roleList = ref([]);
const loadingEditor = ref(false);
const saving = ref(false);
const originalScope = ref('');
const scopeLabel = key => dataScopeOptions.value.find(item => item.value === key)?.label || '未设置';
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
const menuOptions = ref([]);
const menuExpand = ref(false);
const menuNodeAll = ref(false);
const deptExpand = ref(true);
const deptNodeAll = ref(false);
const deptOptions = ref([]);
const openDataScope = ref(false);
const statusUpdatingIds = ref(new Set());
const deletingRoleIds = ref(new Set());
const menuRef = ref(null);
const deptRef = ref(null);
let roleListRequestId = 0;

/** 数据范围选项*/
const dataScopeOptions = ref([
  { value: "1", label: "全部数据权限" },
  { value: "2", label: "自定数据权限" },
  { value: "3", label: "本部门数据权限" },
  { value: "4", label: "本部门及以下数据权限" },
  { value: "5", label: "仅本人数据权限" }
]);

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    roleName: undefined,
    roleKey: undefined,
    status: undefined
  },
  rules: {
    roleName: [{ required: true, message: "角色名称不能为空", trigger: "blur" }],
    roleKey: [{ required: true, message: "权限字符不能为空", trigger: "blur" }],
    roleSort: [{ required: true, message: "角色顺序不能为空", trigger: "blur" }]
  },
});

const { queryParams, form, rules } = toRefs(data);

/** 查询角色列表 */
async function getList() {
  const requestId = ++roleListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listRole(proxy.addDateRange(queryParams.value, dateRange.value));
    if (requestId !== roleListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("角色列表数据格式异常");
    roleList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === roleListRequestId) {
      console.error("获取角色列表失败:", error);
      listError.value = "角色列表加载失败，请重试";
    }
  } finally {
    if (requestId === roleListRequestId) loading.value = false;
  }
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
/** 删除按钮操作 */
async function handleDelete(row) {
  if (deletingRoleIds.value.size > 0) return;
  const roleIds = row?.roleId != null ? [row.roleId] : [...ids.value];
  if (roleIds.length === 0 || roleIds.some(roleId => statusUpdatingIds.value.has(roleId))) return;
  deletingRoleIds.value = new Set(roleIds);
  try {
    await proxy.$modal.confirm('是否确认删除角色编号为"' + roleIds.join(",") + '"的数据项?');
    const response = await delRole(roleIds);
    if (response.code !== 200) throw new Error(response.msg || "删除失败");
    await getList();
    proxy.$modal.msgSuccess("删除成功");
  } catch (error) {
    if (error !== "cancel" && error !== "close") console.error("删除角色失败:", error);
  } finally {
    deletingRoleIds.value = new Set();
  }
}
/** 导出按钮操作 */
function handleExport() {
  proxy.download("system/role/export", {
    ...queryParams.value,
  }, `role_${new Date().getTime()}.xlsx`);
}
/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.roleId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}
/** 角色状态修改 */
async function handleStatusChange(row, requestedStatus) {
  if (statusUpdatingIds.value.has(row.roleId) || deletingRoleIds.value.has(row.roleId)) return;
  const text = requestedStatus === "0" ? "启用" : "停用";
  statusUpdatingIds.value = new Set([...statusUpdatingIds.value, row.roleId]);
  try {
    await proxy.$modal.confirm(`确认${text}角色“${row.roleName}”吗？变更会影响已分配该角色的账号。`);
    const response = await changeRoleStatus(row.roleId, requestedStatus);
    if (response.code !== 200) throw new Error(response.msg || `${text}失败`);
    row.status = requestedStatus;
    if (queryParams.value.status) await getList();
    proxy.$modal.msgSuccess(text + "成功");
  } catch (error) {
    if (error !== "cancel" && error !== "close") console.error(`${text}角色失败:`, error);
  } finally {
    const pendingIds = new Set(statusUpdatingIds.value);
    pendingIds.delete(row.roleId);
    statusUpdatingIds.value = pendingIds;
  }
}
/** 更多操作 */
function handleCommand(command, row) {
  switch (command) {
    case "handleDataScope":
      handleDataScope(row);
      break;
    case "handleAuthUser":
      handleAuthUser(row);
      break;
    default:
      break;
  }
}
/** 分配用户 */
function handleAuthUser(row) {
  router.push("/system/role-auth/user/" + row.roleId);
}
/** 所有部门节点数据 */
function getDeptAllCheckedKeys() {
  // 目前被选中的部门节点
  let checkedKeys = deptRef.value.getCheckedKeys();
  // 半选中的部门节点
  let halfCheckedKeys = deptRef.value.getHalfCheckedKeys();
  checkedKeys.unshift.apply(checkedKeys, halfCheckedKeys);
  return checkedKeys;
}
/** 重置新增的表单以及其他数据  */
function reset() {
  if (menuRef.value != undefined) {
    menuRef.value.setCheckedKeys([]);
  }
  menuExpand.value = false;
  menuNodeAll.value = false;
  deptExpand.value = true;
  deptNodeAll.value = false;
  form.value = {
    roleId: undefined,
    roleName: undefined,
    roleKey: undefined,
    roleSort: 0,
    status: "0",
    menuIds: [],
    deptIds: [],
    menuCheckStrictly: true,
    deptCheckStrictly: true,
    remark: undefined
  };
  proxy.resetForm("roleRef");
}
async function handleAdd() {
  if (loadingEditor.value) return;
  loadingEditor.value = true;
  try {
    reset();
    menuOptions.value = (await menuTreeselect()).data;
    title.value = "添加角色";
    open.value = true;
  } catch {
    proxy.$modal.msgError("菜单读取失败，请重试");
  } finally {
    loadingEditor.value = false;
  }
}

function handleUpdate(row) {
  return openEditor(row.roleId || ids.value[0], false);
}

function handleDataScope(row) {
  return openEditor(row.roleId, true);
}

async function openEditor(roleId, scope) {
  if (loadingEditor.value || !roleId || roleId === 1) return;
  loadingEditor.value = true;
  reset();
  try {
    const [role, tree] = await Promise.all([getRole(roleId), scope ? deptTreeSelect(roleId) : roleMenuTreeselect(roleId)]);
    const options = scope ? tree.depts : tree.menus;
    if (!role.data || !Array.isArray(options) || !Array.isArray(tree.checkedKeys)) throw new Error();
    form.value = role.data;
    originalScope.value = role.data.dataScope;
    form.value.roleSort = Number(form.value.roleSort);
    if (scope) deptOptions.value = options;
    else menuOptions.value = options;
    title.value = scope ? "分配数据权限" : "修改角色";
    const dialog = scope ? openDataScope : open;
    dialog.value = true;
    await nextTick();
    if (scope) deptRef.value?.setCheckedKeys(tree.checkedKeys);
    else tree.checkedKeys.forEach(key => menuRef.value?.setChecked(key, true, false));
  } catch {
    openDataScope.value = open.value = false;
    proxy.$modal.msgError("角色或权限读取失败，请重试");
  } finally {
    loadingEditor.value = false;
  }
}

/** 树权限（展开/折叠）*/
function handleCheckedTreeExpand(value, type) {
  if (type == "menu") {
    let treeList = menuOptions.value;
    for (let i = 0; i < treeList.length; i++) {
      menuRef.value.store.nodesMap[treeList[i].id].expanded = value;
    }
  } else if (type == "dept") {
    let treeList = deptOptions.value;
    for (let i = 0; i < treeList.length; i++) {
      deptRef.value.store.nodesMap[treeList[i].id].expanded = value;
    }
  }
}
/** 树权限（全选/全不选） */
function handleCheckedTreeNodeAll(value, type) {
  if (type == "menu") {
    menuRef.value.setCheckedNodes(value ? menuOptions.value : []);
  } else if (type == "dept") {
    deptRef.value.setCheckedNodes(value ? deptOptions.value : []);
  }
}
/** 树权限（父子联动） */
function handleCheckedTreeConnect(value, type) {
  if (type == "menu") {
    form.value.menuCheckStrictly = value ? true : false;
  } else if (type == "dept") {
    form.value.deptCheckStrictly = value ? true : false;
  }
}
/** 所有菜单节点数据 */
function getMenuAllCheckedKeys() {
  // 目前被选中的菜单节点
  let checkedKeys = menuRef.value.getCheckedKeys();
  // 半选中的菜单节点
  let halfCheckedKeys = menuRef.value.getHalfCheckedKeys();
  checkedKeys.unshift.apply(checkedKeys, halfCheckedKeys);
  return checkedKeys;
}
/** 提交按钮 */
async function submitForm() {
  if (saving.value || loadingEditor.value || !menuRef.value) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.roleRef.validate().catch(() => false)) return;
    form.value.menuIds = getMenuAllCheckedKeys();
    if (form.value.roleId != null) await updateRole(form.value);
    else await addRole(form.value);
    proxy.$modal.msgSuccess(form.value.roleId != null ? "修改成功" : "新增成功");
    open.value = false;
    await getList();
  } catch {
    // 请求层提示错误，保留当前勾选。
  } finally {
    saving.value = false;
  }
}
/** 取消按钮 */
function cancel() {
  open.value = false;
  reset();
}
/** 选择角色权限范围触发 */
function dataScopeSelectChange(value) {
  if (value !== "2") {
    deptRef.value.setCheckedKeys([]);
  }
}
async function submitDataScope() {
  if (saving.value || !form.value.roleId || !deptRef.value) return;
  saving.value = true;
  try {
    form.value.deptIds = form.value.dataScope === "2" ? getDeptAllCheckedKeys() : [];
    await dataScope(form.value);
    proxy.$modal.msgSuccess("数据权限已更新");
    openDataScope.value = false;
    await getList();
  } catch {
    // 保留数据范围和部门选择。
  } finally {
    saving.value = false;
  }
}

function cancelDataScope() {
  openDataScope.value = false;
  reset();
}

getList();
onBeforeUnmount(() => {
  roleListRequestId += 1;
});
</script>

<style scoped>
.scope-preview { display: grid; gap: 8px; margin-bottom: 16px; padding: 14px; border-radius: 12px; background: var(--shop-accent-soft); color: var(--shop-accent-strong); }
.scope-preview span { color: var(--shop-muted); }
.el-tree { max-height: 36dvh; width: 100%; overflow: auto; overscroll-behavior: contain; }
@media (max-width: 850px) {
  .record-actions { flex-direction: column; }
  .record-actions .el-button { font-size: 13px; min-height: 30px; }
}
</style>
