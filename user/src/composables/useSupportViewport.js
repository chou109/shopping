import { onMounted, onUnmounted, reactive, ref } from 'vue'

export function useSupportViewport(onResize) {
  const viewportStyle = reactive({
    '--viewport-height': '100dvh',
    '--viewport-top': '0px',
  })
  const compactViewport = ref(false)
  const updateViewport = () => {
    const viewport = window.visualViewport
    const unzoomed = viewport && viewport.scale === 1
    const height = unzoomed ? `${Math.floor(viewport.height)}px` : '100dvh'
    const resized = viewportStyle['--viewport-height'] !== height
    viewportStyle['--viewport-height'] = height
    viewportStyle['--viewport-top'] = unzoomed ? `${Math.max(0, viewport.offsetTop)}px` : '0px'
    compactViewport.value = Boolean(unzoomed && viewport.height < 220)
    if (resized) onResize?.()
  }
  onMounted(() => {
    updateViewport()
    window.visualViewport?.addEventListener('resize', updateViewport)
    window.visualViewport?.addEventListener('scroll', updateViewport)
  })
  onUnmounted(() => {
    window.visualViewport?.removeEventListener('resize', updateViewport)
    window.visualViewport?.removeEventListener('scroll', updateViewport)
  })
  return { viewportStyle, compactViewport }
}
