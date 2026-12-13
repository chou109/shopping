<template>
  <div class="app-container cache-browser">
    <WorkspaceHeading title="缓存管理" description="按分组查看键名。仅展示数据字典内容，认证和配置数据受保护。">
      <el-button type="danger" plain :disabled="clearing || loading || Boolean(cacheNamesError)" @click="confirmClear('all')">清理全部</el-button>
    </WorkspaceHeading>
    <div class="cache-columns">
      <section class="cache-panel">
        <header>
          <h2>缓存分组</h2>
          <el-button text icon="Refresh" aria-label="刷新分组" :loading="loading" @click="getCacheNames" />
        </header>
        <el-alert v-if="cacheNamesError" :title="cacheNamesError" type="error" :closable="false">
          <el-button link type="primary" @click="getCacheNames">重试</el-button>
        </el-alert>
        <div v-else class="cache-list">
          <button v-for="item in cacheNames" :key="item.cacheName" type="button"
            class="cache-pick" :aria-pressed="item.cacheName === nowCacheName"
            :disabled="clearing" @click="getCacheKeys(item)">
            <b>{{ item.remark }}</b><small>{{ item.cacheName }}</small>
          </button>
        </div>
      </section>
      <section class="cache-panel">
        <header>
          <h2>缓存键 <small v-if="nowCacheName && !subLoading && !cacheKeysError">{{ cacheKeys.length }} 个</small></h2>
          <el-button text icon="Refresh" aria-label="刷新键名" :loading="subLoading"
            :disabled="!nowCacheName || clearing" @click="getCacheKeys()" />
        </header>
        <el-empty v-if="!nowCacheName" :image-size="48" description="请选择缓存分组" />
        <el-skeleton v-else-if="subLoading" :rows="4" animated />
        <el-alert v-else-if="cacheKeysError" :title="cacheKeysError" type="error" :closable="false">
          <el-button link type="primary" @click="getCacheKeys()">重试</el-button>
        </el-alert>
        <template v-else>
          <div class="cache-context">
            <b>{{ groupName }}</b>
            <el-button link type="danger" :disabled="!cacheKeys.length || clearing" @click="confirmClear('group')">清理本组</el-button>
          </div>
          <el-empty v-if="!cacheKeys.length" :image-size="48" description="当前分组没有缓存键" />
          <div v-else class="cache-list">
            <button v-for="key in cacheKeys" :key="key" type="button" class="key-pick"
              :aria-pressed="selectedCacheKey === key" :disabled="clearing" @click="handleCacheValue(key)">
              {{ keyFormatter(key) }}
            </button>
          </div>
        </template>
      </section>
      <section class="cache-panel">
        <header>
          <h2>缓存内容</h2>
          <el-button link type="danger" :disabled="!selectedCacheKey || clearing" @click="confirmClear('key')">清理此键</el-button>
        </header>
        <el-empty v-if="!selectedCacheKey" :image-size="48" description="请选择一个缓存键" />
        <template v-else>
          <div class="cache-context">{{ groupName }} · {{ keyFormatter(selectedCacheKey) }}</div>
          <el-skeleton v-if="valueLoading" :rows="4" animated />
          <el-alert v-else-if="cacheValueError" :title="cacheValueError" type="error" :closable="false">
            <el-button link type="primary" @click="handleCacheValue(selectedCacheKey)">重试</el-button>
          </el-alert>
          <pre v-else class="cache-content">{{ cacheForm.cacheValue ?? '该键已过期或不存在' }}</pre>
        </template>
      </section>
    </div>
  </div>
</template>

<script setup name="CacheList">
import WorkspaceHeading from "@/components/WorkspaceHeading";
import { listCacheName, listCacheKey, getCacheValue, clearCacheName, clearCacheKey, clearCacheAll } from "@/api/monitor/cache";

const { proxy } = getCurrentInstance();

const cacheNames = ref([]);
const cacheKeys = ref([]);
const cacheForm = ref({});
const loading = ref(true);
const subLoading = ref(false);
const cacheNamesError = ref("");
const cacheKeysError = ref("");
const cacheValueError = ref("");
const nowCacheName = ref("");
const groupName = computed(() => cacheNames.value.find(item => item.cacheName === nowCacheName.value)?.remark);
const selectedCacheKey = ref("");
const valueLoading = ref(false);
const clearing = ref(false);
let cacheNamesRequestId = 0;
let cacheKeysRequestId = 0;
let cacheValueRequestId = 0;

/** 查询缓存名称列表 */
async function getCacheNames() {
  const requestId = ++cacheNamesRequestId;
  loading.value = true;
  cacheNamesError.value = "";
  try {
    const response = await listCacheName();
    if (requestId !== cacheNamesRequestId) return;
    if (!Array.isArray(response.data)) throw new Error("缓存名称列表格式异常");
    cacheNames.value = response.data;
  } catch {
    if (requestId === cacheNamesRequestId) {
      cacheNamesError.value = "缓存名称列表加载失败，请重试";
    }
  } finally {
    if (requestId === cacheNamesRequestId) loading.value = false;
  }
}

