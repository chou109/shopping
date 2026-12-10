<template>
  <div class="shop-cards" :class="{ 'shop-cards-list': list }">
    <button v-for="product in products" :key="product.id" class="shop-card-link" type="button"
      :aria-label="`查看商品：${product.name}`" @click="$emit('product', product.id)">
      <div class="shop-card-photo">
        <img :src="getProductImageUrl(product.mainImage)" alt="" loading="lazy" @error="handleImageError" />
      </div>
      <div class="shop-card-copy">
        <h3>{{ product.name }}</h3>
        <p v-if="product.subTitle">{{ product.subTitle }}</p>
        <div class="shop-card-price">
          <strong>¥{{ formatProductPrice(product.price) }}</strong>
          <span v-if="Number(product.stock) <= 0">暂时缺货</span>
        </div>
      </div>
    </button>
  </div>
</template>

<script setup>
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { formatProductPrice } from '@/utils/productDetail.mjs'

defineProps({ products: { type: Array, required: true }, list: Boolean })
defineEmits(['product'])
</script>

<style scoped>
.shop-cards { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 172px), 1fr)); gap: 12px; }
.shop-card-link {
  display: flex; flex-direction: column; min-width: 0; padding: 0; overflow: hidden; text-align: start;
  font: inherit; color: inherit; background: var(--shop-surface); border: 1px solid var(--shop-line);
  border-radius: 10px; cursor: pointer;
}
.shop-card-link:hover { border-color: var(--shop-accent-line); }
.shop-card-photo { display: grid; width: 100%; aspect-ratio: 1; background: var(--shop-page); }
.shop-card-photo img { display: block; width: 100%; height: 100%; min-height: 0; padding: 8px; box-sizing: border-box; object-fit: contain; }
.shop-card-copy { display: flex; flex-direction: column; flex: 1; gap: 5px; min-width: 0; padding: 10px 12px; }
.shop-card-copy h3, .shop-card-copy p { margin: 0; display: -webkit-box; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }
.shop-card-copy h3 { font-size: 14px; line-height: 1.4; -webkit-line-clamp: 2; }
.shop-card-copy p { color: var(--shop-muted); font-size: 12px; -webkit-line-clamp: 1; }
.shop-card-price { display: flex; flex-wrap: wrap; align-items: baseline; gap: 4px 9px; margin-top: auto; }
.shop-card-price strong { color: var(--shop-accent-strong); font-size: 16px; }
.shop-card-price span { color: var(--shop-muted); font-size: 12px; }
.shop-cards-list { grid-template-columns: 1fr; }
.shop-cards-list .shop-card-link { flex-direction: row; align-items: center; }
.shop-cards-list .shop-card-photo { width: 76px; flex: 0 0 76px; }
@media (max-width: 540px) {
  .shop-cards:not(.shop-cards-list) { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px; }
  .shop-card-copy { padding: 8px; }
}
</style>
