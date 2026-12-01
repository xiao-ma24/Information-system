<script setup lang="ts">
import { computed } from 'vue'
import { NIcon } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'

export interface SidebarMenuItem {
  label: string
  key: string
  icon?: any
  group?: string
  color?: string
}

const props = defineProps<{
  collapsed: boolean
  menuOptions: SidebarMenuItem[]
}>()

const emit = defineEmits<{
  'update:collapsed': [value: boolean]
}>()

const route = useRoute()
const router = useRouter()

// Grouped navigation per user specification
const groups = [
  { key: 'overview', label: '总览', items: ['/admin/dashboard', '/admin/notifications'] },
  { key: 'resource', label: '资源管理', items: ['/admin/labs', '/admin/equipment', '/admin/software'] },
  {
    key: 'maintenance',
    label: '运维保障',
    items: [
      '/admin/usage',
      '/admin/maintenance/faults',
      '/admin/maintenance/updates',
      '/admin/maintenance/consumables',
      '/admin/maintenance/scraps',
    ],
  },
  {
    key: 'reservation',
    label: '预约与业务',
    items: ['/admin/reviews', '/admin/teaching', '/admin/rentals', '/admin/rules'],
  },
  { key: 'user', label: '用户与权限', items: ['/admin/users', '/admin/user-reviews'] },
]

const groupedMenu = computed(() =>
  groups
    .map((g) => ({
      ...g,
      options: props.menuOptions.filter((m) => g.items.includes(m.key)),
    }))
    .filter((g) => g.options.length > 0),
)

function isActive(key: string) {
  return route.path === key || route.path.startsWith(key + '/')
}

function navigate(key: string) {
  router.push(key)
}

function toggleCollapse() {
  emit('update:collapsed', !props.collapsed)
}
</script>

<template>
  <aside
    class="sidebar-root h-full flex flex-col border-r border-nb bg-[#FAFAFA] dark:bg-[#141417] transition-all duration-200 overflow-hidden"
    :style="{ width: collapsed ? '68px' : '240px' }"
  >
    <!-- Header -->
    <div class="sidebar-header h-16 flex items-center shrink-0 border-b border-nb px-4 gap-2.5 overflow-hidden bg-[#FAFAFA] dark:bg-[#141417]">
      <div class="h-8 w-8 shrink-0 rounded-lg bg-[#0D9488] text-white flex items-center justify-center shadow-xs">
        <span class="font-semibold text-sm">L</span>
      </div>
      <div v-if="!collapsed" class="min-w-0">
        <div class="font-semibold text-[15px] text-nb whitespace-nowrap tracking-tight leading-tight">
          LabAdmin
        </div>
        <div class="text-[11px] text-nb-muted whitespace-nowrap">实验室综合管理</div>
      </div>
    </div>

    <!-- Menu -->
    <nav class="flex-1 overflow-y-auto overflow-x-hidden py-3 px-2.5 sidebar-scroll space-y-3">
      <div v-for="group in groupedMenu" :key="group.key" class="space-y-0.5">
        <div
          v-if="!collapsed"
          class="px-2.5 pb-1 text-[11px] font-semibold text-nb-muted tracking-wider"
        >
          {{ group.label }}
        </div>
        <div v-else class="mx-auto my-1.5 w-6 border-t border-nb" />

        <button
          v-for="item in group.options"
          :key="item.key"
          class="sidebar-item group relative flex items-center w-full rounded-lg text-left transition-all duration-150"
          :class="[
            collapsed ? 'justify-center px-0 py-2.5 mx-auto' : 'px-2.5 py-2 gap-2.5',
            isActive(item.key)
              ? 'bg-white dark:bg-zinc-800/90 text-[#0D9488] dark:text-[#2DD4BF] font-medium border border-[#E4E4E7] dark:border-zinc-700 shadow-[0_1px_2px_rgba(15,23,42,0.04)]'
              : 'text-nb-secondary hover:text-nb hover:bg-zinc-200/55 dark:hover:bg-zinc-800/50 border border-transparent',
          ]"
          :aria-label="item.label"
          :title="collapsed ? item.label : undefined"
          @click="navigate(item.key)"
        >
          <NIcon
            :size="collapsed ? 20 : 18"
            class="shrink-0"
            :class="isActive(item.key) ? 'text-[#0D9488] dark:text-[#2DD4BF]' : 'text-nb-muted group-hover:text-nb'"
          >
            <component :is="item.icon" />
          </NIcon>
          <span v-if="!collapsed" class="text-[13.5px] truncate">{{ item.label }}</span>
        </button>
      </div>
    </nav>

    <!-- Bottom: collapse toggle only (user profile is in Topbar) -->
    <div class="shrink-0 border-t border-nb bg-[#FAFAFA] dark:bg-[#141417]">
      <button
        class="collapse-toggle w-full flex items-center justify-center py-2.5 text-nb-muted hover:text-nb hover:bg-zinc-200/50 dark:hover:bg-zinc-800/50 transition-colors"
        :aria-label="collapsed ? '展开侧边栏' : '收起侧边栏'"
        @click="toggleCollapse"
      >
        <svg
          xmlns="http://www.w3.org/2000/svg"
          width="15"
          height="15"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          class="transition-transform duration-200"
          :class="collapsed ? 'rotate-180' : ''"
        >
          <polyline points="15 18 9 12 15 6" />
        </svg>
      </button>
    </div>
  </aside>
</template>

<style scoped>
.sidebar-root {
  flex-shrink: 0;
}
.sidebar-scroll {
  scrollbar-width: thin;
  scrollbar-color: rgba(113, 113, 122, 0.25) transparent;
}
.sidebar-scroll::-webkit-scrollbar {
  width: 4px;
}
.sidebar-scroll::-webkit-scrollbar-thumb {
  background: rgba(113, 113, 122, 0.25);
  border-radius: 4px;
}
.sidebar-item {
  cursor: pointer;
  outline: none;
}
.sidebar-item:focus-visible {
  outline: 2px solid #0D9488;
  outline-offset: -2px;
}
.collapse-toggle {
  border: none;
  background: none;
  cursor: pointer;
  outline: none;
}
.collapse-toggle:focus-visible {
  outline: 2px solid #0D9488;
  outline-offset: -2px;
}
</style>
