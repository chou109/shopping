<template>
  <section class="merchant-panel" :aria-label="refunds ? '退款售后' : '订单发货'">
    <form class="merchant-toolbar" @submit.prevent="search">
      <el-input v-model="orderNo" aria-label="订单编号" placeholder="输入完整订单编号" clearable />
      <el-select v-model="status" aria-label="处理状态" @change="changeStatus">
        <el-option label="全部状态" value="" />
        <el-option :label="refunds ? '待本店审核' : '可立即发货'" value="pending" />
        <el-option v-for="option in statusOptions" :key="option[0]" :label="option[1]" :value="option[0]" />
      </el-select>
      <el-button native-type="submit">查询</el-button>
    </form>
    <div v-loading="loading" :aria-busy="loading">
      <div v-if="failed" role="alert">
        <el-alert title="列表加载失败" type="error" :closable="false" />
        <el-button @click="load">重试</el-button>
      </div>
      <el-empty v-else-if="!loading && !rows.length" :description="refunds ? '暂无符合条件的售后申请' : '暂无符合条件的订单'" />
      <div v-else class="merchant-results">
        <article v-for="item in rows" :key="item.id" class="merchant-row">
          <div>
            <strong>{{ item.orderNo }}</strong>
            <p v-if="refunds">{{ item.refundReason }}</p>
            <p v-if="refunds && item.platformRequestedAt && [3, 5].includes(item.refundStatus)">平台裁定 {{ item.auditOpinion }}</p>
            <p v-else>{{ item.createTime }}</p>
          </div>
          <div>
            <strong>¥{{ formatPrice(refunds ? item.refundAmount : item.payment) }}</strong>
            <p>{{ refunds ? item.refundStatusDesc : item.statusDesc }}<template v-if="!refunds && item.refund"> · {{ item.refund.refundStatusDesc }}</template></p>
          </div>
          <div class="merchant-row-actions">
            <el-button text :disabled="busy" @click="openOrder(item.orderNo)">订单详情</el-button>
            <el-button v-if="refunds && canReview(item)" type="primary" :disabled="busy" @click="editReview(item)">审核</el-button>
            <el-button v-if="!refunds && canShip(item)" type="primary" :disabled="busy" @click="editShipment(item)">发货</el-button>
          </div>
        </article>
      </div>
    </div>
    <el-pagination v-if="total > pageSize" v-model:current-page="page" class="merchant-pagination" :total="total" :page-size="pageSize" layout="prev, pager, next" :pager-count="5" @current-change="load" />

    <el-dialog v-model="detailVisible" class="shop-workflow-dialog" title="订单详情" width="520px" align-center append-to-body>
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="订单编号">{{ detail.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.statusDesc }}</el-descriptions-item>
        <el-descriptions-item label="收件人">{{ detail.receiveName }} {{ detail.receivePhone }}</el-descriptions-item>
        <el-descriptions-item label="收件地址">{{ [detail.province, detail.city, detail.area, detail.street].filter(Boolean).join(' ') }}</el-descriptions-item>
        <el-descriptions-item label="商品">
          <div v-for="line in detail.orderDetails" :key="line.id">{{ line.productName }} × {{ line.quantity }}</div>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.trackingNo" label="物流公司">{{ detail.shippingCompany }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.trackingNo" :label="detail.trackingNo.startsWith('SIM-') ? '模拟运单号' : '物流单号'">
          <span class="merchant-tracking-number">{{ detail.trackingNo }}</span>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.refund" label="售后">{{ detail.refund.refundStatusDesc }} {{ detail.refund.auditOpinion }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.refund?.merchantOpinion" label="本店原意见">{{ detail.refund.merchantOpinion }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <el-dialog v-model="shipmentVisible" class="shop-workflow-dialog" title="模拟发货" width="460px"
      align-center append-to-body :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy">
      <el-form id="merchant-shipment-form" label-position="top" @submit.prevent="submitShipment">
        <el-form-item label="物流公司">
          <el-select v-model="carrier" aria-label="物流公司" placeholder="请选择物流公司" :loading="carrierLoading" :disabled="busy">
            <el-option v-for="company in carriers" :key="company" :label="company" :value="company" />
          </el-select>
        </el-form-item>
        <el-button v-if="carrierFailed" link type="primary" @click="loadCarriers">重试加载物流公司</el-button>
        <p class="merchant-field-help">确认发货后自动生成模拟运单号，买家可在订单中查看。</p>
      </el-form>
      <template #footer>
        <el-button :disabled="busy" @click="shipmentVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="merchant-shipment-form" :loading="busy" :disabled="!carrier">确认发货</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="reviewVisible" class="shop-workflow-dialog" title="审核退款" width="520px"
      align-center append-to-body :close-on-click-modal="false">
      <el-form v-if="selectedRefund" label-position="top" @submit.prevent="submitReview">
        <p>{{ selectedRefund.refundReason }} · ¥{{ formatPrice(selectedRefund.refundAmount) }}</p>
        <el-form-item v-if="selectedRefund.returnRequired && !selectedRefund.returnTrackingNo" label="退货地址与说明">
          <el-input v-model="returnInstructions" type="textarea" aria-label="退货地址与说明" maxlength="500"
            placeholder="填写收件人、电话、地址和寄回要求" />
          <el-button type="primary" link :disabled="busy || !returnInstructions.trim()" @click="sendInstructions">发送退货说明</el-button>
        </el-form-item>
        <p v-if="selectedRefund.returnTrackingNo">退货物流：{{ selectedRefund.returnCarrier }} {{ selectedRefund.returnTrackingNo }}</p>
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
      <template #footer><el-button type="primary" :loading="busy" @click="submitReview">提交审核</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { formatOrderPrice as formatPrice } from '@/utils/orderDisplay.mjs'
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
const shipmentVisible = ref(false)
const reviewVisible = ref(false)
const busy = ref(false)
const selectedOrder = ref(null)
const selectedRefund = ref(null)
const carrier = ref('')
const carriers = ref([])
const carrierLoading = ref(false)
const carrierFailed = ref(false)
const review = reactive({ status: null, opinion: '', returned: false })
const returnInstructions = ref('')
const canShip = item => item.status === 20 && ![1, 2].includes(item.refund?.refundStatus)
const canReview = item => [1, 2].includes(item.refundStatus) && !item.platformRequestedAt

async function openOrder(number) {
  busy.value = true
  try {
    detail.value = (await getMerchantOrder(number)).data
    detailVisible.value = true
  } catch { /* 请求层展示错误。 */ }
  finally { busy.value = false }
}

function editShipment(item) {
  selectedOrder.value = item
  carrier.value = ''
  shipmentVisible.value = true
  if (!carriers.value.length) loadCarriers()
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
    await shipMerchantOrder(selectedOrder.value.orderNo, { company: carrier.value })
    shipmentVisible.value = false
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
.merchant-tracking-number { overflow-wrap: anywhere; }
</style>
