import { onBeforeUnmount, onMounted, ref } from 'vue'

/** 演示端窄屏适配：窗口小于 1200px 时隐藏次要列、保留金额与操作列。 */
export function useViewport(breakpoint = 1200) {
  const isNarrow = ref(window.innerWidth < breakpoint)
  const update = () => { isNarrow.value = window.innerWidth < breakpoint }
  onMounted(() => window.addEventListener('resize', update))
  onBeforeUnmount(() => window.removeEventListener('resize', update))
  return { isNarrow }
}
