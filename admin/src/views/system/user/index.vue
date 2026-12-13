<template>
   <div class="app-container directory-page">
      <WorkspaceHeading title="账号管理" :count="loading || listError ? undefined : total" unit="个"
         description="入口由启用中的角色决定。停用账号后，该账号无法登录。">
         <RouterLink to="/platform/shops">店铺与商家绑定 →</RouterLink>
      </WorkspaceHeading>
      <nav class="workspace-filter" aria-label="账号入口">
         <button v-for="(label, key) in filters" :key="key" type="button" :aria-pressed="queryParams.workspace === key"
            @click="queryParams.workspace = key; handleQuery()">{{ label }}</button>
      </nav>
      <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
         <el-form-item label="用户名称" prop="userName">
            <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 240px"
               @keyup.enter="handleQuery" />
         </el-form-item>
         <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="queryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 240px"
               @keyup.enter="handleQuery" />
         </el-form-item>
         <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="用户状态" clearable style="width: 240px">
               <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label"
                  :value="dict.value" />
            </el-select>
         </el-form-item>
         <el-form-item label="部门" prop="deptId">
            <el-tree-select v-model="queryParams.deptId" :data="deptOptions" node-key="id" check-strictly filterable clearable
               placeholder="搜索部门" @change="handleQuery" />
         </el-form-item>
         <el-form-item label="创建时间">
            <el-date-picker v-model="dateRange" value-format="YYYY-MM-DD" type="daterange" range-separator="-"
               start-placeholder="开始日期" end-placeholder="结束日期"></el-date-picker>
         </el-form-item>
         <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
         </el-form-item>
      </el-form>

      <el-alert v-if="departmentError" title="部门读取失败" type="warning" :closable="false">
         <el-button link type="primary" @click="getDeptTree">重试</el-button>
      </el-alert>
      <el-row :gutter="10" class="mb8">
         <el-col :span="1.5">
            <el-button type="primary" icon="Plus" :loading="userDetailLoadingId === 'new'" @click="handleAdd"
               v-hasPermi="['system:user:add']">新增</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button icon="Edit" :disabled="single" @click="handleUpdate"
               v-hasPermi="['system:user:edit']">修改</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button type="danger" plain icon="Delete"
               :disabled="multiple || deletingUserIds.size > 0 || statusUpdatingIds.size > 0 || resettingUserIds.size > 0"
               :loading="deletingUserIds.size > 0" @click="handleDelete"
               v-hasPermi="['system:user:remove']">删除</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button icon="Upload" @click="handleImport"
               v-hasPermi="['system:user:import']">导入</el-button>
         </el-col>
         <el-col :span="1.5">
            <el-button icon="Download" @click="handleExport"
               v-hasPermi="['system:user:export']">导出</el-button>
         </el-col>
         <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" :columns="columns"></right-toolbar>
      </el-row>

      <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
         <template #default><el-button link type="primary" :disabled="loading" @click="getList">重试</el-button></template>
      </el-alert>
      <el-table v-else ref="userTableRef" v-loading="loading" :data="userList" @selection-change="handleSelectionChange"
         :row-class-name="({ row }) => row.status === '1' ? 'is-inactive' : ''" empty-text="没有符合条件的账号">
         <el-table-column type="selection" :selectable="row => row.userId !== 1" width="38" align="center" />
         <el-table-column label="账号与入口" min-width="126">
            <template #default="{ row }">
               <b v-if="columns[1].visible" class="record-main">{{ row.userName }}</b>
               <span class="record-note">
                  <span v-if="columns[0].visible">#{{ row.userId }} · </span>
                  <RouterLink v-if="row.workspace === 'merchant'" :to="{ path: '/platform/shops', query: { name: row.userName } }">商家端 ↗</RouterLink>
                  <span v-else :class="{ 'record-signal': row.workspace === 'none' }">{{ workspaceNames[row.workspace] }}</span>
               </span>
               <template v-if="compact">
                  <span v-if="columns[2].visible" class="record-note">{{ row.nickName }}</span>
                  <span v-if="columns[3].visible && row.dept?.deptName" class="record-note">{{ row.dept.deptName }}</span>
                  <span v-if="columns[4].visible && row.phonenumber" class="record-note">{{ row.phonenumber }}</span>
                  <span v-if="columns[6].visible" class="record-note">{{ parseTime(row.createTime) }}</span>
               </template>
            </template>
         </el-table-column>
         <el-table-column v-if="!compact && columns[2].visible" label="用户昵称" prop="nickName" min-width="114" show-overflow-tooltip />
         <el-table-column v-if="!compact && columns[3].visible" label="部门" prop="dept.deptName" min-width="96" show-overflow-tooltip />
         <el-table-column v-if="!compact && columns[4].visible" label="手机号码" prop="phonenumber" width="126" />
         <el-table-column v-if="!compact && columns[6].visible" label="创建时间" prop="createTime" width="175">
            <template #default="{ row }">{{ parseTime(row.createTime) }}</template>
         </el-table-column>
         <el-table-column label="状态与操作" align="center" :width="compact ? 100 : 236">
            <template #default="scope">
               <div class="record-actions">
                  <el-switch v-if="columns[5].visible" v-hasPermi="['system:user:edit']"
                     :model-value="scope.row.status" active-value="0" inactive-value="1" inline-prompt active-text="启用" inactive-text="停用"
                     :aria-label="'启用账号 ' + scope.row.userName" :loading="statusUpdatingIds.has(scope.row.userId)"
                     :disabled="scope.row.userId === 1 || deletingUserIds.has(scope.row.userId)"
                     @change="value => handleStatusChange(scope.row, value)" />
                  <span v-if="scope.row.userId === 1" class="record-note">受保护</span>
                  <el-tooltip content="修改" placement="top" v-if="scope.row.userId !== 1">
                     <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)"
                        :loading="userDetailLoadingId === scope.row.userId"
                        :aria-label="`修改用户：${scope.row.userName || '未知用户'}`"
                        v-hasPermi="['system:user:edit']"></el-button>
                  </el-tooltip>
                  <el-tooltip content="删除" placement="top" v-if="scope.row.userId !== 1">
                     <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)"
                        :loading="deletingUserIds.has(scope.row.userId)"
                        :disabled="deletingUserIds.size > 0 || statusUpdatingIds.has(scope.row.userId) || resettingUserIds.has(scope.row.userId)"
                        :aria-label="`删除用户：${scope.row.userName || '未知用户'}`"
                        v-hasPermi="['system:user:remove']"></el-button>
                  </el-tooltip>
                  <el-tooltip content="重置密码" placement="top" v-if="scope.row.userId !== 1">
                     <el-button link type="primary" icon="Key" @click="handleResetPwd(scope.row)"
                        :loading="resettingUserIds.has(scope.row.userId)"
                        :disabled="resettingUserIds.has(scope.row.userId)"
                        :aria-label="`重置密码：${scope.row.userName || '未知用户'}`"
                        v-hasPermi="['system:user:resetPwd']"></el-button>
                  </el-tooltip>
                  <el-tooltip content="分配角色" placement="top" v-if="scope.row.userId !== 1">
                     <el-button link type="primary" icon="CircleCheck" @click="handleAuthRole(scope.row)"
                        :aria-label="`分配角色：${scope.row.userName || '未知用户'}`"
                        v-hasPermi="['system:user:edit']"></el-button>
                  </el-tooltip>
               </div>
            </template>
         </el-table-column>
      </el-table>
      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
         v-model:limit="queryParams.pageSize" @pagination="getList" />

      <!-- 添加或修改用户配置对话框 -->
      <el-dialog :title="title" v-model="open" width="660px" append-to-body align-center destroy-on-close
         :close-on-click-modal="!formSubmitting" :close-on-press-escape="!formSubmitting"
         :show-close="!formSubmitting">
         <el-form :model="form" :rules="rules" ref="userRef" label-position="top" :disabled="formSubmitting">
            <el-row>
               <el-col :span="12">
                  <el-form-item label="用户昵称" prop="nickName">
                     <el-input v-model="form.nickName" placeholder="请输入用户昵称" maxlength="30" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="归属部门" prop="deptId">
                     <el-tree-select v-model="form.deptId" :data="deptOptions"
                        :props="{ value: 'id', label: 'label', children: 'children' }" value-key="id"
                        placeholder="请选择归属部门" check-strictly />
                  </el-form-item>
               </el-col>
            </el-row>
            <el-row>
               <el-col :span="12">
                  <el-form-item label="手机号码" prop="phonenumber">
                     <el-input v-model="form.phonenumber" placeholder="请输入手机号码" maxlength="11" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="邮箱" prop="email">
                     <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="50" />
                  </el-form-item>
               </el-col>
            </el-row>
            <el-row>
               <el-col :span="12">
                  <el-form-item v-if="form.userId == undefined" label="用户名称" prop="userName">
                     <el-input v-model="form.userName" placeholder="请输入用户名称" maxlength="20" />
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item v-if="form.userId == undefined" label="用户密码" prop="password">
                     <el-input v-model="form.password" placeholder="请输入用户密码" type="password" maxlength="20"
                        show-password />
                  </el-form-item>
               </el-col>
            </el-row>
            <el-row>
               <el-col :span="12">
                  <el-form-item label="用户性别">
                     <el-select v-model="form.sex" placeholder="请选择">
                        <el-option v-for="dict in sys_user_sex" :key="dict.value" :label="dict.label"
                           :value="dict.value"></el-option>
                     </el-select>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="状态">
                     <el-radio-group v-model="form.status">
                        <el-radio v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.value">{{ dict.label
                           }}</el-radio>
                     </el-radio-group>
                  </el-form-item>
               </el-col>
            </el-row>
            <el-row>
               <el-col :span="12">
                  <el-form-item label="岗位">
                     <el-select v-model="form.postIds" multiple placeholder="请选择">
                        <el-option v-for="item in postOptions" :key="item.postId" :label="item.postName"
                           :value="item.postId" :disabled="item.status == 1"></el-option>
                     </el-select>
                  </el-form-item>
               </el-col>
               <el-col :span="12">
                  <el-form-item label="角色">
                     <el-select v-model="form.roleIds" multiple placeholder="请选择">
                        <el-option v-for="item in roleOptions" :key="item.roleId" :label="item.roleName"
                           :value="item.roleId" :disabled="item.status == 1"></el-option>
                     </el-select>
                  </el-form-item>
               </el-col>
            </el-row>
            <el-row>
               <el-col :span="24">
                  <p class="role-preview" role="status">角色入口 · {{ workspaceNames[preview] }}
                     <span v-if="form.status === '1'"> · 账号已停用</span>
                     <span v-else-if="preview === 'merchant'"> · 需绑定店铺才能管理商品</span>
                     <span v-else-if="preview === 'none'"> · 未分配有效角色时无法登录</span>
                  </p>
                  <el-form-item label="备注">
                     <el-input v-model="form.remark" type="textarea" placeholder="请输入内容"></el-input>
                  </el-form-item>
               </el-col>
            </el-row>
         </el-form>

         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="formSubmitting" :disabled="formSubmitting" @click="submitForm">确 定</el-button>
               <el-button :disabled="formSubmitting" @click="cancel">取 消</el-button>
            </div>
         </template>
      </el-dialog>

      <!-- 用户导入对话框 -->
      <el-dialog :title="upload.title" v-model="upload.open" width="400px" append-to-body>
         <el-upload ref="uploadRef" :limit="1" accept=".xlsx, .xls" :headers="upload.headers"
            :action="upload.url + '?updateSupport=' + upload.updateSupport" :disabled="upload.isUploading"
            :on-progress="handleFileUploadProgress" :on-success="handleFileSuccess" :on-error="handleFileError" :auto-upload="false" drag>
            <el-icon class="el-icon--upload"><upload-filled /></el-icon>
            <div class="el-upload__text">将文件拖到此处，或<em>点击上传</em></div>

            <template #tip>
               <div class="el-upload__tip text-center">
                  <div class="el-upload__tip">
                     <el-checkbox v-model="upload.updateSupport" />是否更新已经存在的用户数据
                  </div>
                  <span>仅允许导入xls、xlsx格式文件。</span>
                  <el-link type="primary" :underline="false" style="font-size:12px;vertical-align: baseline;"
                     @click="importTemplate">下载模板</el-link>
               </div>
            </template>
         </el-upload>

         <template #footer>
            <div class="dialog-footer">
               <el-button type="primary" :loading="upload.isUploading" @click="submitFileForm">确 定</el-button>
               <el-button @click="upload.open = false">取 消</el-button>
            </div>
         </template>
      </el-dialog>
   </div>
