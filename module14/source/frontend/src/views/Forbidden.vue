<template>
  <div class="page">
    <el-result icon="warning" title="无权访问该页面">
      <template #sub-title>
        <p v-if="campusMode && !user">当前统一账号未关联有效的后勤人员记录。</p>
        <p v-else>
          当前身份 <el-tag size="small" type="info">{{ user?.role || '未登录' }}</el-tag>
          不能使用
          <code>{{ path }}</code>
        </p>
      </template>
      <template #extra>
        <el-button v-if="campusMode && !user" type="primary" tag="a" href="/portal.html">返回门户</el-button>
        <el-button v-else type="primary" @click="router.replace('/')">返回首页</el-button>
        <el-button @click="switchAccount">切换账号</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { campusMode } from '../utils/deployment'
import { session, clearUser } from '../utils/session'
import { authApi } from '../api'

const route = useRoute()
const router = useRouter()
const user = computed(() => session.user)
const path = computed(() => route.query.from || '该页面')

async function switchAccount() {
  try {
    await authApi.logout()
  } catch (error) {
    if (campusMode) {
      ElMessage.error(error.message)
      return
    }
  }
  clearUser()
  if (campusMode) {
    window.location.assign('/')
    return
  }
  router.replace('/login')
}
</script>

<style scoped>
code {
  background: #f0f2f5;
  padding: 2px 6px;
  border-radius: 4px;
  font-size: 12px;
}

</style>
