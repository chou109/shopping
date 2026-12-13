<template>
  <div class="app-container">
    <h2>{{ shops ? '店铺与商家账号' : '商品推荐' }}</h2>
    <el-tag v-if="categoryId" closable @close="router.replace({ path: route.path })">平台类目 · {{ route.query.category || categoryId }}</el-tag>
    <form class="platform-filters" @submit.prevent="search">
      <el-input v-model="name" :placeholder="shops ? '店铺名称或商家账号' : '商品名称'" :aria-label="shops ? '店铺名称或商家账号' : '商品名称'" clearable />
      <el-select v-if="!shops" v-model="hotFlag" placeholder="全部推荐状态" clearable aria-label="推荐状态" @change="search">
        <el-option label="已推荐" :value="1" />
        <el-option label="未推荐" :value="0" />
      </el-select>
      <el-button native-type="submit" type="primary">查询</el-button>
    </form>
    <el-alert v-if="failed" title="列表加载失败" type="error" :closable="false" />
    <el-table v-loading="loading" :data="rows" row-key="id" :empty-text="failed ? '请重试查询' : '暂无符合条件的结果'">
      <el-table-column prop="id" label="ID" width="85" />
      <el-table-column :prop="shops ? 'shopName' : 'name'" :label="shops ? '店铺' : '商品'" min-width="170" />
      <el-table-column v-if="shops" label="商家账号" min-width="140">
        <template #default="{ row }">
          <span v-if="row.ownerName">{{ row.ownerName }}（{{ row.userId }}）</span>
          <el-tag v-else type="warning">待绑定</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="shops" prop="salesCount" label="销量" width="85" />
      <el-table-column v-if="shops" prop="followerCount" label="关注" width="85" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">{{ shops ? (shopStatuses[row.status] || '未知') : (row.status === 1 ? '已上架' : '已下架') }}</template>
      </el-table-column>
      <el-table-column v-if="!shops" label="热门商品" width="110">
        <template #default="{ row }">{{ row.hotFlag === 1 ? '已推荐' : '未推荐' }}</template>
      </el-table-column>
      <el-table-column prop="recommendationRank" label="推荐优先级" width="110" />
      <el-table-column label="操作" min-width="225">
        <template #default="{ row }">
          <el-button v-if="shops" link type="primary" @click="open(row, 'owner')">绑定账号</el-button>
          <el-button v-if="shops" link type="primary" @click="open(row, 'status')">营业状态</el-button>
          <el-button link type="primary" @click="open(row, 'recommendation')">编辑推荐</el-button>
        </template>
      </el-table-column>
    </el-table>
    <pagination v-if="total > 0" :total="total" v-model:page="page" v-model:limit="pageSize" @pagination="load" />
    <el-dialog v-model="visible" class="shop-workflow-dialog" :title="titles[action]" width="480px"
      align-center append-to-body :close-on-click-modal="false">
      <el-form label-position="top" :disabled="saving" @submit.prevent="save">
        <strong>{{ draft.label }}</strong>
        <template v-if="action === 'owner'">
          <p class="platform-hint">当前店主 · {{ draft.ownerName || '待绑定' }}　保存后原店主将失去本店管理权限。</p>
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
          <el-form-item label="推荐优先级"><el-input-number v-model="draft.rank" :min="0" :max="9999" :precision="0" :disabled="!shops && !draft.recommended" /></el-form-item>
          <p class="platform-hint">数值越大，推荐位置越靠前。</p>
        </template>
      </el-form>
      <template #footer><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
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
.platform-filters { display: flex; gap: 8px; flex-wrap: wrap; margin: 14px 0; }
.platform-filters .el-input { width: min(240px, 100%); }
.platform-filters .el-select { width: min(160px, 100%); }
.platform-hint { color: var(--shop-muted); font-size: 13px; }
</style>
