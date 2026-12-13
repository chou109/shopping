<template>
  <div class="app-container gogo-knowledge">
    <WorkspaceHeading title="逛逛知识库" description="维护逛逛可引用的常见问题、商城政策与商品说明。">
      <el-button :icon="Refresh" :loading="loadingMetrics" @click="loadMetrics">刷新统计</el-button>
      <RouterLink to="/platform/support">人工客服 →</RouterLink>
    </WorkspaceHeading>
    <el-alert v-if="metricsError" title="统计加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="loadMetrics">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="!metrics" :rows="4" animated />
    <section v-else class="knowledge-overview" v-loading="loadingMetrics" aria-label="逛逛服务统计">
      <div class="metrics-row">
        <div><span>会话请求</span><strong>{{ metrics.requests }}</strong></div>
        <div><span>知识引用覆盖率</span><strong>{{ metrics.knowledgeCitationRate == null ? '暂无样本' : percent(metrics.knowledgeCitationRate) }}</strong></div>
        <div><span>平均响应</span><strong>{{ Math.round(metrics.averageResponseMs || 0) }} ms</strong></div>
        <div><span>转人工率</span><strong>{{ percent(metrics.handoffRate) }}</strong></div>
      </div>
      <details class="more-metrics">
        <summary>{{ metrics.periodDays ? '近 ' + metrics.periodDays + ' 天' : '本次服务启动以来' }} · 检索、工具与模型用量</summary>
        <dl>
          <div><dt>候选资料返回率</dt><dd>{{ percent(metrics.retrievalHitRate) }}</dd></div>
          <div><dt>无知识候选率</dt><dd>{{ percent(metrics.retrievalNoCandidateRate) }}</dd></div>
          <div><dt>工具调用 / 成功率</dt><dd>{{ metrics.toolCalls }} 次 / {{ percent(metrics.toolSuccessRate) }}</dd></div>
          <div v-if="metrics.responseP95Ms != null"><dt>响应 P50 / P95</dt><dd>{{ metrics.responseP50Ms }} / {{ metrics.responseP95Ms }} ms</dd></div>
          <div><dt>输入 / 输出 Token</dt><dd>{{ metrics.promptTokens }} / {{ metrics.completionTokens }}</dd></div>
          <div><dt>估算模型费用</dt><dd>{{ Number(metrics.estimatedCost || 0).toFixed(6) }}</dd></div>
        </dl>
        <p>{{ metrics.periodDays ? '统计记录在服务重启后保留。' : '数据库统计未启用，服务重启后清零。' }}引用覆盖率统计有候选资料且成功回答的请求。引用正确率需通过标注评测核实。</p>
      </details>
    </section>

    <el-tabs v-model="tab" @tab-change="resetFilter">
      <el-tab-pane name="questions" :label="'问答知识 · ' + knowledgeRows.length" />
      <el-tab-pane name="documents" :label="'长文档 · ' + documentRows.length" />
    </el-tabs>
    <p class="source-help">{{ isDocument ? '长文档按段落切片检索，引用保留原文档来源。' : '停用后立即退出后续检索。编辑或启停资料会递增版本号。' }}</p>
    <div class="knowledge-toolbar">
      <el-input v-model="keyword" clearable :placeholder="isDocument ? '搜索标题或正文' : '搜索问题或答案'" aria-label="检索知识" :prefix-icon="Search" />
      <el-select v-model="enabled" clearable placeholder="全部状态" aria-label="知识状态">
        <el-option label="启用" :value="1" /><el-option label="停用" :value="0" />
      </el-select>
      <div>
        <el-button :icon="Refresh" :loading="busy" @click="refresh">刷新</el-button>
        <el-button v-hasPermi="['system:ai:knowledge:edit']" type="primary" :icon="Plus" @click="isDocument ? openDocumentCreate() : openCreate()">{{ isDocument ? '新增文档' : '新增知识' }}</el-button>
      </div>
    </div>
    <el-alert v-if="error" :title="error" type="error" :closable="false">
      <el-button link type="primary" @click="refresh">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="busy && !filteredRows.length" :rows="4" animated />
    <el-empty v-else-if="!filteredRows.length" :description="keyword || enabled != null ? '没有符合筛选条件的资料' : '暂无资料'">
      <el-button v-if="keyword || enabled != null" @click="resetFilter">清除筛选</el-button>
    </el-empty>
    <section v-else v-loading="busy" aria-label="知识资料">
      <article v-for="row in filteredRows" :key="tab + row.id" class="knowledge-entry" :class="{ disabled: row.enabled === 0 }">
        <div>
          <div class="entry-meta">
            <el-tag size="small" :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag>
            <b>{{ sourceLabel(row.sourceType) }}</b>
            <span>{{ row.productId == null ? '通用' : '商品 #' + row.productId }}</span>
            <span v-if="!isDocument">优先级 {{ row.priority }}</span>
          </div>
          <h2>{{ isDocument ? row.title : row.question }}</h2>
          <details class="knowledge-body">
            <summary>查看全文</summary>
            <div>{{ isDocument ? row.content : row.answer }}</div>
          </details>
          <p class="preview">{{ isDocument ? row.content : row.answer }}</p>
          <small>v{{ row.version || 1 }} · {{ formatUpdatedAt(row.updatedAt) }}</small>
        </div>
        <div v-hasPermi="['system:ai:knowledge:edit']" class="entry-actions">
          <el-switch :model-value="row.enabled !== 0" :aria-label="'启用' + (isDocument ? row.title : row.question)"
            :loading="updatingId === row.id" :disabled="updatingId != null"
            @change="value => isDocument ? changeDocumentStatus(row, value) : changeStatus(row, value)" />
          <el-button link type="primary" @click="isDocument ? openDocumentEdit(row) : openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="isDocument ? removeDocument(row) : removeRow(row)">删除</el-button>
        </div>
      </article>
    </section>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑知识' : '新增知识'" width="680px" :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving" destroy-on-close append-to-body align-center>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" :disabled="saving">
        <el-form-item label="问题 / 标题" prop="question">
          <el-input v-model="form.question" maxlength="255" show-word-limit placeholder="例如：如何申请退款？" />
        </el-form-item>
        <el-form-item label="资料类型" prop="sourceType">
          <el-select v-model="form.sourceType" class="product-select" aria-label="资料类型">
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
              :loading="loadingProducts" v-if="!isGlobal" placeholder="搜索并选择商品" class="product-select">
              <el-option v-for="product in productOptions" :key="product.id" :label="`${product.name}（#${product.id}）`" :value="product.id" />
            </el-select>
          </div>
          <div class="field-hint">通用知识适用于所有商品。关联商品资料会在用户查看该商品时一并检索。列表只显示当前账号可访问的在售商品。</div>
        </el-form-item>
        <el-form-item label="优先级" prop="priority">
          <el-input-number v-model="form.priority" :min="0" :max="10000" :precision="0" controls-position="right" />
          <span class="field-hint inline-hint">数值越高越优先参与候选排序</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveKnowledge">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="documentDialogVisible" :title="documentForm.id ? '编辑知识文档' : '新增知识文档'" width="760px" :close-on-click-modal="false" :close-on-press-escape="!savingDocument" :show-close="!savingDocument" destroy-on-close append-to-body align-center>
      <el-form ref="documentFormRef" :model="documentForm" :rules="documentRules" label-position="top" :disabled="savingDocument">
        <el-form-item label="文档标题" prop="title"><el-input v-model="documentForm.title" maxlength="200" show-word-limit placeholder="例如：退换货与售后政策" /></el-form-item>
        <el-form-item label="资料类型"><el-select v-model="documentForm.sourceType" class="product-select"><el-option label="商城政策" value="POLICY" /><el-option label="商品说明" value="PRODUCT" /><el-option label="常见问题" value="FAQ" /></el-select></el-form-item>
        <el-form-item label="文档正文" prop="content"><el-input v-model="documentForm.content" type="textarea" :rows="14" maxlength="30000" show-word-limit placeholder="粘贴已核实的政策或说明。建议按主题分段，不要写入密钥、用户隐私或临时库存价格。" /></el-form-item>
        <el-form-item label="关联商品">
          <div class="scope-control">
            <el-checkbox v-model="documentIsGlobal" @change="toggleDocumentGlobal">通用知识</el-checkbox>
            <el-select v-model="documentForm.productId" filterable remote clearable reserve-keyword :remote-method="searchProducts" :loading="loadingProducts" v-if="!documentIsGlobal" placeholder="搜索并选择商品" class="product-select">
              <el-option v-for="product in productOptions" :key="product.id" :label="`${product.name}（#${product.id}）`" :value="product.id" />
            </el-select>
          </div>
        </el-form-item>
      </el-form>
      <template #footer><el-button :disabled="savingDocument" @click="documentDialogVisible = false">取消</el-button><el-button type="primary" :loading="savingDocument" @click="saveDocument">保存文档</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import WorkspaceHeading from '@/components/WorkspaceHeading'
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
const tab = ref('questions')
const enabled = ref()
const isDocument = computed(() => tab.value === 'documents')
const busy = computed(() => isDocument.value ? loadingDocuments.value : loading.value)
const updatingId = computed(() => isDocument.value ? documentStatusUpdatingId.value : statusUpdatingId.value)
const error = computed(() => isDocument.value ? documentError.value : errorMessage.value)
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
const metrics = ref(null)
const metricsError = ref(false)
const form = reactive({ id: null, question: '', answer: '', productId: null, priority: 0, sourceType: 'FAQ' })
const documentForm = reactive({ id: null, title: '', content: '', productId: null, sourceType: 'POLICY' })
const rules = {
  question: [{ required: true, whitespace: true, message: '请填写问题或标题', trigger: 'blur' }, { max: 255, message: '最多 255 个字符', trigger: 'blur' }],
  answer: [{ required: true, whitespace: true, message: '请填写回答或内容', trigger: 'blur' }, { max: 10000, message: '最多 10000 个字符', trigger: 'blur' }]
}
const documentRules = {
  title: [{ required: true, whitespace: true, message: '请填写文档标题', trigger: 'blur' }, { max: 200, message: '最多 200 个字符', trigger: 'blur' }],
  content: [{ required: true, whitespace: true, message: '请填写文档正文', trigger: 'blur' }, { max: 30000, message: '最多 30000 个字符', trigger: 'blur' }]
}

