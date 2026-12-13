<template>
  <div class="app-container">
    <WorkspaceHeading :title="shops ? '店铺与商家账号' : '商品推荐'" :count="failed || loading ? undefined : total"
      :unit="shops ? '家' : '款'" :description="shops ? '核对店主、营业状态和店铺推荐顺序。' : '管理热门标记与推荐顺序。价格、库存由所属店铺维护。'">
      <RouterLink :to="shops ? '/platform/recommendations' : '/platform/shops'">{{ shops ? '商品推荐' : '店铺与商家账号' }} →</RouterLink>
    </WorkspaceHeading>
    <el-tag v-if="categoryId" closable @close="router.replace({ path: route.path })">平台类目 · {{ route.query.category || categoryId }}</el-tag>
    <form class="platform-filters" @submit.prevent="search">
      <el-input v-model="name" :placeholder="shops ? '店铺名称或商家账号' : '商品名称'" :aria-label="shops ? '店铺名称或商家账号' : '商品名称'" clearable @clear="search" />
      <el-select v-if="!shops" v-model="hotFlag" placeholder="全部推荐状态" clearable aria-label="推荐状态" @change="search">
        <el-option label="已推荐" :value="1" />
        <el-option label="未推荐" :value="0" />
      </el-select>
      <el-button native-type="submit" type="primary">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
    </form>
    <el-alert v-if="failed" title="列表加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <section v-else v-loading="loading" :aria-busy="loading" class="catalog-records">
      <el-empty v-if="!rows.length && !loading" description="暂无符合条件的结果" />
      <article v-for="row in rows" :key="row.id" class="catalog-record" :class="{ attention: shops && (!row.ownerName || row.status !== 1) }">
        <div class="record-name">
          <el-image v-if="image(row)" :src="image(row)" fit="contain" lazy>
            <template #error><el-icon><Box /></el-icon></template>
          </el-image>
          <el-icon v-else class="record-placeholder"><Box /></el-icon>
          <div>
            <strong>{{ row.shopName || row.name }}</strong>
            <small>#{{ row.id }} <template v-if="!shops">· {{ row.category?.name || '未分类' }} · {{ row.shopId ? '店铺 #' + row.shopId : '平台商品' }}</template></small>
          </div>
        </div>
        <div class="record-meta">
          <template v-if="shops">
            <b v-if="row.ownerName">{{ row.ownerName }} · #{{ row.userId }}</b>
            <b v-else class="missing">{{ row.userId ? '原店主不可用 · #' + row.userId : '待绑定账号' }}</b>
            <small>销量 {{ row.salesCount ?? 0 }} · 关注 {{ row.followerCount ?? 0 }}</small>
          </template>
          <template v-else>
            <b>{{ row.hotFlag === 1 ? '已推荐' : '未推荐' }}</b>
            <small>¥{{ Number(row.price).toFixed(2) }} · 库存 {{ row.stock }}</small>
          </template>
        </div>
        <div class="record-state">
          <el-tag round :type="row.status === 1 ? 'success' : 'warning'">
            {{ shops ? (shopStatuses[row.status] || '未知') : (row.status === 1 ? '已上架' : '已下架') }}
          </el-tag>
          <small>优先级 {{ row.recommendationRank ?? 0 }}</small>
        </div>
        <div class="record-actions">
          <el-button v-if="shops" text type="primary" @click="open(row, 'owner')">绑定账号</el-button>
          <el-button v-if="shops" text type="primary" @click="open(row, 'status')">营业状态</el-button>
          <el-button plain type="primary" @click="open(row, 'recommendation')">编辑推荐</el-button>
        </div>
      </article>
    </section>
    <pagination v-if="total > 0" :total="total" v-model:page="page" v-model:limit="pageSize" @pagination="load" />
    <el-dialog v-model="visible" class="shop-workflow-dialog" :title="titles[action]" width="480px"
      align-center append-to-body :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
      <el-form label-position="top" :disabled="saving" @submit.prevent="save">
        <strong>{{ draft.label }} · #{{ draft.id }}</strong>
        <dl class="platform-changes">
          <div><dt>当前</dt><dd>{{ before }}</dd></div>
          <div><dt>保存后</dt><dd>{{ after }}</dd></div>
        </dl>
        <template v-if="action === 'owner'">
          <p class="platform-hint">绑定后仅新店主能管理本店，原店主将失去管理权限。</p>
          <el-form-item label="新店主">
            <el-select v-model="draft.userId" filterable remote :remote-method="findOwners" :loading="finding"
              placeholder="搜索商家账号、昵称或 ID" aria-label="新店主" no-data-text="未找到可用商家账号">
              <el-option v-for="owner in owners" :key="owner.userId" :value="owner.userId"
                :label="`${owner.userName} · ${owner.nickName} (#${owner.userId})`" :disabled="!!owner.shopName">
                {{ owner.userName }} · {{ owner.shopName ? '已绑定 ' + owner.shopName : owner.nickName }}
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="绑定原因"><el-input v-model="draft.reason" type="textarea" aria-label="绑定原因" maxlength="200" /></el-form-item>
        </template>
        <el-form-item v-else-if="action === 'status'" label="营业状态">
          <el-select v-model="draft.status" aria-label="营业状态">
            <el-option v-for="(label, value) in shopStatuses" :key="value" :label="label" :value="Number(value)" />
          </el-select>
        </el-form-item>
        <template v-else>
          <el-form-item v-if="!shops" label="列入热门商品"><el-switch v-model="draft.recommended" aria-label="列入热门商品" /></el-form-item>
          <el-form-item v-if="shops || draft.recommended" label="推荐优先级"><el-input-number v-model="draft.rank" aria-label="推荐优先级" :min="0" :max="9999" :precision="0" /></el-form-item>
          <p class="platform-hint">{{ shops || draft.recommended ? '数值越大，推荐位置越靠前。' : '开启热门推荐后可设置优先级，关闭并保存会将优先级归零。' }}</p>
        </template>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { Box } from '@element-plus/icons-vue'
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  bindPlatformShop, changePlatformShopStatus, findMerchantAccounts, listPlatformShops, listRecommendedProducts,
  saveProductRecommendation, saveShopRecommendation
} from '@/api/system/platform'

