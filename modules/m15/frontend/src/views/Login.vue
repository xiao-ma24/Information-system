<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<template>
  <main class="entry">
    <h1>对外交流系统</h1>
    <p>请先通过校园信息系统统一登录，再从模块门户进入。</p>
    <a href="/">返回统一登录</a>
    <button type="button" @click="router.push('/visitor')">访客入口</button>
  </main>
</template>

<style scoped>
.entry { min-height: 100vh; display: grid; place-content: center; gap: 12px; text-align: center; }
button { cursor: pointer; }
</style>
