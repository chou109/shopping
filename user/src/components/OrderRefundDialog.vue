<template>
  <el-dialog v-model="visible" class="shop-workflow-dialog" title="申请退款" width="600px" align-center append-to-body
    :show-close="!loading" :close-on-click-modal="false" :close-on-press-escape="!loading">
    <p class="refund-origin">订单号 {{ order?.orderNo }}</p>
    <el-alert :title="order?.status === 20 ? '售后审核通过后，款项全额退回账户余额。' : '请等处理方提供退货地址，寄回商品后在订单里登记物流。'" type="warning" :closable="false" show-icon />
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="refund-form" :disabled="loading">
      <el-form-item label="商品信息">
        <div class="refund-product-info">
          <div v-for="(detail, index) in order?.orderDetails || []" :key="detail.id || detail.productId || index" class="refund-product-item">
            <div class="product-image">
              <img :src="getProductImageUrl(detail.productMainImage)" :alt="detail.productName" @error="handleImageError" />
            </div>
            <div class="product-info">
              <div class="product-name">{{ detail.productName }}</div>
              <div v-if="detail.specifications" class="product-spec">{{ detail.specifications }}</div>
              <div class="product-quantity">数量：{{ detail.quantity }}</div>
            </div>
          </div>
        </div>
      </el-form-item>
      <el-form-item label="退款原因" prop="reason">
        <el-select v-model="form.reason" placeholder="请选择退款原因" style="width: 100%">
          <el-option label="不想要了" value="不想要了" />
          <el-option label="重量/数量/大小等描述不符" value="重量/数量/大小等描述不符" />
          <el-option label="图片/品种/口味/标签等描述不符" value="图片/品种/口味/标签等描述不符" />
          <el-option label="包装/商品破损" value="包装/商品破损" />
          <el-option label="少件/漏发" value="少件/漏发" />
          <el-option label="商品变质/发霉/有异物" value="商品变质/发霉/有异物" />
          <el-option label="生产日期/保质期与商品描述不符" value="生产日期/保质期与商品描述不符" />
          <el-option label="质量问题" value="质量问题" />
          <el-option label="商家发错货" value="商家发错货" />
          <el-option label="假冒品牌" value="假冒品牌" />
          <el-option label="其他原因" value="其他原因" />
        </el-select>
      </el-form-item>
      <el-form-item label="补充说明"><el-input v-model="form.description" type="textarea" :rows="3" maxlength="400" show-word-limit placeholder="可填写商品问题或退货情况" /></el-form-item>
      <el-form-item label="退款金额">
        <div class="refund-amount">¥{{ formatPrice(order?.payment) }}</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="loading" @click="visible = false">返回</el-button>
      <el-button type="primary" :loading="loading" @click="submit">提交退款申请</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { getProductImageUrl, handleImageError } from '@/utils/image'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  order: { type: Object, default: null },
  loading: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue', 'submit'])
const formRef = ref()
const form = reactive({ reason: '', description: '' })
const rules = {
  reason: [{ required: true, message: '请选择退款原因', trigger: 'change' }]
}
const visible = computed({
  get: () => props.modelValue,
  set: value => emit('update:modelValue', value)
})

watch(() => props.modelValue, value => {
  if (value) Object.assign(form, { reason: '', description: '' })
})

const formatPrice = value => (Number(value) || 0).toFixed(2)
const submit = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
    emit('submit', { ...form })
  } catch {
    // Element Plus 已显示具体校验错误。
  }
}
</script>

<style scoped>
.refund-origin { margin: 0 0 14px; color: var(--shop-muted); font-size: 13px; }
.refund-form { margin-top: 16px; }
.refund-form .el-form-item:last-child { margin: 0; }
.refund-form :deep(.el-select__wrapper) { min-height: 40px; }
.refund-product-info { width: 100%; background: var(--shop-page); border-radius: 12px; padding: 12px; }
.refund-product-item { display: grid; grid-template-columns: 60px 1fr; gap: 12px; align-items: center; line-height: 1.6; }
.refund-product-item + .refund-product-item { margin-top: 12px; }
.product-image img { display: block; width: 60px; height: 60px; border-radius: 8px; object-fit: contain; }
.product-name { color: var(--shop-ink); font-weight: 600; }
.product-spec, .product-quantity { color: var(--shop-muted); font-size: 13px; }
.refund-amount { font-size: 23px; font-weight: 700; color: var(--shop-accent); }
</style>
