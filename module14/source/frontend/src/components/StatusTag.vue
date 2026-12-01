<template>
  <el-tag v-if="meta" :type="meta.type" size="small" effect="light" round>
    {{ meta.label }}
  </el-tag>
  <span v-else class="muted">—</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  value: { type: [Number, String], default: null },
  map: { type: Object, required: true }
})

const meta = computed(() => {
  if (props.value === null || props.value === undefined) return null
  return props.map[Number(props.value)] || null
})
</script>
