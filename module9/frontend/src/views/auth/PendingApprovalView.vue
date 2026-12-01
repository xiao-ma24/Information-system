<script setup lang="ts">
import { NButton, NIcon } from 'naive-ui'
import { TimeOutline } from '@vicons/ionicons5'
import { RouterLink } from 'vue-router'
</script>

<template>
  <div class="w-full max-w-md">
    <div class="bg-surface border border-nb rounded-2xl nb-shadow-lg p-8 md:p-10 flex flex-col items-center text-center">
      <div class="inline-flex h-16 w-16 items-center justify-center rounded-2xl bg-amber-50 text-amber-600 dark:bg-amber-500/15 dark:text-amber-300 mb-5">
        <NIcon size="34"><TimeOutline /></NIcon>
      </div>

      <h1 class="text-2xl font-semibold text-nb tracking-tight mb-2">
        审核中
      </h1>

      <p class="text-sm text-nb-secondary leading-relaxed mb-7 max-w-xs">
        您的注册申请已提交，请等待管理员审核通过后即可登录使用系统。
      </p>

      <RouterLink to="/login" class="w-full">
        <NButton type="primary" block size="large">
          返回登录
        </NButton>
      </RouterLink>
    </div>
  </div>
</template>