const props = defineProps({ shops: Boolean })
const shopStatuses = { 1: '营业中', 2: '已关闭', 3: '审核中' }
const titles = { owner: '绑定商家账号', status: '调整营业状态', recommendation: '编辑热门推荐' }
const route = useRoute()
const router = useRouter()
const categoryId = ref()
const name = ref('')
const hotFlag = ref()
const owners = ref([])
const finding = ref(false)
let ownerRequest = 0
const rows = ref([])
const page = ref(1)
const pageSize = ref(15)
const total = ref(0)
const failed = ref(false)
const loading = ref(true)
const saving = ref(false)
const visible = ref(false)
const action = ref('')
const draft = reactive({})
let loadId = 0
const original = ref({})
const before = computed(() => {
  if (action.value === 'owner') return draft.previousOwnerId ? (draft.ownerName || '原账号不可用') + ' · #' + draft.previousOwnerId : '待绑定'
  if (action.value === 'status') return shopStatuses[original.value.status]
  return rankLabel(original.value.hotFlag === 1, original.value.recommendationRank)
})
const after = computed(() => {
  if (action.value === 'status') return shopStatuses[draft.status]
  if (action.value === 'recommendation') return rankLabel(draft.recommended, draft.rank)
  if (!draft.userId) return '请选择店主'
  const owner = owners.value.find(item => item.userId === draft.userId)
  return (owner?.userName || '新店主') + ' · #' + draft.userId
})
function rankLabel(recommended, rank) {
  return props.shops || recommended ? '推荐优先级 ' + (rank ?? 0) : '不推荐 · 优先级 0'
}
function image(row) {
  const path = props.shops ? row.shopLogo : row.mainImage
  if (!path || path.endsWith('/blind_box_mystery.jpg')) return ''
  return /^https?:/.test(path) ? path : import.meta.env.VITE_APP_BASE_API + path
}
function resetFilters() {
  name.value = ''
  hotFlag.value = undefined
  if (categoryId.value || route.query.name) router.replace({ path: route.path })
  else search()
}

