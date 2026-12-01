<script setup>
import { ArrowUpRight } from 'lucide-vue-next'
defineProps({ items: Array })
</script>

<template>
  <div class="metrics">
    <component :is="metric.to ? 'RouterLink' : 'div'" v-for="metric in items" :key="metric.label" :to="metric.to" class="surface metric">
      <div class="metric-top">
        <span class="metric-icon" :class="metric.color"><component :is="metric.icon" :size="18" /></span>
        <ArrowUpRight v-if="metric.to" :size="15" class="metric-link" />
      </div>
      <div class="metric-value">{{ metric.value }} <small>{{ metric.unit }}</small></div>
      <div class="metric-label">{{ metric.label }}</div>
    </component>
  </div>
</template>
