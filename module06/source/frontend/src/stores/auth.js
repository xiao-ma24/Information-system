import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api } from '../api'
import { ROLE, ROLE_META } from '../constants'
import { campusMode } from '../utils/deployment'

const USER_KEY = 'club_current_user'

function readStoredUser() {
  try {
    const value = localStorage.getItem(USER_KEY)
    if (!value) return null
    const user = JSON.parse(value)
    // Migrate sessions created before club responsibility became dynamic.
    if (user?.role_code === 2) user.role_code = ROLE.STUDENT
    return user
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref(campusMode ? null : readStoredUser())
  const loading = ref(false)
  const isAuthenticated = computed(() => Boolean(user.value))
  const roleCode = computed(() => user.value?.role_code || null)
  const roleMeta = computed(() => ROLE_META[roleCode.value] || null)
  const isStudent = computed(() => roleCode.value === ROLE.STUDENT)
  const isAdmin = computed(() => roleCode.value === ROLE.ADMIN)
  const hasClubResponsibility = computed(
    () => Number(user.value?.managed_club_count || 0) > 0,
  )
  const hasHobbyProfile = computed(
    () =>
      roleCode.value === ROLE.ADMIN
      || (Array.isArray(user.value?.hobby_tags)
        && user.value.hobby_tags.length > 0),
  )

  async function selectIdentity(credentials) {
    loading.value = true
    try {
      const nextUser = await api.selectIdentity(credentials)
      user.value = nextUser
      localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
      localStorage.setItem('club_demo_user_id', nextUser.student_id)
      return nextUser
    } finally {
      loading.value = false
    }
  }

  function clear() {
    user.value = null
    if (!campusMode) {
      localStorage.removeItem(USER_KEY)
      localStorage.removeItem('club_demo_user_id')
    }
  }

  async function logout() {
    if (campusMode) await api.logout()
    clear()
  }

  async function refresh() {
    if (!campusMode && !user.value) return null
    const nextUser = await api.me()
    user.value = nextUser
    if (!campusMode) localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
    return nextUser
  }

  async function updateHobbies(tags) {
    const profile = await api.hobbies.update(tags)
    const nextTags = Array.isArray(profile.tags) ? profile.tags : tags
    user.value = {
      ...user.value,
      hobby_tags: nextTags,
      hobby_profile_complete: nextTags.length > 0,
    }
    if (!campusMode) localStorage.setItem(USER_KEY, JSON.stringify(user.value))
    return profile
  }

  return {
    user,
    loading,
    isAuthenticated,
    roleCode,
    roleMeta,
    isStudent,
    isAdmin,
    hasClubResponsibility,
    hasHobbyProfile,
    selectIdentity,
    clear,
    logout,
    refresh,
    updateHobbies,
  }
})
