import { inject, nextTick } from 'vue'
import { onBeforeRouteLeave, useRoute } from 'vue-router'

// 只保存本次浏览记录的位置和筛选。返回时重查数据，避免显示已下架或已取消收藏的内容。
export function useListReturn(getFilters = () => ({})) {
  const container = inject('scrollContainer')
  const route = useRoute()
  const entry = history.state?.shoppingList
  const saved = entry?.path === route.fullPath ? entry : null

  onBeforeRouteLeave((to, from) => {
    if (history.state?.current !== from.fullPath || !['ProductDetail', 'ShopDetail'].includes(to.name)) return
    const shoppingList = { path: from.fullPath, top: container.value.scrollTop, ...getFilters() }
    history.replaceState({ ...history.state, shoppingList }, '')
  })

  async function restoreScroll() {
    if (!saved?.top) return
    await nextTick()
    if (container.value) container.value.scrollTop = saved.top
  }

  return { saved, restoreScroll, container }
}