/** 查询缓存键名列表 */
async function getCacheKeys(row) {
  const cacheName = row !== undefined ? row.cacheName : nowCacheName.value;
  if (cacheName === "") {
    return;
  }
  const requestId = ++cacheKeysRequestId;
  cacheValueRequestId += 1;
  selectedCacheKey.value = "";
  valueLoading.value = false;
  cacheValueError.value = "";
  cacheKeys.value = [];
  nowCacheName.value = cacheName;
  subLoading.value = true;
  cacheKeysError.value = "";
  cacheForm.value = {};
  try {
    const response = await listCacheKey(cacheName);
    if (requestId !== cacheKeysRequestId) return;
    if (!Array.isArray(response.data)) throw new Error("缓存键名列表格式异常");
    cacheKeys.value = response.data;
  } catch {
    if (requestId === cacheKeysRequestId) {
      cacheKeys.value = [];
      cacheKeysError.value = "缓存键名列表加载失败，请重试";
    }
  } finally {
    if (requestId === cacheKeysRequestId) subLoading.value = false;
  }
}

function keyFormatter(cacheKey) {
  const name = cacheKey.slice(nowCacheName.value.length);
  return ["sys_dict:", "sys_config:"].includes(nowCacheName.value) ? name : "尾号 " + name.slice(-6);
}

/** 查询缓存内容详细 */
async function handleCacheValue(cacheKey) {
  const requestId = ++cacheValueRequestId;
  selectedCacheKey.value = cacheKey;
  cacheForm.value = {};
  valueLoading.value = true;
  cacheValueError.value = "";
  try {
    const response = await getCacheValue(nowCacheName.value, cacheKey);
    if (requestId !== cacheValueRequestId) return;
    if (!response?.data || typeof response.data !== "object") throw new Error("缓存内容格式异常");
    cacheForm.value = response.data;
  } catch {
    if (requestId === cacheValueRequestId) {
      cacheValueError.value = "缓存内容加载失败，请重试";
    }
  } finally {
    if (requestId === cacheValueRequestId) valueLoading.value = false;
  }
}

async function confirmClear(scope) {
  if (clearing.value) return;
  const all = scope === "all";
  const single = scope === "key";
  const name = nowCacheName.value;
  const key = selectedCacheKey.value;
  const target = all ? "全部已登记分组" : single ? groupName.value + "中的“" + keyFormatter(key) + "”" : groupName.value + "分组";
  const impact = all || name === "login_tokens:" ? "相关账号需要重新登录。" : "此操作无法撤销。";
  clearing.value = true;
  try {
    await proxy.$modal.confirm("确定清理" + target + "吗？" + impact);
    if (all) await clearCacheAll();
    else if (single) await clearCacheKey(key);
    else await clearCacheName(name);
    proxy.$modal.msgSuccess("缓存清理成功");
    if (all) {
      cacheKeysRequestId += 1;
      cacheValueRequestId += 1;
      nowCacheName.value = "";
      selectedCacheKey.value = "";
      cacheKeys.value = [];
      cacheForm.value = {};
      subLoading.value = false;
      valueLoading.value = false;
      await getCacheNames();
    } else {
      await getCacheKeys();
    }
  } catch {
    // 取消或请求失败时保留当前选择。
  } finally {
    clearing.value = false;
  }
}

getCacheNames();
onBeforeUnmount(() => {
  cacheNamesRequestId += 1;
  cacheKeysRequestId += 1;
  cacheValueRequestId += 1;
});
</script>

<style scoped>
.cache-columns { display: grid; grid-template-columns: minmax(180px, .85fr) minmax(200px, 1fr) minmax(220px, 1.3fr); gap: 14px; }
.cache-panel { padding: 12px; border: 1px solid var(--shop-line); border-radius: 14px; min-width: 0; animation: var(--shop-enter); }
.cache-panel header, .cache-context { display: flex; justify-content: space-between; gap: 6px; align-items: center; flex-wrap: wrap; }
.cache-panel header { min-height: 38px; margin-bottom: 10px; }
.cache-panel h2 { color: var(--shop-ink); font-size: 15px; margin: 0; }
.cache-panel small { color: var(--shop-muted); font-size: 12px; font-weight: 400; }
.cache-context { background: var(--shop-page); padding: 8px 10px; font-size: 13px; border-radius: 8px; margin-bottom: 8px; overflow-wrap: anywhere; }
.cache-list, .cache-content { max-height: min(55dvh, 580px); overflow: auto; overscroll-behavior: contain; }
.cache-list { display: grid; gap: 5px; }
.cache-list button {
  display: grid;
  gap: 3px;
  min-width: 0;
  padding: 11px 10px;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 10px;
  color: var(--shop-ink);
  line-height: 1.5;
  text-align: left;
  overflow-wrap: anywhere;
  cursor: pointer;
  transition: background .16s ease;
}
.cache-list button:hover, .cache-list button[aria-pressed="true"] { color: var(--shop-accent-strong); background: var(--shop-accent-soft); }
.cache-list button[aria-pressed="true"] { border-color: currentColor; }
.cache-list button:focus-visible { outline-offset: -3px; }
.cache-content { font: 13px/1.7 monospace; margin: 0; padding: 8px; white-space: pre-wrap; overflow-wrap: anywhere; }
@media (max-width: 1020px) {
  .cache-columns { grid-template-columns: minmax(0, 1fr); }
  .cache-list { grid-template-columns: repeat(auto-fit, minmax(130px, 1fr)); max-height: 220px; }
  .cache-list:has(.cache-pick) { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .cache-pick small { display: none; }
  .cache-panel :deep(.el-empty) { padding: 16px 0; }
}
</style>
