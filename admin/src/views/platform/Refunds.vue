<template>
  <div class="app-container">
    <div class="refund-heading">
      <h2>平台售后</h2>
      <RouterLink to="/platform/support">平台客服收件箱</RouterLink>
    </div>
    <el-tabs v-model="queue" @tab-change="search">
      <el-tab-pane label="平台售后申请" name="refunds" />
      <el-tab-pane label="历史归属异常订单" name="unassigned" />
    </el-tabs>
    <form class="refund-filters" @submit.prevent="search">
      <el-input v-model="orderNo" placeholder="输入完整订单编号" aria-label="订单编号" clearable />
      <el-select v-if="queue === 'refunds'" v-model="status" aria-label="处理状态" @change="search">
        <el-option label="全部状态" value="" />
        <el-option label="待处理" :value="2" />
        <el-option label="退款成功" :value="3" />
        <el-option label="已拒绝" :value="5" />
      </el-select>
      <el-button type="primary" native-type="submit">查询</el-button>
    </form>
    <el-alert v-if="failed" title="售后列表加载失败" type="error" :closable="false" />
    <el-table v-if="queue === 'refunds'" v-loading="loading" :data="rows" row-key="id" :empty-text="failed ? '请重试查询' : '暂无已提交平台的售后申请'">
      <el-table-column prop="orderNo" label="订单编号" min-width="190" />
      <el-table-column prop="refundReason" label="申请原因" min-width="205" show-overflow-tooltip />
      <el-table-column prop="refundAmount" label="退款金额（元）" width="125" />
      <el-table-column prop="refundStatusDesc" label="处理状态" width="115" />
      <el-table-column label="处理人" width="110">
        <template #default="{ row }">{{ pending(row) ? '待裁定' : '平台 #' + row.updateUser }}</template>
      </el-table-column>
      <el-table-column label="操作" width="112">
        <template #default="{ row }"><el-button link type="primary" @click="open(row)">{{ pending(row) ? '处理' : '查看' }}</el-button></template>
      </el-table-column>
    </el-table>
    <el-table v-else v-loading="loading" :data="rows" row-key="id" :empty-text="failed ? '请重试查询' : '暂无待处理的历史归属异常订单'">
      <el-table-column prop="orderNo" label="订单编号" min-width="190" />
      <el-table-column prop="payment" label="实付金额（元）" width="125" />
      <el-table-column prop="paymentTime" label="付款时间" min-width="144" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }"><el-button link type="primary" @click="open(row)">接手售后</el-button></template>
      </el-table-column>
    </el-table>
    <pagination v-if="total > 0" :total="total" v-model:page="page" v-model:limit="pageSize" @pagination="load" />
    <el-dialog v-model="visible" class="shop-workflow-dialog" :title="exceptionSelected ? '接手历史订单售后' : '平台售后处理'"
      width="540px" align-center append-to-body :close-on-click-modal="false">
      <el-form v-if="exceptionSelected" label-position="top" :disabled="saving" @submit.prevent="takeOver">
        <p>订单 {{ selected.orderNo }} · 实付 ¥{{ selected.payment }}</p>
        <p>此订单无法由单一店铺发货。接手后可在平台售后申请里审核退款。</p>
        <el-form-item label="处理原因">
          <el-input v-model="draft.opinion" type="textarea" aria-label="处理原因" maxlength="500" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving">接手售后</el-button>
      </el-form>
      <template v-else-if="selected">
        <div v-if="orderFailed" role="alert">
          订单资料加载失败
          <el-button link type="primary" @click="loadOrder(selected)">重新加载</el-button>
        </div>
        <el-skeleton v-else-if="!order" :rows="3" animated />
        <div v-else class="refund-order">
          <strong>{{ order.statusDesc }} · 实付 ¥{{ order.payment }}</strong>
          <p v-for="line in order.orderDetails" :key="line.id">{{ line.productName }} · ¥{{ line.currentUnitPrice }} × {{ line.quantity }}</p>
          <p v-if="order.trackingNo">发货物流 {{ order.shippingCompany }} {{ order.trackingNo }}</p>
        </div>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="订单编号">{{ selected.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="退款单号">{{ selected.refundNo }}</el-descriptions-item>
          <el-descriptions-item label="申请原因">{{ selected.refundReason }}</el-descriptions-item>
          <el-descriptions-item label="退款金额">¥{{ selected.refundAmount }}</el-descriptions-item>
          <el-descriptions-item v-if="selected.merchantOpinion" label="商家原意见">
            {{ selected.merchantOpinion }} <span v-if="selected.merchantReviewerId"> · 商家 #{{ selected.merchantReviewerId }}</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="selected.auditOpinion && (!pending(selected) || !selected.merchantOpinion)"
            :label="pending(selected) ? '此前处理说明' : '平台裁定'">
            {{ selected.auditOpinion }} <span v-if="!pending(selected)"> · 平台 #{{ selected.updateUser }}</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="selected.returnTrackingNo" label="退货物流">{{ selected.returnCarrier }} {{ selected.returnTrackingNo }}</el-descriptions-item>
          <el-descriptions-item v-if="selected.returnInstructions && !pending(selected)" label="退货说明">{{ selected.returnInstructions }}</el-descriptions-item>
        </el-descriptions>
        <el-form v-if="pending(selected)" class="refund-form" label-position="top" :disabled="saving || !order" @submit.prevent="save">
          <el-form-item v-if="selected.returnRequired && !selected.returnTrackingNo" label="退货地址与说明">
            <el-input v-model="returnInstructions" type="textarea" aria-label="退货地址与说明" maxlength="500"
              placeholder="填写收件人、电话、地址和寄回要求" />
            <el-button type="primary" link :disabled="!returnInstructions.trim()" @click="sendInstructions">发送退货说明</el-button>
          </el-form-item>
          <p v-if="selected.returnRequired && !selected.returnTrackingNo">买家填写退货物流后可确认退款。</p>
          <el-form-item label="处理结果">
            <el-radio-group v-model="draft.status" aria-label="处理结果">
              <el-radio :value="3" :disabled="selected.returnRequired && !selected.returnTrackingNo">同意退款</el-radio>
              <el-radio :value="5">拒绝申请</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="处理说明"><el-input v-model="draft.opinion" type="textarea" aria-label="处理说明" maxlength="500" placeholder="消费者和商家可见" /></el-form-item>
          <el-checkbox v-if="selected.returnRequired && draft.status === 3" v-model="draft.returned">已核实商品退回</el-checkbox>
        </el-form>
      </template>
      <template #footer><el-button v-if="pending(selected)" type="primary" :disabled="!order" :loading="saving" @click="save">提交处理结果</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  getPlatformRefundOrder, listPlatformRefunds, listUnassignedPaidOrders, openUnassignedRefund, reviewPlatformRefund, sendPlatformReturnInstructions
} from '@/api/system/platform'

const route = useRoute()
const initialQueue = () => route.query.queue === 'unassigned' ? 'unassigned' : 'refunds'
const initialStatus = () => route.query.status === '2' ? 2 : ''
const queue = ref(initialQueue())
const routeOrderNo = computed(() => typeof route.query.orderNo === 'string' ? route.query.orderNo.slice(0, 60) : '')
const orderNo = ref(routeOrderNo.value)
const status = ref(initialStatus())
const page = ref(1)
const pageSize = ref(15)
const total = ref(0)
const rows = ref([])
const loading = ref(true)
const failed = ref(false)
const saving = ref(false)
const visible = ref(false)
const selected = ref(null)
const order = ref(null)
const orderFailed = ref(false)
const exceptionSelected = computed(() => selected.value != null && !selected.value.refundNo)
const draft = reactive({ status: null, opinion: '', returned: false })
const returnInstructions = ref('')
const pending = item => [1, 2].includes(item?.refundStatus)
let loadId = 0

async function load() {
  const requestId = ++loadId
  failed.value = false
  loading.value = true
  try {
    const params = { orderNo: orderNo.value.trim(), pageNum: page.value, pageSize: pageSize.value }
    const result = queue.value === 'refunds'
      ? await listPlatformRefunds({ ...params, status: status.value })
      : await listUnassignedPaidOrders(params)
    if (requestId !== loadId) return
    rows.value = result.rows || []
    total.value = result.total || 0
  } catch {
    if (requestId === loadId) failed.value = true
  } finally {
    if (requestId === loadId) loading.value = false
  }
}

function search() {
  page.value = 1
  rows.value = []
  total.value = 0
  load()
}

watch(() => route.query, () => {
  orderNo.value = routeOrderNo.value
  queue.value = initialQueue()
  status.value = initialStatus()
  search()
})

async function loadOrder(item) {
  order.value = null
  orderFailed.value = false
  try {
    const { data } = await getPlatformRefundOrder(item.refundNo)
    if (selected.value.refundNo === item.refundNo) order.value = data
  } catch {
    if (selected.value.refundNo === item.refundNo) orderFailed.value = true
  }
}

function open(item) {
  selected.value = item
  if (item.refundNo) loadOrder(item)
  returnInstructions.value = item.returnInstructions || ''
  Object.assign(draft, { status: null, opinion: '', returned: false })
  visible.value = true
}

async function save() {
  if (saving.value || !order.value) return
  if (!draft.status || !draft.opinion.trim() || (draft.status === 3 && selected.value.returnRequired && !draft.returned)) {
    ElMessage.warning('请选择处理结果、填写说明，并确认退货状态')
    return
  }
  saving.value = true
  try {
    const { refundNo, returnCarrier, returnTrackingNo } = selected.value
    await reviewPlatformRefund(refundNo, { ...draft, returnCarrier, returnTrackingNo })
    visible.value = false
    ElMessage.success('处理结果已保存')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

async function takeOver() {
  if (saving.value) return
  if (!draft.opinion.trim()) {
    ElMessage.warning('请填写接手原因')
    return
  }
  saving.value = true
  try {
    await openUnassignedRefund(selected.value.orderNo, draft.opinion.trim())
    visible.value = false
    ElMessage.success('已接手，可在平台售后申请中审核退款')
    orderNo.value = selected.value.orderNo
    status.value = ''
    queue.value = 'refunds'
    search()
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

async function sendInstructions() {
  if (saving.value || !returnInstructions.value.trim()) return
  saving.value = true
  try {
    await sendPlatformReturnInstructions(selected.value.refundNo, returnInstructions.value.trim())
    visible.value = false
    ElMessage.success('退货说明已发送')
    await load()
  } catch { /* 请求层展示错误。 */ }
  finally { saving.value = false }
}

onMounted(load)
</script>

<style scoped>
.refund-filters { display: flex; gap: 8px; flex-wrap: wrap; margin: 14px 0; }
.refund-filters .el-input { width: min(240px, 100%); }
.refund-filters .el-select { width: min(150px, 100%); }
.refund-form { margin-top: 16px; }
</style>
