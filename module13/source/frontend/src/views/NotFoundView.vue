<script setup>
import AppIcon from "../components/AppIcon.vue";
</script>
<template>
  <section class="workspace-panel empty-workspace">
    <span class="page-context">404</span>
    <h1>没有找到这个页面</h1>
    <p>地址可能有误，请返回首页选择服务。</p>
    <RouterLink class="text-link" :to="{ name: 'home' }"
      ><AppIcon name="back" :size="17" />返回首页</RouterLink
    >
  </section>
</template>
