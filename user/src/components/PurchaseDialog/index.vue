<template>
  <el-dialog
    v-model="dialogVisible"
    class="shop-workflow-dialog"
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
                  <span class="label">收货人：</span>
                  <span class="value">{{ orderData.receiveName }}</span>
                </div>
                <div class="info-row">
                  <span class="label">联系电话：</span>
                  <span class="value">{{ orderData.receivePhone }}</span>
                </div>
                <div class="info-row">
                  <span class="label">收货地址：</span>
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

            <!-- 价格汇总 -->
            <div class="price-summary">
              <div class="summary-row">
                <span class="label">商品总价：</span>
                <span class="value">¥{{ formatPrice(totalProductPrice) }}</span>
              </div>
              <div class="summary-row">
                <span class="label">邮费：</span>
                <span class="value">¥{{ formatPrice(orderData.postage || 0) }}</span>
              </div>
              <div class="summary-row total">
                <span class="label">实付金额：</span>
                <span class="value total-price">¥{{ formatPrice(orderData.payment ?? totalPayment) }}</span>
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
.purchase-container {
  min-height: 400px;
}

.purchase-content {
  display: flex;
  gap: 16px;
}

.order-section {
  flex: 1;
  min-width: 0;
}

.payment-section {
  width: 280px;
  flex-shrink: 0;
}

.section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
  color: #333;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--shop-line);
  margin-bottom: 16px;
}

.section-title .el-icon {
  color: var(--shop-accent);
  font-size: 20px;
}

.order-info {
  background: #f8f9fa;
  border-radius: 8px;
  padding: 16px;
}

.sub-title {
  font-size: 14px;
  font-weight: 600;
  color: #333;
  margin-bottom: 12px;
}

.products-section {
  padding-bottom: 16px;
  border-bottom: 1px solid #e5e5e5;
  margin-bottom: 16px;
}

.product-list {
  max-height: 200px;
  overflow-y: auto;
}

.product-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  background: #fff;
  border-radius: 6px;
  margin-bottom: 8px;
}

.product-item:last-child {
  margin-bottom: 0;
}

.product-image {
  width: 60px;
  height: 60px;
  border-radius: 4px;
  overflow: hidden;
  flex-shrink: 0;
}

.product-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.product-info {
  flex: 1;
  min-width: 0;
}

.product-name {
  font-size: 14px;
  color: #333;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-spec {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}

.product-price {
  text-align: right;
  min-width: 100px;
}

.product-price .price {
  color: var(--shop-accent);
  font-size: 14px;
  font-weight: 600;
}

.product-price .quantity {
  color: #999;
  font-size: 12px;
  margin-left: 4px;
}

.product-subtotal {
  color: var(--shop-accent);
  font-size: 14px;
  font-weight: 600;
  min-width: 80px;
  text-align: right;
}

.price-summary {
  padding-bottom: 16px;
  border-bottom: 1px solid #e5e5e5;
  margin-bottom: 16px;
}

.summary-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 0;
}

.summary-row .label {
  color: #666;
  font-size: 13px;
}

.summary-row .value {
  color: #333;
  font-size: 13px;
  font-weight: 500;
}

.summary-row .value.free {
  color: #67c23a;
}

.summary-row.total {
  padding-top: 12px;
  border-top: 1px dashed #e5e5e5;
  margin-top: 4px;
}

.summary-row .total-price {
  color: var(--shop-accent);
  font-size: 18px;
  font-weight: 700;
}

.address-section .address-info {
  background: #fff;
  padding: 12px;
  border-radius: 6px;
}

.address-section {
  padding-bottom: 16px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--shop-line);
}

.address-loading {
  margin: 0;
  font-size: 13px;
  color: var(--shop-muted);
}

.address-section .info-row {
  display: flex;
  align-items: flex-start;
  margin-bottom: 8px;
}

.address-section .info-row:last-child {
  margin-bottom: 0;
}

.address-section .label {
  color: #666;
  font-size: 13px;
  min-width: 70px;
  flex-shrink: 0;
}

.address-section .value {
  color: #333;
  font-size: 13px;
  line-height: 1.5;
}

.no-address {
  background: #fff;
  padding: 16px;
  border-radius: 6px;
  text-align: center;
}

.address-heading,
.address-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 12px;
}

.address-heading {
  justify-content: space-between;
}

.address-actions > .el-button + .el-button {
  margin-left: 0;
}

.payment-method {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  background: var(--shop-accent-soft);
  border: 1px solid var(--shop-line);
  border-radius: 8px;
}

.method-icon {
  flex-shrink: 0;
  color: var(--shop-accent);
  font-size: 24px;
}

.method-name {
  font-size: 14px;
  font-weight: 600;
}

.method-desc {
  margin-top: 4px;
  font-size: 12px;
  color: var(--shop-muted);
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.dialog-footer > .el-button + .el-button {
  margin-left: 0;
}

/* 地址选择器 */
.address-selector {
  max-height: 400px;
  overflow-y: auto;
}

.address-item {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px;
  border: 2px solid #e5e5e5;
  border-radius: 8px;
  margin-bottom: 12px;
  cursor: pointer;
  transition: all 0.3s;
  color: inherit;
  font: inherit;
  text-align: left;
}

.address-item:focus-visible {
  outline: 3px solid var(--shop-accent);
  outline-offset: 2px;
}

.address-item:hover {
  border-color: var(--shop-accent);
  background: var(--shop-accent-soft);
}

.address-item.active {
  border-color: var(--shop-accent);
  background: var(--shop-accent-soft);
}

.address-content {
  flex: 1;
}

.address-header {
  margin-bottom: 8px;
}

.address-header .name {
  font-weight: 600;
  color: #333;
  margin-right: 12px;
}

.address-header .phone {
  color: #666;
}

.address-detail {
  color: #666;
  font-size: 13px;
  line-height: 1.5;
}

.address-check {
  color: var(--shop-accent);
  font-size: 24px;
}

@media (max-width: 768px) {
  .purchase-container {
    min-height: 0;
  }

  .purchase-content {
    flex-direction: column;
    gap: 20px;
  }

  .payment-section {
    width: 100%;
  }
}

@media (max-width: 480px) {
  .product-item {
    flex-wrap: wrap;
    gap: 8px;
    padding: 8px;
  }

  .product-info {
    flex-basis: calc(100% - 72px);
  }

  .product-price {
    margin-left: 68px;
    min-width: 0;
    text-align: left;
  }

  .product-subtotal {
    margin-left: auto;
    min-width: 70px;
  }

  .dialog-footer {
    flex-wrap: wrap;
    gap: 8px;
  }
}
</style>
