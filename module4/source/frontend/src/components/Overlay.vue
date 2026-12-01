<script setup>
import { onMounted, ref } from 'vue'
import { X } from 'lucide-vue-next'
defineProps({ title: { type: String, required: true }, wide: Boolean, busy: Boolean })
defineEmits(['close'])
const dialog = ref()
onMounted(() => dialog.value.showModal())
</script>

<template>
  <Teleport to="body">
    <dialog ref="dialog" class="overlay" :class="{ wide }" aria-labelledby="dialog-title"
      @cancel.prevent="!busy && $emit('close')">
      <header class="overlay-head">
        <h2 id="dialog-title">{{ title }}</h2>
        <button class="icon-button" aria-label="关闭" type="button" :disabled="busy" @click="$emit('close')"><X :size="19" /></button>
      </header>
      <div class="overlay-body"><slot /></div>
    </dialog>
  </Teleport>
</template>

