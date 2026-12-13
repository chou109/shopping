<template>
  <el-dialog v-model="visible" title="商品预览" class="shop-workflow-dialog" width="740px" align-center append-to-body>
    <div v-if="product" class="preview-product">
      <div>
        <el-image class="preview-cover" :src="images[current]" :alt="product.name || '商品主图'"
          :preview-src-list="images" :initial-index="current" preview-teleported fit="contain">
          <template #error><img :src="DEFAULT_PRODUCT_IMAGE" alt="" /></template>
        </el-image>
        <div v-if="images.length > 1" class="preview-images">
          <button v-for="(image, index) in images" :key="image" type="button" :aria-label="`查看第 ${index + 1} 张商品图`"
            :aria-pressed="current === index" @click="current = index">
            <img :src="image" alt="" @error="handleImageError" />
          </button>
        </div>
      </div>
      <div class="preview-copy">
        <h2>{{ product.name || '未命名商品' }}</h2>
        <p v-if="product.subTitle">{{ product.subTitle }}</p>
        <div class="preview-price">
          <strong>¥{{ formatProductPrice(product.price) }}</strong>
          <span>库存 {{ product.stock ?? 0 }} 件</span>
        </div>
        <div v-if="product.descriptionText || product.detail">
          <h3>商品详情</h3><p>{{ product.descriptionText || product.detail }}</p>
        </div>
        <div v-if="product.specificationsText || product.specifications">
          <h3>规格参数</h3><p>{{ product.specificationsText || product.specifications }}</p>
        </div>
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { DEFAULT_PRODUCT_IMAGE, getProductImageUrl, handleImageError } from '@/utils/image'
import { formatProductPrice } from '@/utils/productDetail.mjs'

const props = defineProps({ product: Object })
const visible = defineModel({ type: Boolean, default: false })
const current = ref(0)
const images = computed(() => {
  const extra = props.product?.images || String(props.product?.subImages || '').split(',')
  const paths = [props.product?.mainImage, ...extra].filter(Boolean)
  return paths.length ? [...new Set(paths.map(path => getProductImageUrl(path)))] : [DEFAULT_PRODUCT_IMAGE]
})
watch([visible, images], () => { current.value = 0 })
</script>

<style scoped>
.preview-product { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 24px; align-items: start; line-height: 1.7; }
.preview-cover { display: grid; width: 100%; aspect-ratio: 1; border-radius: 14px; background: var(--shop-page); }
.preview-images { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.preview-images button { padding: 2px; border: 1px solid var(--shop-line); border-radius: 6px; background: var(--shop-surface); cursor: pointer; }
.preview-images button[aria-pressed="true"] { border-color: var(--shop-accent); box-shadow: 0 0 0 2px var(--shop-accent-soft); }
.preview-images img { display: block; width: 42px; aspect-ratio: 1; object-fit: contain; }
.preview-copy { min-width: 0; overflow-wrap: anywhere; }
.preview-copy h2 { margin: 0 0 4px; font-size: 21px; line-height: 1.4; }
.preview-copy h3 { margin: 12px 0 4px; font-size: 14px; }
.preview-copy p { margin: 0 0 7px; white-space: pre-wrap; }
.preview-price {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 12px;
  margin-block: 16px;
  border-radius: 12px;
  background: var(--shop-accent-soft);
  color: var(--shop-accent-strong);
}
.preview-price strong { font-size: 22px; }
.preview-copy p { color: var(--shop-muted); }
@media (max-width: 560px) {
  .preview-product { grid-template-columns: minmax(0, 1fr); }
  .preview-cover { max-height: 32dvh; }
  .preview-product { gap: 14px; }
}
</style>
