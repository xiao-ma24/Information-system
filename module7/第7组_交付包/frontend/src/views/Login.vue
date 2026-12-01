<template>
  <div class="login-page">
    <div class="login-card">
      <!-- 左侧品牌区 -->
      <div class="brand-side">
        <div class="brand-logo">北科</div>
        <h1 class="brand-title">固定资产管理系统</h1>
        <p class="brand-sub">北京科技大学 · 第 7 组</p>

        <div class="role-cards">
          <div class="role-card">
            <el-icon><User /></el-icon>
            <div>
              <div class="rc-title">教职工</div>
              <div class="rc-desc">查看本人资产占用、欠费情况，提交场地与设备借用申请</div>
            </div>
          </div>
          <div class="role-card">
            <el-icon><Setting /></el-icon>
            <div>
              <div class="rc-title">资产管理人员</div>
              <div class="rc-desc">在教职工权限基础上，审核借用申请、调配空间资源</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="form-side">
        <h2 class="form-title">欢迎登录</h2>
        <p class="form-sub">请使用工号与密码登录</p>

        <el-form :model="form" @keyup.enter="doLogin">
          <el-form-item>
            <el-input
              v-model="form.empId"
              placeholder="请输入工号"
              size="large"
              :prefix-icon="UserFilled"
              clearable
            />
          </el-form-item>

          <el-form-item>
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              :prefix-icon="Lock"
              show-password
            />
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            class="login-btn"
            :loading="loading"
            @click="doLogin"
          >登 录</el-button>
        </el-form>

        <!-- 演示账号快捷入口 -->
        <div class="demo-box">
          <div class="demo-title">
            <el-icon><InfoFilled /></el-icon>
            演示账号（点击直接填入）
          </div>
          <div class="demo-items">
            <span class="demo-item" @click="fill('2026000003')">
              <b>管理人员</b> 2026000003 王建国
            </span>
            <span class="demo-item" @click="fill('2026000004')">
              <b>普通教师</b> 2026000004 陈晓芸
            </span>
          </div>
          <div class="demo-pwd">统一密码：123456</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, UserFilled, Lock, Setting, InfoFilled } from '@element-plus/icons-vue'
import { login } from '@/api/auth'
import { TOKEN_KEY, USER_KEY } from '@/api/request'

const router = useRouter()
const loading = ref(false)

const form = reactive({
  empId: '',
  password: ''
})

function fill(empId) {
  form.empId = empId
  form.password = '123456'
}

async function doLogin() {
  if (!form.empId.trim()) {
    ElMessage.warning('请输入工号')
    return
  }
  if (!form.password) {
    ElMessage.warning('请输入密码')
    return
  }

  loading.value = true
  try {
    const res = await login(form.empId.trim(), form.password)
    const data = res.data

    localStorage.setItem(TOKEN_KEY, data.token)
    localStorage.setItem(USER_KEY, JSON.stringify(data))

    ElMessage.success(`欢迎，${data.empName}`)

    // 管理人员进工作台，教师进个人资产页
    if (data.isManager) {
      router.push('/person')
    } else {
      router.push('/my')
    }
  } catch (e) {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1e2a44 0%, #2f4573 50%, #4d7cfe 100%);
  padding: 20px;
}

.login-card {
  display: flex;
  width: 900px;
  max-width: 100%;
  min-height: 520px;
  background: #fff;
  border-radius: 14px;
  overflow: hidden;
  box-shadow: 0 16px 48px rgba(0, 0, 0, 0.28);
}

/* 左侧品牌 */
.brand-side {
  width: 380px;
  flex-shrink: 0;
  background: linear-gradient(160deg, #1e2a44 0%, #2b3d61 100%);
  color: #fff;
  padding: 44px 34px;
  display: flex;
  flex-direction: column;
}

.brand-logo {
  width: 52px;
  height: 52px;
  border-radius: 12px;
  background: #d4a017;
  color: #1e2a44;
  font-size: 17px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 22px;
}

.brand-title {
  font-size: 24px;
  font-weight: 700;
  margin: 0 0 8px;
  line-height: 1.35;
}

.brand-sub {
  font-size: 12px;
  color: #8fa3c8;
  margin: 0 0 32px;
  letter-spacing: 0.5px;
}

.role-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.role-card {
  display: flex;
  gap: 12px;
  padding: 14px 15px;
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 9px;
  font-size: 19px;
}

.rc-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 4px;
}

.rc-desc {
  font-size: 11px;
  color: #a9bcd8;
  line-height: 1.6;
}

/* 右侧表单 */
.form-side {
  flex: 1;
  padding: 54px 46px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.form-title {
  font-size: 22px;
  font-weight: 700;
  color: #1e2a44;
  margin: 0 0 6px;
}

.form-sub {
  font-size: 13px;
  color: #909399;
  margin: 0 0 28px;
}

.login-btn {
  width: 100%;
  margin-top: 6px;
  letter-spacing: 4px;
  background: linear-gradient(90deg, #4d7cfe, #6ea8fe);
  border: none;
}

/* 演示账号 */
.demo-box {
  margin-top: 26px;
  padding: 13px 15px;
  background: #f5f7fa;
  border: 1px dashed #dcdfe6;
  border-radius: 8px;
}

.demo-title {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #909399;
  margin-bottom: 9px;
}

.demo-items {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.demo-item {
  font-size: 12px;
  color: #606266;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 4px;
  transition: all 0.16s;
}

.demo-item b {
  color: #4d7cfe;
  margin-right: 6px;
}

.demo-item:hover {
  background: #ecf5ff;
}

.demo-pwd {
  font-size: 11px;
  color: #c0c4cc;
  margin-top: 8px;
  text-align: right;
}

@media (max-width: 760px) {
  .brand-side { display: none; }
  .login-card { width: 420px; }
}
</style>