</template>

<script setup name="User">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { workspaceNames, workspaceForRoles } from '@/utils/workspaceRoles.mjs'

const compact = useMediaQuery('(max-width: 880px)')
const filters = { '': '全部', ...workspaceNames }
import { getToken } from "@/utils/auth";
import { changeUserStatus, listUser, resetUserPwd, delUser, getUser, updateUser, addUser, deptTreeSelect } from "@/api/system/user";

const router = useRouter();
const { proxy } = getCurrentInstance();
const { sys_normal_disable, sys_user_sex } = proxy.useDict("sys_normal_disable", "sys_user_sex");

const userList = ref([]);
const userTableRef = ref(null);
const departmentError = ref(false);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const formSubmitting = ref(false);
const userDetailLoadingId = ref(null);
const statusUpdatingIds = ref(new Set());
const deletingUserIds = ref(new Set());
const resettingUserIds = ref(new Set());
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
const dateRange = ref([]);
const deptOptions = ref(undefined);
const initPassword = ref(undefined);
const postOptions = ref([]);
const roleOptions = ref([]);
let userListRequestId = 0;
let userDetailRequestId = 0;
/*** 用户导入参数 */
const upload = reactive({
   // 是否显示弹出层（用户导入）
   open: false,
   // 弹出层标题（用户导入）
   title: "",
   // 是否禁用上传
   isUploading: false,
   // 是否更新已经存在的用户数据
   updateSupport: 0,
   // 设置上传的请求头部
   headers: { Authorization: "Bearer " + getToken() },
   // 上传的地址
   url: import.meta.env.VITE_APP_BASE_API + "/system/user/importData"
});
// 列显隐信息
const columns = ref([
   { key: 0, label: `用户编号`, visible: true },
   { key: 1, label: `用户名称`, visible: true },
   { key: 2, label: `用户昵称`, visible: true },
   { key: 3, label: `部门`, visible: true },
   { key: 4, label: `手机号码`, visible: true },
   { key: 5, label: `状态`, visible: true },
   { key: 6, label: `创建时间`, visible: true }
]);

