<template>
  <el-dialog
    v-model="dialogVisible"
    class="shop-workflow-dialog purchase-dialog"
    title="确认订单"
    width="min(860px, calc(100vw - 24px))" align-center append-to-body
    :show-close="!processing"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    :before-close="handleDialogClose"
  >
    <div class="purchase-container">
      <el-alert v-if="order?.isBlindBox" type="warning" :closable="false"
        title="每人限购一次。提交订单后即占用名额，付款后不支持退款。" />
      <div class="purchase-content">
        <!-- 左侧订单信息 -->
        <div class="order-section">
          <div class="section-title">
            <el-icon><Document /></el-icon>
            <span>订单与收货信息</span>
          </div>

          <div class="order-info">
            <!-- 收货信息 -->
            <div class="address-section">
              <div class="sub-title address-heading">
                <span>收货信息</span>
                <div v-if="!loading && !addressLoadError" class="address-actions">
                  <el-button v-if="addressList.length > 1" type="primary" link size="small"
                    :disabled="processing" @click="showAddressSelector = true">
                    更换地址
                  </el-button>
                  <el-button type="primary" link size="small" :disabled="processing"
                    @click="addressEditor?.openAddAddressDialog()">
                    新增收货地址
                  </el-button>
                </div>
              </div>
              <p v-if="loading" class="address-loading" role="status">正在加载收货地址…</p>
              <el-alert v-else-if="addressLoadError" :title="addressLoadError" type="error" :closable="false" show-icon>
                <template #default>
                  <el-button link type="primary" :disabled="processing" @click="loadAddressList()">重试加载地址</el-button>
                </template>
              </el-alert>
              <div class="address-info" v-else-if="orderData.addressId">
                <div class="info-row">
                  <span class="label">收货人</span>
                  <span class="value">{{ orderData.receiveName }}</span>
                </div>
                <div class="info-row">
                  <span class="label">联系电话</span>
                  <span class="value">{{ orderData.receivePhone }}</span>
                </div>
                <div class="info-row">
                  <span class="label">收货地址</span>
                  <span class="value">{{ fullAddress }}</span>
                </div>
              </div>
              <div class="no-address" v-else>
                <el-alert
                  title="暂无收货地址，添加后即可下单"
                  type="warning"
                  :closable="false"
                  show-icon
                />
              </div>
            </div>

            <!-- 商品信息 -->
            <div class="products-section">
              <div class="sub-title">商品明细</div>
              <div class="product-list">
                <div
                  v-for="(item, index) in productList"
                  :key="index"
                  class="product-item"
                >
                  <div class="product-image">
                    <img :src="getProductImageUrl(item.mainImage || item.productMainImage)" :alt="item.name || item.productName" @error="handleImageError" />
                  </div>
                  <div class="product-info">
                    <div class="product-name">{{ item.name || item.productName }}</div>
                    <div class="product-spec" v-if="item.specifications">{{ item.specifications }}</div>
                  </div>
                  <div class="product-price">
                    <span class="price">¥{{ formatPrice(item.price ?? item.productUnitPrice) }}</span>
                    <span class="quantity">×{{ item.quantity }}</span>
                  </div>
                  <div class="product-subtotal">
                    ¥{{ formatPrice((item.price ?? item.productUnitPrice) * item.quantity) }}
                  </div>
                </div>
              </div>
            </div>

          </div>
        </div>

        <!-- 右侧支付方式 -->
        <div class="payment-section">
          <div class="section-title">
            <el-icon><CreditCard /></el-icon>
            <span>支付方式</span>
          </div>

          <div class="payment-method">
            <el-icon class="method-icon"><Wallet /></el-icon>
            <div>
              <div class="method-name">余额支付</div>
              <div class="method-desc">使用商城模拟余额</div>
            </div>
          </div>
          <!-- 价格汇总 -->
          <div class="price-summary">
            <div class="summary-row">
              <span class="label">商品总价</span>
              <span class="value">¥{{ formatPrice(totalProductPrice) }}</span>
            </div>
            <div class="summary-row">
              <span class="label">邮费</span>
              <span class="value">¥{{ formatPrice(orderData.postage || 0) }}</span>
            </div>
            <div class="summary-row total">
              <span class="label">应付金额</span>
              <span class="value total-price">¥{{ formatPrice(orderData.payment ?? totalPayment) }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button @click="handleCancel" :disabled="processing">取消</el-button>
        <el-button :disabled="!canSubmitOrder" @click="submitOrder('payLater')">稍后支付</el-button>
        <el-button
          type="primary"
          @click="submitOrder('payNow')"
          :disabled="!canSubmitOrder"
          :loading="processing"
        >
          确认支付
        </el-button>
      </div>
    </template>
  </el-dialog>

  <!-- 地址选择弹窗 -->
  <el-dialog
    v-model="showAddressSelector"
    class="shop-workflow-dialog"
    title="选择收货地址"
    width="min(500px, calc(100vw - 24px))" align-center append-to-body
    :close-on-click-modal="true"
  >
    <div class="address-selector">
      <button
        type="button"
        v-for="addr in addressList"
        :key="addr.id"
        :class="['address-item', { active: selectedAddressId === addr.id }]"
        :aria-pressed="selectedAddressId === addr.id"
        :aria-label="`选择${addr.receiveName}，${addr.receivePhone}，${formatFullAddress(addr)}`"
        :disabled="processing"
        @click="handleSelectAddress(addr)"
      >
        <div class="address-content">
          <div class="address-header">
            <span class="name">{{ addr.receiveName }}</span>
            <span class="phone">{{ addr.receivePhone }}</span>
            <el-tag v-if="addr.defaultFlag === 1" type="primary" size="small" style="margin-left: 8px;">默认</el-tag>
          </div>
          <div class="address-detail">
            {{ formatFullAddress(addr) }}
          </div>
        </div>
        <div class="address-check" v-if="selectedAddressId === addr.id">
          <el-icon><CircleCheckFilled /></el-icon>
        </div>
      </button>
    </div>
  </el-dialog>

  <AddressEditorDialog v-if="dialogVisible" ref="addressEditor" @saved="handleAddressSaved" />
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, CreditCard, CircleCheckFilled, Wallet } from '@element-plus/icons-vue'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { getMyAddressList } from '@/api/system/address'
import { formatProductPrice } from '@/utils/productDetail.mjs'
import { formatFullAddress } from '@/utils/profile.mjs'
import AddressEditorDialog from '@/components/AddressEditorDialog/index.vue'

