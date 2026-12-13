<template>
  <div class="app-container generator-edit">
    <WorkspaceHeading title="生成配置" :count="info ? columns.length : undefined" unit="个字段"
      :description="info ? info.tableName + ' · ' + info.className : '配置表信息、字段映射与生成模板。'">
      <el-button :disabled="saving" @click="close">返回</el-button>
      <el-button type="primary" :disabled="!info || loading" :loading="saving" @click="submitForm">提交</el-button>
    </WorkspaceHeading>
    <el-alert v-if="loadError" type="error" title="配置或字典加载失败，请重新加载后再编辑。" :closable="false" show-icon>
      <el-button link type="primary" @click="loadTable">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="loading" :rows="7" animated />
    <el-tabs v-else-if="info" v-model="activeName" :inert="saving">
      <el-tab-pane label="基本信息" name="basic">
        <basic-info-form ref="basicInfo" :info="info" />
      </el-tab-pane>
      <el-tab-pane label="字段信息" name="columnInfo">
        <div v-if="field" class="editor-grid">
          <nav class="fields" aria-label="数据表字段">
            <button v-for="(column, i) in columns" :key="column.columnId" type="button"
              :aria-current="i === selected" @click="selected = i">
              <span>{{ i + 1 }}</span>{{ column.columnName }}
            </button>
          </nav>
          <el-select v-model="selected" class="choose-field" aria-label="选择字段" filterable>
            <el-option v-for="(column, i) in columns" :key="column.columnId"
              :label="(i + 1) + ' · ' + column.columnName" :value="i" />
          </el-select>
          <section class="field-detail">
            <div class="field-heading">
              <div>
                <strong>{{ field.columnName }}</strong>
                <span>{{ field.columnType }}</span>
              </div>
              <el-button-group>
                <el-button icon="Top" :disabled="selected === 0" @click="move(-1)">上移</el-button>
                <el-button icon="Bottom" :disabled="selected === columns.length - 1" @click="move(1)">下移</el-button>
              </el-button-group>
            </div>
            <el-form :key="field.columnId" :model="field" label-position="top" class="field-form">
              <el-form-item label="字段描述">
                <el-input v-model="field.columnComment" placeholder="请输入字段描述" />
              </el-form-item>
              <el-form-item label="Java 属性">
                <el-input v-model="field.javaField" />
              </el-form-item>
              <el-form-item label="Java 类型">
                <el-select v-model="field.javaType">
                  <el-option v-for="type in javaTypes" :key="type" :value="type" />
                </el-select>
              </el-form-item>
              <el-form-item label="查询方式">
                <el-select v-model="field.queryType">
                  <el-option v-for="(label, value) in operators" :key="value" :value="value" :label="label" />
                </el-select>
              </el-form-item>
              <el-form-item label="显示类型">
                <el-select v-model="field.htmlType">
                  <el-option v-for="(label, value) in controls" :key="value" :value="value" :label="label" />
                </el-select>
              </el-form-item>
              <el-form-item label="字典类型">
                <el-select v-model="field.dictType" clearable filterable placeholder="请选择字典">
                  <el-option v-for="dict in dictOptions" :key="dict.dictType" :value="dict.dictType"
                    :label="dict.dictName + ' · ' + dict.dictType" />
                </el-select>
              </el-form-item>
              <div class="field-flags">
                <el-checkbox v-for="(label, key) in flags" :key="key" v-model="field[key]" true-value="1" false-value="0">{{ label }}</el-checkbox>
              </div>
              <div class="field-flags">
                <el-switch v-model="info.haveSubColumn" active-value="1" inactive-value="0" active-text="启用全表字段关联" />
              </div>
              <template v-if="info.haveSubColumn === '1'">
                <el-form-item label="关联表">
                  <el-select v-model="field.subColumnTableName" clearable placeholder="请选择关联表" @change="resetRelation">
                    <el-option v-for="table in tables" :key="table.tableName" :value="table.tableName"
                      :label="table.tableName + ' · ' + table.tableComment" />
                  </el-select>
                </el-form-item>
                <el-form-item v-for="(label, key) in relations" :key="key" :label="label">
                  <el-select v-model="field[key]" clearable :disabled="!subColumns.length">
                    <el-option v-for="column in subColumns" :key="column.columnName" :value="column.columnName"
                      :label="column.columnName + ' · ' + column.columnComment" />
                  </el-select>
                </el-form-item>
                <el-form-item label="映射 Java 属性">
                  <el-input v-model="field.subColumnJavaField" clearable />
                </el-form-item>
                <el-form-item label="映射字段 Java 类型">
                  <el-select v-model="field.subColumnJavaType" clearable>
                    <el-option v-for="type in javaTypes" :key="type" :value="type" />
                  </el-select>
                </el-form-item>
              </template>
            </el-form>
          </section>
        </div>
        <el-empty v-else description="暂无字段，请返回列表同步表结构" />
      </el-tab-pane>
      <el-tab-pane label="生成信息" name="genInfo">
        <gen-info-form ref="genInfo" :info="info" :tables="tables" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup name="GenEdit">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { getGenTable, updateGenTable } from "@/api/tool/gen";
import { optionselect as getDictOptionselect } from "@/api/system/dict/type";
import basicInfoForm from "./basicInfoForm";
import genInfoForm from "./genInfoForm";