const data = reactive({
   form: {},
   queryParams: {
      pageNum: 1,
      pageSize: 10,
      userName: undefined,
      phonenumber: undefined,
      status: undefined,
      deptId: undefined,
      workspace: ""
   },
   rules: {
      userName: [{ required: true, message: "用户名称不能为空", trigger: "blur" }, { min: 2, max: 20, message: "用户名称长度必须介于 2 和 20 之间", trigger: "blur" }],
      nickName: [{ required: true, message: "用户昵称不能为空", trigger: "blur" }],
      password: [
         { required: true, message: "用户密码不能为空", trigger: "blur" },
         { min: 5, max: 20, message: "用户密码长度必须介于 5 和 20 之间", trigger: "blur" },
         { pattern: /^[^<>"'|\\]+$/, message: "不能包含非法字符：< > \" ' \\\ |", trigger: "blur" }
      ],
      email: [{ type: "email", message: "请输入正确的邮箱地址", trigger: ["blur", "change"] }],
      phonenumber: [{ pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/, message: "请输入正确的手机号码", trigger: "blur" }]
   }
});

const { queryParams, form, rules } = toRefs(data);
const preview = computed(() => workspaceForRoles(roleOptions.value, form.value.roleIds || []));

async function getDeptTree() {
   try {
      deptOptions.value = (await deptTreeSelect()).data;
      departmentError.value = false;
   } catch {
      departmentError.value = true;
   }
}

function handleFileError() {
   upload.isUploading = false;
   proxy.$modal.msgError('导入失败，请检查文件后重试');
}

/** 查询用户列表 */
function getList() {
   const requestId = ++userListRequestId;
   loading.value = true;
   listError.value = "";
   userTableRef.value?.clearSelection();
   return listUser(proxy.addDateRange(queryParams.value, dateRange.value)).then(res => {
      if (requestId !== userListRequestId) return;
      if (!Array.isArray(res.rows)) throw new Error("用户列表数据格式异常");
      userList.value = res.rows;
      total.value = Number(res.total) || 0;
   }).catch(error => {
      if (requestId === userListRequestId) {
         console.error("获取用户列表失败:", error);
         listError.value = "用户列表加载失败，请重试";
      }
   }).finally(() => {
      if (requestId === userListRequestId) loading.value = false;
   });
};
/** 搜索按钮操作 */
function handleQuery() {
   queryParams.value.pageNum = 1;
   getList();
};
/** 重置按钮操作 */
function resetQuery() {
   dateRange.value = [];
   proxy.resetForm("queryRef");
   queryParams.value.workspace = "";
   handleQuery();
};
/** 删除按钮操作 */
async function handleDelete(row) {
   if (deletingUserIds.value.size > 0) return;
   const userIds = row?.userId != null ? [row.userId] : [...ids.value];
   if (userIds.length === 0 || userIds.some(userId => statusUpdatingIds.value.has(userId) || resettingUserIds.value.has(userId))) return;
   deletingUserIds.value = new Set(userIds);
   try {
      await proxy.$modal.confirm('是否确认删除用户编号为"' + userIds.join(",") + '"的数据项？');
      const response = await delUser(userIds);
      if (response.code !== 200) throw new Error(response.msg || "删除失败");
      await getList();
      proxy.$modal.msgSuccess("删除成功");
   } catch (error) {
      if (error !== "cancel" && error !== "close") console.error("删除用户失败:", error);
   } finally {
      deletingUserIds.value = new Set();
   }
};
/** 导出按钮操作 */
function handleExport() {
   proxy.download("system/user/export", {
      ...queryParams.value,
   }, `user_${new Date().getTime()}.xlsx`);
};
/** 用户状态修改  */
async function handleStatusChange(row, requestedStatus) {
   if (statusUpdatingIds.value.has(row.userId)) return;
   const text = requestedStatus === "0" ? "启用" : "停用";
   statusUpdatingIds.value = new Set([...statusUpdatingIds.value, row.userId]);
   try {
      await proxy.$modal.confirm(`确认${text}账号“${row.userName}”吗？`);
      const response = await changeUserStatus(row.userId, requestedStatus);
      if (response.code !== 200) throw new Error(response.msg || `${text}失败`);
      row.status = requestedStatus;
      if (queryParams.value.status) await getList();
      proxy.$modal.msgSuccess(text + "成功");
   } catch (error) {
      if (error !== "cancel" && error !== "close") console.error(`${text}用户失败:`, error);
   } finally {
      const pendingIds = new Set(statusUpdatingIds.value);
      pendingIds.delete(row.userId);
      statusUpdatingIds.value = pendingIds;
   }
};
/** 更多操作 */
function handleCommand(command, row) {
   switch (command) {
      case "handleResetPwd":
         handleResetPwd(row);
         break;
      case "handleAuthRole":
         handleAuthRole(row);
         break;
      default:
         break;
   }
};
/** 跳转角色分配 */
function handleAuthRole(row) {
   const userId = row.userId;
   router.push("/system/user-auth/role/" + userId);
};
/** 重置密码按钮操作 */
async function handleResetPwd(row) {
   if (resettingUserIds.value.has(row.userId) || deletingUserIds.value.has(row.userId)) return;
   resettingUserIds.value = new Set([...resettingUserIds.value, row.userId]);
   try {
      const { value } = await proxy.$prompt('请输入"' + row.userName + '"的新密码', "提示", {
         confirmButtonText: "确定",
         cancelButtonText: "取消",
         closeOnClickModal: false,
         inputType: "password",
         inputPattern: /^.{5,20}$/,
         inputErrorMessage: "用户密码长度必须介于 5 和 20 之间",
         inputValidator: (value) => {
            if (/<|>|"|'|\||\\/.test(value)) {
               return "不能包含非法字符：< > \" ' \\\ |"
            }
         },
      });
      const response = await resetUserPwd(row.userId, value);
      if (response.code !== 200) throw new Error(response.msg || "密码重置失败");
      proxy.$modal.msgSuccess("密码重置成功");
   } catch (error) {
      if (error !== "cancel" && error !== "close") console.error("重置用户密码失败:", error);
   } finally {
      const pendingIds = new Set(resettingUserIds.value);
      pendingIds.delete(row.userId);
      resettingUserIds.value = pendingIds;
   }
};
/** 选择条数  */
function handleSelectionChange(selection) {
   ids.value = selection.map(item => item.userId);
   single.value = selection.length != 1;
   multiple.value = !selection.length;
};
/** 导入按钮操作 */
function handleImport() {
   upload.title = "用户导入";
   upload.open = true;
};
/** 下载模板操作 */
function importTemplate() {
   proxy.download("system/user/importTemplate", {
   }, `user_template_${new Date().getTime()}.xlsx`);
};
/**文件上传中处理 */
const handleFileUploadProgress = (event, file, fileList) => {
   upload.isUploading = true;
};
/** 文件上传成功处理 */
const handleFileSuccess = (response, file, fileList) => {
   upload.open = false;
   upload.isUploading = false;
   proxy.$refs["uploadRef"].handleRemove(file);
   proxy.$alert(response.msg || "导入处理完成。", "导入结果", { customClass: "user-import-result" });
   getList();
};
/** 提交上传文件 */
function submitFileForm() {
   proxy.$refs["uploadRef"].submit();
};
/** 重置操作表单 */
function reset() {
   form.value = {
      userId: undefined,
      deptId: undefined,
      userName: undefined,
      nickName: undefined,
      password: undefined,
      phonenumber: undefined,
      email: undefined,
      sex: undefined,
      status: "0",
      remark: undefined,
      postIds: [],
      roleIds: []
   };
   proxy.resetForm("userRef");
};
/** 取消按钮 */
function cancel() {
   userDetailRequestId++;
   userDetailLoadingId.value = null;
   open.value = false;
   reset();
};
/** 新增按钮操作 */
function handleAdd() {
   if (formSubmitting.value) return;
   userDetailRequestId++;
   const requestId = userDetailRequestId;
   userDetailLoadingId.value = "new";
   reset();
   getUser().then(response => {
      if (requestId !== userDetailRequestId) return;
      postOptions.value = response.posts;
      roleOptions.value = response.roles;
      open.value = true;
      title.value = "添加用户";
      form.value.password = initPassword.value;
   }).catch(error => {
      if (requestId === userDetailRequestId) console.error("加载新增用户选项失败:", error);
   }).finally(() => {
      if (requestId === userDetailRequestId) userDetailLoadingId.value = null;
   });
};
/** 修改按钮操作 */
function handleUpdate(row) {
   if (formSubmitting.value) return;
   reset();
   const userId = row?.userId || ids.value[0];
   if (!userId) return;
   const requestId = ++userDetailRequestId;
   userDetailLoadingId.value = userId;
   getUser(userId).then(response => {
      if (requestId !== userDetailRequestId) return;
      form.value = response.data;
      postOptions.value = response.posts;
      roleOptions.value = response.roles;
      form.value.postIds = response.postIds;
      form.value.roleIds = response.roleIds;
      open.value = true;
      title.value = "修改用户";
      form.value.password = undefined;
   }).catch(error => {
      if (requestId === userDetailRequestId) console.error("加载用户详情失败:", error);
   }).finally(() => {
      if (requestId === userDetailRequestId) userDetailLoadingId.value = null;
   });
};
/** 提交按钮 */
async function submitForm() {
   if (formSubmitting.value || !proxy.$refs["userRef"]) return;
   formSubmitting.value = true;
   try {
      let valid = false;
      try {
         valid = await proxy.$refs["userRef"].validate();
      } catch {
         return;
      }
      if (!valid) return;
      if (form.value.userId != undefined) {
         await updateUser(form.value);
         proxy.$modal.msgSuccess("修改成功");
      } else {
         await addUser(form.value);
         proxy.$modal.msgSuccess("新增成功");
      }
      open.value = false;
      await getList();
   } finally {
      formSubmitting.value = false;
   }
};

getDeptTree();
getList();
let wasHidden = false;
onDeactivated(() => { wasHidden = true; });
onActivated(() => { if (wasHidden) getList(); });
</script>

<style scoped>
.workspace-filter { display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 14px; }
.workspace-filter button { border: 0; padding: 8px 12px; background: var(--shop-page); border-radius: 9px; cursor: pointer; font-size: 13px; color: var(--shop-muted); }
.workspace-filter button[aria-pressed=true] { background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 600; }
.record-actions .el-switch { margin-right: 6px; }
.role-preview { padding: 12px; background: var(--shop-accent-soft); border-radius: 10px; color: var(--shop-accent-strong); line-height: 1.6; margin: 0 0 14px; }
@media (max-width: 880px) {
   .workspace-filter button { padding: 8px; }
   .record-actions .el-switch { margin-right: 0; flex-basis: 100%; justify-content: center; }
}
</style>
