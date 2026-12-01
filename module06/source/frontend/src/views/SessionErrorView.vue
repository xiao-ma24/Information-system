<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const denied = computed(() => route.query.denied === '1')

function retry() {
  const from = route.query.from
  router.replace(typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : '/')
}
</script>

<template>
  <el-result
    :icon="denied ? 'warning' : 'error'"
    :title="denied ? '当前账号无权进入社团管理' : '暂时无法连接社团管理'"
  >
    <template #extra>
      <el-button v-if="!denied" type="primary" @click="retry">重试</el-button>
      <el-button tag="a" href="/portal.html">返回校园门户</el-button>
    </template>
  </el-result>
</template>
