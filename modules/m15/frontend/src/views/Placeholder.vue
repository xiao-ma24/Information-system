<script setup>
import { useRoute } from 'vue-router'
const route = useRoute()
</script>

<template>
  <el-empty :description="`页面「${route.meta.title || ''}」开发中…`" />
</template>