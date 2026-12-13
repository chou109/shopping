<script setup>
import request from '@/utils/request'

const visible = defineModel()
const { row } = defineProps({ row: { type: Object, required: true } })
const { proxy } = getCurrentInstance()
const tabsName = ref('mapper.xml')
const testRef = ref(null)
const testing = ref(false)
const testData = reactive({ data: '', response: '' })
const isGet = row.method?.toUpperCase() === 'GET'
const path = '/online/api' + row.path
const attributes = [['id', row.tagId], ['parameterType', row.parameterType], ['resultMap', row.resultMap]]
  .filter(([, value]) => value)
  .map(([name, value]) => ` ${name}="${value}"`).join('')
const payload = isGet ? 'params' : 'data'
const codes = {
  'mapper.xml': `<${row.tag}${attributes}>\n${row.sql || ''}\n</${row.tag}>`,
  'api.js': `import request from '@/utils/request'

export function ${row.tagId}(${payload}) {
  return request({
    url: ${JSON.stringify(path)},
    method: ${JSON.stringify(row.method)},
    ${payload}
  })
}`
}
function copyTextSuccess() {
  proxy.$modal.msgSuccess('复制成功')
}
const rules = {
  data: [
    { required: true, message: '请输入测试数据', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        try {
          JSON.parse(value)
        } catch {
          return callback(new Error('请输入有效的 JSON 参数'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}
async function testClick() {
  if (testing.value) return
  testing.value = true
  testData.response = ''
  try {
    if (!await testRef.value.validate().catch(() => false)) return
    const res = await request({ url: path, method: row.method, [payload]: JSON.parse(testData.data) })
    testData.response = JSON.stringify(res, null, 2)
  } catch {
    testData.response = '请求失败，请核对接口配置与参数后重试。'
  } finally {
    testing.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="`${row.method} ${row.path}`" width="800px" align-center append-to-body>
    <el-tabs v-model="tabsName">
      <el-tab-pane v-for="(code, name) in codes" :key="name" :name="name" :label="name">
        <div class="code-actions">
          <span>{{ row.tagId }}</span>
          <el-button v-copyText="code" v-copyText:callback="copyTextSuccess" link type="primary" icon="DocumentCopy">复制</el-button>
        </div>
        <pre>{{ code }}</pre>
      </el-tab-pane>
    </el-tabs>
    <el-form ref="testRef" :rules="rules" :model="testData" label-position="top" hide-required-asterisk @submit.prevent="testClick">
      <el-form-item prop="data" label="请求参数（JSON）">
        <el-input v-model="testData.data" :disabled="testing" placeholder="请输入测试数据" @input="testData.response = ''" />
      </el-form-item>
      <div class="code-actions">
        <span>测试将向该接口发送实际请求。</span>
        <el-button type="primary" :loading="testing" native-type="submit">测试</el-button>
      </div>
      <pre v-if="testData.response" aria-label="响应内容" aria-live="polite">{{ testData.response }}</pre>
    </el-form>
  </el-dialog>
</template>

<style scoped>
.code-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  color: var(--shop-muted);
  overflow-wrap: anywhere;
}
pre {
  margin: 10px 0 18px;
  max-height: 30vh;
  padding: 14px;
  overflow: auto;
  background: var(--shop-page);
  color: var(--shop-ink);
  border-radius: 10px;
  line-height: 1.65;
}
</style>