// Props
const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  // 商品列表
  products: {
    type: Array,
    default: () => []
  },
  // 订单数据
  order: {
    type: Object,
    default: () => ({})
  },
  // 父页面正在创建订单或支付
  processing: {
    type: Boolean,
    default: false
  }
})

// Emits
const emit = defineEmits(['update:modelValue', 'cancel', 'payNow', 'payLater'])

// 响应式数据
const dialogVisible = ref(false)
const showAddressSelector = ref(false)
const loading = ref(false)
const addressList = ref([])
const selectedAddressId = ref(null)
const addressLoadError = ref('')
const addressEditor = ref(null)
let addressRequestId = 0

// 订单数据
const orderData = ref({
  id: null,
  orderNo: '',
  payment: null,
  paymentType: null,
  paymentTypeDesc: '',
  postage: 0,
  status: 10, // 待付款
  statusDesc: '待付款',
  receiveName: '',
  receivePhone: '',
  province: '',
  city: '',
  area: '',
  street: '',
  postalCode: '',
  createTime: null,
  userId: null
})

// 商品列表
const productList = ref([])

// 计算属性
const totalProductPrice = computed(() => {
  return productList.value.reduce((total, item) => {
    return total + ((item.price ?? item.productUnitPrice) * item.quantity)
  }, 0)
})

