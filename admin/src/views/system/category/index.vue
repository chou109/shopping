<template>
  <div class="app-container">
    <WorkspaceHeading title="平台商品分类" :count="loading || listError ? undefined : filtered ? rows.length : total"
      unit="个" description="热门分类优先展示在商城首页。可点击直属商品数查看对应商品。">
      <el-button type="primary" icon="Plus" :disabled="loading || !!listError" @click="edit()">新增分类</el-button>
    </WorkspaceHeading>
    <form class="category-filters" @submit.prevent="search">
      <el-input v-model="query.name" placeholder="请输入分类名称" aria-label="分类名称" clearable @clear="search" />
      <el-select v-model="query.status" placeholder="全部状态" aria-label="分类状态" clearable @change="search">
        <el-option label="启用" :value="1" />
        <el-option label="禁用" :value="0" />
      </el-select>
      <div>
        <el-button type="primary" native-type="submit" icon="Search">搜索</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
      <el-button v-if="!filtered && branches.length" link type="primary" icon="Sort" @click="toggleAll">{{ allOpen ? '全部折叠' : '全部展开' }}</el-button>
    </form>
    <el-alert v-if="listError" type="error" :closable="false" title="分类读取失败">
      <el-button type="primary" link @click="getList">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="loading && !tree.length" :rows="6" animated />
    <el-empty v-else-if="!rows.length" :description="filtered ? '没有符合条件的分类' : '暂无分类'">
      <el-button v-if="filtered" @click="reset">清除筛选</el-button>
    </el-empty>
    <section v-else v-loading="loading" aria-label="分类列表">
      <article v-for="{ row, depth } in rows" :key="row.id" class="category-row" :class="{ nested: depth }">
        <div class="category-name" :style="{ '--depth': Math.min(depth, 4) }">
          <button v-if="!filtered && row.children.length" type="button" class="category-branch"
            :aria-label="(expanded.has(row.id) ? '折叠' : '展开') + row.name" :aria-expanded="expanded.has(row.id)" @click="toggle(row.id)">
            <el-icon><ArrowRight /></el-icon>
          </button>
          <el-icon v-else class="category-leaf"><Document /></el-icon>
          <div>
            <strong>{{ row.name }}</strong>
            <small>{{ row.parentName || '顶级分类' }}{{ row.children.length ? ' · ' + row.children.length + ' 个子分类' : '' }}</small>
          </div>
        </div>
        <RouterLink v-if="row.productCount" class="product-count"
          :to="{ path: '/platform/recommendations', query: { categoryId: row.id, category: row.name } }">直属商品 {{ row.productCount }} ↗</RouterLink>
        <span v-else class="product-count">直属商品 0</span>
        <div class="category-switches">
          <label>热门 <el-switch :model-value="row.hotFlag ?? 0" :active-value="1" :inactive-value="0"
            :loading="row.pendingHot" :aria-label="row.name + ' 热门推荐'" @change="value => setHot(row, value)" /></label>
          <label>{{ row.status ? '启用' : '禁用' }} <el-switch :model-value="row.status" :active-value="1" :inactive-value="0"
            :loading="row.pendingStatus" :aria-label="row.name + ' 启用'" @change="value => setStatus(row, value)" /></label>
        </div>
        <div class="category-actions">
          <el-button link type="primary" icon="Plus" @click="edit(null, row.id)">添加子类</el-button>
          <el-button link type="primary" @click="edit(row)">修改</el-button>
          <el-button v-if="row.parentId && !row.children.length" link type="danger" :disabled="row.productCount > 0"
            :title="row.productCount ? '请先将直属商品移至其他分类' : '删除分类'" @click="remove(row)">删除</el-button>
        </div>
      </article>
    </section>
    <el-dialog v-model="open" :title="form.id ? '修改分类' : '添加分类'" width="480px" align-center append-to-body
      destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
      <el-form ref="categoryRef" :model="form" label-position="top" :disabled="saving" @submit.prevent="submitForm">
        <el-form-item label="上级分类" prop="parentId">
          <el-tree-select v-model="form.parentId" :data="options" node-key="id" :props="{ label: 'name' }"
            placeholder="请选择上级分类" check-strictly filterable />
        </el-form-item>
        <el-form-item label="分类名称" prop="name" :rules="nameRules">
          <el-input v-model.trim="form.name" placeholder="请输入分类名称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="open = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight, Document } from '@element-plus/icons-vue'
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { listCategory, getCategory, addCategory, updateCategory, delCategory, changeCategoryHot, changeCategoryStatus } from '@/api/system/category'
import { buildCategoryTree, fetchAllCategoryPages, visibleCategories, categoryParents } from '@/utils/product-category.mjs'

const tree = ref([])
const total = ref(0)
const loading = ref(false)
const listError = ref(false)
const query = reactive({ name: '', status: undefined })
const filters = ref({})
const filtered = computed(() => !!filters.value.name || filters.value.status != null)
const expanded = ref(new Set())
const branches = ref([])
const allOpen = computed(() => branches.value.every(id => expanded.value.has(id)))
const rows = computed(() => visibleCategories(tree.value, expanded.value, filters.value))
let requestId = 0
let editId = 0

async function getList() {
  const id = ++requestId
  loading.value = true
  listError.value = false
  try {
    const list = await fetchAllCategoryPages(listCategory, { deleteFlag: 0 })
    if (id !== requestId) return
    tree.value = buildCategoryTree(list)
    total.value = list.length
    branches.value = [...new Set(list.map(row => row.parentId).filter(Boolean))]
  } catch {
    if (id === requestId) listError.value = true
  } finally {
    if (id === requestId) loading.value = false
  }
}

