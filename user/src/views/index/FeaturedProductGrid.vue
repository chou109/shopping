<template>
  <div class="featured-section">
    <div class="section-heading">
      <h2>{{ title }}</h2>
      <button v-if="showMore" type="button" @click="$emit('view-more')">查看全部 <span>›</span></button>
    </div>
    <div class="product-grid">
      <article v-for="(product, index) in products" :key="product.id" class="product-card" role="button" tabindex="0"
        :aria-label="`查看商品：${product.name}`" @click="$emit('select', product)"
        @keydown.enter.prevent="$emit('select', product)" @keydown.space.prevent="$emit('select', product)">
        <div class="product-image">
          <span v-if="showMore && index < 3" class="product-position" aria-hidden="true">0{{ index + 1 }}</span>
          <img loading="lazy" :src="getProductImageUrl(product.mainImage || product.main_image)" :alt="product.name" @error="handleImageError" />
        </div>
        <div class="product-info">
          <h3>{{ product.name }}</h3>
          <p class="subtitle">{{ product.subTitle || product.sub_title || '精选好物' }}</p>
          <strong>¥{{ formatPrice(product.price || product.currentUnitPrice || product.current_unit_price) }}</strong>
        </div>
      </article>
    </div>
  </div>
</template>

<script setup>
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { formatProductPrice } from '@/utils/productDetail.mjs'

defineProps({
  title: { type: String, required: true },
  products: { type: Array, required: true },
  showMore: { type: Boolean, default: false }
})

defineEmits(['select', 'view-more'])

const formatPrice = formatProductPrice
</script>
