import type { Directive } from 'vue'
import { useAuthStore } from '@/stores/auth'

function applyPermission(el: HTMLElement, value: string | string[] | undefined) {
  const authStore = useAuthStore()
  if (!value) {
    el.hidden = false
    return
  }
  const permissions = Array.isArray(value) ? value : [value]
  el.hidden = !permissions.some((p) => authStore.hasPermission(p))
}

export const permissionDirective: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    applyPermission(el, binding.value)
  },
  updated(el, binding) {
    applyPermission(el, binding.value)
  },
}
