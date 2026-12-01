<script setup lang="ts">
import { computed, h, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  NAvatar,
  NBreadcrumb,
  NBreadcrumbItem,
  NButton,
  NDropdown,
  NIcon,
} from 'naive-ui'
import {
  LogOutOutline,
  MenuOutline,
  MoonOutline,
  PersonCircleOutline,
  SettingsOutline,
  SunnyOutline,
} from '@vicons/ionicons5'
import NotificationBell from './NotificationBell.vue'
import { useAuth } from '@/composables/useAuth'
import { useAppStore } from '@/stores/app'
import { useAuthStore } from '@/stores/auth'

defineProps<{ collapsed: boolean }>()
const emit = defineEmits<{ 'toggle-sidebar': [] }>()

const route = useRoute()
const router = useRouter()
const { logout } = useAuth()
const appStore = useAppStore()
const authStore = useAuthStore()

const renderIcon = (icon: Component) => () => h(NIcon, null, { default: () => h(icon) })

const breadcrumbs = computed(() => {
  return route.matched
    .filter((r) => r.meta.title)
    .map((r) => ({ title: r.meta.title as string, path: r.path }))
})

const userOptions = [
  { label: '个人资料', key: 'profile', icon: renderIcon(PersonCircleOutline) },
  { label: '偏好设置', key: 'settings', icon: renderIcon(SettingsOutline) },
  { type: 'divider' as const, key: 'd1' },
  { label: '退出登录', key: 'logout', icon: renderIcon(LogOutOutline) },
]

function handleUserAction(key: string) {
  switch (key) {
    case 'profile':
      router.push(`${route.path.startsWith('/admin') ? '/admin' : ''}/profile`)
      break
    case 'settings':
      router.push(`${route.path.startsWith('/admin') ? '/admin' : ''}/settings`)
      break
    case 'logout':
      logout()
      break
  }
}
</script>

<template>
  <header
    class="h-16 flex items-center justify-between px-4 md:px-6 bg-white dark:bg-[#141417] border-b border-nb sticky top-0 z-10 transition-colors duration-200"
  >
    <div class="flex items-center gap-3">
      <NButton text @click="emit('toggle-sidebar')">
        <template #icon>
          <NIcon size="22" class="text-nb-secondary hover:text-nb transition-transform duration-200" :class="collapsed ? 'rotate-180' : ''">
            <MenuOutline />
          </NIcon>
        </template>
      </NButton>

      <NBreadcrumb>
        <NBreadcrumbItem v-for="(item, index) in breadcrumbs" :key="item.path">
          <span :class="index === breadcrumbs.length - 1 ? 'font-medium text-nb' : 'text-nb-secondary'">
            {{ item.title }}
          </span>
        </NBreadcrumbItem>
      </NBreadcrumb>
    </div>

    <div class="flex items-center gap-2.5 md:gap-3">
      <NButton
        text
        circle
        @click="appStore.toggleDark"
        class="w-9 h-9 rounded-lg hover:bg-surface-alt transition-colors"
      >
        <template #icon>
          <NIcon size="19" class="text-nb-secondary">
            <MoonOutline v-if="!appStore.isDark" />
            <SunnyOutline v-else />
          </NIcon>
        </template>
      </NButton>

      <NotificationBell />

      <NDropdown :options="userOptions" placement="bottom-end" trigger="click" @select="handleUserAction">
        <div class="flex items-center gap-2 cursor-pointer px-2.5 py-1.5 rounded-full border border-nb bg-surface hover:bg-surface-alt transition-colors">
          <NAvatar round size="small" :src="authStore.user?.avatar" class="bg-[#0D9488] text-white font-medium">
            <template v-if="!authStore.user?.avatar">
              {{ authStore.user?.realName?.charAt(0) ?? 'U' }}
            </template>
          </NAvatar>
          <span class="text-sm font-medium text-nb hidden sm:block pr-1">
            {{ authStore.user?.realName ?? '用户' }}
          </span>
        </div>
      </NDropdown>
    </div>
  </header>
</template>