async function load() {
  const requestId = ++loadId
  failed.value = false
  loading.value = true
  try {
    const query = { name: name.value.trim(), pageNum: page.value, pageSize: pageSize.value }
    const result = await (props.shops ? listPlatformShops(query) : listRecommendedProducts({ ...query, hotFlag: hotFlag.value, categoryId: categoryId.value }))
    if (requestId !== loadId) return
    rows.value = result.rows || []
    total.value = result.total || 0
  } catch {
    if (requestId === loadId) failed.value = true
  } finally {
    if (requestId === loadId) loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

async function findOwners(keyword) {
  const id = ++ownerRequest
  finding.value = true
  try {
    const result = await findMerchantAccounts(keyword)
    if (id === ownerRequest) owners.value = result.data
  } catch {
    if (id === ownerRequest) owners.value = []
  } finally {
    if (id === ownerRequest) finding.value = false
  }
}

function open(row, mode) {
  original.value = row
  action.value = mode
  if (mode === 'owner') findOwners('')
  Object.assign(draft, {
    id: row.id, label: row.shopName || row.name, previousOwnerId: row.userId, ownerName: row.ownerName,
    userId: null, reason: '', status: row.status,
    recommended: row.hotFlag === 1, rank: row.recommendationRank ?? 0
  })
  visible.value = true
}

async function save() {
  if (saving.value) return
  if (action.value === 'owner' && (!draft.userId || !draft.reason.trim())) {
    ElMessage.warning('请选择新店主并填写绑定原因')
    return
  }
  saving.value = true
  try {
    if (action.value === 'owner') await bindPlatformShop(draft.id, {
      userId: draft.userId, previousOwnerId: draft.previousOwnerId, reason: draft.reason.trim()
    })
    else if (action.value === 'status') await changePlatformShopStatus(draft.id, draft.status)
    else if (props.shops) await saveShopRecommendation(draft.id, draft.rank ?? 0)
    else await saveProductRecommendation(draft.id, { recommended: draft.recommended, rank: draft.rank ?? 0 })
    visible.value = false
    ElMessage.success('已保存')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

watch([() => props.shops, () => route.query], () => {
  visible.value = false
  hotFlag.value = undefined
  categoryId.value = !props.shops && /^[1-9]\d*$/.test(route.query.categoryId) ? route.query.categoryId : undefined
  name.value = typeof route.query.name === 'string' ? route.query.name : ''
  rows.value = []
  search()
}, { immediate: true })
</script>

<style scoped>
.workspace-heading a { color: var(--shop-accent); font-size: 14px; }
.platform-filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding: 12px;
  margin-block: 14px;
  background: var(--shop-page);
  border-radius: 12px;
}
.platform-filters .el-input { max-width: 330px; flex: 1 1 210px; }
.platform-filters .el-select { width: min(160px, 100%); }
.platform-filters .el-button, .record-actions .el-button { margin: 0; }
.catalog-records { min-height: 96px; }
.catalog-record {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(0, 1fr) minmax(105px, .65fr) auto;
  align-items: center;
  gap: 10px 16px;
  padding: 16px 10px;
  border-bottom: 1px solid var(--shop-line);
  transition: background-color .18s;
}
.catalog-record:hover { background: var(--shop-page); }
.catalog-record.attention { box-shadow: inset 3px 0 #d78928; }
.record-meta b, .record-name strong { font-weight: 600; overflow-wrap: anywhere; }
.record-meta .missing { color: #a4550b; }
.record-name { display: flex; align-items: center; gap: 12px; }
.record-name > div { min-width: 0; }
.record-name .el-image, .record-placeholder {
  flex: 0 0 52px;
  height: 52px;
  background: white;
  border: 1px solid var(--shop-line);
  display: grid;
  place-items: center;
  border-radius: 12px;
  font-size: 20px;
  color: var(--shop-muted);
}
.catalog-record small { display: block; margin-top: 5px; font-size: 12px; color: var(--shop-muted); }
.record-actions { display: flex; gap: 4px; justify-content: end; align-items: center; flex-wrap: wrap; }
.record-actions .el-button { padding-inline: 9px; }
.platform-hint { color: var(--shop-muted); font-size: 13px; line-height: 1.6; }
.platform-changes { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; border-radius: 12px; background: var(--shop-page); }
.platform-changes div { min-width: 0; padding: 12px; }
.platform-changes div:last-child { border-radius: inherit; background: var(--shop-accent-soft); color: var(--shop-accent-strong); }
.platform-changes dt { font-size: 12px; }
.platform-changes dd { font-weight: 600; margin: 6px 0 0; line-height: 1.6; overflow-wrap: anywhere; }
@media (max-width: 1120px) {
  .catalog-record { grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr) auto; }
  .record-actions { grid-column: 1 / -1; }
}
@media (max-width: 660px) {
  .platform-filters { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; padding: 9px; }
  .platform-filters .el-input, .platform-filters .el-select { grid-column: 1 / -1; max-width: none; width: 100%; }
  .catalog-record { grid-template-columns: minmax(0, 1fr) auto; padding-inline: 6px; }
  .record-state { text-align: right; }
  .record-name { grid-column: 1 / -1; }
  .record-actions .el-button { flex: 1; padding-inline: 4px; font-size: 13px; min-height: 38px; }
}
</style>
