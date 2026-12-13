<template>
  <div class="app-container">
    <WorkspaceHeading title="平台售后" :count="failed || loading ? undefined : total" unit="笔"
      description="核对双方意见和退货凭证，处理平台介入或无法分配给店铺的订单。">
      <RouterLink to="/platform/support">平台客服收件箱 →</RouterLink>
    </WorkspaceHeading>
    <el-tabs v-model="queue" @tab-change="search">
      <el-tab-pane label="平台售后申请" name="refunds" />
      <el-tab-pane label="历史归属异常订单" name="unassigned" />
    </el-tabs>
    <form class="refund-filters" @submit.prevent="search">
      <el-input v-model="orderNo" placeholder="输入完整订单编号" aria-label="订单编号" clearable @clear="search" />
      <el-select v-if="queue === 'refunds'" v-model="status" placeholder="全部状态" aria-label="处理状态" @change="search">
        <el-option label="全部状态" value="" />
        <el-option label="待处理" :value="2" />
        <el-option label="退款成功" :value="3" />
        <el-option label="已拒绝" :value="5" />
      </el-select>
      <el-button type="primary" native-type="submit" icon="Search">查询</el-button>
    </form>
    <el-alert v-if="failed" title="售后列表加载失败" type="error" :closable="false">
      <el-button link type="primary" @click="load">重试</el-button>
    </el-alert>
    <el-skeleton v-else-if="loading && !rows.length" :rows="5" animated />
    <el-empty v-else-if="!rows.length" :description="queue === 'refunds' ? '暂无符合条件的售后申请' : '暂无待处理的历史归属异常订单'" />
    <section v-else v-loading="loading" aria-label="平台售后记录">
      <article v-for="row in rows" :key="row.refundNo || row.orderNo" class="refund-record" :class="{ pending: !row.refundNo || pending(row) }">
        <div>
          <strong>{{ row.orderNo }}</strong>
          <small>{{ row.refundNo ? '平台介入' : '付款' }} · {{ time(row.refundNo ? row.platformRequestedAt : row.paymentTime) }}</small>
        </div>
        <div class="refund-brief">
          <span>{{ row.refundNo ? row.refundReason || '未填写申请原因' : '暂无可履约的唯一店铺' }}</span>
          <small>{{ row.refundNo ? row.returnRequired ? row.returnTrackingNo ? '已提交退货物流' : '待退货' : '仅退款' : '需平台核实' }}</small>
        </div>
        <div>
          <b>¥{{ money(row.refundNo ? row.refundAmount : row.payment) }}</b>
          <small>{{ row.refundNo ? '申请金额' : '实付金额' }}</small>
        </div>
        <div>
          <el-tag :type="!row.refundNo || pending(row) ? 'warning' : row.refundStatus === 3 ? 'success' : 'info'">
            {{ row.refundStatusDesc || '归属异常' }}
          </el-tag>
          <small>{{ !row.refundNo ? '待接手' : pending(row) ? '待裁定' : reviewer(row) }}</small>
        </div>
        <el-button type="primary" :plain="!!row.refundNo && !pending(row)" @click="open(row)">
          {{ !row.refundNo ? '接手售后' : pending(row) ? '处理' : '查看' }}
        </el-button>
      </article>
    </section>
    <pagination v-if="!failed && total > 0" :total="total" v-model:page="page" v-model:limit="pageSize" @pagination="load" />

    <el-dialog v-model="visible" class="shop-workflow-dialog" :title="exceptionSelected ? '接手历史订单售后' : '平台售后处理'"
      width="600px" align-center append-to-body :close-on-click-modal="false" :close-on-press-escape="!saving" :show-close="!saving">
      <el-form v-if="exceptionSelected" label-position="top" :disabled="saving" @submit.prevent="takeOver">
        <div class="refund-order"><strong>订单 {{ selected.orderNo }} · 实付 ¥{{ money(selected.payment) }}</strong>
          <p>此订单无法由单一店铺履约。接手后进入平台审核，确认同意退款后才会退回余额。</p>
        </div>
        <el-form-item label="接手原因">
          <el-input v-model="draft.opinion" type="textarea" aria-label="处理原因" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving">接手售后</el-button>
      </el-form>
      <template v-else-if="selected">
        <el-alert v-if="orderFailed" title="订单资料加载失败" type="error" :closable="false">
          <el-button link type="primary" @click="loadOrder(selected)">重新加载</el-button>
        </el-alert>
        <el-skeleton v-else-if="!order" :rows="4" animated />
        <template v-else>
          <div class="refund-order">
            <strong>{{ order.statusDesc }} · 实付 ¥{{ money(order.payment) }}</strong>
            <p v-for="line in order.orderDetails" :key="line.id">{{ line.productName }} · ¥{{ money(line.currentUnitPrice) }} × {{ line.quantity }}</p>
            <p v-if="order.trackingNo">发货物流 {{ order.shippingCompany }} {{ order.trackingNo }}</p>
          </div>
          <dl class="refund-evidence">
            <dt>订单编号</dt><dd>{{ selected.orderNo }}</dd>
            <dt>退款单号</dt><dd>{{ selected.refundNo }}</dd>
            <dt>申请金额</dt><dd><strong>¥{{ money(selected.refundAmount) }}</strong></dd>
            <dt>申请原因</dt><dd>{{ selected.refundReason || '未填写' }}</dd>
            <template v-if="selected.merchantOpinion">
              <dt>商家原意见</dt><dd>{{ selected.merchantOpinion }} <small v-if="selected.merchantReviewerId">商家 #{{ selected.merchantReviewerId }}</small></dd>
            </template>
            <template v-if="pending(selected) && selected.auditOpinion && !selected.merchantOpinion">
              <dt>此前说明</dt><dd>{{ selected.auditOpinion }}</dd>
            </template>
            <template v-if="selected.returnInstructions">
              <dt>退货说明</dt><dd>{{ selected.returnInstructions }}</dd>
            </template>
            <template v-if="selected.returnTrackingNo">
              <dt>退货物流</dt><dd>{{ selected.returnCarrier }} {{ selected.returnTrackingNo }}</dd>
            </template>
            <template v-if="!pending(selected)">
              <dt>平台裁定</dt>
              <dd><b>{{ selected.refundStatusDesc }}</b> · {{ selected.auditOpinion }}<small>{{ reviewer(selected) }} · {{ time(selected.updateTime) }}</small></dd>
            </template>
          </dl>
        </template>
        <el-form v-if="order && pending(selected)" class="refund-form" label-position="top" :disabled="saving || !order" @submit.prevent="save">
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
          <p v-if="draft.status" role="status" class="refund-change">
            当前 {{ selected.refundStatusDesc }} → {{ draft.status === 3 ? '退回余额 ¥' + money(selected.refundAmount) : '拒绝申请，保留原订单' }}
          </p>
        </el-form>
      </template>
      <template #footer><el-button v-if="order && pending(selected)" type="primary" :loading="saving" @click="save">提交处理结果</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { pending, fetchReview } from '@/utils/platformRefund.mjs'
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
const money = value => Number(value).toFixed(2)
const time = value => value ? value.replace('T', ' ').slice(0, 19) : '时间未记录'
const reviewer = row => row.updateUser ? '平台 #' + row.updateUser : '处理人未记录'
let loadId = 0
let detailId = 0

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
    if (!rows.value.length && page.value > 1 && total.value <= (page.value - 1) * pageSize.value) {
      page.value = Math.max(1, Math.ceil(total.value / pageSize.value))
      if (total.value) return load()
    }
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
  const id = ++detailId
  order.value = null
  orderFailed.value = false
  try {
    const current = await fetchReview(item, getPlatformRefundOrder, listPlatformRefunds)
    if (id !== detailId || selected.value?.refundNo !== item.refundNo) return
    order.value = current.order
    selected.value = current.refund
    returnInstructions.value = current.refund.returnInstructions || ''
    if (pending(item) && !pending(current.refund)) {
      ElMessage.info('该申请已处理，已更新为最新裁定')
      load()
    }
  } catch {
    if (id === detailId) orderFailed.value = true
  }
}

