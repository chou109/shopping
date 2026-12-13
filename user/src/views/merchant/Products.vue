<template>
  <section class="merchant-panel" aria-label="商品管理">
    <form class="merchant-toolbar" @submit.prevent="search">
      <el-input v-model="name" aria-label="商品名称" placeholder="搜索商品名称" clearable />
      <el-select v-model="status" aria-label="商品状态" placeholder="全部状态" @change="search">
        <el-option label="全部状态" value="" />
        <el-option label="上架" :value="1" />
        <el-option label="下架" :value="0" />
      </el-select>
      <el-select v-if="shopCategories.length" v-model="shopCategoryFilter" aria-label="店内分类筛选" placeholder="全部店内分类" clearable @change="search">
        <el-option v-for="category in shopCategories" :key="category.id" :label="category.name" :value="category.id" />
      </el-select>
      <el-button native-type="submit">查询</el-button>
      <div class="merchant-toolbar-spacer"></div>
      <el-button type="primary" :disabled="!canEdit || Boolean(busy)" @click="openEditor()">新增商品</el-button>
    </form>
    <div v-loading="loading" :aria-busy="loading">
      <div v-if="failed" role="alert">
        <el-alert title="商品列表加载失败" type="error" :closable="false" />
        <el-button @click="load">重试</el-button>
      </div>
      <el-empty v-else-if="!loading && !rows.length" description="暂无符合条件的商品" />
      <div v-else class="merchant-results">
        <article v-for="item in rows" :key="item.id" class="merchant-row">
          <div class="merchant-product">
            <img :src="getProductImageUrl(item.mainImage)" alt="" loading="lazy" />
            <div>
              <strong>{{ item.name }}</strong>
              <p>{{ item.category?.name || '暂无平台类目' }} · #{{ item.id }}</p>
              <p>{{ shopCategoryName(item.shopCategoryId) }} · 顺序 {{ item.shopSort }}<template v-if="item.shopHomeFeatured"> · 首页精选</template></p>
            </div>
          </div>
          <div>
            <strong>¥{{ formatPrice(item.price) }}</strong>
            <p>库存 {{ item.stock }} · {{ item.status === 1 ? '已上架' : '已下架' }}</p>
          </div>
          <div class="merchant-row-actions">
            <el-button text size="small" :disabled="busy" @click="openPreview(item)">预览</el-button>
            <el-button text size="small" :disabled="Boolean(busy)" @click="openEditor(item)">{{ canEdit ? '编辑' : '查看' }}</el-button>
            <el-button v-if="canEdit" text size="small" :disabled="Boolean(busy)" @click="openStock(item)">库存</el-button>
            <el-button v-if="canEdit" text size="small" :disabled="Boolean(busy)" @click="toggleStatus(item)">{{ item.status === 1 ? '下架' : '上架' }}</el-button>
            <el-button v-if="canEdit" text size="small" type="danger" :disabled="Boolean(busy)" @click="archive(item)">归档</el-button>
          </div>
        </article>
      </div>
    </div>
    <el-pagination v-if="total > pageSize" v-model:current-page="page" class="merchant-pagination" :total="total" :page-size="pageSize" layout="prev, pager, next" :pager-count="5" @current-change="load" />

    <el-dialog v-model="stockVisible" class="shop-workflow-dialog" title="调整库存" width="420px" align-center append-to-body
      :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy">
      <el-form v-if="stockItem" id="merchant-stock-form" label-position="top" :disabled="busy" @submit.prevent="saveStock">
        <p>{{ stockItem.name }}</p>
        <el-form-item label="调整方式">
          <el-radio-group v-model="stockAction" aria-label="调整方式">
            <el-radio-button :value="1" :disabled="stockItem.stock >= maxStock">补货</el-radio-button>
            <el-radio-button :value="-1" :disabled="stockItem.stock <= 0">扣减</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="调整数量">
          <el-input-number v-model="stockCount" aria-label="调整数量" :min="1" :max="maxStock" :precision="0" />
        </el-form-item>
        <p aria-live="polite">当前 {{ stockItem.stock }} 件 → 调整后 {{ nextStock ?? '—' }} 件</p>
        <el-alert v-if="stockCount && nextStock === null" :closable="false" type="warning"
          :title="stockAction < 0 ? '扣减数量不能超过现有库存' : '补货后库存超出上限'" />
      </el-form>
      <template #footer>
        <el-button :disabled="busy" @click="stockVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="merchant-stock-form" :loading="busy"
          :disabled="!stockDelta || nextStock === null">确认调整</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editing" class="shop-workflow-dialog" :title="draft?.id ? (canEdit ? '编辑商品' : '商品信息') : '新增商品'"
      width="560px" align-center append-to-body :close-on-click-modal="false">
      <el-form v-if="draft" label-position="top" :disabled="!canEdit || saving" @submit.prevent="save">
        <el-form-item label="商品名称"><el-input v-model="draft.name" maxlength="60" /></el-form-item>
        <el-form-item label="简要描述"><el-input v-model="draft.subTitle" maxlength="100" /></el-form-item>
        <el-form-item label="平台商品类目">
          <el-select v-model="draft.categoryId" filterable placeholder="选择平台类目" aria-label="平台商品类目">
            <el-option v-for="category in categories" :key="category.id" :label="category.name" :value="category.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="价格（元）"><el-input-number v-model="draft.price" :min="0.01" :max="99999999.99" :precision="2" :controls="false" /></el-form-item>
        <el-form-item v-if="!draft.id" label="初始库存"><el-input-number v-model="draft.stock" :min="0" :max="2147483647" :precision="0" :controls="false" /></el-form-item>
        <el-form-item label="商品主图">
          <div class="merchant-image-grid">
            <img v-if="draft.mainImage" :src="getProductImageUrl(draft.mainImage)" alt="商品主图" />
            <el-upload v-if="canEdit" accept="image/jpeg,image/png" :show-file-list="false" :http-request="request => upload(request.file, true)">
              <el-button :disabled="uploading">{{ draft.mainImage ? '替换图片' : '上传图片' }}</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="商品附图">
          <div class="merchant-image-grid">
            <div v-for="(image, index) in draft.images" :key="`${image}-${index}`">
              <img :src="getProductImageUrl(image)" alt="商品附图" />
              <el-button v-if="canEdit" text size="small" @click="draft.images.splice(index, 1)">移除</el-button>
            </div>
            <el-upload v-if="canEdit && draft.images.length < 8" accept="image/jpeg,image/png" :show-file-list="false" :http-request="request => upload(request.file, false)">
              <el-button :disabled="uploading">添加附图</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="详细说明"><el-input v-model="draft.detail" type="textarea" :rows="4" maxlength="4000" /></el-form-item>
        <el-form-item label="规格参数"><el-input v-model="draft.specifications" type="textarea" :rows="3" maxlength="1500" /></el-form-item>
        <fieldset class="merchant-display-options">
          <legend>店铺展示</legend>
          <el-form-item label="店内分类">
            <el-select v-model="draft.display.categoryId" aria-label="店内分类" placeholder="未分类" clearable :value-on-clear="null">
              <el-option v-for="category in shopCategories" :key="category.id" :label="category.name" :value="category.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="展示顺序">
            <el-input-number v-model="draft.display.sortOrder" aria-label="展示顺序" :min="0" :max="9999" :precision="0" />
          </el-form-item>
          <el-checkbox v-model="draft.display.homeFeatured">设为首页精选</el-checkbox>
          <p class="merchant-field-help">顺序数字越小越靠前。首页使用「手动挑选」时，只展示已上架的精选商品。</p>
        </fieldset>
      </el-form>
      <template #footer>
        <el-button @click="editing = false">关闭</el-button>
        <el-button :disabled="saving || uploading || !draft" @click="previewDraft">预览</el-button>
        <el-button v-if="canEdit" type="primary" :loading="saving" :disabled="uploading" @click="save">保存</el-button>
      </template>
    </el-dialog>
    <MerchantProductPreview v-model="previewVisible" :product="previewProduct" />
  </section>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getProductImageUrl } from '@/utils/image'
