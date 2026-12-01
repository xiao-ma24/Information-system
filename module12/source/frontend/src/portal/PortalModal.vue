<script setup>
import { onMounted, ref } from 'vue'
import { X } from 'lucide-vue-next'

defineProps({ title: String, wide: Boolean })
const emit = defineEmits(['close'])
const dialog = ref(null)
onMounted(() => dialog.value.showModal())
</script>

<template>
  <dialog ref="dialog" class="portal-modal" :class="{ wide }" aria-labelledby="portal-dialog-title"
    @cancel.prevent="emit('close')" @click.self="emit('close')">
    <div class="portal-modal-inner">
      <div class="portal-modal-header">
        <h2 id="portal-dialog-title">{{ title }}</h2>
        <button type="button" class="portal-icon-button" aria-label="关闭" @click="emit('close')"><X :size="20" /></button>
      </div>
      <slot />
    </div>
  </dialog>
</template>
