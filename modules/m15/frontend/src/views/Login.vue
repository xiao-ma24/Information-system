<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login, DEMO_ACCOUNTS } from '../store/auth'
import logoImage from '../assets/北京科技大学标志_透明.png'
import bgImage from '../assets/北京科技大学背景图.jpg'

const router = useRouter()
const form = ref({ account: '', password: '' })

function submit() {
  if (!form.value.account || !form.value.password) { ElMessage.warning('请输入账号和密码'); return }
  const res = login(form.value.account, form.value.password)
  if (!res.ok) { ElMessage.error(res.msg); return }
  ElMessage.success('登录成功')
  router.push('/' + res.user.role)
}
</script>

<template>
  <div class="login" :style="{ backgroundImage: `linear-gradient(rgba(8,35,80,0.5), rgba(18,63,126,0.72)), url(${bgImage})` }">
    <el-card class="login-card" shadow="always">
      <div class="brand">
        <img :src="logoImage" class="logo" alt="北京科技大学校徽" />
        <div class="brand-name">北京科技大学</div>
        <div class="brand-en">University of Science and Technology Beijing</div>
        <div class="brand-sub">对外交流系统</div>
      </div>

      <el-form label-position="top" style="margin-top: 20px">
        <el-form-item label="账号（学号 / 工号）">
          <el-input v-model="form.account" placeholder="如 U202441119" size="large" @keyup.enter="submit" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="开发期统一为 admin" size="large" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" size="large" style="width: 100%" @click="submit">登 录</el-button>
      </el-form>

      <div class="visitor-entry" @click="router.push('/visitor')">
        <div class="ve-text">访客入口</div>
        <div class="ve-sub">交流生 / 留学生 申请材料提交</div>
      </div>

      <el-collapse style="margin-top: 8px">
        <el-collapse-item title="演示账号（密码均为 admin）" name="demo">
          <el-table :data="DEMO_ACCOUNTS" size="small" :show-header="false">
            <el-table-column prop="account" width="150" />
            <el-table-column prop="role" />
          </el-table>
        </el-collapse-item>
      </el-collapse>
    </el-card>
  </div>
</template>

<style scoped>
.login { min-height: 100vh; position: relative; display: flex; align-items: center; justify-content: center; background-size: cover; background-position: center; padding: 24px; }
.login-card { position: relative; z-index: 1; width: 470px; background: rgba(255,255,255,0.94); backdrop-filter: blur(12px); border-radius: 18px; padding: 8px; }
.brand { text-align: center; }
.logo { width: 110px; height: 110px; object-fit: cover; margin: 0 auto 6px; display: block; }
.brand-name { font-size: 28px; font-weight: 700; color: #123f7e; letter-spacing: 6px; font-family: 'STZhongsong', 'SimSun', serif; }
.brand-en { font-size: 12px; color: #7a8ba6; margin-top: 4px; }
.brand-sub { font-size: 18px; font-weight: 600; color: #1a5ba8; margin-top: 8px; letter-spacing: 3px; }
.visitor-entry { margin-top: 14px; padding: 12px; border: 1px dashed #1a5ba8; border-radius: 10px; text-align: center; cursor: pointer; transition: all 0.2s; }
.visitor-entry:hover { background: #eef4fc; border-style: solid; }
.ve-text { font-size: 15px; font-weight: 600; color: #123f7e; }
.ve-sub { font-size: 12px; color: #7a8ba6; margin-top: 3px; }
</style>