import { formatOrderPrice as formatPrice } from '@/utils/orderDisplay.mjs'
import { getFrontCategoryTree } from '@/api/system/category'
import MerchantProductPreview from '@/components/MerchantProductPreview.vue'
import {
  adjustMerchantStock, archiveMerchantProduct, changeMerchantProductStatus, getMerchantProduct,
  getMerchantShopCategories, listMerchantProducts, saveMerchantProduct, uploadMerchantProductImage
} from '@/api/system/merchant'
import { useMerchantList } from './useMerchantList'

const props = defineProps({ shop: { type: Object, required: true } })
const route = useRoute()
const canEdit = computed(() => props.shop.status === 1)
const name = ref('')
const status = ref('')
const shopCategoryFilter = ref()
const shopCategories = ref([])
const { rows, page, pageSize, total, loading, failed, load, search } = useMerchantList(listMerchantProducts, () => ({
  name: name.value.trim(), status: status.value, shopCategoryId: shopCategoryFilter.value
}))
const editing = ref(false)
const categories = ref([])
const draft = ref(null)
const busy = ref(false)
const saving = ref(false)
const uploading = ref(false)
const previewProduct = ref(null)
const previewVisible = ref(false)
const maxStock = 2147483647
const stockVisible = ref(false)
const stockItem = ref(null)
const stockAction = ref(1)
const stockCount = ref(1)
const stockDelta = computed(() => stockAction.value * stockCount.value)
const shopCategoryName = id => shopCategories.value.find(category => category.id === id)?.name || '店内未分类'
const nextStock = computed(() => {
  if (!stockItem.value || !Number.isInteger(stockDelta.value)) return null
  const quantity = Number(stockItem.value.stock) + stockDelta.value
  return quantity >= 0 && quantity <= maxStock ? quantity : null
})

