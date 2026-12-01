<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { NDrawer, NDrawerContent } from 'naive-ui'
import { useBreakpoints, breakpointsTailwind } from '@vueuse/core'
import {
  AppsOutline,
  BookOutline,
  BriefcaseOutline,
  BuildOutline,
  CheckmarkDoneOutline,
  CloudDownloadOutline,
  CubeOutline,
  FlaskOutline,
  GridOutline,
  HammerOutline,
  HardwareChipOutline,
  NotificationsOutline,
  PeopleOutline,
  PersonAddOutline,
  PulseOutline,
  ShieldCheckmarkOutline,
} from '@vicons/ionicons5'
import Sidebar from '@/components/layout/Sidebar.vue'
import Topbar from '@/components/layout/Topbar.vue'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'
import { useWsNotification } from '@/composables/useWsNotification'
import { useAppStore } from '@/stores/app'

const appStore = useAppStore()
useWsNotification()
const collapsed = computed({
  get: () => appStore.sidebarCollapsed,
  set: (value: boolean) => appStore.setSidebarCollapsed(value),
})
const mobileDrawerOpen = ref(false)

const breakpoints = useBreakpoints(breakpointsTailwind)
const isMobile = breakpoints.smaller('lg')
const overlayScrollLock = useOverlayScrollLock('admin-layout-mobile-drawer')

watch(mobileDrawerOpen, (open) => {
  if (open) {
    overlayScrollLock.lock()
    return
  }
  overlayScrollLock.unlock()
}, { immediate: true })

watch(isMobile, (mobile) => {
  if (mobile) {
    appStore.sidebarCollapsed = true
  } else {
    try {
      const stored = localStorage.getItem('sidebar-collapsed')
      appStore.sidebarCollapsed = stored === 'true'
    } catch {
      appStore.sidebarCollapsed = false
    }
  }
}, { immediate: true })

function handleToggleSidebar() {
  if (isMobile.value) {
    mobileDrawerOpen.value = !mobileDrawerOpen.value
  } else {
    appStore.toggleSidebar()
  }
}

const menuOptions = [
  { label: '管理面板', key: '/admin/dashboard', icon: GridOutline },
  { label: '消息通知', key: '/admin/notifications', icon: NotificationsOutline },
  { label: '实验室管理', key: '/admin/labs', icon: FlaskOutline },
  { label: '设备管理', key: '/admin/equipment', icon: HardwareChipOutline },
  { label: '软件管理', key: '/admin/software', icon: AppsOutline },
  { label: '设备状态', key: '/admin/usage', icon: PulseOutline },
  { label: '故障报修', key: '/admin/maintenance/faults', icon: BuildOutline },
  { label: '软硬件更新', key: '/admin/maintenance/updates', icon: CloudDownloadOutline },
  { label: '耗材管理', key: '/admin/maintenance/consumables', icon: CubeOutline },
  { label: '报废移交', key: '/admin/maintenance/scraps', icon: HammerOutline },
  { label: '预约审核', key: '/admin/reviews', icon: CheckmarkDoneOutline },
  { label: '教学排课', key: '/admin/teaching', icon: BookOutline },
  { label: '校外租借', key: '/admin/rentals', icon: BriefcaseOutline },
  { label: '预约规则', key: '/admin/rules', icon: ShieldCheckmarkOutline },
  { label: '用户管理', key: '/admin/users', icon: PeopleOutline },
  { label: '用户审核', key: '/admin/user-reviews', icon: PersonAddOutline },
]
</script>

<template>
  <div class="admin-layout-root bg-background">
    <!-- Desktop Sidebar -->
    <Sidebar
      v-if="!isMobile"
      v-model:collapsed="collapsed"
      :menu-options="menuOptions"
    />

    <!-- Mobile Drawer -->
    <NDrawer
      v-model:show="mobileDrawerOpen"
      placement="left"
      :width="256"
      :trap-focus="true"
      :block-scroll="false"
    >
      <NDrawerContent body-content-style="padding: 0;">
        <Sidebar
          :collapsed="false"
          :menu-options="menuOptions"
          @update:collapsed="mobileDrawerOpen = false"
        />
      </NDrawerContent>
    </NDrawer>

    <div class="admin-layout-main bg-transparent">
      <Topbar :collapsed="collapsed" @toggle-sidebar="handleToggleSidebar" />
      <div class="admin-layout-content n-layout-scroll-container p-4 md:p-6 bg-background">
        <RouterView v-slot="{ Component: viewComponent }">
          <transition name="fade-transform" mode="out-in">
            <component :is="viewComponent" />
          </transition>
        </RouterView>
      </div>
    </div>
  </div>
</template>

<style scoped>
.fade-transform-enter-active,
.fade-transform-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}
.fade-transform-enter-from {
  opacity: 0;
  transform: translateY(4px);
}
.fade-transform-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.admin-layout-root {
  display: flex;
  width: 100%;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
}

.admin-layout-main {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-width: 0;
  height: 100%;
  overflow: hidden;
}

.admin-layout-content {
  flex: 1 1 auto;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-gutter: stable both-edges;
}
</style>
