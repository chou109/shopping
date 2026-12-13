<template>
  <div class="app-container monitor-metrics">
    <WorkspaceHeading title="服务器监控" description="本次采样显示主机和 Java 进程的资源占用。使用率超过 80% 时以橙色标记。">
      <el-button icon="Refresh" :loading="loading" @click="getList">刷新数据</el-button>
    </WorkspaceHeading>
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon>
      <template #default><el-button link type="primary" @click="getList">重试</el-button></template>
    </el-alert>
    <el-skeleton v-else-if="!server" :rows="6" animated />
    <template v-else>
      <div class="metric-grid" aria-label="资源使用率">
        <article v-for="item in readings" :key="item.name" :class="{ high: item.percent > 80 }">
          <h2>{{ item.name }}</h2>
          <strong>{{ item.percent }}%</strong>
          <div class="meter" aria-hidden="true"><i :style="{ width: item.percent + '%' }"></i></div>
          <small>{{ item.caption }}</small>
        </article>
      </div>
      <div class="metric-panels">
        <section class="metric-panel">
          <h2>磁盘空间</h2>
          <div v-for="disk in server.sysFiles" :key="disk.dirName" class="metric-item" :class="{ high: disk.usage > 80 }">
            <div class="metric-line">
              <b>{{ disk.dirName }} · {{ disk.sysTypeName }}</b><span>{{ disk.usage }}%</span>
            </div>
            <div class="meter" aria-hidden="true"><i :style="{ width: disk.usage + '%' }"></i></div>
            <small>{{ disk.typeName }} · 已用 {{ disk.used }} / {{ disk.total }} · 可用 {{ disk.free }}</small>
          </div>
          <el-empty v-if="!server.sysFiles?.length" description="暂无磁盘信息" :image-size="54" />
        </section>
        <section class="metric-panel">
          <h2>运行环境</h2>
          <dl>
            <dt>操作系统</dt><dd>{{ server.sys.osName }} · {{ server.sys.osArch }}</dd>
            <dt>处理器</dt><dd>{{ server.cpu.cpuNum }} 个逻辑核心</dd>
            <dt>Java 版本</dt><dd>{{ server.jvm.version }}</dd>
            <dt>虚拟机</dt><dd>{{ server.jvm.name }}</dd>
            <dt>启动时间</dt><dd>{{ server.jvm.startTime }}</dd>
            <dt>运行时长</dt><dd>{{ server.jvm.runTime }}</dd>
            <dt>最大堆内存</dt><dd>{{ server.jvm.max }} MB</dd>
          </dl>
          <details>
            <summary>主机与进程详情</summary>
            <dl class="server-info">
              <dt>主机名称</dt><dd>{{ server.sys.computerName }}</dd>
              <dt>IP 地址</dt><dd>{{ server.sys.computerIp }}</dd>
              <dt>Java 目录</dt><dd>{{ server.jvm.home }}</dd>
              <dt>工作目录</dt><dd>{{ server.sys.userDir }}</dd>
              <dt>运行参数</dt><dd>{{ processOptions }}</dd>
            </dl>
          </details>
        </section>
      </div>
    </template>
  </div>
</template>

<script setup name="Server">
import WorkspaceHeading from '@/components/WorkspaceHeading'
import { getServer } from '@/api/monitor/server'

const server = ref(null);
const readings = computed(() => {
  const { cpu, mem, jvm } = server.value;
  return [
    { name: 'CPU 使用率', percent: Math.round((100 - cpu.free) * 100) / 100,
      caption: `用户 ${cpu.used}% · 系统 ${cpu.sys}% · 空闲 ${cpu.free}%` },
    { name: '主机内存', percent: mem.usage,
      caption: `已用 ${mem.used} / ${mem.total} GB · 可用 ${mem.free} GB` },
    { name: 'JVM 内存', percent: jvm.usage,
      caption: `已用 ${jvm.used} / ${jvm.total} MB · 可用 ${jvm.free} MB` }
  ];
});
const processOptions = computed(() => String(server.value.jvm.inputArgs || "")
  .replace(/^\[|\]$/g, "").split(", ").filter(Boolean)
  .map(option => option.split("=")[0]).join(" · ") || "—");
const loading = ref(true);
const loadError = ref("");
let requestId = 0;

async function getList() {
  const currentRequestId = ++requestId;
  loading.value = true;
  loadError.value = "";
  try {
    const response = await getServer();
    if (currentRequestId !== requestId) return;
    if (!response?.data?.cpu || !response.data.mem || !response.data.jvm || !response.data.sys) throw new Error("服务器监控数据格式异常");
    server.value = response.data;
  } catch {
    if (currentRequestId === requestId) {
      loadError.value = "服务器监控数据加载失败，请重试";
    }
  } finally {
    if (currentRequestId === requestId) loading.value = false;
  }
}

getList();
onBeforeUnmount(() => {
  requestId += 1;
});
</script>

<style scoped src="../metrics.css"></style>
