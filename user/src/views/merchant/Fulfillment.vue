<template>
  <section class="merchant-panel fulfillment-panel" :aria-label="refunds ? '退款售后' : '订单发货'">
    <form class="merchant-toolbar" @submit.prevent="search">
      <el-input v-model="orderNo" aria-label="订单编号" placeholder="输入完整订单编号" clearable @clear="search" />
      <el-select v-model="status" aria-label="处理状态" @change="changeStatus">
        <el-option label="全部状态" value="" />
        <el-option :label="refunds ? '待本店审核' : '可立即发货'" value="pending" />
        <el-option v-for="option in statusOptions" :key="option[0]" :label="option[1]" :value="option[0]" />
      </el-select>
      <el-button native-type="submit">查询</el-button>
      <span v-if="!failed && !loading" class="result-count" role="status">{{ total }} 笔{{ refunds ? '售后' : '订单' }}</span>
    </form>
    <div v-loading="loading" :aria-busy="loading">
      <div v-if="failed" role="alert">
        <el-alert title="列表加载失败" type="error" :closable="false" />
        <el-button @click="load">重试</el-button>
      </div>
      <el-empty v-else-if="!loading && !rows.length" :description="refunds ? '暂无符合条件的售后申请' : '暂无符合条件的订单'" />
      <div v-else class="merchant-results fulfillment-list">
        <article v-for="item in rows" :key="item.id" class="merchant-row">
          <div class="fulfillment-order">
            <strong>{{ item.orderNo }}</strong>
            <p>{{ item.createTime }}</p>
            <p v-if="refunds">{{ item.refundReason }}</p>
            <p v-if="refunds && item.platformRequestedAt && [3, 5].includes(item.refundStatus)">平台裁定 {{ item.auditOpinion }}</p>
          </div>
          <div class="fulfillment-progress">
            <strong>¥{{ formatPrice(refunds ? item.refundAmount : item.payment) }}</strong>
            <span :class="{ actionable: refunds ? canReview(item) : canShip(item) }">
              {{ refunds ? item.refundStatusDesc : item.statusDesc }}
            </span>
            <p v-if="refunds && item.platformRequestedAt">已转交平台</p>
            <p v-else-if="refunds && canReview(item) && item.returnRequired">{{ returnStatus(item) }}</p>
            <p v-else-if="!refunds && item.refund">
              {{ item.refund.refundStatusDesc }}<b v-if="item.status === 20 && !canShip(item)"> · 暂停发货</b>
            </p>
          </div>
          <div class="merchant-row-actions">
            <el-button text :disabled="busy" @click="openOrder(item.orderNo)">订单详情</el-button>
            <el-button v-if="refunds && canReview(item)" type="primary" :disabled="busy" @click="editReview(item)">审核</el-button>
            <el-button v-if="!refunds && canShip(item)" type="primary" :disabled="busy" @click="openOrder(item.orderNo, true)">发货</el-button>
          </div>
        </article>
      </div>
    </div>
    <el-pagination v-if="total > pageSize" v-model:current-page="page" class="merchant-pagination" :total="total" :page-size="pageSize" layout="prev, pager, next" :pager-count="5" @current-change="load" />

    <el-dialog v-model="detailVisible" class="shop-workflow-dialog" :title="shipping ? '模拟发货' : '订单详情'"
      width="560px" align-center append-to-body :close-on-click-modal="!shipping" :close-on-press-escape="!busy" :show-close="!busy">
      <div v-if="detail" class="fulfillment-details">
        <div class="order-stamp">
          <div><span>{{ detail.statusDesc }}</span><strong>{{ detail.orderNo }}</strong></div>
          <strong>{{ orderAmountLabel(detail) }} ¥{{ formatPrice(detail.payment) }}</strong>
        </div>
        <ol v-if="!shipping" class="order-events" aria-label="订单进度">
          <li v-for="step in getOrderTimeline(detail)" :key="step.label" :class="{ done: step.done }">
            {{ step.label }}<time v-if="step.time">{{ formatOrderTime(step.time) }}</time>
          </li>
        </ol>
        <h3>收货信息</h3>
        <p>{{ detail.receiveName }} {{ detail.receivePhone }}</p>
        <p>{{ [detail.province, detail.city, detail.area, detail.street].filter(Boolean).join(' ') }}</p>
        <h3>商品清单 · {{ getOrderTotalQuantity(detail) }} 件</h3>
        <div v-for="line in detail.orderDetails" :key="line.id" class="fulfillment-line">
          <img :src="getProductImageUrl(line.productMainImage)" alt="" @error="handleImageError" />
          <span>{{ line.productName }}</span><b>× {{ line.quantity }}</b>
        </div>
        <template v-if="detail.trackingNo">
          <h3>{{ detail.trackingNo.startsWith('SIM-') ? '模拟运单号' : '物流单号' }}</h3>
          <p>{{ detail.shippingCompany }} <strong>{{ detail.trackingNo }}</strong></p>
        </template>
        <template v-if="detail.refund">
          <h3>售后 · {{ detail.refund.refundStatusDesc }}</h3>
          <p>{{ detail.refund.refundReason }}</p>
          <p v-if="detail.refund.merchantOpinion">本店原意见　{{ detail.refund.merchantOpinion }}</p>
          <p v-if="detail.refund.auditOpinion">{{ detail.refund.platformRequestedAt ? '平台意见' : '审核意见' }}　{{ detail.refund.auditOpinion }}</p>
          <p v-if="detail.refund.returnTrackingNo">退货物流　{{ detail.refund.returnCarrier }} {{ detail.refund.returnTrackingNo }}</p>
        </template>
      </div>
      <el-form v-if="shipping" id="merchant-shipment-form" label-position="top" @submit.prevent="submitShipment">
        <el-form-item label="物流公司">
          <el-select v-model="carrier" aria-label="物流公司" placeholder="请选择物流公司" :loading="carrierLoading" :disabled="busy">
            <el-option v-for="company in carriers" :key="company" :label="company" :value="company" />
          </el-select>
        </el-form-item>
        <el-button v-if="carrierFailed" link type="primary" @click="loadCarriers">重试加载物流公司</el-button>
        <p class="merchant-field-help">确认后自动生成模拟运单号，买家可在订单中查看。</p>
      </el-form>
      <template v-if="shipping" #footer>
        <el-button :disabled="busy" @click="detailVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="merchant-shipment-form" :loading="busy" :disabled="!carrier">确认发货</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="reviewVisible" class="shop-workflow-dialog" title="审核退款" width="520px"
      align-center append-to-body :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy">
      <el-form v-if="selectedRefund" label-position="top" class="refund-form" :disabled="busy" @submit.prevent="submitReview">
        <div class="order-stamp">
          <div><span>{{ selectedRefund.refundStatusDesc }}</span><strong>{{ selectedRefund.orderNo }}</strong></div>
          <strong>申请退款 ¥{{ formatPrice(selectedRefund.refundAmount) }}</strong>
        </div>
        <h3>申请原因</h3>
        <p>{{ selectedRefund.refundReason }}</p>
        <el-form-item v-if="selectedRefund.returnRequired && !selectedRefund.returnTrackingNo" label="退货地址与说明">
          <el-input v-model="returnInstructions" type="textarea" aria-label="退货地址与说明" :rows="3" maxlength="500"
            placeholder="填写收件人、电话、地址和寄回要求" />
          <el-button type="primary" plain :disabled="busy || !returnInstructions.trim()" @click="sendInstructions">发送退货说明</el-button>
        </el-form-item>
        <p v-if="selectedRefund.returnTrackingNo" class="refund-tracking">退货物流　{{ selectedRefund.returnCarrier }} {{ selectedRefund.returnTrackingNo }}</p>
        <p v-else-if="selectedRefund.returnRequired">买家填写退货物流后可确认退款。</p>
        <el-form-item label="审核结果">
          <el-radio-group v-model="review.status" aria-label="审核结果">
            <el-radio :value="3" :disabled="selectedRefund.returnRequired && !selectedRefund.returnTrackingNo">同意退款</el-radio>
            <el-radio :value="5">拒绝申请</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理说明">
          <el-input v-model="review.opinion" type="textarea" aria-label="处理说明" maxlength="500" :placeholder="review.status === 5 ? '必填，消费者可见' : '消费者可见'" />
        </el-form-item>
        <el-checkbox v-if="selectedRefund.returnRequired && review.status === 3" v-model="review.returned">已收到退回商品</el-checkbox>
      </el-form>
      <template #footer>
        <el-button :disabled="busy" @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="submitReview">提交审核</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getProductImageUrl, handleImageError } from '@/utils/image'
