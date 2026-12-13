<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="菜单与权限标识" :count="loading || listError ? undefined : total" unit="个" description="展开目录查看页面和按钮。隐藏只影响侧栏，停用会影响角色权限。" />
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
         <el-form-item label="菜单名称" prop="menuName">
            <el-input
               v-model="queryParams.menuName"
               placeholder="请输入菜单名称"
               clearable
               style="width: 200px"
               @keyup.enter="handleQuery"
            />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="菜单状态" clearable style="width: 200px">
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
               v-hasPermi="['system:menu:add']"
            >新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button
               type="default"
               icon="Sort"
               @click="toggleExpandAll"
            >{{ isExpandAll ? '全部折叠' : '全部展开' }}</el-button>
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
         :data="menuList"
         row-key="menuId"
         :default-expand-all="isExpandAll"
         :indent="compact ? 8 : 18"
         :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
         <el-table-column prop="menuName" label="菜单与权限" min-width="172">
            <template #default="{ row }">
               <svg-icon v-if="row.icon && row.icon !== '#'" :icon-class="row.icon" />
               <b> {{ row.menuName }}</b>
               <span class="record-note">
                  {{ menuTypes[row.menuType] }} · 排序 {{ row.orderNum }}
                  <span v-if="row.status === '1'" class="record-signal"> · 停用</span>
                  <span v-else-if="row.menuType !== 'F' && row.visible === '1'"> · 已隐藏</span>
               </span>
               <span v-if="compact" class="record-note">{{ row.perms || row.component || row.path }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="权限标识 / 组件路径" min-width="168">
            <template #default="{ row }">
               <span class="record-main">{{ row.perms || row.path || '—' }}</span>
               <span class="record-note">{{ row.component }}</span>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" prop="status" label="状态" width="90">
            <template #default="{ row }">
               <dict-tag :options="sys_normal_disable" :value="row.status" />
            </template>
         </el-table-column>
         <el-table-column v-if="!compact" label="创建时间" align="center" prop="createTime" width="126">
            <template #default="{ row }">{{ parseTime(row.createTime) || '—' }}</template>
         </el-table-column>
         <el-table-column label="操作" align="center" :width="compact ? 84 : 226">
            <template #default="scope">
               <div class="record-actions">
                  <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:menu:edit']">修改</el-button>
                  <el-button v-if="scope.row.menuType !== 'F'" link type="primary" icon="Plus" @click="handleAdd(scope.row)" v-hasPermi="['system:menu:add']">新增</el-button>
                  <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:menu:remove']">删除</el-button>
               </div>
            </template>
         </el-table-column>
      </el-table>

      <!-- 添加或修改菜单对话框 -->
      <el-dialog :title="title" v-model="open" width="680px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
         <el-form ref="menuRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
            <el-row :gutter="16">
               <el-col :span="24">
                  <el-form-item label="上级菜单">
                     <el-alert v-if="menuOptionsError" :title="menuOptionsError" type="error" :closable="false" show-icon>
                        <template #default>
                           <el-button link type="primary" :disabled="menuOptionsLoading" @click="getTreeselect">重试</el-button>
                        </template>
                     </el-alert>
                     <el-tree-select
                        v-model="form.parentId"
                        :data="parentOptions" filterable
                        :loading="menuOptionsLoading"
                        :disabled="menuOptionsLoading || Boolean(menuOptionsError)"
                        :props="{ value: 'menuId', label: 'menuName', children: 'children' }"
                        value-key="menuId"
                        placeholder="选择上级菜单"
                        check-strictly
                     />
                  </el-form-item>
               </el-col>
               <el-col :span="24">
                  <el-form-item label="菜单类型" prop="menuType">
                     <el-radio-group v-model="form.menuType">
                        <el-radio value="M">目录</el-radio>
                        <el-radio value="C">菜单</el-radio>
                        <el-radio value="F">按钮</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="24" v-if="form.menuType != 'F'">
                  <el-form-item label="菜单图标" prop="icon">
                     <el-popover
                        placement="bottom-start"
                        ref="iconPopover"
                        width="min(540px, calc(100vw - 32px))"
                        trigger="click"
                        @show="iconSelectRef?.reset()"
                     >
                        <template #reference>
                           <el-input v-model="form.icon" placeholder="点击选择图标" @keydown.enter.prevent="$event.target.click()" readonly>
                              <template #prefix>
                                 <svg-icon
                                    v-if="form.icon"
                                    :icon-class="form.icon"
                                    class="el-input__icon"
                                    style="height: 32px;width: 16px;"
                                 />
                                 <el-icon v-else style="height: 32px;width: 16px;"><search /></el-icon>
                              </template>
                           </el-input>
                        </template>
                        <icon-select ref="iconSelectRef" @selected="selected" />
                     </el-popover>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="菜单名称" prop="menuName">
                     <el-input v-model="form.menuName" placeholder="请输入菜单名称" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="显示排序" prop="orderNum">
                     <el-input-number v-model="form.orderNum" controls-position="right" :min="0" />
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType != 'F'">
                  <el-form-item>
                     <template #label>
                        <span>
                           <el-tooltip content="选择是外链则路由地址需要以`http(s)://`开头" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>是否外链
                        </span>
                     </template>
                     <el-radio-group v-model="form.isFrame">
                        <el-radio value="0">是</el-radio>
                        <el-radio value="1">否</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType != 'F'">
                  <el-form-item prop="path">
                     <template #label>
                        <span>
                           <el-tooltip content="访问的路由地址，如：`user`，如外网地址需内链访问则以`http(s)://`开头" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           路由地址
                        </span>
                     </template>
                     <el-input v-model="form.path" placeholder="请输入路由地址" />
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType == 'C'">
                  <el-form-item prop="component">
                     <template #label>
                        <span>
                           <el-tooltip content="访问的组件路径，如：`system/user/index`，默认在`views`目录下" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           组件路径
                        </span>
                     </template>
                     <el-input v-model="form.component" placeholder="请输入组件路径" >
                        <template #prepend>src/views/</template>
                     </el-input>
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType != 'M'">
                  <el-form-item>
                     <el-input v-model="form.perms" placeholder="请输入权限标识" maxlength="100" />
                     <template #label>
                        <span>
                           <el-tooltip content="控制器中定义的权限字符，如：@PreAuthorize(`@ss.hasPermi('system:user:list')`)" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           权限字符
                        </span>
                     </template>
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType == 'C'">
                  <el-form-item>
                     <el-input v-model="form.query" placeholder="请输入路由参数" maxlength="255" />
                     <template #label>
                        <span>
                           <el-tooltip content='访问路由的默认传递参数，如：`{"id": 1, "name": "ry"}`' placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           路由参数
                        </span>
                     </template>
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType == 'C'">
                  <el-form-item>
                     <template #label>
                        <span>
                           <el-tooltip content="选择是则会被`keep-alive`缓存，需要匹配组件的`name`和地址保持一致" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           是否缓存
                        </span>
                     </template>
                     <el-radio-group v-model="form.isCache">
                        <el-radio value="0">缓存</el-radio>
                        <el-radio value="1">不缓存</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="12" v-if="form.menuType != 'F'">
                  <el-form-item>
                     <template #label>
                        <span>
                           <el-tooltip content="选择隐藏则路由将不会出现在侧边栏，但仍然可以访问" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           显示状态
                        </span>
                     </template>
                     <el-radio-group v-model="form.visible">
                        <el-radio
                           v-for="dict in sys_show_hide"
                           :key="dict.value"
                           :value="dict.value"
                        >{{ dict.label }}</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item>
                     <template #label>
                        <span>
                           <el-tooltip content="选择停用后，不再向角色授予该菜单或按钮权限" placement="top">
                              <el-icon><question-filled /></el-icon>
                           </el-tooltip>
                           菜单状态
                        </span>
                     </template>
                     <el-radio-group v-model="form.status">
                        <el-radio
                           v-for="dict in sys_normal_disable"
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
               <el-button type="primary" :disabled="menuOptionsLoading || Boolean(menuOptionsError)" :loading="saving" @click="submitForm">保存</el-button>
               <el-button :disabled="saving" @click="cancel">取消</el-button>
            </div>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="Menu">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { addMenu, delMenu, getMenu, listMenu, updateMenu } from "@/api/system/menu";
import SvgIcon from "@/components/SvgIcon";
import IconSelect from "@/components/IconSelect";

const compact = useMediaQuery('(max-width: 1040px)');
const { proxy } = getCurrentInstance();
const { sys_show_hide, sys_normal_disable } = proxy.useDict("sys_show_hide", "sys_normal_disable");

const menuList = ref([]);
const total = ref(0);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const title = ref("");
const menuOptions = ref([]);
const menuOptionsLoading = ref(false);
const menuOptionsError = ref("");
const isExpandAll = ref(false);
const refreshTable = ref(true);
const menuTypes = { M: '目录', C: '页面', F: '按钮' };
const iconPopover = ref(null);
const iconSelectRef = ref(null);
let menuListRequestId = 0;
let menuOptionsRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    menuName: undefined,
    status: undefined
  },
  rules: {
    menuName: [{ required: true, message: "菜单名称不能为空", trigger: "blur" }],
    orderNum: [{ required: true, message: "菜单顺序不能为空", trigger: "blur" }],
    path: [{ required: true, message: "路由地址不能为空", trigger: "blur" }]
  },
});

