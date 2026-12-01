<script setup>
import AppIcon from "./AppIcon.vue";
defineProps({
  variant: { type: String, default: "secondary" },
  icon: { type: String, default: "" },
  loading: Boolean,
  disabled: Boolean,
});
</script>

<template>
  <button
    type="button"
    class="action-button"
    :class="`action-button--${variant}`"
    :disabled="disabled || loading"
    :aria-busy="loading || undefined"
  >
    <AppIcon
      v-if="icon"
      :name="icon"
      :size="17"
      :class="{ 'is-spinning': loading }"
    />
    <slot />
  </button>
</template>
