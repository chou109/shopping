<template>
  <div class="app-container gogo-knowledge">
    <el-card shadow="never" class="intro-card">
      <div class="intro-heading">
        <div>
          <h2>逛逛知识库</h2>
          <p>维护客服可引用的常见问题与商品资料。内容会作为知识资料提供给模型，不会作为系统指令执行。</p>
        </div>
        <el-button type="primary" :icon="Refresh" :loading="loadingMetrics" @click="loadMetrics">刷新统计</el-button>
      </div>
      <div class="metrics-row">
        <div class="metric"><span>会话请求</span><strong>{{ metrics.requests ?? 0 }}</strong></div>
        <div class="metric"><span>候选资料返回率</span><strong>{{ percent(metrics.retrievalHitRate) }}</strong></div>
        <div class="metric"><span>无知识候选率</span><strong>{{ percent(metrics.retrievalNoCandidateRate) }}</strong></div>
        <div class="metric"><span>知识引用覆盖率</span><strong>{{ metrics.knowledgeCitationRate == null ? '暂无样本' : percent(metrics.knowledgeCitationRate) }}</strong></div>
        <div class="metric"><span>工具成功率</span><strong>{{ percent(metrics.toolSuccessRate) }}</strong></div>
        <div class="metric"><span>转人工率</span><strong>{{ percent(metrics.handoffRate) }}</strong></div>
        <div class="metric"><span>平均响应</span><strong>{{ Math.round(metrics.averageResponseMs || 0) }} ms</strong></div>
        <div v-if="metrics.responseP95Ms != null" class="metric"><span>响应 P50 / P95</span><strong>{{ metrics.responseP50Ms }} / {{ metrics.responseP95Ms }} ms</strong></div>
        <div class="metric"><span>输入 / 输出 Token</span><strong>{{ metrics.promptTokens ?? 0 }} / {{ metrics.completionTokens ?? 0 }}</strong></div>
        <div class="metric"><span>估算模型费用</span><strong>{{ Number(metrics.estimatedCost || 0).toFixed(6) }}</strong></div>
      </div>
      <div class="metrics-note">{{ metrics.periodDays ? `统计近 ${metrics.periodDays} 天，后端重启后保留` : '数据库统计表未启用，当前显示本进程数据，重启后清零' }}。引用覆盖率统计有知识候选且成功回答的请求，引用正确率由标注评测计算。</div>
    </el-card>

    <el-card shadow="never" class="knowledge-card">
      <div class="toolbar">
        <el-input v-model="keyword" clearable placeholder="搜索问题或答案" :prefix-icon="Search" class="keyword-input" @keyup.enter="loadKnowledge" />
        <div class="toolbar-actions">
          <el-button :icon="Refresh" :loading="loading" @click="loadKnowledge">刷新</el-button>
          <el-button v-hasPermi="['system:ai:knowledge:edit']" type="primary" :icon="Plus" @click="openCreate">新增知识</el-button>
        </div>
      </div>

      <el-alert v-if="errorMessage" :title="errorMessage" type="error" show-icon :closable="false" class="error-alert">
        <template #default><el-button link type="primary" :disabled="loading" @click="loadKnowledge">重试</el-button></template>
      </el-alert>

      <el-table v-loading="loading" :data="filteredRows" row-key="id" empty-text="暂无知识，可新增 FAQ 或商品说明">
        <el-table-column prop="question" label="问题 / 标题" :min-width="compactTable ? 130 : 220">
          <template #default="{ row }">
            <strong>{{ row.question }}</strong>
            <template v-if="compactTable">
              <div class="answer-cell">{{ row.answer }}</div>
              <small class="compact-meta">{{ sourceLabel(row.sourceType) }} · {{ row.productId == null ? '通用' : `商品 #${row.productId}` }} · v{{ row.version || 1 }}</small>
            </template>
          </template>
        </el-table-column>
        <el-table-column v-if="!compactTable" prop="answer" label="回答 / 内容" min-width="360">
          <template #default="{ row }"><div class="answer-cell">{{ row.answer }}</div></template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="适用范围" width="150">
          <template #default="{ row }">
            <el-tag v-if="row.productId == null" type="success" effect="light">通用知识</el-tag>
            <span v-else>商品 #{{ row.productId }}</span>
          </template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="资料类型" width="110" align="center">
          <template #default="{ row }">{{ sourceLabel(row.sourceType) }}</template>
        </el-table-column>
        <el-table-column v-if="!compactTable" prop="priority" label="优先级" width="100" align="center" />
        <el-table-column label="状态" :width="compactTable ? 66 : 100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 0 ? 'info' : 'success'" size="small" class="status-tag">{{ row.enabled === 0 ? '停用' : '启用' }}</el-tag>
            <el-switch v-hasPermi="['system:ai:knowledge:edit']" :model-value="row.enabled !== 0" :loading="statusUpdatingId === row.id"
              active-text="启用" inactive-text="停用" inline-prompt @change="value => changeStatus(row, value)" />
          </template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="版本 / 更新" min-width="160">
          <template #default="{ row }"><span>v{{ row.version || 1 }} · {{ formatUpdatedAt(row.updatedAt) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" :width="compactTable ? 72 : 150" :fixed="compactTable ? false : 'right'" align="center">
          <template #default="{ row }">
            <el-button v-hasPermi="['system:ai:knowledge:edit']" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-hasPermi="['system:ai:knowledge:edit']" link type="danger" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-footnote">停用资料会立即退出后续检索；编辑或切换状态都会递增版本号。每次检索最多向模型提供 5 条资料。</div>
    </el-card>

    <el-card shadow="never" class="knowledge-card">
      <div class="toolbar">
        <div>
          <h3 class="section-title">长文档知识</h3>
          <div class="field-hint">粘贴商城政策、配送说明或商品手册；逛逛检索时会按段落切片，来源仍指向原文档。</div>
        </div>
        <div class="toolbar-actions">
          <el-button :icon="Refresh" :loading="loadingDocuments" @click="loadDocuments">刷新</el-button>
          <el-button v-hasPermi="['system:ai:knowledge:edit']" type="primary" :icon="Plus" @click="openDocumentCreate">新增文档</el-button>
        </div>
      </div>
      <el-alert v-if="documentError" :title="documentError" type="error" show-icon :closable="false" class="error-alert">
        <template #default><el-button link type="primary" :disabled="loadingDocuments" @click="loadDocuments">重试</el-button></template>
      </el-alert>
      <el-table v-loading="loadingDocuments" :data="documentRows" row-key="id" empty-text="暂无长文档">
        <el-table-column prop="title" label="文档标题" :min-width="compactTable ? 130 : 220">
          <template #default="{ row }">
            <strong>{{ row.title }}</strong>
            <template v-if="compactTable">
              <div class="answer-cell">{{ row.content }}</div>
              <small class="compact-meta">{{ sourceLabel(row.sourceType) }} · {{ row.productId == null ? '通用' : `商品 #${row.productId}` }} · v{{ row.version || 1 }}</small>
            </template>
          </template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="内容预览" min-width="320">
          <template #default="{ row }"><div class="answer-cell">{{ row.content }}</div></template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="适用范围" width="140">
          <template #default="{ row }"><el-tag v-if="row.productId == null" type="success" effect="light">通用知识</el-tag><span v-else>商品 #{{ row.productId }}</span></template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="资料类型" width="110" align="center"><template #default="{ row }">{{ sourceLabel(row.sourceType) }}</template></el-table-column>
        <el-table-column label="状态" :width="compactTable ? 66 : 100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled === 0 ? 'info' : 'success'" size="small">{{ row.enabled === 0 ? '停用' : '启用' }}</el-tag>
            <el-switch v-hasPermi="['system:ai:knowledge:edit']" :model-value="row.enabled !== 0" :loading="documentStatusUpdatingId === row.id" inline-prompt @change="value => changeDocumentStatus(row, value)" />
          </template>
        </el-table-column>
        <el-table-column v-if="!compactTable" label="版本 / 更新" min-width="150"><template #default="{ row }">v{{ row.version || 1 }} · {{ formatUpdatedAt(row.updatedAt) }}</template></el-table-column>
        <el-table-column label="操作" :width="compactTable ? 72 : 130" :fixed="compactTable ? false : 'right'" align="center">
          <template #default="{ row }">
            <el-button v-hasPermi="['system:ai:knowledge:edit']" link type="primary" @click="openDocumentEdit(row)">编辑</el-button>
            <el-button v-hasPermi="['system:ai:knowledge:edit']" link type="danger" @click="removeDocument(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑知识' : '新增知识'" width="min(680px, calc(100vw - 32px))" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="问题 / 标题" prop="question">
          <el-input v-model="form.question" maxlength="255" show-word-limit placeholder="例如：如何申请退款？" />
        </el-form-item>
        <el-form-item label="资料类型" prop="sourceType">
          <el-select v-model="form.sourceType" class="product-select">
            <el-option label="常见问题" value="FAQ" />
            <el-option label="商城政策" value="POLICY" />
            <el-option label="商品说明" value="PRODUCT" />
          </el-select>
        </el-form-item>
        <el-form-item label="回答 / 内容" prop="answer">
          <el-input v-model="form.answer" type="textarea" :rows="8" maxlength="10000" show-word-limit placeholder="填写已核实的商城规则或商品说明。不要写入密钥、用户隐私或临时库存价格。" />
        </el-form-item>
        <el-form-item label="关联商品" prop="productId">
          <div class="scope-control">
            <el-checkbox v-model="isGlobal" @change="toggleGlobal">通用知识</el-checkbox>
            <el-select v-model="form.productId" filterable remote clearable reserve-keyword :remote-method="searchProducts"
              :loading="loadingProducts" :disabled="isGlobal" placeholder="搜索并选择商品" class="product-select">
              <el-option v-for="product in productOptions" :key="product.id" :label="`${product.name}（#${product.id}）`" :value="product.id" />
            </el-select>
          </div>
          <div class="field-hint">通用知识适用于所有商品；关联商品资料会在用户查看该商品时一并检索。列表只显示当前账号可访问的在售商品。</div>
        </el-form-item>
        <el-form-item label="优先级" prop="priority">
          <el-input-number v-model="form.priority" :min="0" :max="10000" :precision="0" controls-position="right" />
          <span class="field-hint inline-hint">数值越高越优先参与候选排序</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveKnowledge">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="documentDialogVisible" :title="documentForm.id ? '编辑知识文档' : '新增知识文档'" width="min(760px, calc(100vw - 32px))" destroy-on-close>
      <el-form ref="documentFormRef" :model="documentForm" :rules="documentRules" label-width="100px">
        <el-form-item label="文档标题" prop="title"><el-input v-model="documentForm.title" maxlength="200" show-word-limit placeholder="例如：退换货与售后政策" /></el-form-item>
        <el-form-item label="资料类型"><el-select v-model="documentForm.sourceType" class="product-select"><el-option label="商城政策" value="POLICY" /><el-option label="商品说明" value="PRODUCT" /><el-option label="常见问题" value="FAQ" /></el-select></el-form-item>
        <el-form-item label="文档正文" prop="content"><el-input v-model="documentForm.content" type="textarea" :rows="14" maxlength="30000" show-word-limit placeholder="粘贴已核实的政策或说明。建议按主题分段，不要写入密钥、用户隐私或临时库存价格。" /></el-form-item>
        <el-form-item label="关联商品">
          <div class="scope-control">
            <el-checkbox v-model="documentIsGlobal" @change="toggleDocumentGlobal">通用知识</el-checkbox>
            <el-select v-model="documentForm.productId" filterable remote clearable reserve-keyword :remote-method="searchProducts" :loading="loadingProducts" :disabled="documentIsGlobal" placeholder="搜索并选择商品" class="product-select">
              <el-option v-for="product in productOptions" :key="product.id" :label="`${product.name}（#${product.id}）`" :value="product.id" />
            </el-select>
          </div>
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="documentDialogVisible = false">取消</el-button><el-button type="primary" :loading="savingDocument" @click="saveDocument">保存文档</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { useWindowSize } from '@vueuse/core'
import { addAiKnowledge, addAiKnowledgeDocument, deleteAiKnowledge, deleteAiKnowledgeDocument, getAiKnowledgeMetrics, listAiKnowledge, listAiKnowledgeDocuments, updateAiKnowledge, updateAiKnowledgeDocument, updateAiKnowledgeDocumentStatus, updateAiKnowledgeStatus } from '@/api/system/aiKnowledge'
import { listProduct } from '@/api/system/product'

