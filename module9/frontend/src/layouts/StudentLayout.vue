<script setup lang="ts">
import { computed, h, type Component } from 'vue'
import { useRouter } from 'vue-router'
import {
  NAvatar,
  NButton,
  NDropdown,
  NIcon,
} from 'naive-ui'
import {
  BookOutline,
  BuildOutline,
  CalendarOutline,
  CubeOutline,
  FlaskOutline,
  HomeOutline,
  LogOutOutline,
  MoonOutline,
  NotificationsOutline,
  PersonCircleOutline,
  SunnyOutline,
} from '@vicons/ionicons5'
import NotificationBell from '@/components/layout/NotificationBell.vue'
import SearchBar from '@/components/common/SearchBar.vue'
import { useAuth } from '@/composables/useAuth'
import { useWsNotification } from '@/composables/useWsNotification'
import { useAppStore } from '@/stores/app'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const { logout } = useAuth()
const appStore = useAppStore()
const authStore = useAuthStore()
useWsNotification()

const renderIcon = (icon: Component) => () => h(NIcon, null, { default: () => h(icon) })

const isTeacher = computed(() => authStore.user?.role === 'teacher')

const navItems = computed(() => {
  const base = [
    { label: '首页', path: '/dashboard', icon: HomeOutline },
    { label: '实验室预约', path: '/labs', icon: FlaskOutline },
  ]
  if (isTeacher.value) {
    base.push({ label: '教学排课', path: '/teaching', icon: BookOutline })
  }
  base.push(
    { label: '我的预约', path: '/my-reservations', icon: CalendarOutline },
    { label: '故障报修', path: '/maintenance/faults', icon: BuildOutline },
  )
  if (isTeacher.value) {
    base.push({ label: '耗材申购', path: '/maintenance/materials', icon: CubeOutline })
  }
  return base
})

const mobileNavItems = computed(() => {
  const items = [
    { label: '首页', path: '/dashboard', icon: HomeOutline },
    { label: '实验室预约', path: '/labs', icon: FlaskOutline },
    { label: '我的预约', path: '/my-reservations', icon: CalendarOutline },
    { label: '故障报修', path: '/maintenance/faults', icon: BuildOutline },
  ]
  if (isTeacher.value) {
    items.push({ label: '耗材申购', path: '/maintenance/materials', icon: CubeOutline })
  }
  return items
})

const userOptions = computed(() => {
  const opts: Array<{ label?: string; key: string; icon?: () => ReturnType<typeof h>; type?: 'divider' }> = [
    { label: '我的预约', key: 'my-reservations', icon: renderIcon(CalendarOutline) },
    { label: '故障报修', key: 'faults', icon: renderIcon(BuildOutline) },
  ]
  if (isTeacher.value) {
    opts.push(
      { label: '耗材申购', key: 'materials', icon: renderIcon(CubeOutline) },
      { label: '教学排课', key: 'teaching', icon: renderIcon(BookOutline) },
    )
  }
  opts.push(
    { label: '消息通知', key: 'notifications', icon: renderIcon(NotificationsOutline) },
    { label: '个人中心', key: 'profile', icon: renderIcon(PersonCircleOutline) },
    { type: 'divider', key: 'd1' },
    { label: '退出登录', key: 'logout', icon: renderIcon(LogOutOutline) },
  )
  return opts
})

function handleUserAction(key: string) {
  switch (key) {
    case 'my-reservations':
      router.push('/my-reservations')
      break
    case 'faults':
      router.push('/maintenance/faults')
      break
    case 'materials':
      router.push('/maintenance/materials')
      break
    case 'teaching':
      router.push('/teaching')
      break
    case 'notifications':
      router.push('/notifications')
      break
    case 'profile':
      router.push('/profile')
      break
    case 'logout':
      logout()
      break
  }
}

function isNavActive(path: string) {
  const current = router.currentRoute.value.path
  if (path === '/labs') {
    return current === '/labs' || current.startsWith('/labs/') || current === '/lab-reservation'
  }
  return current === path || current.startsWith(path + '/')
}

function navigateTo(path: string) {
  router.push(path)
}
</script>