const totalPayment = computed(() => {
  return totalProductPrice.value + (orderData.value.postage || 0)
})

const fullAddress = computed(() => formatFullAddress(orderData.value))

const canSubmitOrder = computed(() => !loading.value && !addressLoadError.value && !props.processing
  && Boolean(orderData.value.receiveName && orderData.value.addressId))

// 监听props变化
watch(() => props.modelValue, (val) => {
  dialogVisible.value = val
  if (val) {
    initData()
  } else {
    addressRequestId++
    showAddressSelector.value = false
  }
})

watch(dialogVisible, (val) => {
  emit('update:modelValue', val)
})

watch(() => props.products, (val) => {
  if (val && val.length > 0) {
    productList.value = [...val]
  }
}, { deep: true, immediate: true })

watch(() => props.order, (val) => {
  if (val && Object.keys(val).length > 0) {
    orderData.value = { ...orderData.value, ...val }
  }
}, { deep: true, immediate: true })

// 方法
const initData = () => {
  showAddressSelector.value = false
  addressList.value = []
  productList.value = [...props.products]
  orderData.value = {
    id: null,
    orderNo: '',
    payment: null,
    paymentType: null,
    paymentTypeDesc: '',
    postage: 0,
    status: 10,
    statusDesc: '待付款',
    receiveName: '',
    receivePhone: '',
    province: '',
    city: '',
    area: '',
    street: '',
    postalCode: '',
    createTime: null,
    userId: null,
    ...props.order
  }
  selectedAddressId.value = props.order?.addressId || null
  loadAddressList()
}

const formatPrice = formatProductPrice

// 加载用户地址列表
const loadAddressList = async (preferredId = selectedAddressId.value) => {
  const requestId = ++addressRequestId
  loading.value = true
  addressLoadError.value = ''
  try {
    const res = await getMyAddressList()
    if (requestId !== addressRequestId) return
    const addresses = Array.isArray(res.data) ? res.data : res.rows
    if (res.code !== 200 || !Array.isArray(addresses)) throw new Error('收货地址加载失败')

    addressList.value = addresses.filter(address => address?.id)
    const selectedAddress = addressList.value.find(address => String(address.id) === String(preferredId))
      || addressList.value.find(address => Number(address.defaultFlag) === 1 || Number(address.isDefault) === 1)
      || addressList.value[0]
    if (selectedAddress) handleSelectAddress(selectedAddress, false)
    else {
      selectedAddressId.value = null
      orderData.value.addressId = null
      orderData.value.receiveName = ''
    }
  } catch {
    if (requestId === addressRequestId) {
      addressList.value = []
      addressLoadError.value = '收货地址加载失败，请重试'
    }
  } finally {
    if (requestId === addressRequestId) loading.value = false
  }
}

const handleAddressSaved = (addressId) => loadAddressList(addressId ?? selectedAddressId.value)

// 选择地址
const handleSelectAddress = (addr, notify = true) => {
  selectedAddressId.value = addr.id
  // 更新订单数据中的地址信息
  orderData.value.addressId = addr.id
  orderData.value.receiveName = addr.receiveName
  orderData.value.receivePhone = addr.receivePhone
  orderData.value.province = addr.province
  orderData.value.city = addr.city
  orderData.value.area = addr.area
  orderData.value.street = addr.street
  orderData.value.postalCode = addr.postalCode
  showAddressSelector.value = false
  if (notify) ElMessage.success('地址已更换')
}

const handleCancel = () => {
  if (props.processing) return
  dialogVisible.value = false
  emit('cancel')
}

const handleDialogClose = (done) => {
  if (props.processing) return
  handleCancel()
  done()
}

const submitOrder = (action) => {
  if (!canSubmitOrder.value) return
  emit(action, {
    ...orderData.value,
    products: productList.value,
    paymentType: 4,
    paymentTypeDesc: '余额支付',
    status: 10,
    statusDesc: '待付款'
  })
}