function open(item) {
  selected.value = item
  if (item.refundNo) loadOrder(item)
  else order.value = null
  returnInstructions.value = item.returnInstructions || ''
  Object.assign(draft, { status: null, opinion: '', returned: false })
  visible.value = true
}

async function save() {
  if (saving.value || !order.value || !pending(selected.value)) return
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
.refund-filters { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 18px; }
.refund-filters .el-input { width: min(280px, 100%); }
.refund-filters .el-select { width: min(146px, 100%); }
.refund-record {
  display: grid; grid-template-columns: 1.15fr 1.5fr .72fr .8fr 100px; gap: 14px;
  align-items: center; padding: 16px 10px; border-top: 1px solid var(--shop-line);
  overflow-wrap: anywhere; font-variant-numeric: tabular-nums; transition: background .18s;
}
.refund-record.pending { box-shadow: inset 3px 0 #cf861c; }
.refund-record:is(:hover,:focus-within) { background: var(--shop-accent-soft); }
.refund-record small, .refund-evidence small { display: block; margin-top: 5px; font-size: 12px; color: var(--shop-muted); }
.refund-brief span { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.refund-record b { font-size: 16px; color: var(--shop-ink); }
.refund-order, .refund-change {
  padding: 14px; border-radius: 12px; background: var(--shop-accent-soft);
  color: var(--shop-ink); line-height: 1.55; overflow-wrap: anywhere; margin-bottom: 16px;
}
.refund-order p { margin: 5px 0 0; }
.refund-evidence { display: grid; grid-template-columns: 6em minmax(0, 1fr); gap: 12px; line-height: 1.55; }
.refund-evidence dt { color: var(--shop-muted); }
.refund-evidence dd { margin: 0; overflow-wrap: anywhere; white-space: pre-line; }
.refund-form { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--shop-line); }
.refund-change { margin: 12px 0 0; color: var(--shop-accent-strong); }
@media (max-width: 1050px) {
  .refund-record { grid-template-columns: 1fr 1fr 110px; }
  .refund-record .refund-brief { grid-column: span 2; grid-row: 2; }
}
@media (max-width: 680px) {
  .refund-filters .el-input { width: 100%; }
  .refund-filters .el-select { flex: 1; }
  .refund-record { grid-template-columns: minmax(0, 1fr) 106px; }
  .refund-record > div:first-child { grid-column: span 2; }
  .refund-record .el-button { grid-column: 1 / -1; min-height: 38px; }
  .refund-evidence { grid-template-columns: 5em minmax(0, 1fr); gap: 10px; }
}
</style>
