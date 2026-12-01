<script setup>
defineProps({ options: Array, modelValue: String, label: String })
defineEmits(['update:modelValue'])
</script>

<template>
  <div class="portal-tabs" role="group" :aria-label="label">
    <button v-for="[key, title] in options" :key="key" type="button"
      :aria-pressed="modelValue === key" :class="{ selected: modelValue === key }"
      @click="$emit('update:modelValue', key)">{{ title }}</button>
  </div>
</template>
