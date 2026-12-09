<template>
  <section class="merchant-panel" aria-label="商品管理">
    <form class="merchant-toolbar" @submit.prevent="search">
      <el-input v-model="name" aria-label="商品名称" placeholder="搜索商品名称" clearable />
      <el-select v-model="status" aria-label="商品状态" @change="search">
        <el-option label="全部状态" value="" />
        <el-option label="上架" :value="1" />
        <el-option label="下架" :value="0" />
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
            <div><strong>{{ item.name }}</strong><p>{{ item.category?.name || '未分组' }} · #{{ item.id }}</p></div>
          </div>
          <div>
            <strong>¥{{ formatPrice(item.price) }}</strong>
            <p>库存 {{ item.stock }} · {{ item.status === 1 ? '已上架' : '已下架' }}</p>
          </div>
          <div class="merchant-row-actions">
            <el-button text size="small" :disabled="Boolean(busy)" @click="openEditor(item)">{{ canEdit ? '编辑' : '查看' }}</el-button>
            <el-button v-if="canEdit" text size="small" :disabled="Boolean(busy)" @click="changeStock(item)">库存</el-button>
            <el-button v-if="canEdit" text size="small" :disabled="Boolean(busy)" @click="toggleStatus(item)">{{ item.status === 1 ? '下架' : '上架' }}</el-button>
            <el-button v-if="canEdit" text size="small" type="danger" :disabled="Boolean(busy)" @click="archive(item)">归档</el-button>
          </div>
        </article>
      </div>
    </div>
    <el-pagination v-if="total > pageSize" v-model:current-page="page" class="merchant-pagination" :total="total" :page-size="pageSize" layout="prev, pager, next" :pager-count="5" @current-change="load" />

    <el-dialog v-model="editing" :title="draft?.id ? (canEdit ? '编辑商品' : '商品信息') : '新增商品'" :width="'min(560px, calc(100vw - 24px))'" :close-on-click-modal="false">
      <el-form v-if="draft" label-position="top" :disabled="!canEdit || saving" @submit.prevent="save">
        <el-form-item label="商品名称"><el-input v-model="draft.name" maxlength="60" /></el-form-item>
        <el-form-item label="简要描述"><el-input v-model="draft.subTitle" maxlength="100" /></el-form-item>
        <el-form-item label="商品类目">
          <el-select v-model="draft.categoryId" filterable placeholder="选择商品类目" aria-label="商品类目">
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
      </el-form>
      <template #footer>
        <el-button @click="editing = false">关闭</el-button>
        <el-button v-if="canEdit" type="primary" :loading="saving" :disabled="uploading" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getProductImageUrl } from '@/utils/image'
import { formatOrderPrice as formatPrice } from '@/utils/orderDisplay.mjs'
import { getEnabledCategories } from '@/api/system/category'
import {
  adjustMerchantStock, archiveMerchantProduct, changeMerchantProductStatus, getMerchantProduct,
  listMerchantProducts, saveMerchantProduct, uploadMerchantProductImage
} from '@/api/system/merchant'
import { useMerchantList } from './useMerchantList'

const props = defineProps({ shop: { type: Object, required: true } })
const canEdit = computed(() => props.shop.status === 1)
const name = ref('')
const status = ref('')
const { rows, page, pageSize, total, loading, failed, load, search } = useMerchantList(listMerchantProducts, () => ({
  name: name.value.trim(), status: status.value
}))
const editing = ref(false)
const categories = ref([])
const draft = ref(null)
const busy = ref(false)
const saving = ref(false)
const uploading = ref(false)

async function openEditor(row) {
  busy.value = true
  try {
    const [categoryRes, productRes] = await Promise.all([
      getEnabledCategories(), row ? getMerchantProduct(row.id) : null
    ])
    categories.value = categoryRes.data || []
    const item = productRes?.data || {}
    draft.value = {
      id: item.id, name: item.name || '', subTitle: item.subTitle || '', categoryId: item.categoryId,
      price: Number(item.price || 0), stock: 0, mainImage: item.mainImage || '',
      images: String(item.subImages || '').split(',').filter(Boolean),
      detail: item.descriptionText || '', specifications: item.specificationsText || ''
    }
    editing.value = true
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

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

async function changeStock(item) {
  try {
    const { value } = await ElMessageBox.prompt('输入库存变化量，正数为补货，负数为扣减。', `调整库存 · 当前 ${item.stock}`, {
      inputValidator: text => (/^-?\d+$/.test(text || '') && Number(text) !== 0 && Math.abs(Number(text)) <= 2147483647) || '请输入有效的非零整数'
    })
    await mutate(() => adjustMerchantStock(item.id, Number(value)), '库存已更新')
  } catch { /* 用户关闭弹窗。 */ }
}

async function archive(item) {
  try {
    await ElMessageBox.confirm(`归档「${item.name}」后将从商品列表移除，历史订单仍可处理。`, '归档商品', { type: 'warning' })
    await mutate(() => archiveMerchantProduct(item.id), '商品已归档')
  } catch { /* 用户关闭弹窗。 */ }
}
</script>