import { formatOrderPrice as formatPrice, formatOrderTime, getOrderTimeline, getOrderTotalQuantity, orderAmountLabel } from '@/utils/orderDisplay.mjs'
import {
  getMerchantOrder, getMerchantShippingCarriers, listMerchantOrders, listMerchantRefunds, reviewMerchantRefund,
  sendMerchantReturnInstructions, shipMerchantOrder
} from '@/api/system/merchant'
import { useMerchantList } from './useMerchantList'

const props = defineProps({ refunds: Boolean, shop: { type: Object, required: true } })
const emit = defineEmits(['tasks-changed'])
const router = useRouter()
const route = useRoute()
const routeOrderNo = computed(() => typeof route.query.orderNo === 'string' ? route.query.orderNo.slice(0, 60) : '')
const orderNo = ref(routeOrderNo.value)
const pendingOnly = computed(() => route.query.pending === '1')
const status = ref(pendingOnly.value ? 'pending' : '')
const statusOptions = computed(() => props.refunds
  ? [[1, '待商家审核'], [2, '处理中'], [3, '退款成功'], [5, '已拒绝']]
  : [[20, '待发货'], [30, '待收货'], [40, '待评价'], [50, '交易完成'], [60, '已取消']])
const { rows, page, pageSize, total, loading, failed, load, search } = useMerchantList(
  props.refunds ? listMerchantRefunds : listMerchantOrders,
  () => ({ orderNo: orderNo.value.trim(), status: status.value === 'pending' ? '' : status.value, pendingOnly: status.value === 'pending' })
)
defineExpose({ refreshTasks: load })

