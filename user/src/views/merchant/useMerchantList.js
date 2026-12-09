import { onBeforeUnmount, onMounted, ref } from 'vue'

export function useMerchantList(fetchRows, filters) {
  const rows = ref([])
  const total = ref(0)
  const page = ref(1)
  const loading = ref(true)
  const failed = ref(false)
  const pageSize = 12
  let requested = 0

  async function load() {
    const request = ++requested
    loading.value = true
    failed.value = false
    try {
      const result = await fetchRows({ ...filters(), pageNum: page.value, pageSize })
      if (requested !== request) return
      total.value = result.total || 0
      const lastPage = Math.max(1, Math.ceil(total.value / pageSize))
      if (page.value > lastPage) {
        page.value = lastPage
        await load()
        return
      }
      rows.value = result.rows || []
    } catch {
      if (requested === request) failed.value = true
    } finally {
      if (requested === request) loading.value = false
    }
  }

  function search() {
    page.value = 1
    load()
  }

  onMounted(load)
  onBeforeUnmount(() => { requested++ })
  return { rows, total, page, pageSize, loading, failed, load, search }
}
