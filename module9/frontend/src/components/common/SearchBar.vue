<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { NEmpty, NIcon, NInput, NModal, NSpin } from 'naive-ui'
import { FlaskOutline, HardwareChipOutline, SearchOutline } from '@vicons/ionicons5'
import { useRouter } from 'vue-router'
import { useQuery } from '@tanstack/vue-query'
import { getEquipmentList } from '@/api/modules/equipment'
import { getLabList } from '@/api/modules/lab'
import { useOverlayScrollLock } from '@/composables/useOverlayScrollLock'

const router = useRouter()
const showModal = ref(false)
const keyword = ref('')
const inputRef = ref<InstanceType<typeof NInput> | null>(null)
const { lock: lockOverlayScroll, unlock: unlockOverlayScroll } = useOverlayScrollLock('search-bar-modal')

const debouncedKeyword = ref('')
let debounceTimer: ReturnType<typeof setTimeout> | null = null

watch(keyword, (val) => {
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    debouncedKeyword.value = val.trim()
  }, 300)
})

watch(showModal, (visible) => {
  if (visible) {
    lockOverlayScroll()
    return
  }
  unlockOverlayScroll()
})

const searchEnabled = computed(() => debouncedKeyword.value.length > 0)

const { data: equipmentData, isLoading: equipLoading } = useQuery({
  queryKey: ['equipment', 'search', debouncedKeyword],
  queryFn: () => getEquipmentList({ keyword: debouncedKeyword.value, page: 1, size: 5 }).then((r) => r.data.data),
  enabled: searchEnabled,
  staleTime: 30_000,
})

const { data: labData, isLoading: labLoading } = useQuery({
  queryKey: ['labs', 'search', debouncedKeyword],
  queryFn: () => getLabList({ keyword: debouncedKeyword.value, page: 1, size: 5 }).then((r) => r.data.data),
  enabled: searchEnabled,
  staleTime: 30_000,
})

const isLoading = computed(() => searchEnabled.value && (equipLoading.value || labLoading.value))
const equipmentResults = computed(() => equipmentData.value?.records ?? [])
const labResults = computed(() => labData.value?.records ?? [])
const hasResults = computed(() => equipmentResults.value.length > 0 || labResults.value.length > 0)

function openModal() {
  showModal.value = true
  keyword.value = ''
  debouncedKeyword.value = ''
  nextTick(() => {
    inputRef.value?.focus()
  })
}

function closeModal() {
  showModal.value = false
}

function goToEquipment(id: number) {
  closeModal()
  router.push(`/equipment/${id}`)
}

function goToLab(id: number) {
  closeModal()
  router.push(`/labs/${id}`)
}

function handleKeydown(e: KeyboardEvent) {
  if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
    e.preventDefault()
    openModal()
  }
}

onMounted(() => document.addEventListener('keydown', handleKeydown))
onUnmounted(() => {
  document.removeEventListener('keydown', handleKeydown)
  if (debounceTimer) clearTimeout(debounceTimer)
})
</script>

<template>
  <div class="w-44 lg:w-56 hidden sm:block">
    <div
      class="border border-nb rounded-lg bg-surface-alt/70 hover:bg-surface hover:border-teal-500/50 px-3 py-1.5 flex items-center justify-between gap-2 cursor-pointer text-xs transition-all"
      @click="openModal"
    >
      <span class="flex items-center gap-2 text-nb-muted truncate">
        <NIcon class="text-nb-secondary"><SearchOutline /></NIcon>
        <span>搜索实验室或设备 (Cmd+K)</span>
      </span>
    </div>
  </div>

  <NModal v-model:show="showModal" :auto-focus="false" transform-origin="center" class="max-w-lg">
    <div class="bg-surface border border-nb rounded-xl nb-shadow-lg overflow-hidden">
      <div class="p-3 border-b border-nb bg-surface">
        <NInput
          ref="inputRef"
          v-model:value="keyword"
          placeholder="搜索设备或实验室..."
          size="large"
          clearable
          :bordered="false"
          @keydown.esc="closeModal"
        >
          <template #prefix>
            <NIcon class="text-nb-secondary"><SearchOutline /></NIcon>
          </template>
        </NInput>
      </div>

      <div class="max-h-96 overflow-y-auto p-3">
        <NSpin v-if="isLoading" class="py-8 w-full flex justify-center" />

        <template v-else-if="searchEnabled">
          <template v-if="hasResults">
            <div v-if="equipmentResults.length" class="mb-3">
              <div class="px-2.5 py-1 text-xs font-semibold text-nb-muted mb-1">设备</div>
              <button
                v-for="e in equipmentResults"
                :key="'e-' + e.id"
                class="w-full text-left px-3 py-2 rounded-lg hover:bg-teal-50/70 dark:hover:bg-teal-500/10 flex items-center gap-3 transition-colors"
                @click="goToEquipment(e.id)"
              >
                <NIcon size="18" class="text-primary flex-shrink-0"><HardwareChipOutline /></NIcon>
                <div class="min-w-0 flex-1">
                  <div class="font-medium text-nb text-sm truncate">{{ e.name }}</div>
                  <div class="text-xs text-nb-secondary truncate">{{ e.model }} · {{ e.labName }}</div>
                </div>
                <span
                  class="px-2 py-0.5 rounded-full text-xs font-medium"
                  :class="e.status === 'available' ? 'bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300' : 'bg-surface-alt text-nb-secondary'"
                >
                  {{ e.status === 'available' ? '可用' : e.status }}
                </span>
              </button>
            </div>

            <div v-if="labResults.length">
              <div class="px-2.5 py-1 text-xs font-semibold text-nb-muted mb-1">实验室</div>
              <button
                v-for="lab in labResults"
                :key="'l-' + lab.id"
                class="w-full text-left px-3 py-2 rounded-lg hover:bg-teal-50/70 dark:hover:bg-teal-500/10 flex items-center gap-3 transition-colors"
                @click="goToLab(lab.id)"
              >
                <NIcon size="18" class="text-sky-600 flex-shrink-0"><FlaskOutline /></NIcon>
                <div class="min-w-0 flex-1">
                  <div class="font-medium text-nb text-sm truncate">{{ lab.name }}</div>
                  <div class="text-xs text-nb-secondary truncate">{{ lab.building }} {{ lab.roomNumber }}</div>
                </div>
              </button>
            </div>
          </template>

          <NEmpty v-else description="无匹配结果" class="py-8" />
        </template>

        <div v-else class="py-8 text-center text-sm text-nb-muted">
          输入关键词开始搜索
        </div>
      </div>

      <div class="px-4 py-2 border-t border-nb bg-surface-alt/60 flex items-center gap-4 text-xs text-nb-muted">
        <span><kbd class="px-1.5 py-0.5 bg-surface border border-nb rounded text-[10px] font-medium">ESC</kbd> 关闭</span>
      </div>
    </div>
  </NModal>
</template>