const loading = ref(false)
const loadingMetrics = ref(false)
const saving = ref(false)
const savingDocument = ref(false)
const dialogVisible = ref(false)
const documentDialogVisible = ref(false)
const errorMessage = ref('')
const keyword = ref('')
const { width } = useWindowSize()
const compactTable = computed(() => width.value <= 720)
const knowledgeRows = ref([])
const documentRows = ref([])
const loadingDocuments = ref(false)
const documentError = ref('')
const documentStatusUpdatingId = ref(null)
const productOptions = ref([])
const formRef = ref()
const documentFormRef = ref()
const isGlobal = ref(true)
const documentIsGlobal = ref(true)
const loadingProducts = ref(false)
const statusUpdatingId = ref(null)
let productSearchRequestId = 0
const metrics = reactive({})
const form = reactive({ id: null, question: '', answer: '', productId: null, priority: 0, sourceType: 'FAQ' })
const documentForm = reactive({ id: null, title: '', content: '', productId: null, sourceType: 'POLICY' })
const rules = {
  question: [{ required: true, message: '请填写问题或标题', trigger: 'blur' }, { max: 255, message: '最多 255 个字符', trigger: 'blur' }],
  answer: [{ required: true, message: '请填写回答或内容', trigger: 'blur' }, { max: 10000, message: '最多 10000 个字符', trigger: 'blur' }]
}
const documentRules = {
  title: [{ required: true, message: '请填写文档标题', trigger: 'blur' }, { max: 200, message: '最多 200 个字符', trigger: 'blur' }],
  content: [{ required: true, message: '请填写文档正文', trigger: 'blur' }, { max: 30000, message: '最多 30000 个字符', trigger: 'blur' }]
}

