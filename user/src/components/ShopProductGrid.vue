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
          <span v-else-if="product.stock != null && list">库存 {{ product.stock }} 件</span>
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
.shop-cards { display: grid; grid-template-columns: repeat(4,minmax(0,1fr)); gap: var(--market-gap,14px); }
.shop-card-link {
  display: flex; flex-direction: column; min-width: 0; padding: 8px; text-align: start; font: inherit; background: white; color: var(--shop-ink);
  border: 1px solid var(--shop-line); border-radius: var(--shop-radius); cursor: pointer; transition: border-color .18s, box-shadow .18s, transform .18s;
}
.shop-card-photo { position: relative; width: 100%; aspect-ratio: 1.3; overflow: hidden; background: #f6f6f6; border-radius: 10px; }
.shop-card-photo img { display: block; width: 100%; height: 100%; padding: 10px; object-fit: contain; mix-blend-mode: multiply; transition: transform .35s var(--shop-ease); }
.shop-card-copy { display: flex; flex: 1; flex-direction: column; width: 100%; gap: 6px; min-width: 0; padding: 13px 8px 7px; }
.shop-card-copy h3 { margin: 0; font-size: 15px; font-weight: 620; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }
.shop-card-copy p { margin: 0; font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--shop-muted); }
.shop-card-price { display: flex; align-items: center; flex-wrap: wrap; justify-content: space-between; gap: 6px; margin-top: auto; padding-top: 5px; }
.shop-card-price strong { color: var(--shop-accent); font-size: 19px; overflow-wrap: anywhere; }
.shop-card-price span { font-size: 12px; color: var(--shop-muted); }
.shop-cards-list { grid-template-columns: 1fr; gap: 10px; }
.shop-cards-list .shop-card-link { flex-direction: row; align-items: center; gap: 10px; }
.shop-cards-list .shop-card-photo { width: clamp(84px,12vw,128px); aspect-ratio: 1; }
.shop-cards-list .shop-card-copy { padding: 4px; }
@media (hover:hover) {
  .shop-card-link:hover { transform: translateY(-3px); box-shadow: var(--shop-shadow); border-color: var(--shop-accent-line); }
  .shop-card-link:hover img { transform: scale(1.06); }
}
@container (max-width:900px) { .shop-cards:not(.shop-cards-list) { grid-template-columns: repeat(3,minmax(0,1fr)); } }
@container (max-width:650px) {
  .shop-cards:not(.shop-cards-list) { grid-template-columns: repeat(2,minmax(0,1fr)); }
  .shop-card-link { padding: 5px; }
  .shop-card-photo { aspect-ratio: 1; }
  .shop-card-copy { padding: 9px 5px 6px; gap: 4px; }
  .shop-card-copy h3 { font-size: 14px; }
  .shop-card-copy p { font-size: 12px; }
  .shop-card-price strong { font-size: 17px; }
}
</style>
