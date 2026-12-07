import { onMounted, onUnmounted, ref } from 'vue'

export function useSupportViewport(onResize) {
  const viewportHeight = ref('100dvh')
  const updateViewport = () => {
    const viewport = window.visualViewport
    viewportHeight.value = viewport?.scale === 1 ? `${Math.floor(viewport.height)}px` : '100dvh'
    onResize?.()
  }
  onMounted(() => {
    updateViewport()
    window.visualViewport?.addEventListener('resize', updateViewport)
  })
  onUnmounted(() => window.visualViewport?.removeEventListener('resize', updateViewport))
  return viewportHeight
}
