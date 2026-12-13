<template>
  <div class="app-container monitor-metrics">
    <WorkspaceHeading title="缓存监控" description="查看 Redis 当前占用、连接与累计命令分布。">
      <el-button icon="Refresh" :loading="loading" @click="getList">刷新数据</el-button>
    </WorkspaceHeading>
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
      <template #default><el-button link type="primary" @click="getList">重试</el-button></template>
    </el-alert>
    <el-skeleton v-else-if="!cache" :rows="6" animated />
    <template v-else>
      <section class="metric-grid" aria-label="Redis 概况">
        <article>
          <h2>内存占用</h2><strong>{{ info.used_memory_human || '—' }}</strong>
          <div class="meter" aria-hidden="true"><i :style="{ width: memoryPercent + '%' }"></i></div>
          <small v-if="memoryLimit > 0">
            占{{ hasLimit ? '内存上限' : '历史峰值' }} {{ memoryPercent }}% ·
            {{ hasLimit ? info.maxmemory_human : info.used_memory_peak_human }}
          </small>
          <small v-else>暂无可用的内存基准</small>
        </article>
        <article>
          <h2>缓存键数</h2><strong>{{ cache.dbSize ?? '—' }}</strong>
          <small>{{ info.connected_clients ?? '—' }} 个客户端连接</small>
        </article>
        <article>
          <h2>运行天数</h2><strong>{{ info.uptime_in_days ?? '—' }}</strong>
          <small>Redis {{ info.redis_version }} · {{ mode }}</small>
        </article>
      </section>
      <div class="metric-panels">
        <section class="metric-panel">
          <h2>命令调用分布</h2>
          <div v-for="item in commands" :key="item.name" class="metric-item">
            <div class="metric-line">{{ item.name }}<span>{{ item.calls.toLocaleString() }} 次 · {{ item.share }}%</span></div>
            <div class="meter" aria-hidden="true"><i :style="{ width: item.share + '%' }"></i></div>
          </div>
          <el-empty v-if="!commands.length" description="暂无命令记录" :image-size="56" />
        </section>
        <section class="metric-panel">
          <h2>实例信息</h2>
          <dl>
            <dt>端口</dt><dd>{{ info.tcp_port || '—' }}</dd>
            <dt>内存上限</dt><dd>{{ hasLimit ? info.maxmemory_human : '未设置' }}</dd>
            <dt>内存峰值</dt><dd>{{ info.used_memory_peak_human || '—' }}</dd>
            <dt>入站速率</dt><dd>{{ info.instantaneous_input_kbps ?? '—' }} KB/s</dd>
            <dt>出站速率</dt><dd>{{ info.instantaneous_output_kbps ?? '—' }} KB/s</dd>
            <dt>子进程用户态 CPU</dt><dd>{{ Number(info.used_cpu_user_children || 0).toFixed(2) }} 秒</dd>
            <dt>AOF 持久化</dt><dd>{{ info.aof_enabled === '1' ? '开启' : '关闭' }}</dd>
            <dt>最近 RDB 保存</dt><dd>{{ info.rdb_last_bgsave_status || '—' }}</dd>
          </dl>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup name="Cache">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { getCache } from '@/api/monitor/cache'

const cache = ref(null)
const info = computed(() => cache.value.info)
const mode = computed(() => ({ standalone: '单机', cluster: '集群', sentinel: '哨兵' }[info.value.redis_mode] || info.value.redis_mode))
const hasLimit = computed(() => Number(info.value.maxmemory) > 0)
const memoryLimit = computed(() => Number(hasLimit.value ? info.value.maxmemory : info.value.used_memory_peak))
const memoryPercent = computed(() => memoryLimit.value > 0 ? Math.round(1000 * info.value.used_memory / memoryLimit.value) / 10 : 0)
const commands = computed(() => {
  const rows = cache.value.commandStats.map(row => ({ name: row.name, calls: Number(row.value) || 0 }))
  const total = rows.reduce((sum, row) => sum + row.calls, 0)
  return rows.sort((a, b) => b.calls - a.calls).map(row => ({
    ...row, share: total ? Math.round(1000 * row.calls / total) / 10 : 0
  }))
})
const loading = ref(true)
const loadError = ref('')
let requestId = 0

async function getList() {
  const id = ++requestId
  loading.value = true
  loadError.value = ''
  try {
    const { data } = await getCache()
    if (id !== requestId) return
    if (!data?.info || !Array.isArray(data.commandStats)) throw new Error('缓存监控数据格式异常')
    cache.value = data
  } catch {
    if (id === requestId) loadError.value = '缓存监控数据加载失败，请重试'
  } finally {
    if (id === requestId) loading.value = false
  }
}

getList()
onBeforeUnmount(() => { requestId += 1 })
</script>

<style scoped src="../metrics.css"></style>