function categoryOptions(nodes, prefix = '') {
  return nodes.flatMap(node => {
    const name = prefix + node.name
    return [{ id: node.id, name }, ...categoryOptions(node.children || [], name + ' / ')]
  })
}

async function openEditor(row) {
  busy.value = true
  try {
    const [categoryRes, productRes, shopCategoryRes] = await Promise.all([
      getFrontCategoryTree(), row ? getMerchantProduct(row.id) : null, getMerchantShopCategories()
    ])
    categories.value = categoryOptions(categoryRes.data || [])
    shopCategories.value = shopCategoryRes.data || []
    const item = productRes?.data || {}
    draft.value = {
      id: item.id, name: item.name || '', subTitle: item.subTitle || '', categoryId: item.categoryId,
      price: Number(item.price || 0), stock: item.stock ?? 0, mainImage: item.mainImage || '',
      images: String(item.subImages || '').split(',').filter(Boolean),
      detail: item.descriptionText || '', specifications: item.specificationsText || '',
      display: { categoryId: item.shopCategoryId ?? null, sortOrder: item.shopSort ?? 100, homeFeatured: Boolean(item.shopHomeFeatured) }
    }
    editing.value = true
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

onMounted(async () => {
  try { shopCategories.value = (await getMerchantShopCategories()).data || [] } catch { /* 可在商品编辑中重试。 */ }
})

async function openPreview(item) {
  busy.value = true
  try {
    previewProduct.value = (await getMerchantProduct(item.id)).data
    previewVisible.value = true
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

function previewDraft() {
  previewProduct.value = draft.value
  previewVisible.value = true
}

watch(() => route.query.productId, value => {
  if (typeof value !== 'string' || !/^[1-9]\d*$/.test(value)) return
  openEditor({ id: value })
}, { immediate: true })

async function upload(file, main) {
  const target = draft.value
  uploading.value = true
  try {
    const { data } = await uploadMerchantProductImage(file)
    if (main) target.mainImage = data.path
    else target.images.push(data.path)
  } catch { /* 请求层展示错误。 */ }
  finally { uploading.value = false }
}

async function save() {
  if (saving.value || uploading.value || !draft.value?.name.trim() || !draft.value.categoryId) {
    if (!saving.value && !uploading.value) ElMessage.warning('请填写商品名称和类目')
    return
  }
  saving.value = true
  try {
    const { id, images, ...data } = draft.value
    await saveMerchantProduct(id, { ...data, subImages: images.join(',') })
    editing.value = false
    ElMessage.success('商品已保存')
    if (!id) page.value = 1
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

async function mutate(operation, message) {
  busy.value = true
  try {
    await operation()
    ElMessage.success(message)
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

const toggleStatus = item => mutate(() => changeMerchantProductStatus(item.id, item.status === 1 ? 0 : 1), '商品状态已更新')

function openStock(item) {
  stockItem.value = item
  stockAction.value = item.stock < maxStock ? 1 : -1
  stockCount.value = 1
  stockVisible.value = true
}

async function saveStock() {
  if (busy.value || !canEdit.value || !stockDelta.value || nextStock.value === null) return
  busy.value = true
  try {
    const { data } = await adjustMerchantStock(stockItem.value.id, stockDelta.value, stockItem.value.stock)
    stockVisible.value = false
    ElMessage.success(`库存已更新，${data.before} → ${data.after} 件`)
  } catch {
    // 响应丢失时也重新读取，避免重复补货。
    stockVisible.value = false
  } finally {
    await load()
    busy.value = false
  }
}

async function archive(item) {
  try {
    await ElMessageBox.confirm(`归档「${item.name}」后将从商品列表移除，历史订单仍可处理。`, '归档商品', { type: 'warning' })
    await mutate(() => archiveMerchantProduct(item.id), '商品已归档')
  } catch { /* 用户关闭弹窗。 */ }
}
</script>
