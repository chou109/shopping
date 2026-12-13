<template>
  <section class="merchant-panel shop-settings" aria-label="店铺管理">
    <el-skeleton v-if="loading" :rows="5" animated />
    <el-alert v-else-if="failed" title="店铺设置加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <template v-else-if="catalog">
      <div class="shop-settings-heading store-overview">
        <img :src="getProductImageUrl(profile.shopLogo, DEFAULT_SHOP_IMAGE)" alt="" @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
        <div>
          <h2>{{ profile.shopName || '未命名店铺' }}</h2>
          <p>{{ catalog.products.length }} 款在售 · {{ catalog.categories.length }} 个店内分类</p>
        </div>
        <el-button plain type="primary" :icon="View" @click="openPreview">预览店铺</el-button>
      </div>
      <el-tabs v-model="section" class="store-editor-tabs">
        <el-tab-pane label="主页" name="home" />
        <el-tab-pane label="分类" name="categories" />
        <el-tab-pane label="会员" name="member" />
      </el-tabs>

      <el-form v-if="section !== 'categories'" id="store-profile-form" label-position="top" :disabled="saving" @submit.prevent="save">
        <div v-if="section === 'home'" class="store-editor-grid">
          <section>
            <h3>店铺资料</h3>
            <el-form-item label="店铺名称">
              <el-input v-model="profile.shopName" maxlength="100" aria-label="店铺名称" />
            </el-form-item>
            <el-form-item label="店铺简介">
              <el-input v-model="profile.description" type="textarea" :rows="3" maxlength="500" show-word-limit aria-label="店铺简介" />
            </el-form-item>
            <el-form-item v-for="image in imageFields" :key="image.key" :label="image.label">
              <div class="store-editor-image" :class="{ banner: image.key === 'shopBanner' }">
                <img v-if="profile[image.key]" :src="getProductImageUrl(profile[image.key], DEFAULT_SHOP_IMAGE)"
                  :alt="image.label" @error="handleImageError($event, DEFAULT_SHOP_IMAGE)" />
                <el-upload accept="image/jpeg,image/png" :show-file-list="false" :disabled="Boolean(uploading)"
                  :http-request="request => upload(request.file, image.key)">
                  <el-button :loading="uploading === image.key">{{ profile[image.key] ? '更换' : '上传' }}{{ image.label }}</el-button>
                </el-upload>
                <el-button v-if="profile[image.key]" link :disabled="Boolean(uploading)" @click="profile[image.key] = ''">移除</el-button>
              </div>
            </el-form-item>
          </section>
          <section>
            <h3>首页展示</h3>
            <el-form-item label="精选商品标题">
              <el-input v-model="profile.settings.homeTitle" maxlength="80" placeholder="店铺精选" aria-label="精选商品标题" />
            </el-form-item>
            <el-form-item label="首页公告">
              <el-input v-model="profile.settings.homeNotice" type="textarea" :rows="3" maxlength="300" show-word-limit aria-label="首页公告" />
            </el-form-item>
            <el-form-item label="首页商品">
              <el-radio-group v-model="profile.settings.homeMode" aria-label="首页商品">
                <el-radio value="auto">按展示顺序显示前 12 件</el-radio>
                <el-radio value="manual">手动挑选</el-radio>
              </el-radio-group>
              <p class="merchant-field-help">
                在 <RouterLink to="/merchant/products">商品管理</RouterLink> 可调整商品的展示顺序，或勾选「设为首页精选」。
              </p>
            </el-form-item>
          </section>
        </div>
        <div v-else class="store-editor-member">
          <div>
            <el-form-item>
              <el-switch v-model="profile.settings.memberEnabled" aria-label="公开会员内容" active-text="公开会员内容" />
            </el-form-item>
            <el-form-item label="会员页标题">
              <el-input v-model="profile.settings.memberTitle" maxlength="80" aria-label="会员页标题" placeholder="店铺会员" />
            </el-form-item>
            <p class="merchant-field-help">公开后，买家可从店铺会员页查看条件和优惠，并联系店铺咨询入会。</p>
          </div>
          <div>
            <el-form-item label="入会门槛">
              <el-input v-model="profile.settings.memberThreshold" type="textarea" :rows="3" maxlength="500" show-word-limit
                aria-label="入会门槛" placeholder="写明需要满足的条件，例如关注店铺或达到指定消费金额" />
            </el-form-item>
            <el-form-item label="入会优惠">
              <el-input v-model="profile.settings.memberBenefits" type="textarea" :rows="4" maxlength="1000" show-word-limit
                aria-label="入会优惠" placeholder="写明可享的权益及适用范围" />
            </el-form-item>
            <el-form-item label="使用说明">
              <el-input v-model="profile.settings.memberNotes" type="textarea" :rows="3" maxlength="500" show-word-limit
                aria-label="使用说明" placeholder="例如有效期、领取方式或其他限制" />
            </el-form-item>
          </div>
        </div>
        <div class="profile-save">
          <span v-if="section === 'member'">{{ profile.settings.memberEnabled ? '保存后公开会员内容' : '保存后隐藏会员内容' }}</span>
          <el-button type="primary" native-type="submit" :loading="saving" :disabled="Boolean(uploading)">保存店铺设置</el-button>
        </div>
      </el-form>

      <section v-else class="store-category-editor" aria-label="分类管理">
        <div class="shop-settings-heading">
          <p>分类页按店内分类分组。商品的归类和展示顺序可在 <RouterLink to="/merchant/products">商品管理</RouterLink> 中调整。</p>
          <el-button type="primary" @click="editCategory()">新增分类</el-button>
        </div>
        <el-empty v-if="!catalog.categories.length" description="还没有店内分类" />
        <ul v-else class="store-category-list">
          <li v-for="category in catalog.categories" :key="category.id">
            <div>
              <strong>{{ category.name }}</strong>
              <span>顺序 {{ category.sortOrder }} · {{ categoryCounts[category.id] || 0 }} 款在售</span>
            </div>
            <div class="merchant-row-actions">
              <el-button text :disabled="categoryBusy" @click="editCategory(category)">编辑</el-button>
              <el-button text type="danger" :disabled="categoryBusy" @click="removeCategory(category)">删除</el-button>
            </div>
          </li>
        </ul>
      </section>
    </template>

    <el-dialog v-model="categoryVisible" class="shop-workflow-dialog" :title="categoryDraft.id ? '编辑店内分类' : '新增店内分类'"
      width="440px" align-center append-to-body :close-on-click-modal="false" :show-close="!categoryBusy" :close-on-press-escape="!categoryBusy">
      <el-form id="shop-category-form" label-position="top" :disabled="categoryBusy" @submit.prevent="saveCategory">
        <el-form-item label="分类名称">
          <el-input v-model="categoryDraft.name" maxlength="60" aria-label="分类名称" />
        </el-form-item>
        <el-form-item label="分类顺序">
          <el-input-number v-model="categoryDraft.sortOrder" :min="0" :max="9999" :precision="0" aria-label="分类顺序" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="categoryBusy" @click="categoryVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="shop-category-form" :loading="categoryBusy">保存分类</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="previewVisible" class="shop-workflow-dialog" title="店铺预览" width="960px" align-center append-to-body>
      <el-alert v-if="previewTab === 'member' && !profile.settings.memberEnabled" class="store-preview-status"
        title="会员内容未公开" type="info" :closable="false" show-icon />
      <ShopStorefront v-if="catalog" :shop="previewShop" :settings="{ ...profile.settings, memberEnabled: true }" :categories="catalog.categories"
        :products="catalog.products" :tab="previewTab" :filters="previewFilters"
        @tab="previewTab = $event" @filters="previewFilters = $event" @product="openProduct">
        <template #actions><el-button type="primary" disabled>关注店铺</el-button><el-button disabled>店铺客服</el-button></template>
        <template #member-contact><el-button plain type="primary" disabled>咨询入会</el-button></template>
      </ShopStorefront>
    </el-dialog>
    <MerchantProductPreview v-model="productVisible" :product="previewProduct" />
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { View } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import MerchantProductPreview from '@/components/MerchantProductPreview.vue'
import ShopStorefront from '@/components/ShopStorefront.vue'
import { DEFAULT_SHOP_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import {
  deleteMerchantShopCategory, getMerchantProduct, getMerchantShopCatalog, getMerchantShopCategories,
  saveMerchantShopCategory, saveMerchantShopProfile, uploadMerchantShopImage
} from '@/api/system/merchant'

defineProps({ shop: { type: Object, required: true } })
const emit = defineEmits(['shop-updated'])
const imageFields = [{ key: 'shopLogo', label: '店铺头像' }, { key: 'shopBanner', label: '店铺横幅' }]
const catalog = ref(null)
const categoryCounts = computed(() => {
  const counts = {}
  for (const item of catalog.value.products) {
    counts[item.shopCategoryId] = (counts[item.shopCategoryId] || 0) + 1
  }
  return counts
})
const section = ref('home')
const loading = ref(true)
const failed = ref(false)
const saving = ref(false)
const uploading = ref('')
const profile = reactive({ shopName: '', shopLogo: '', shopBanner: '', description: '', settings: {} })
const previewShop = computed(() => ({
  ...catalog.value?.shop, shopName: profile.shopName, shopLogo: profile.shopLogo,
  shopBanner: profile.shopBanner, description: profile.description
}))
const previewVisible = ref(false)
const previewTab = ref('home')
const previewFilters = ref({})
const previewProduct = ref(null)
const productVisible = ref(false)
const categoryVisible = ref(false)
const categoryBusy = ref(false)
const categoryDraft = ref({})

async function load() {
  loading.value = true
  failed.value = false
  try {
    const { data } = await getMerchantShopCatalog()
    catalog.value = data
    for (const key of ['shopName', 'shopLogo', 'shopBanner', 'description']) profile[key] = data.shop[key] || ''
    profile.settings = { ...data.settings }
  } catch { failed.value = true }
  finally { loading.value = false }
}

async function upload(file, key) {
  if (uploading.value) return
  uploading.value = key
  try {
    profile[key] = (await uploadMerchantShopImage(file)).data.path
  } catch { /* 请求层展示错误。 */ }
  finally { uploading.value = '' }
}

async function save() {
  if (saving.value || uploading.value) return
  if (!profile.shopName.trim()) {
    section.value = 'home'
    ElMessage.warning('请输入店铺名称')
    return
  }
  const { memberEnabled, memberThreshold, memberBenefits } = profile.settings
  if (memberEnabled && (!memberThreshold?.trim() || !memberBenefits?.trim())) {
    section.value = 'member'
    ElMessage.warning('请填写入会门槛和入会优惠')
    return
  }
  saving.value = true
  try {
    await saveMerchantShopProfile(profile)
    profile.shopName = profile.shopName.trim()
    emit('shop-updated', { shopName: profile.shopName })
    ElMessage.success('店铺设置已保存')
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

function openPreview() {
  previewTab.value = section.value
  previewFilters.value = {}
  previewVisible.value = true
}

async function openProduct(id) {
  try {
    previewProduct.value = (await getMerchantProduct(id)).data
    productVisible.value = true
  } catch { /* 请求层展示错误。 */ }
}

function editCategory(category) {
  categoryDraft.value = category ? { ...category } : { name: '', sortOrder: 100 }
  categoryVisible.value = true
}

async function refreshCategories() {
  catalog.value.categories = (await getMerchantShopCategories()).data
}

async function saveCategory() {
  const { id, name, sortOrder } = categoryDraft.value
  if (categoryBusy.value) return
  if (!name.trim() || !Number.isInteger(sortOrder)) {
    ElMessage.warning('请输入分类名称和分类顺序')
    return
  }
  categoryBusy.value = true
  try {
    await saveMerchantShopCategory(id, { name: name.trim(), sortOrder })
    categoryVisible.value = false
    await refreshCategories()
    ElMessage.success('店内分类已保存')
  } catch { /* 请求层展示错误。 */ }
  finally { categoryBusy.value = false }
}

async function removeCategory(category) {
  categoryBusy.value = true
  try {
    await ElMessageBox.confirm(`删除「${category.name}」后，原分类的商品会移到「未分类」。`, '删除店内分类', { type: 'warning' })
    await deleteMerchantShopCategory(category.id)
    await refreshCategories()
    ElMessage.success('店内分类已删除')
  } catch { /* 取消确认或请求层已展示错误。 */ }
  finally { categoryBusy.value = false }
}

onMounted(load)
</script>

<style scoped>
.shop-settings-heading, .store-category-list li, .profile-save {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px 14px;
}
.shop-settings-heading h2 { font-size: 20px; margin: 0 0 4px; line-height: 1.4; overflow-wrap: anywhere; }
.shop-settings-heading p, .store-category-list span, .profile-save span { margin: 0; font-size: 13px; color: var(--shop-muted); }
.store-overview {
  padding: 18px;
  border-radius: 12px;
  background: linear-gradient(125deg, var(--shop-accent-soft), var(--shop-page));
}
.store-overview > div { flex: 1 1 180px; }
.store-overview img { width: 60px; height: 60px; object-fit: contain; background: #fff; border-radius: 14px; }
.store-editor-tabs { margin: 12px 0 4px; }
.store-editor-tabs :deep(.el-tabs__item) { height: 46px; font-size: 15px; }
.store-editor-grid, .store-editor-member {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px clamp(16px, 3vw, 46px);
  animation: var(--shop-enter);
}
.store-editor-member { grid-template-columns: minmax(0, 2fr) minmax(0, 3fr); }
.store-editor-member > div:first-child { background: var(--shop-page); border-radius: 14px; align-self: start; padding: 18px; }
.store-editor-grid h3 { font-size: 16px; margin: 0 0 14px; color: var(--shop-accent-strong); }
.store-editor-image { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; }
.store-editor-image img {
  width: 64px;
  height: 64px;
  border-radius: 12px;
  object-fit: contain;
  background: var(--shop-page);
  border: 1px solid var(--shop-line);
}
.store-editor-image.banner img { width: min(174px, 100%); object-fit: cover; }
.shop-settings a { color: var(--shop-accent-strong); font-weight: 600; text-decoration: underline; text-underline-offset: 3px; }
.shop-settings :deep(.el-radio-group) { flex-wrap: wrap; }
.shop-settings :deep(.el-radio) { margin-right: 14px; }
.store-category-editor { animation: var(--shop-enter); }
.store-category-list { margin: 18px 0 0; padding: 0; }
.store-category-list li { padding: 14px 6px; border-top: 1px solid var(--shop-line); }
.store-category-list li > div:first-child { display: grid; gap: 4px; overflow-wrap: anywhere; }
.shop-settings :deep(:is(input, textarea, button)) { scroll-margin-bottom: 110px; }
.profile-save {
  position: sticky;
  bottom: 0;
  z-index: 3;
  background: #fffffffa;
  justify-content: flex-end;
  border-top: 1px solid var(--shop-line);
  padding: 14px 0 6px;
}
.store-preview-status { margin-bottom: 12px; }
@media (max-width: 960px) {
  .shop-settings :deep(:is(input, textarea, button)) { scroll-margin-bottom: 180px; }
  .profile-save { bottom: calc(65px + env(safe-area-inset-bottom)); padding-bottom: 14px; }
}
@media (max-width: 700px) {
  .store-overview { padding: 12px; align-items: flex-start; }
  .store-overview > div { flex-basis: calc(100% - 65px); }
  .store-overview img { width: 46px; height: 46px; }
  .store-overview h2 { font-size: 16px; }
  .store-overview .el-button, .profile-save .el-button { width: 100%; }
  .profile-save { justify-content: center; }
  .store-editor-grid, .store-editor-member { grid-template-columns: minmax(0, 1fr); }
}
</style>