const route = useRoute();
const tableId = route.params.tableId;
const { proxy } = getCurrentInstance();
const activeName = ref("columnInfo");
const info = ref(null);
const columns = ref([]);
const tables = ref([]);
const dictOptions = ref([]);
const loading = ref(true);
const loadError = ref(false);
const saving = ref(false);
const selected = ref(0);
const field = computed(() => columns.value[selected.value]);
const subColumns = computed(() => tables.value.find(item => item.tableName === field.value?.subColumnTableName)?.columns || []);
const javaTypes = ['Long', 'String', 'Integer', 'Double', 'BigDecimal', 'Date', 'Boolean', 'LocalDate'];
const operators = { EQ: '=', NE: '!=', GT: '>', GTE: '>=', LT: '<', LTE: '<=', LIKE: 'LIKE', BETWEEN: 'BETWEEN' };
const controls = {
  input: '文本框', textarea: '文本域', select: '下拉框', radio: '单选框', checkbox: '复选框',
  datetime: '日期控件', imageUpload: '图片上传', fileUpload: '文件上传', editor: '富文本控件'
};
const flags = { isInsert: '插入', isEdit: '编辑', isList: '列表', isQuery: '查询', isRequired: '必填' };
const relations = { subColumnFkName: '关联字段', subColumnName: '映射字段' };

function resetRelation() {
  field.value.subColumnFkName = "";
  field.value.subColumnName = "";
}

function move(offset) {
  const next = selected.value + offset;
  if (!columns.value[next]) return;
  const [current] = columns.value.splice(selected.value, 1);
  columns.value.splice(next, 0, current);
  columns.value.forEach((column, index) => { column.sort = index + 1; });
  selected.value = next;
}

let requestId = 0;
async function loadTable() {
  const id = ++requestId;
  info.value = null;
  loadError.value = false;
  loading.value = true;
  try {
    const [{ data }, dict] = await Promise.all([getGenTable(tableId), getDictOptionselect()]);
    if (id !== requestId) return;
    if (!data?.info?.tableId || !Array.isArray(data.rows) || !Array.isArray(dict.data)) throw new Error("配置缺失");
    selected.value = 0;
    columns.value = data.rows;
    info.value = { ...data.info, columns: data.rows };
    tables.value = data.tables || [];
    dictOptions.value = dict.data;
  } catch {
    if (id === requestId) loadError.value = true;
  } finally {
    if (id === requestId) loading.value = false;
  }
}

async function submitForm() {
  if (!info.value || loading.value || saving.value) return;
  saving.value = true;
  try {
    const forms = { basic: proxy.$refs.basicInfo.$refs.basicInfoForm, genInfo: proxy.$refs.genInfo.$refs.genInfoForm };
    for (const [tab, form] of Object.entries(forms)) {
      if (!await form.validate().catch(() => false)) {
        activeName.value = tab;
        proxy.$modal.msgError("请核对标注的必填项");
        return;
      }
    }
    const { treeCode, treeName, treeParentCode, parentMenuId } = info.value;
    const res = await updateGenTable({ ...info.value, params: { treeCode, treeName, treeParentCode, parentMenuId } });
    if (route.name === "GenEdit" && route.params.tableId === tableId) {
      proxy.$modal.msgSuccess(res.msg);
      close();
    }
  } catch {
    // 接口层提示请求错误，保留当前编辑内容。
  } finally {
    saving.value = false;
  }
}

function close() {
  proxy.$tab.closeOpenPage({ path: "/tool/gen", query: { t: Date.now(), pageNum: route.query.pageNum || 1 } });
}

loadTable();
onBeforeUnmount(() => { requestId += 1; });
</script>

<style scoped>
.editor-grid { display: grid; grid-template-columns: minmax(170px, 24%) minmax(0, 1fr); align-items: start; gap: 22px; }
.fields { display: grid; gap: 5px; max-height: 58vh; overflow: auto; padding: 6px; border-radius: 12px; background: var(--shop-page); }
.fields button {
  display: flex;
  align-items: center;
  gap: 8px;
  text-align: left;
  padding: 10px;
  color: var(--shop-ink);
  background: transparent;
  border: none;
  border-radius: 9px;
  cursor: pointer;
  overflow-wrap: anywhere;
  transition: color .18s, background .18s;
}
.fields button span { min-width: 20px; font-variant-numeric: tabular-nums; opacity: .76; }
.fields button:hover { background: var(--shop-accent-soft); }
.fields button[aria-current="true"] { background: var(--shop-accent); color: white; }
.choose-field { display: none; }
.field-heading, .field-flags { display: flex; align-items: center; flex-wrap: wrap; gap: 6px 16px; }
.field-heading { justify-content: space-between; margin-bottom: 16px; overflow-wrap: anywhere; }
.field-heading strong { font-size: 17px; }
.field-heading span { margin-left: 8px; color: var(--shop-muted); }
.field-form { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); column-gap: 18px; }
.field-flags { grid-column: 1 / -1; padding: 6px 0; border-top: 1px solid var(--shop-line); }
.field-flags .el-checkbox { margin: 0; }
.generator-edit :deep(.el-form-item__label) { font-weight: 600; color: var(--shop-ink); }
.generator-edit :deep(.el-form-item__content) { min-width: 0; }
.generator-edit :deep(.el-tabs__item) { padding-inline: 12px; }
@media (max-width: 970px) {
  .fields { display: none; }
  .choose-field { display: inline-flex; }
  .editor-grid { grid-template-columns: minmax(0, 1fr); gap: 14px; }
}
@media (max-width: 580px) {
  .field-form { grid-template-columns: minmax(0, 1fr); }
  .generator-edit :deep(.el-tabs__item) { padding-inline: 8px; }
}
</style>
