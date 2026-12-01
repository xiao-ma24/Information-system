<template>
  <div class="notfound">
    <el-result icon="warning" title="页面不存在" sub-title="地址可能输错了，或者该页面还没有开发">
      <template #extra>
        <el-button type="primary" @click="router.replace('/')">回到首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<style scoped>
.notfound {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