function changeStatus(value) {
  if ((value === 'pending') === pendingOnly.value) search()
  else router.replace({ query: { orderNo: orderNo.value.trim() || undefined, pending: value === 'pending' ? '1' : undefined } })
}
watch([routeOrderNo, pendingOnly], ([number, pending]) => {
  orderNo.value = number
  if (pending) status.value = 'pending'
  else if (status.value === 'pending') status.value = ''
  search()
})
const detail = ref(null)
const detailVisible = ref(false)
const shipping = ref(false)
const reviewVisible = ref(false)
const busy = ref(false)
const selectedRefund = ref(null)
const carrier = ref('')
const carriers = ref([])
const carrierLoading = ref(false)
const carrierFailed = ref(false)
const review = reactive({ status: null, opinion: '', returned: false })
const returnInstructions = ref('')
const canShip = item => item.status === 20 && ![1, 2].includes(item.refund?.refundStatus)
const canReview = item => [1, 2].includes(item.refundStatus) && !item.platformRequestedAt
function returnStatus(item) {
  if (item.returnTrackingNo) return '买家已寄回，请核对物流'
  return item.returnInstructions ? '待买家寄回' : '待提供退货说明'
}

async function openOrder(number, dispatch = false) {
  busy.value = true
  try {
    detail.value = (await getMerchantOrder(number)).data
    shipping.value = dispatch && canShip(detail.value)
    detailVisible.value = true
    if (shipping.value) {
      carrier.value = ''
      if (!carriers.value.length) loadCarriers()
    } else if (dispatch) {
      ElMessage.warning('订单状态已变化，暂不可发货')
      emit('tasks-changed')
      await load()
    }
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

async function loadCarriers() {
  if (carrierLoading.value) return
  carrierLoading.value = true
  carrierFailed.value = false
  try {
    carriers.value = (await getMerchantShippingCarriers()).data
  } catch {
    carrierFailed.value = true
  } finally {
    carrierLoading.value = false
  }
}

function editReview(item) {
  selectedRefund.value = item
  returnInstructions.value = item.returnInstructions || ''
  Object.assign(review, { status: null, opinion: '', returned: false })
  reviewVisible.value = true
}

async function submitShipment() {
  if (busy.value || !carrier.value) return
  busy.value = true
  try {
    await shipMerchantOrder(detail.value.orderNo, { company: carrier.value })
    detailVisible.value = false
    ElMessage.success('订单已发货')
    emit('tasks-changed')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

async function submitReview() {
  if (busy.value) return
  if (!review.status || (review.status === 5 && !review.opinion.trim()) ||
      (review.status === 3 && selectedRefund.value.returnRequired && !review.returned)) {
    ElMessage.warning('请选择审核结果，并填写拒绝原因或确认退回商品')
    return
  }
  busy.value = true
  try {
    const { refundNo, returnCarrier, returnTrackingNo } = selectedRefund.value
    await reviewMerchantRefund(refundNo, { ...review, returnCarrier, returnTrackingNo })
    reviewVisible.value = false
    ElMessage.success('售后审核已提交')
    emit('tasks-changed')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

async function sendInstructions() {
  if (busy.value || !returnInstructions.value.trim()) return
  busy.value = true
  try {
    await sendMerchantReturnInstructions(selectedRefund.value.refundNo, returnInstructions.value.trim())
    reviewVisible.value = false
    ElMessage.success('退货说明已发送')
    emit('tasks-changed')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}
</script>

<style scoped>
.result-count { margin-left: auto; color: var(--shop-muted); font-size: 13px; }
.fulfillment-list .merchant-row { grid-template-columns: minmax(0, 1fr) minmax(175px, .65fr) 180px; }
.fulfillment-order strong { font-size: 15px; }
.fulfillment-progress { display: flex; gap: 6px 12px; align-items: center; flex-wrap: wrap; }
.fulfillment-progress strong { font-size: 16px; }
.fulfillment-progress span {
  font-size: 12px;
  color: var(--shop-muted);
  background: var(--shop-page);
  padding: 3px 9px;
  border-radius: 12px;
  overflow-wrap: anywhere;
}
.fulfillment-progress .actionable { background: var(--shop-accent-soft); color: var(--shop-accent-strong); font-weight: 600; }
.fulfillment-progress p { flex-basis: 100%; margin-top: 0; }
.fulfillment-progress b { color: #a54a12; }
.fulfillment-details, .refund-form { color: var(--shop-ink); line-height: 1.65; }
.fulfillment-details h3, .refund-form h3 { margin: 16px 0 5px; font-size: 15px; }
.fulfillment-details p, .refund-form p { margin: 3px 0; white-space: pre-wrap; color: var(--shop-muted); }
.order-stamp {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 6px;
  padding: 14px;
  color: var(--shop-accent-strong);
  background: var(--shop-accent-soft);
  border-radius: 12px;
  font-size: 16px;
}
.order-stamp span { display: block; font-size: 13px; }
.order-stamp div { min-width: 0; font-size: 14px; }
.order-events { margin: 14px 0; padding: 0; list-style: none; font-size: 13px; }
.order-events li { display: flex; gap: 10px; align-items: center; color: var(--shop-muted); padding: 3px 0; }
.order-events li::before { content: ''; height: 8px; width: 8px; border-radius: 50%; background: var(--shop-line); }
.order-events li.done { color: var(--shop-accent-strong); }
.order-events li.done::before { background: currentColor; }
.order-events time { margin-left: auto; color: var(--shop-muted); }
.fulfillment-line { display: grid; grid-template-columns: 48px minmax(0, 1fr) auto; gap: 12px; align-items: center; margin-top: 9px; }
.fulfillment-line img { width: 48px; height: 48px; object-fit: contain; border-radius: 8px; background: var(--shop-page); }
#merchant-shipment-form { border-top: 1px solid var(--shop-line); padding-top: 12px; margin-top: 16px; }
.refund-form .el-form-item { margin-block: 16px 8px; }
.refund-form .el-button { margin-top: 8px; }
.refund-form .refund-tracking { margin-top: 12px; padding: 10px 12px; background: var(--shop-page); border-radius: 10px; color: var(--shop-ink); }
@media (max-width: 700px) {
  .fulfillment-panel .merchant-toolbar { display: grid; grid-template-columns: minmax(0, 1fr) auto; }
  .fulfillment-panel .merchant-toolbar .el-input { grid-column: 1 / -1; }
  .fulfillment-panel .merchant-toolbar .el-select { width: 100%; }
  .result-count { grid-column: 1 / -1; margin-left: 0; }
  .fulfillment-list .merchant-row { grid-template-columns: minmax(0, 1fr); gap: 10px; }
  .fulfillment-list .merchant-row-actions .el-button { flex: 1; }
  .fulfillment-list .merchant-row-actions .el-button:only-child { flex: none; }
  .fulfillment-progress { justify-content: space-between; }
}
</style>
