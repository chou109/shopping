import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { comparisonIds } from '@/utils/productComparison.mjs'

const storageKey = 'eshop-compare-ids'
export const selectedIds = ref(comparisonIds(sessionStorage.getItem(storageKey)))
export const comparing = ref(false)

export function toggleProduct(id) {
  const value = Number(id)
  if (selectedIds.value.includes(value)) {
    selectedIds.value = selectedIds.value.filter(item => item !== value)
  } else if (selectedIds.value.length < 3) {
    selectedIds.value = comparisonIds([...selectedIds.value, value])
  } else {
    ElMessage.info('最多对比 3 件，可先移除一件')
    comparing.value = true
    return
  }
  sessionStorage.setItem(storageKey, selectedIds.value.join(','))
  if (!selectedIds.value.length) comparing.value = false
}
