<template>
  <el-dialog v-model="visible" :title="title" width="760px" align-center append-to-body>
    <form class="order-lookup" @submit.prevent="search">
      <el-input v-model="number" placeholder="输入完整订单编号" aria-label="订单编号" clearable @clear="search" />
      <el-button type="primary" native-type="submit">查询</el-button>
    </form>
    <div v-loading="loading" :aria-busy="loading">
      <el-alert v-if="failed" type="error" title="订单加载失败" :closable="false">
        <el-button link type="primary" @click="load">重试</el-button>
      </el-alert>
      <el-skeleton v-else-if="loading" :rows="2" />
      <el-empty v-else-if="!rows.length" description="暂无符合条件的订单" :image-size="80" />
      <template v-else>
        <p class="read-only">共 {{ total }} 笔 · 订单金额按下单时记录，退款与取消不计入销售额</p>
        <article v-for="row in rows" :key="row.orderNo" class="summary-order">
          <div><strong>{{ row.orderNo }}</strong><small>{{ row.createTime }} · {{ row.quantity ?? 0 }} 件</small></div>
          <div><strong>¥{{ Number(row.payment).toFixed(2) }}</strong><small>{{ row.statusGroup === 'refunded' ? '已退款' : row.statusDesc }}</small></div>
        </article>
        <el-pagination v-if="total > 10" v-model:current-page="page" layout="prev, pager, next"
          :total="total" :page-size="10" :pager-count="5" @current-change="load" />
      </template>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { listDashboardOrders } from '@/api/system/dashboard'

const visible = ref(false)
const title = ref('')
const number = ref('')
const page = ref(1)
const total = ref(0)
const rows = ref([])
const loading = ref(false)
const failed = ref(false)
let params = {}
let version = 0

async function load() {
  const current = ++version
  loading.value = true
  failed.value = false
  try {
    const result = await listDashboardOrders({ ...params, orderNo: number.value.trim(), pageNum: page.value, pageSize: 10 })
    if (current !== version) return
    rows.value = result.rows
    total.value = result.total
  } catch {
    if (current === version) failed.value = true
  } finally {
    if (current === version) loading.value = false
  }
}
function search() {
  page.value = 1
  load()
}
function open(label, { group = 'all', day, endDay, orderNo = '' } = {}) {
  title.value = label
  params = { group, day, endDay }
  number.value = orderNo
  rows.value = []
  total.value = 0
  visible.value = true
  search()
}
defineExpose({ open })
</script>

<style scoped>
.order-lookup, .summary-order { display: flex; align-items: center; gap: 10px; justify-content: space-between; }
.order-lookup .el-input { max-width: 320px; }
.read-only, .summary-order small { color: var(--shop-muted); line-height: 1.6; }
.summary-order { border-top: 1px solid var(--shop-line); padding: 13px 0; }
.summary-order small { display: block; margin-top: 4px; font-size: 13px; }
.summary-order > div:last-child { text-align: right; }
.el-pagination { margin-top: 10px; justify-content: center; }
@media (max-width: 480px) {
  .summary-order { align-items: start; flex-direction: column; gap: 3px; }
  .summary-order > div:last-child { display: flex; gap: 12px; align-items: baseline; }
  .el-pagination { --el-pagination-button-width: 26px; }
}
</style>
