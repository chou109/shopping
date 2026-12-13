<template>
  <div class="app-container directory-page">
    <WorkspaceHeading title="MyBatis 在线接口" :count="loading || listError ? undefined : total" unit="条" description="按请求路径和标签查找接口，核对映射、响应类型与访问权限。" />
    <el-form :model="queryParams" ref="queryRef" inline v-show="showSearch" label-width="68px">
      <el-form-item label="标签名" prop="tag">
        <el-select v-model="queryParams.tag" placeholder="请选择标签名" clearable style="width: 200px;">
          <el-option v-for="dict in online_api_tag" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="标签 ID" prop="tagId">
        <el-input v-model="queryParams.tagId" placeholder="请输入标签 ID" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="参数类型" prop="parameterType">
        <el-input v-model="queryParams.parameterType" placeholder="请输入参数类型" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="结果类型" prop="resultMap">
        <el-input v-model="queryParams.resultMap" placeholder="请输入结果类型" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="请求路径" prop="path">
        <el-input v-model="queryParams.path" placeholder="请输入请求路径" clearable @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="请求方式" prop="method">
        <el-select v-model="queryParams.method" placeholder="请选择请求方式" clearable style="width: 200px;">
          <el-option v-for="dict in online_api_method" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="响应类型" prop="resultType">
        <el-select v-model="queryParams.resultType" placeholder="请选择响应类型" clearable style="width: 200px;">
          <el-option v-for="dict in online_api_result" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="执行器" prop="actuator">
        <el-select v-model="queryParams.actuator" placeholder="请选择执行器" clearable style="width: 200px;">
          <el-option v-for="dict in online_api_actuator" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" icon="Plus" @click="handleAdd" v-hasPermi="['online:mb:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button icon="Edit" :disabled="single" @click="handleUpdate"
          v-hasPermi="['online:mb:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete"
          v-hasPermi="['online:mb:remove']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button icon="Download" @click="handleExport"
          v-hasPermi="['online:mb:export']">导出</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-alert v-if="listError" :title="listError" type="error" :closable="false" show-icon>
      <template #default><el-button link type="primary" :disabled="loading" @click="getList">重试</el-button></template>
    </el-alert>

    <el-table v-else v-loading="loading" :data="mbList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" align="center" :width="compact ? 34 : 46" />
      <el-table-column label="接口 / 请求路径" prop="path" min-width="146">
        <template #default="{ row }">
          <span class="record-main">{{ row.tagId || '未命名' }}</span>
          <span class="record-note">{{ row.method }} · {{ row.path }}</span>
          <span class="record-note">编号 {{ row.mbId }} · {{ row.tag }}</span>
          <span v-if="compact" class="record-note">{{ row.permissionType || '未配置鉴权' }} {{ row.permissionValue }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" label="操作 / 权限" min-width="132">
        <template #default="{ row }">
          <div class="api-types">
            <dict-tag :options="online_api_method" :value="row.method" />
            <dict-tag :options="online_api_tag" :value="row.tag" />
          </div>
          <span class="record-note">{{ row.permissionType || '未配置鉴权' }} {{ row.permissionValue }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" label="参数 / 结果" min-width="118">
        <template #default="{ row }">
          <span class="record-main">{{ row.parameterType || '—' }}</span>
          <span class="record-note">{{ row.resultMap || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column v-if="!compact" label="响应 / 执行器" min-width="118">
        <template #default="{ row }">
          <dict-tag :options="online_api_result" :value="row.resultType" />
          <dict-tag :options="online_api_actuator" :value="row.actuator" />
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" :width="compact ? 84 : 218">
        <template #default="{ row }">
          <div class="record-actions">
            <el-button v-hasPermi="['online:mb:edit']" link type="primary" icon="Edit" @click="handleUpdate(row)">修改</el-button>
            <el-button v-hasPermi="['online:mb:edit']" link type="primary" icon="View" @click="previewRow = row, previewShow = true">查看</el-button>
            <el-button v-hasPermi="['online:mb:remove']" link type="danger" icon="Delete" @click="handleDelete(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0 && !listError" :total="total" v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize" @pagination="getList" />

    <onlinePreview v-if="previewShow" :row="previewRow" v-model="previewShow"></onlinePreview>

    <!-- 添加或修改 MyBatis 在线接口对话框 -->
    <el-dialog :title="title" v-model="open" width="700px" append-to-body align-center :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" destroy-on-close>
      <el-form ref="mbRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="标签名" prop="tag">
              <el-select v-model="form.tag" placeholder="请选择标签名">
                <el-option v-for="dict in online_api_tag" :key="dict.value" :label="dict.label"
                  :value="dict.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="标签 ID" prop="tagId">
              <el-input v-model="form.tagId" placeholder="请输入标签 ID" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="参数类型" prop="parameterType">
              <el-input v-model="form.parameterType" placeholder="请输入参数类型" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="结果类型" prop="resultMap">
              <el-input v-model="form.resultMap" placeholder="请输入结果类型" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="请求路径" prop="path">
              <el-input v-model="form.path" placeholder="请输入请求路径" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item prop="userId">
              <el-checkbox v-model="form.userId" true-value="1" false-value="0" label="启用用户 ID" />
            </el-form-item>
          </el-col>
          <el-col :xs="12" :sm="6">
            <el-form-item prop="deptId">
              <el-checkbox v-model="form.deptId" true-value="1" false-value="0" label="启用部门 ID" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="SQL 语句" prop="sql">
          <mybatis-input v-model="form.sql" placeholder="请输入 SQL 语句"></mybatis-input>
        </el-form-item>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="请求方式" prop="method">
              <el-select v-model="form.method" placeholder="请选择请求方式">
                <el-option v-for="dict in online_api_method" :key="dict.value" :label="dict.label"
                  :value="dict.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="执行器" prop="actuator">
              <el-select v-model="form.actuator" placeholder="请选择执行器">
                <el-option v-for="dict in online_api_actuator" :key="dict.value" :label="dict.label"
                  :value="dict.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="响应类型" prop="resultType">
          <el-select v-model="form.resultType" placeholder="请选择响应类型">
            <el-option v-for="dict in online_api_result" :key="dict.value" :label="dict.label"
              :value="dict.value"></el-option>
          </el-select>
        </el-form-item>
        <el-row :gutter="10">
          <el-col :xs="24" :sm="12">
            <el-form-item label="鉴权类型" prop="permissionType">
              <el-select v-model="form.permissionType" placeholder="请选择鉴权类型">
                <el-option label="无" value="无"></el-option>
                <el-option label="hasPermi(含有这些权限)" value="hasPermi"></el-option>
                <el-option label="lacksPermi(不含这些权限)" value="lacksPermi"></el-option>
                <el-option label="hasAnyPerm(含有任何权限)" value="hasAnyPermi"></el-option>
                <el-option label="hasRole(含有这些角色)" value="hasRole"></el-option>
                <el-option label="lacksRole(不含这些角色)" value="lacksRole"></el-option>
                <el-option label="hasAnyRoles(含有任何角色)" value="hasAnyRoles"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="鉴权值" prop="permissionValue">
              <el-input v-model="form.permissionValue" placeholder="请输入权限或者角色字符串"></el-input>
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

<script setup>
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { useMediaQuery } from '@vueuse/core'
import { listMb, getMb, delMb, addMb, updateMb } from "@/api/online/mb";
import mybatisInput from '@/views/online/mb/mybatis-input.vue'
import onlinePreview from './online-preview.vue'

const previewRow = ref(null)
const previewShow = ref(false)
const compact = useMediaQuery('(max-width: 1050px)');
const { proxy } = getCurrentInstance();
const { online_api_method, online_api_result, online_api_actuator, online_api_tag } = proxy.useDict('online_api_method', 'online_api_result', 'online_api_actuator', 'online_api_tag');

const mbList = ref([]);
const open = ref(false);
const loading = ref(true);
const listError = ref("");
const showSearch = ref(!compact.value);
const ids = ref([]);
const single = ref(true);
const multiple = ref(true);
const total = ref(0);
const title = ref("");
let mbListRequestId = 0;

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    tag: null,
    tagId: null,
    parameterType: null,
    resultMap: null,
    sql: null,
    path: null,
    method: null,
    resultType: null,
    actuator: null
  },
  rules: {
    path: [
      { required: true, message: "请求路径不能为空", trigger: "blur" },
      { pattern: /^[^<>"' |\\]+$/, message: "不能包含非法字符：< > \" ' \\\ |", trigger: "blur" },
      {
        validator: (rule, value, callback) => {
          if (!value?.startsWith('/')) {
            callback(new Error('请以斜杠开头'))
          } else {
            callback()
          }
        }
      }
    ],
    method: [
      { required: true, message: "请求方式不能为空", trigger: "change" }
    ],
    actuator: [
      { required: true, message: "执行器不能为空", trigger: "change" }
    ]
  }
});

const { queryParams, form, rules } = toRefs(data);

/** 查询 MyBatis 在线接口列表 */
async function getList() {
  const requestId = ++mbListRequestId;
  loading.value = true;
  listError.value = "";
  try {
    const response = await listMb(queryParams.value);
    if (requestId !== mbListRequestId) return;
    if (!Array.isArray(response.rows)) throw new Error("MyBatis 接口列表数据格式异常");
    mbList.value = response.rows;
    total.value = Number(response.total) || 0;
  } catch (error) {
    if (requestId === mbListRequestId) {
      console.error("获取 MyBatis 接口列表失败:", error);
      handleSelectionChange([]);
      mbList.value = [];
      listError.value = "MyBatis 接口列表加载失败，请重试";
    }
  } finally {
    if (requestId === mbListRequestId) loading.value = false;
  }
}

// 取消按钮
function cancel() {
  open.value = false;
  reset();
}

// 表单重置
function reset() {
  form.value = {
    mbId: null,
    tag: null,
    tagId: null,
    parameterType: null,
    resultMap: null,
    sql: null,
    path: null,
    method: null,
    resultType: null,
    actuator: null
  };
  proxy.resetForm("mbRef");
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

// 多选框选中数据
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.mbId);
  single.value = selection.length != 1;
  multiple.value = !selection.length;
}

/** 新增按钮操作 */
function handleAdd() {
  reset();
  open.value = true;
  title.value = "添加 MyBatis 在线接口";
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset();
  const _mbId = row.mbId || ids.value[0]
  getMb(_mbId).then(response => {
    form.value = response.data;
    open.value = true;
    title.value = "修改 MyBatis 在线接口";
  }).catch(() => proxy.$modal.msgError("加载接口配置失败，请重试"));
}

/** 提交按钮 */
const saving = ref(false);
async function submitForm() {
  if (saving.value || !proxy.$refs.mbRef) return;
  saving.value = true;
  try {
    if (!await proxy.$refs.mbRef.validate().catch(() => false)) return;
    const editing = form.value.mbId != null;
    if (editing) await updateMb(form.value);
    else await addMb(form.value);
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
  const _mbIds = row.mbId || ids.value;
  proxy.$modal.confirm('是否确认删除 MyBatis 在线接口编号为"' + _mbIds + '"的数据项？').then(function () {
    return delMb(_mbIds);
  }).then(() => {
    getList();
    proxy.$modal.msgSuccess("删除成功");
  }).catch(() => { });
}



/** 导出按钮操作 */
function handleExport() {
  proxy.download('online/mb/export', {
    ...queryParams.value
  }, `mb_${new Date().getTime()}.xlsx`)
}

getList();
onBeforeUnmount(() => {
  mbListRequestId += 1;
});

</script>

<style scoped>
.api-types { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin-bottom: 4px; }
</style>
