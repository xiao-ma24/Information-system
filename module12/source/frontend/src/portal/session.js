import { ref } from 'vue'

const storageKey = 'campus-clinic-session'
export const campusMode = import.meta.env.MODE === 'campus'
export const token = ref(campusMode ? '' : sessionStorage.getItem(storageKey) || '')
export const sessionKey = () => campusMode ? 'campus' : token.value

export function setSession(value = '') {
  if (campusMode) return
  token.value = value
  if (value) sessionStorage.setItem(storageKey, value)
  else sessionStorage.removeItem(storageKey)
}