const { queryParams, form, rules } = toRefs(data);

// 上级不能是按钮、当前菜单或其下级。
const parentOptions = computed(() => {
  const eligible = items => items
    .filter(item => item.menuType !== 'F' && item.menuId !== form.value.menuId)
    .map(item => item.children ? { ...item, children: eligible(item.children) } : item);
  return eligible(menuOptions.value);
});

/** 查询菜单列表 */
async function getList() {
  const requestId = ++menuListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listMenu(queryParams.value);
    if (requestId !== menuListRequestId) return;
    if (!Array.isArray(response.data)) throw new Error("菜单列表数据格式异常");
    total.value = response.data.length;
    menuList.value = proxy.handleTree(response.data, "menuId");
  } catch (error) {
    if (requestId === menuListRequestId) {
      console.error("获取菜单列表失败:", error);
      listError.value = "菜单列表加载失败，请重试";
    }
  } finally {
    if (requestId === menuListRequestId) loading.value = false;
  }
}
/** 查询菜单下拉树结构 */
async function getTreeselect() {
  const requestId = ++menuOptionsRequestId;
  menuOptionsLoading.value = true;
  menuOptionsError.value = "";
  menuOptions.value = [];
  try {
    const response = await listMenu();
    if (requestId !== menuOptionsRequestId) return;
    if (!Array.isArray(response.data)) throw new Error("菜单选项数据格式异常");
    const menu = { menuId: 0, menuName: "主类目", children: [] };
    menu.children = proxy.handleTree(response.data, "menuId");
    menuOptions.value.push(menu);
  } catch (error) {
    if (requestId === menuOptionsRequestId) {
      console.error("获取上级菜单选项失败:", error);
      menuOptionsError.value = "上级菜单加载失败，请重试";
    }
  } finally {
    if (requestId === menuOptionsRequestId) menuOptionsLoading.value = false;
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
    menuId: undefined,
    parentId: 0,
    menuName: undefined,
    icon: undefined,
    menuType: "M",
    orderNum: undefined,
    isFrame: "1",
    isCache: "0",
    visible: "0",
    status: "0"
  };
  proxy.resetForm("menuRef");
}
function selected(name) {
  form.value.icon = name;
  iconPopover.value?.hide();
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
  reset();
  getTreeselect();
  if (row != null && row.menuId) {
    form.value.parentId = row.menuId;
  } else {
    form.value.parentId = 0;
  }
  open.value = true;
  title.value = "添加菜单";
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
async function handleUpdate(row) {
  reset();
  await getTreeselect();
  getMenu(row.menuId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改菜单";
  });
}
/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || menuOptionsLoading.value || menuOptionsError.value || !proxy.$refs.menuRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.menuRef.validate().catch(() => false)) return;
    const editing = form.value.menuId != null;
    if (editing) await updateMenu(form.value);
    else await addMenu(form.value);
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
  proxy.$modal.confirm('是否确认删除名称为"' + row.menuName + '"的数据项?').then(function() {
    return delMenu(row.menuId);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => {});
}

getList();
onBeforeUnmount(() => {
  menuListRequestId += 1;
  menuOptionsRequestId += 1;
});
</script>
