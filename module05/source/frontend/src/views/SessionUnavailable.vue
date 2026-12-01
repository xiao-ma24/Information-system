<template>
  <div class="forbidden">
    <div class="forbidden-card">
      <h1>{{ denied ? '当前账号无法访问财务系统' : '暂时无法连接财务系统' }}</h1>
      <p v-if="denied" class="forbidden-sub">请联系财务系统管理员核对财务岗位与工号或学号。</p>
      <div class="forbidden-actions">
        <el-button v-if="!denied" type="primary" @click="$router.replace('/dashboard')">重试</el-button>
        <a class="el-button" href="/portal.html">返回校园门户</a>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const denied = computed(() => route.query.access === 'denied')
</script>