// 更新订单数据
const updateOrderData = (data) => {
  orderData.value = { ...orderData.value, ...data }
}

// 暴露方法
defineExpose({
  updateOrderData
})
</script>


<style scoped>
.purchase-content { display: grid; grid-template-columns: minmax(0,1fr) 248px; gap: 20px; color: var(--shop-ink); }
.purchase-container > .el-alert { margin-bottom: 16px; }
.section-title, .payment-method, .sub-title, .summary-row, .address-item, .address-header, .dialog-footer { display: flex; align-items: center; gap: 8px; }
.section-title { font-size: 16px; font-weight: 650; margin-bottom: 14px; }
.section-title .el-icon, .method-icon, .address-check { color: var(--shop-accent); font-size: 20px; }
.address-section { background: var(--shop-page); border: 1px solid var(--shop-line); border-radius: 12px; padding: 16px; }
.sub-title { justify-content: space-between; font-weight: 650; flex-wrap: wrap; }
.info-row { display: grid; grid-template-columns: 64px 1fr; margin-top: 8px; line-height: 1.55; }
.label, .product-spec, .quantity, .method-desc, .address-detail, .address-loading { color: var(--shop-muted); font-size: 13px; }
.products-section { margin-top: 18px; }
.product-item { display: grid; grid-template-columns: 64px 1fr auto auto; gap: 14px; align-items: center; padding: 14px 0; }
.product-item + .product-item { border-top: 1px solid var(--shop-line); }
.product-image img { width: 100%; aspect-ratio: 1; display: block; object-fit: contain; border-radius: 9px; }
.product-name, .name, .method-name, .product-subtotal { font-weight: 600; line-height: 1.55; }
.product-price { display: grid; gap: 4px; text-align: right; }
.payment-section { align-self: start; border-radius: 12px; border: 1px solid var(--shop-line); padding: 18px; }
.payment-method { gap: 12px; background: var(--shop-accent-soft); border-radius: 10px; padding: 12px; }
.price-summary { margin-top: 18px; }
.summary-row { justify-content: space-between; margin-top: 10px; }
.summary-row.total { padding-top: 14px; margin-top: 16px; border-top: 1px solid var(--shop-line); }
.summary-row.total .label { color: var(--shop-ink); font-weight: 600; flex-shrink: 0; }
.total-price { font-weight: 700; color: var(--shop-accent); font-size: 22px; }
.address-selector { display: grid; gap: 10px; }
.address-item { justify-content: space-between; padding: 16px; font: inherit; text-align: left; background: white; color: var(--shop-ink); border-radius: 12px; border: 1px solid var(--shop-line); cursor: pointer; transition: border-color .2s, background-color .2s; }
.address-item:is(:hover,.active) { border-color: var(--shop-accent); background: var(--shop-accent-soft); }
.address-header { flex-wrap: wrap; }
.address-detail { margin-top: 5px; line-height: 1.6; }
.dialog-footer .el-button { min-height: 40px; }
@media (max-width: 740px) {
  .purchase-content { grid-template-columns: 100%; gap: 6px; }
  .address-section, .payment-section { padding: 12px; }
  .section-title { font-size: 15px; margin-bottom: 10px; }
  .payment-section .section-title { display: none; }
  .payment-method { padding: 8px; }
  .price-summary { margin-top: 10px; }
  .product-item { grid-template-columns: 54px 1fr auto; gap: 4px 10px; }
  .product-image { grid-row: span 2; }
  .product-info { grid-column: 2/-1; }
  .product-price { display: flex; }
  .dialog-footer { width: 100%; gap: 6px; }
  .dialog-footer .el-button { padding: 0 6px; flex: 1; }
  .dialog-footer .el-button:first-child { flex: .65; }
}
</style>
