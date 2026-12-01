<script setup>
defineProps({ title: String })
</script>

<template>
  <section class="portal-card">
    <header v-if="title || $slots.actions" class="portal-card-title">
      <h2 v-if="title">{{ title }}</h2>
      <div v-if="$slots.actions" class="portal-actions"><slot name="actions" /></div>
    </header>
    <slot />
  </section>
</template>