<template>
  <div class="student-layout-root bg-background">
    <header
      class="h-16 flex items-center justify-between px-4 md:px-8 lg:px-12 bg-white dark:bg-[#141417] border-b border-nb sticky top-0 z-50 transition-colors duration-200"
    >
      <div class="flex items-center gap-2.5 cursor-pointer shrink-0" @click="navigateTo('/dashboard')">
        <div class="h-8 w-8 rounded-lg bg-[#0D9488] text-white flex items-center justify-center font-semibold text-sm shadow-xs">
          C
        </div>
        <span class="font-semibold text-lg text-nb tracking-tight hidden sm:block">CampusLab</span>
      </div>

      <nav class="hidden md:flex flex-1 justify-center items-center gap-1 lg:gap-1.5 text-sm">
        <a
          v-for="item in navItems"
          :key="item.path"
          class="cursor-pointer px-3 py-1.5 rounded-lg transition-colors whitespace-nowrap"
          :class="
            isNavActive(item.path)
              ? 'bg-teal-50 text-[#0D9488] dark:bg-teal-500/15 dark:text-[#2DD4BF] font-medium'
              : 'text-nb-secondary hover:text-nb hover:bg-surface-alt'
          "
          @click="navigateTo(item.path)"
        >
          {{ item.label }}
        </a>
      </nav>

      <div class="flex items-center gap-2.5 md:gap-3.5 shrink-0">
        <SearchBar />

        <div class="flex items-center gap-1.5 md:gap-2.5 border-l border-nb pl-2.5 md:pl-3.5">
          <NButton
            quaternary
            circle
            size="small"
            aria-label="切换深浅色主题"
            @click="appStore.toggleDark"
          >
            <template #icon>
              <NIcon size="19">
                <MoonOutline v-if="!appStore.isDark" />
                <SunnyOutline v-else />
              </NIcon>
            </template>
          </NButton>

          <NotificationBell />

          <NDropdown :options="userOptions" placement="bottom-end" trigger="click" @select="handleUserAction">
            <div class="flex items-center gap-2 cursor-pointer px-2 py-1 rounded-full hover:bg-surface-alt transition-colors">
              <NAvatar
                round
                size="small"
                :src="authStore.user?.avatar"
                class="bg-[#0D9488] text-white font-medium"
              >
                <template v-if="!authStore.user?.avatar">
                  {{ authStore.user?.realName?.charAt(0) ?? 'U' }}
                </template>
              </NAvatar>
              <span class="text-sm font-medium text-nb hidden lg:block">
                {{ authStore.user?.realName ?? '用户' }}
              </span>
            </div>
          </NDropdown>
        </div>
      </div>
    </header>

    <main class="w-full max-w-7xl mx-auto px-4 md:px-6 lg:px-8 py-6 pb-24 md:pb-8 bg-transparent">
      <RouterView v-slot="{ Component: viewComponent }">
        <transition name="fade-slide" mode="out-in">
          <component :is="viewComponent" />
        </transition>
      </RouterView>
    </main>

    <!-- Mobile Bottom Navigation -->
    <nav class="fixed bottom-0 left-0 right-0 z-50 md:hidden bg-white dark:bg-[#141417] border-t border-nb safe-area-pb transition-colors duration-200">
      <div class="flex items-center justify-around h-15">
        <button
          v-for="item in mobileNavItems"
          :key="item.path"
          class="flex flex-col items-center justify-center gap-0.5 flex-1 h-full text-xs transition-colors"
          :class="
            $route.path === item.path
              ? 'text-[#0D9488] dark:text-[#2DD4BF] font-medium'
              : 'text-nb-secondary hover:text-nb'
          "
          @click="navigateTo(item.path)"
        >
          <NIcon :size="20"><component :is="item.icon" /></NIcon>
          <span>{{ item.label }}</span>
        </button>
      </div>
    </nav>
  </div>
</template>

<style scoped>
.student-layout-root {
  min-height: 100vh;
  min-height: 100dvh;
}

.fade-slide-enter-active,
.fade-slide-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}
.fade-slide-enter-from {
  opacity: 0;
  transform: translateY(6px);
}
.fade-slide-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}
.safe-area-pb {
  padding-bottom: env(safe-area-inset-bottom, 0);
}
</style>
