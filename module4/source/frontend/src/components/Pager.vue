<script setup>
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
defineProps({ page: { type: Number, required: true }, total: { type: Number, required: true }, size: { type: Number, default: 20 } })
defineEmits(['change'])
</script>
<template>
  <div class="pager" v-if="total > size">
    <span>共 {{ total }} 条 · 第 {{ page }} 页</span>
    <button class="icon-button" type="button" aria-label="上一页" :disabled="page <= 1" @click="$emit('change', page - 1)"><ChevronLeft :size="16" /></button>
    <button class="icon-button" type="button" aria-label="下一页" :disabled="page * size >= total" @click="$emit('change', page + 1)"><ChevronRight :size="16" /></button>
  </div>
</template>

