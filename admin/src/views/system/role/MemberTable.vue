<template>
  <el-table ref="members" :data="rows" :height="picker ? 'min(320px, 38dvh)' : undefined" empty-text="暂无符合条件的账号"
    @selection-change="items => emit('selection-change', items)" @row-click="pick">
    <el-table-column type="selection" width="38" :selectable="row => row.userId !== 1" />
    <el-table-column label="账号" min-width="124">
      <template #default="{ row }">
        <strong class="member-name">{{ row.userName }}</strong>
        <small>#{{ row.userId }} · {{ row.nickName }}</small>
        <template v-if="compact">
          <small v-if="row.phonenumber">{{ row.phonenumber }}</small>
          <small v-if="row.email">{{ row.email }}</small>
          <small>{{ parseTime(row.createTime) }}</small>
          <dict-tag :options="sys_normal_disable" :value="row.status" />
        </template>
      </template>
    </el-table-column>
    <el-table-column v-if="!compact" label="联系方式" min-width="154">
      <template #default="{ row }">{{ row.phonenumber || '未填写手机' }}<small v-if="row.email">{{ row.email }}</small></template>
    </el-table-column>
    <el-table-column v-if="!compact" label="状态" width="88">
      <template #default="{ row }"><dict-tag :options="sys_normal_disable" :value="row.status" /></template>
    </el-table-column>
    <el-table-column v-if="!compact" label="创建时间" width="182">
      <template #default="{ row }">{{ parseTime(row.createTime) }}</template>
    </el-table-column>
    <el-table-column v-if="$slots.default" label="操作" width="100" align="center">
      <template #default="{ row }"><slot v-if="row.userId !== 1" :row="row" /><span v-else>受保护</span></template>
    </el-table-column>
  </el-table>
</template>

<script setup>
import { useMediaQuery } from '@vueuse/core'
const props = defineProps({ rows: { type: Array, required: true }, picker: Boolean })
const emit = defineEmits(['selection-change'])
const { proxy } = getCurrentInstance()
const { sys_normal_disable } = proxy.useDict('sys_normal_disable')
const compact = useMediaQuery('(max-width: 800px)')
const members = ref()
function pick(row) {
  if (props.picker && row.userId !== 1) members.value.toggleRowSelection(row)
}
</script>

<style scoped>
.member-name, small { display: block; overflow-wrap: anywhere; }
.member-name { color: var(--shop-ink); }
small { color: var(--shop-muted); font-size: 12px; line-height: 1.65; }
</style>