const filteredRows = computed(() => {
  const query = keyword.value.trim().toLocaleLowerCase()
  if (!query) return knowledgeRows.value
  return knowledgeRows.value.filter(row => `${row.question || ''}\n${row.answer || ''}`.toLocaleLowerCase().includes(query))
})

function percent(value) {
  return `${Math.round((Number(value) || 0) * 100)}%`
}

function sourceLabel(type) {
  return ({ FAQ: '常见问题', POLICY: '商城政策', PRODUCT: '商品说明' })[type] || '常见问题'
}

function formatUpdatedAt(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

async function loadKnowledge() {
  loading.value = true
  errorMessage.value = ''
  try {
    const response = await listAiKnowledge()
    if (response?.code !== 200 || !Array.isArray(response.data)) throw new Error(response?.msg || '知识库返回格式异常')
    knowledgeRows.value = response.data
  } catch (error) {
    errorMessage.value = error?.message || '知识库加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function loadMetrics() {
  loadingMetrics.value = true
  try {
    const response = await getAiKnowledgeMetrics()
    if (response?.code !== 200 || !response.data || typeof response.data !== 'object') throw new Error(response?.msg || '统计返回格式异常')
    Object.assign(metrics, response.data)
  } catch (error) {
    ElMessage.warning(error?.message || '统计加载失败')
  } finally {
    loadingMetrics.value = false
  }
}

async function loadDocuments() {
  loadingDocuments.value = true
  documentError.value = ''
  try {
    const response = await listAiKnowledgeDocuments()
    if (response?.code !== 200 || !Array.isArray(response.data)) throw new Error(response?.msg || '文档列表返回格式异常')
    documentRows.value = response.data
  } catch (error) {
    documentError.value = error?.message || '文档列表加载失败，请先确认已执行 service/ai_knowledge.sql'
  } finally {
    loadingDocuments.value = false
  }
}

function resetDocumentForm(row = null) {
  documentForm.id = row?.id ?? null
  documentForm.title = row?.title ?? ''
  documentForm.content = row?.content ?? ''
  documentForm.productId = row?.productId ?? null
  documentForm.sourceType = row?.sourceType ?? 'POLICY'
  documentIsGlobal.value = row?.productId == null
  productOptions.value = row?.productId == null ? [] : [{ id: row.productId, name: `商品 #${row.productId}` }]
  documentFormRef.value?.clearValidate()
}

function openDocumentCreate() { resetDocumentForm(); documentDialogVisible.value = true }
function openDocumentEdit(row) { resetDocumentForm(row); documentDialogVisible.value = true }
function toggleDocumentGlobal(value) { if (value) { documentForm.productId = null; productOptions.value = [] } }

async function saveDocument() {
  const valid = await documentFormRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!documentIsGlobal.value && (!Number.isInteger(Number(documentForm.productId)) || Number(documentForm.productId) < 1)) {
    ElMessage.warning('请选择有效的商品，或切换为通用知识')
    return
  }
  const payload = { ...(documentForm.id == null ? {} : { id: documentForm.id }), title: documentForm.title.trim(), content: documentForm.content.trim(), sourceType: documentForm.sourceType, productId: documentIsGlobal.value ? null : Number(documentForm.productId) }
  savingDocument.value = true
  try {
    const response = documentForm.id == null ? await addAiKnowledgeDocument(payload) : await updateAiKnowledgeDocument(payload)
    if (response?.code !== 200) throw new Error(response?.msg || '保存文档失败')
    ElMessage.success('知识文档已保存，检索切片将按新内容生成')
    documentDialogVisible.value = false
    await loadDocuments()
  } catch (error) { ElMessage.error(error?.message || '保存文档失败') }
  finally { savingDocument.value = false }
}

async function changeDocumentStatus(row, enabled) {
  documentStatusUpdatingId.value = row.id
  try {
    const response = await updateAiKnowledgeDocumentStatus(row.id, enabled ? 1 : 0)
    if (response?.code !== 200) throw new Error(response?.msg || '状态更新失败')
    await loadDocuments()
  } catch (error) { ElMessage.error(error?.message || '状态更新失败') }
  finally { documentStatusUpdatingId.value = null }
}

async function removeDocument(row) {
  try {
    await ElMessageBox.confirm(`确定删除“${row.title}”吗？该文档会立即退出检索。`, '删除知识文档', { type: 'warning' })
    const response = await deleteAiKnowledgeDocument(row.id)
    if (response?.code !== 200) throw new Error(response?.msg || '删除文档失败')
    ElMessage.success('知识文档已删除')
    await loadDocuments()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(error?.message || '删除文档失败')
  }
}

function resetForm(row = null) {
  form.id = row?.id ?? null
  form.question = row?.question ?? ''
  form.answer = row?.answer ?? ''
  form.productId = row?.productId ?? null
  form.priority = row?.priority ?? 0
  form.sourceType = row?.sourceType ?? 'FAQ'
  isGlobal.value = row?.productId == null
  productOptions.value = row?.productId == null ? [] : [{ id: row.productId, name: `商品 #${row.productId}` }]
  formRef.value?.clearValidate()
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row) {
  resetForm(row)
  dialogVisible.value = true
}

function toggleGlobal(value) {
  if (value) {
    form.productId = null
    productOptions.value = []
  }
}

async function searchProducts(query = '') {
  const requestId = ++productSearchRequestId
  loadingProducts.value = true
  try {
    const response = await listProduct({ pageNum: 1, pageSize: 30, status: 1, name: query.trim() })
    if (requestId !== productSearchRequestId) return
    if (response?.code !== 200 || !Array.isArray(response.rows)) throw new Error(response?.msg || '商品列表返回格式异常')
    const selectedProductId = documentDialogVisible.value ? documentForm.productId : form.productId
    const selected = productOptions.value.filter(product => product.id === selectedProductId)
    const matches = response.rows.map(product => ({ id: product.id, name: product.name || `商品 #${product.id}` }))
    productOptions.value = [...new Map([...selected, ...matches].map(product => [product.id, product])).values()]
  } catch (error) {
    if (requestId === productSearchRequestId) ElMessage.warning(error?.message || '商品搜索失败')
  } finally {
    if (requestId === productSearchRequestId) loadingProducts.value = false
  }
}

async function saveKnowledge() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (!isGlobal.value && (!Number.isInteger(Number(form.productId)) || Number(form.productId) < 1)) {
    ElMessage.warning('请选择有效的商品，或切换为通用知识')
    return
  }
  const payload = {
    ...(form.id == null ? {} : { id: form.id }),
    question: form.question.trim(),
    answer: form.answer.trim(),
    productId: isGlobal.value ? null : Number(form.productId),
    priority: Number(form.priority) || 0,
    sourceType: form.sourceType
  }
  saving.value = true
  try {
    const response = form.id == null ? await addAiKnowledge(payload) : await updateAiKnowledge(payload)
    if (response?.code !== 200) throw new Error(response?.msg || '保存失败')
    ElMessage.success('知识已保存')
    dialogVisible.value = false
    await loadKnowledge()
  } catch (error) {
    ElMessage.error(error?.message || '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function changeStatus(row, enabled) {
  statusUpdatingId.value = row.id
  try {
    const response = await updateAiKnowledgeStatus(row.id, enabled ? 1 : 0)
    if (response?.code !== 200) throw new Error(response?.msg || '状态更新失败')
    ElMessage.success(enabled ? '知识已启用' : '知识已停用')
    await loadKnowledge()
  } catch (error) {
    ElMessage.error(error?.message || '状态更新失败，请稍后重试')
  } finally {
    statusUpdatingId.value = null
  }
}

async function removeRow(row) {
  try {
    await ElMessageBox.confirm(`确定删除“${row.question}”吗？删除后该知识将不再参与检索。`, '删除知识', { type: 'warning' })
    const response = await deleteAiKnowledge(row.id)
    if (response?.code !== 200) throw new Error(response?.msg || '删除失败')
    ElMessage.success('知识已删除')
    await loadKnowledge()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(error?.message || '删除失败，请稍后重试')
  }
}

onMounted(() => {
  loadKnowledge()
  loadDocuments()
  loadMetrics()
})
</script>

<style scoped>
.intro-card, .knowledge-card { border: 1px solid var(--el-border-color-lighter); border-radius: 10px; }
.knowledge-card { margin-top: 16px; }
.intro-heading, .toolbar, .toolbar-actions, .scope-control { display: flex; align-items: center; }
.intro-heading, .toolbar { justify-content: space-between; gap: 16px; }
.intro-heading h2 { margin: 0; font-size: 18px; color: var(--el-text-color-primary); }
.section-title { margin: 0 0 4px; font-size: 16px; color: var(--el-text-color-primary); }
.intro-heading p { margin: 7px 0 0; color: var(--el-text-color-secondary); font-size: 13px; line-height: 1.6; }
.metrics-row { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 125px), 1fr)); gap: 8px; margin-top: 14px; }
.metric { display: flex; flex-direction: column; gap: 6px; min-width: 0; padding: 10px 12px; border-radius: 8px; background: var(--el-fill-color-light); }
.metric span, .metrics-note, .field-hint, .table-footnote { color: var(--el-text-color-secondary); font-size: 12px; }
.metric strong { color: var(--shop-accent-strong); font-size: 18px; font-weight: 600; overflow-wrap: anywhere; }
.metrics-note { margin-top: 10px; line-height: 1.6; }
.toolbar { margin-bottom: 16px; }
.toolbar-actions { gap: 8px; }
.keyword-input { max-width: 360px; }
.error-alert { margin-bottom: 14px; }
.answer-cell { display: -webkit-box; overflow: hidden; line-height: 1.6; white-space: pre-line; -webkit-box-orient: vertical; -webkit-line-clamp: 3; }
.compact-meta { display: block; color: var(--shop-muted); }
.table-footnote { padding-top: 12px; line-height: 1.6; }
.scope-control { flex-wrap: wrap; gap: 8px 14px; min-width: 0; }
.product-select { width: min(320px, 100%); }
.field-hint { display: block; margin-top: 4px; line-height: 1.5; }
.inline-hint { display: inline-block; margin: 0 0 0 10px; }
@media (max-width: 720px) {
  .intro-heading, .toolbar { align-items: stretch; flex-direction: column; }
  .gogo-knowledge :deep(.el-card__body) { padding: 10px; }
  .gogo-knowledge :deep(.el-table .el-button) { display: flex; margin: 2px auto; }
  .keyword-input { max-width: none; }
  .toolbar-actions { justify-content: flex-end; }
}
</style>
