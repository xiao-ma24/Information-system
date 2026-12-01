<script setup>
import { computed } from 'vue'
import { workflows } from '../api'
const props = defineProps({ state: String })
const tone = computed(() => {
  if (['CLOSED','APPROVED','ARCHIVED','ACCEPTED','DELIVERED','CONFIRMED','REVIEWED'].includes(props.state)) return 'green'
  if (['REJECTED','CONFLICT','OBJECTED','MISSING'].includes(props.state)) return 'warm'
  if (['PENDING','CLOSE_PENDING','PROPOSED','SCHEDULED','OPEN','RETURNED','REGISTERED','OUT','PUBLISHED'].includes(props.state)) return 'blue'
  return 'gray'
})
</script>
<template><span class="status" :class="tone"><i></i>{{ workflows[state] || state || '—' }}</span></template>

