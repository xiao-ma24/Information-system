<script setup>
import { useRouter } from 'vue-router'
import EmptyState from '../components/EmptyState.vue'

const router = useRouter()
</script>

<template>
  <div class="not-found">
    <EmptyState
      title="页面不存在"
      description="当前地址没有对应的社团管理页面，请返回工作台继续操作。"
    >
      <el-button type="primary" @click="router.push('/dashboard')">
        返回工作台
      </el-button>
    </EmptyState>
  </div>
</template>