function search() {
  filters.value = { name: query.name.trim(), status: query.status }
  getList()
}

function reset() {
  query.name = ''
  query.status = undefined
  search()
}

function toggle(id) {
  if (expanded.value.has(id)) expanded.value.delete(id)
  else expanded.value.add(id)
}

function toggleAll() {
  expanded.value = new Set(allOpen.value ? [] : branches.value)
}

const categoryRef = ref()
const open = ref(false)
const saving = ref(false)
const form = ref({})
const nameRules = [
  { required: true, message: '分类名称不能为空', trigger: 'blur' },
  { min: 2, max: 50, message: '分类名称长度为 2 至 50 个字符', trigger: 'blur' }
]
const options = computed(() => [{ id: 0, name: '顶级分类', children: categoryParents(tree.value, form.value.id) }])

async function edit(row, parentId = 0) {
  const id = ++editId
  const data = row ? await getCategory(row.id).then(res => res.data).catch(() => null) : { parentId, name: '', status: 1 }
  if (id !== editId || !data) return
  form.value = { id: data.id, parentId: data.parentId || 0, name: data.name, status: data.status ?? 0 }
  open.value = true
}

async function setHot(row, value) {
  if (row.pendingHot || value === (row.hotFlag ?? 0)) return
  row.pendingHot = true
  try {
    await changeCategoryHot(row.id, value)
    row.hotFlag = value
    ElMessage.success(value ? '已设为热门分类' : '已取消热门推荐')
  } catch {
    // 请求层已显示错误，保持服务端最后一次确认的状态。
  } finally {
    row.pendingHot = false
  }
}

async function setStatus(row, value) {
  if (row.pendingStatus || value === row.status) return
  row.pendingStatus = true
  try {
    await changeCategoryStatus(row.id, value)
    row.status = value
    ElMessage.success(value ? '已启用分类' : '已禁用分类')
  } catch {
    // 请求层已显示错误，保持服务端最后一次确认的状态。
  } finally {
    row.pendingStatus = false
  }
}

async function submitForm() {
  if (saving.value || !await categoryRef.value.validate().catch(() => false)) return
  saving.value = true
  try {
    if (form.value.id) await updateCategory(form.value)
    else await addCategory(form.value)
    ElMessage.success(form.value.id ? '修改成功' : '新增成功')
    if (form.value.parentId) expanded.value.add(form.value.parentId)
    open.value = false
    await getList()
  } catch {
    // 保留未保存的编辑内容以便重试。
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  if (!row.parentId || row.children.length || row.productCount > 0) return
  const ok = await ElMessageBox.confirm('确定删除分类“' + row.name + '”吗？删除后不可恢复。', '删除确认', {
    confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'warning', confirmButtonClass: 'el-button--danger'
  }).catch(() => false)
  if (!ok) return
  if (!await delCategory(row.id).catch(() => null)) return
  ElMessage.success('删除成功')
  await getList()
}

onMounted(getList)
</script>

<style scoped>
.category-filters, .category-row { display: grid; align-items: center; gap: 12px; }
.category-filters { grid-template-columns: minmax(140px, 300px) 150px 1fr auto; margin-bottom: 16px; }
.category-row {
  grid-template-columns: minmax(172px, 1fr) 112px 175px 206px;
  padding: 15px 8px;
  border-top: 1px solid var(--shop-line);
  transition: background .18s;
}
.category-row.nested { background: var(--shop-page); }
.category-row:is(:hover, :focus-within) { background: var(--shop-accent-soft); }
.category-name, .category-switches, .category-switches label, .category-actions { display: flex; align-items: center; gap: 8px; }
.category-name { padding-left: calc(var(--depth) * 14px); overflow-wrap: anywhere; }
.category-name strong { font-size: 15px; color: var(--shop-ink); }
.category-name small { display: block; color: var(--shop-muted); margin-top: 4px; }
.category-branch, .category-leaf {
  flex: none; width: 32px; height: 32px; display: grid; place-items: center;
  color: var(--shop-accent-strong); background: var(--shop-accent-soft); border: 0; border-radius: 9px;
}
.category-branch { cursor: pointer; }
.category-branch .el-icon { transition: transform .18s; }
.category-branch[aria-expanded=true] .el-icon { transform: rotate(90deg); }
.category-switches, .product-count { font-size: 13px; color: var(--shop-muted); }
.category-switches { justify-content: space-between; }
a.product-count { color: var(--shop-accent-strong); font-weight: 600; }
.category-actions { justify-content: flex-end; }
.category-actions .el-button { margin: 0; min-height: 34px; }
@media (max-width: 1030px) {
  .category-row { grid-template-columns: 1fr auto; padding: 12px; gap: 8px; }
  .product-count { text-align: right; }
  .category-switches { justify-content: flex-start; gap: 18px; }
}
@media (max-width: 700px) {
  .category-filters { grid-template-columns: 1fr auto; gap: 10px 4px; }
  .category-filters :is(.el-input, .el-select) { grid-column: 1 / -1; }
  .category-row { grid-template-columns: minmax(0, 1fr); padding: 14px 8px; }
  .product-count { text-align: left; padding-left: 40px; }
  .category-name { padding-left: calc(var(--depth) * 6px); }
  .category-switches { justify-content: space-between; }
  .category-actions { justify-content: flex-start; gap: 16px; }
}
</style>