const filteredRows = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  const rows = isDocument.value ? documentRows.value : knowledgeRows.value
  return rows.filter(row => (enabled.value == null || row.enabled === enabled.value)
    && (!query || [row.question || row.title, row.answer || row.content].some(text => text?.toLowerCase().includes(query))))
})

function resetFilter() {
  keyword.value = ''
  enabled.value = undefined
}

function refresh() {
  return isDocument.value ? loadDocuments() : loadKnowledge()
}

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
    metrics.value = response.data
    metricsError.value = false
  } catch {
    metricsError.value = true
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
  ++productSearchRequestId
  loadingProducts.value = false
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
  if (savingDocument.value) return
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
  ++productSearchRequestId
  loadingProducts.value = false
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
  if (saving.value || !formRef.value) return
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
.knowledge-overview, .gogo-knowledge > .el-alert { margin-bottom: 20px; }
.knowledge-overview { background: var(--shop-page); border-radius: 14px; padding: 18px; }
.metrics-row, .more-metrics dl { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.metrics-row strong { display: block; color: var(--shop-ink); font-size: clamp(18px, 2vw, 25px); line-height: 1.5; letter-spacing: -.02em; margin-top: 6px; }
.metrics-row div:first-child strong { color: var(--shop-accent-strong); }
.metrics-row, .more-metrics, .entry-meta, .source-help, .knowledge-entry small, .field-hint {
  color: var(--shop-muted); font-size: 13px; line-height: 1.6; overflow-wrap: anywhere;
}
.knowledge-overview, .knowledge-entry small { font-variant-numeric: tabular-nums; }
.more-metrics { border-top: 1px solid var(--shop-line); margin-top: 16px; padding-top: 10px; }
.more-metrics dl { grid-template-columns: repeat(3, minmax(0, 1fr)); }
.more-metrics dd { margin: 2px 0; color: var(--shop-ink); font-weight: 600; }
.more-metrics p { margin: 4px 0; }
summary { color: var(--shop-accent-strong); cursor: pointer; font-size: 13px; }
.source-help { margin: 0 0 14px; }
.knowledge-toolbar { display: grid; grid-template-columns: minmax(160px, 340px) 148px 1fr; gap: 10px; margin-bottom: 16px; }
.knowledge-toolbar > div:last-child { text-align: right; }
.knowledge-entry {
  display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 16px;
  padding: 18px 12px; border-top: 1px solid var(--shop-line); overflow-wrap: anywhere; transition: background .18s;
}
.knowledge-entry.disabled { background: var(--shop-page); }
.knowledge-entry:is(:hover, :focus-within) { background: var(--shop-accent-soft); }
.entry-meta, .entry-actions { display: flex; flex-wrap: wrap; gap: 8px 12px; align-items: center; }
.entry-actions { align-self: start; }
.entry-actions .el-button { margin: 0; min-height: 34px; }
.knowledge-entry h2 { margin: 10px 0 6px; font-size: 16px; line-height: 1.55; font-weight: 650; color: var(--shop-ink); }
.knowledge-body { font-size: 14px; line-height: 1.7; margin-bottom: 6px; }
.knowledge-body[open] div { max-height: 44dvh; overflow: auto; white-space: pre-wrap; margin-top: 6px; }
.preview { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; line-height: 1.65; margin: 6px 0; }
.knowledge-body[open] + .preview { display: none; }
.scope-control { display: flex; align-items: center; gap: 10px; width: 100%; flex-wrap: wrap; }
.scope-control .product-select { flex: 1; min-width: min(240px, 100%); }
.field-hint { display: block; margin-top: 8px; }
.inline-hint { width: 100%; }
@media (max-width: 860px) {
  .metrics-row, .more-metrics dl, .knowledge-toolbar { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .knowledge-toolbar > div:last-child { grid-column: 1 / -1; text-align: left; }
}
@media (max-width: 600px) {
  .knowledge-overview { padding: 12px; }
  .knowledge-toolbar, .knowledge-entry { grid-template-columns: minmax(0, 1fr); }
  .knowledge-entry { gap: 8px; padding: 14px 6px; }
  .entry-actions { gap: 22px; }
}
</style>
