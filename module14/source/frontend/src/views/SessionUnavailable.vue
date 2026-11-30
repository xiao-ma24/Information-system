<template>
  <el-result icon="error" title="暂时无法连接后勤管理系统" sub-title="请稍后重试，或返回校园门户。">
    <template #extra>
      <el-button type="primary" @click="retry">重试</el-button>
      <el-button tag="a" href="/portal.html">返回门户</el-button>
    </template>
  </el-result>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

function retry() {
  const from = route.query.from
  router.replace(typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : '/')
}
</script>
