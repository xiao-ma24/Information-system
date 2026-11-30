<template>
  <div class="login-page">
    <header class="login-header">
      <a class="university-brand" href="https://www.ustb.edu.cn/" target="_blank" rel="noopener noreferrer">
        <img :src="universityLogo" alt="北京科技大学 University of Science and Technology Beijing" width="290" height="56" />
      </a>
      <span class="header-signature" aria-hidden="true">BEIJING <span>·</span> USTB</span>
    </header>

    <main class="login-main">
      <section class="campus-panel" aria-label="北京科技大学校园秋景">
        <img class="campus-photo" :src="campusPhoto" alt="秋日树荫下的北京科技大学校园建筑" fetchpriority="high" />
        <div class="campus-shade" aria-hidden="true"></div>
        <div class="campus-topline" aria-hidden="true">
          <span class="campus-marker"></span><span>USTB CAMPUS</span><span class="campus-year">SINCE 1952</span>
        </div>
        <div class="campus-caption">
          <span class="caption-rule" aria-hidden="true"></span>
          <p class="campus-motto">求实<span>鼎新</span></p>
          <p class="campus-name">北京科技大学</p>
        </div>
        <span class="campus-coordinate" aria-hidden="true">01 / CAMPUS MOMENTS</span>
      </section>

      <section class="form-panel" aria-labelledby="system-title login-title">
        <div class="form-content">
          <div class="welcome-label"><span aria-hidden="true"></span>欢迎回来</div>
          <h1 id="system-title">后勤管理系统</h1>
          <h2 id="login-title" class="login-subtitle">账号登录<span aria-hidden="true">.</span></h2>
          <div class="title-rule" aria-hidden="true"></div>
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" hide-required-asterisk size="large" class="login-form" @submit.prevent="onSubmit">
            <el-form-item label="工号 / 学号" prop="personCode" for="login-person-code">
              <el-input id="login-person-code" v-model="form.personCode" name="username" autocomplete="username" placeholder="请输入工号或学号" clearable>
                <template #prefix><el-icon aria-hidden="true"><User /></el-icon></template>
              </el-input>
            </el-form-item>
            <el-form-item label="密码" prop="password" for="login-password">
              <el-input id="login-password" v-model="form.password" name="password" type="password" autocomplete="current-password" placeholder="请输入密码" show-password>
                <template #prefix><el-icon aria-hidden="true"><Lock /></el-icon></template>
              </el-input>
            </el-form-item>
            <el-button type="primary" native-type="submit" class="submit" :loading="loading">
              <span>{{ loading ? '正在登录' : '登 录' }}</span>
              <el-icon v-if="!loading" class="submit-arrow" aria-hidden="true"><Right /></el-icon>
            </el-button>
          </el-form>
          <div class="form-signature" aria-hidden="true">
            <span></span><span>UNIVERSITY OF SCIENCE AND<br />TECHNOLOGY BEIJING</span>
          </div>
          <div class="demo-box">
            <p class="demo-title">演示账号（密码均为 123456，点击自动填入）</p>
            <div class="demo-grid">
              <button v-for="a in demos" :key="a.code" type="button" class="demo-item" @click="fill(a)">
                <b>{{ a.role }}</b><span class="demo-name">{{ a.name }}</span><code>{{ a.code }}</code><em class="demo-dept">{{ a.dept }}</em>
              </button>
            </div>
          </div>
        </div>      </section>
    </main>
    <footer class="login-footer">
      <span>北京科技大学</span><span class="footer-year">USTB <span aria-hidden="true">/</span> 1952</span>
    </footer>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../api'
import { setUser } from '../utils/session'
import campusPhoto from '../assets/login/campus.jpg'
import universityLogo from '../assets/login/ustb-logo.png'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const loading = ref(false)
const form = reactive({ personCode: '', password: '' })
const demos = [
  { role: '学生', name: '张小明', code: '20240101', dept: '计算机与通信工程学院' },
  { role: '老师', name: '吴建国', code: 'T2020001', dept: '计算机与通信工程学院' },
  { role: '后勤员工', name: '李娜', code: '1002', dept: '物业服务中心 · 维修工' },
  { role: '部门管理员', name: '赵敏', code: '1004', dept: '物业服务中心 · 宿舍管理' },
  { role: '部门管理员', name: '张伟', code: '1001', dept: '办公室 · 调度' },
  { role: '部门管理员', name: '周涛', code: '1008', dept: '财务室 · 收费' },
  { role: '部门管理员', name: '孙丽', code: '1007', dept: '计划管理科 · 计划核对' },
  { role: '部门管理员', name: '刘洋', code: '1006', dept: '车辆管理中心 · 负责人' }
]
function fill(a) { form.personCode = a.code; form.password = '123456' }

const rules = {
  personCode: [{ required: true, message: '请输入工号或学号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const LANDING = {
  学生: '/commute',
  教职工: '/parking',
  后勤员工: '/repair',
  部门管理员: '/requisition',
  系统管理员: '/'
}

async function onSubmit() {
  if (!formRef.value || loading.value) return
  const ok = await formRef.value.validate().catch(() => false)
  if (!ok) return

  loading.value = true
  try {
    const user = await authApi.login(form.personCode.trim(), form.password)
    setUser(user)
    ElMessage.success(`欢迎，${user.name}`)
    const redirect = route.query.redirect
    const target = redirect ? router.resolve(String(redirect)) : null
    const allowed = target && (!target.meta?.roles || target.meta.roles.includes(user.role))
      && (!target.meta?.check || target.meta.check(user))
    router.replace(allowed && target ? String(redirect) : (LANDING[user.role] || '/'))
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  --login-blue: #005a9c;
  --login-ink: #172c42;
  min-height: 100vh;
  min-height: 100svh;
  display: flex;
  flex-direction: column;
  padding: 0 48px;
  background: #f8f9f8;
  color: var(--login-ink);
}
.login-header, .login-main, .login-footer { width: 100%; max-width: 1360px; margin-inline: auto; }
.login-header { height: 112px; flex-shrink: 0; display: flex; align-items: center; justify-content: space-between; }
.university-brand { display: inline-flex; border-radius: 4px; }
.university-brand:focus-visible { outline: 2px solid var(--login-blue); outline-offset: 8px; }
.university-brand img { display: block; width: 268px; height: auto; }
.header-signature { color: #6a7785; font-size: 10px; letter-spacing: 3px; }
.header-signature > span { margin-inline: 9px; color: #b49b75; }
.login-main {
  flex: 1;
  display: grid;
  grid-template-columns: 55% 45%;
  min-height: 570px;
  max-height: 800px;
  background: #fff;
  border: 1px solid #e7eaf0;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 20px 70px -40px #17345340;
}
.campus-panel { position: relative; min-height: 100%; overflow: hidden; isolation: isolate; background: #14382e; color: white; }
.campus-photo, .campus-shade { position: absolute; inset: 0; width: 100%; height: 100%; }
.campus-photo { object-fit: cover; object-position: 49% center; }
.campus-shade { background: linear-gradient(180deg, #06223d46, #0b28392b 35%, #071e32a6 75%, #071e32e6); }
.campus-topline { position: absolute; inset: 32px 34px auto; display: flex; align-items: center; gap: 9px; color: #ffffffdb; font-size: 9px; letter-spacing: 2px; }
.campus-marker { width: 5px; height: 5px; border-radius: 50%; background: #e2c38c; }
.campus-year { margin-left: auto; }
.campus-caption { position: absolute; inset: auto 54px 92px; }
.caption-rule { display: block; width: 34px; height: 2px; margin-bottom: 26px; background: #dfc190; }
.campus-motto { margin: 0; font-family: 'STSong', 'SimSun', 'Noto Serif SC', serif; font-size: clamp(44px, 4.5vw, 68px); font-weight: 400; line-height: 1.4; letter-spacing: 13px; text-shadow: 0 2px 20px #071e3240; }
.campus-motto > span { display: block; }
.campus-name { margin: 22px 0 0; font-size: 12px; letter-spacing: 5px; color: #ffffffbf; }
.campus-coordinate { position: absolute; inset: auto 34px 30px; padding-top: 16px; border-top: 1px solid #ffffff2e; color: #ffffff94; font-size: 8px; letter-spacing: 2px; }
.form-panel { display: flex; align-items: center; justify-content: center; padding: 52px 40px; }
.form-content { width: 100%; max-width: 340px; }
.welcome-label { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; color: #748192; font-size: 12px; letter-spacing: 2px; }
.welcome-label > span { width: 6px; height: 6px; border-radius: 50%; background: var(--login-blue); }
h1 { margin: 0; font-size: 28px; font-weight: 600; line-height: 1.5; letter-spacing: 2px; }
.login-subtitle { margin: 12px 0 0; color: #748192; font-size: 16px; font-weight: 400; line-height: 1.5; letter-spacing: 1px; }
.login-subtitle > span { color: var(--login-blue); }
.title-rule { width: 26px; height: 3px; margin: 18px 0 34px; background: var(--login-blue); }
.login-form { --el-color-primary: var(--login-blue); --el-color-primary-light-3: #317db4; --el-color-primary-dark-2: #00477d; }
.login-form :deep(.el-form-item) { margin-bottom: 27px; }
.login-form :deep(.el-form-item__label) { height: auto; margin-bottom: 9px; color: #41536a; font-size: 12px; font-weight: 500; line-height: 1.5; }
.login-form :deep(.el-input__wrapper) { min-height: 50px; padding-inline: 15px; border-radius: 5px; background: #fbfcfd; box-shadow: 0 0 0 1px #e0e5ec inset; transition: background 160ms, box-shadow 160ms; }
.login-form :deep(.el-input__wrapper:hover) { box-shadow: 0 0 0 1px #a9b8c9 inset; }
.login-form :deep(.el-input__wrapper.is-focus) { background: #fff; box-shadow: 0 0 0 1px var(--login-blue) inset, 0 0 0 3px #005a9c0d; }
.login-form :deep(.el-form-item.is-error .el-input__wrapper) { box-shadow: 0 0 0 1px var(--el-color-danger) inset; }
.login-form :deep(.el-input__prefix-inner) { margin-right: 4px; color: #7c8ca0; font-size: 17px; }
.login-form :deep(.el-input__inner) { color: var(--login-ink); font-size: 13px; }
.login-form :deep(.el-input__inner::placeholder) { color: #a4adb8; }
.submit { width: 100%; height: 50px; margin-top: 5px; border-radius: 5px; box-shadow: 0 6px 16px #005a9c1a; font-size: 14px; font-weight: 500; }
.submit :deep(> span) { width: 100%; justify-content: center; position: relative; }
.submit-arrow { position: absolute; right: 4px; font-size: 18px; }
.form-signature { display: flex; align-items: center; gap: 13px; margin-top: 44px; color: #a0a9b4; font-size: 8px; line-height: 1.8; letter-spacing: 1.4px; }
.form-signature > span:first-child { width: 24px; height: 1px; background: #ccd4dc; }
.login-footer { display: flex; align-items: center; justify-content: space-between; flex-shrink: 0; padding-block: 24px; color: #8d98a4; font-size: 10px; letter-spacing: 2px; }
.footer-year { font-size: 9px; letter-spacing: 2px; }
.footer-year > span { margin-inline: 10px; color: #c4cbd3; }
@media (min-height: 1000px) {
  .login-main { flex: none; height: 720px; margin-block: auto; }
}
@media (max-width: 1000px) {
  .login-page { padding-inline: 28px; }
  .login-main { grid-template-columns: 48% 52%; }
  .campus-caption { left: 34px; right: 24px; }
  .form-panel { padding-inline: 30px; }
  .campus-topline { inset-inline: 24px; letter-spacing: 1px; }
}
@media (max-width: 700px) {
  .login-page { padding-inline: 20px; }
  .login-header { height: 88px; }
  .university-brand img { width: 224px; }
  .header-signature { display: none; }
  .login-main { display: flex; flex-direction: column; min-height: 0; max-height: none; flex: none; }
  .campus-panel { min-height: 198px; }
  .campus-photo { object-position: center 44%; }
  .campus-shade { background: linear-gradient(90deg, #071e32b3, #071e3259); }
  .campus-topline { top: 20px; }
  .campus-caption { inset: auto 26px 28px; }
  .caption-rule { width: 24px; margin-bottom: 13px; }
  .campus-motto { font-size: 32px; letter-spacing: 9px; }
  .campus-motto > span { display: inline; margin-left: 14px; }
  .campus-name, .campus-coordinate { display: none; }
  .form-panel { padding: 36px 26px 32px; }
  h1 { font-size: 24px; }
  .title-rule { margin-block: 14px 26px; }
  .form-signature { margin-top: 30px; }
  .login-footer { padding-block: 20px; font-size: 9px; }
}
@media (prefers-reduced-motion: reduce) {
  .login-form :deep(.el-input__wrapper) { transition: none; }
}
.demo-box { margin-top: 12px; border-top: 1px dashed #dcdfe6; padding-top: 8px; }
.demo-title { margin: 0 0 6px; font-size: 11px; color: #909399; }
.demo-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 4px; max-height: 150px; overflow-y: auto; padding-right: 4px; }
.demo-item { display: flex; align-items: center; flex-wrap: wrap; gap: 4px; border: 1px solid #e4e7ed; background: #fafbfc; border-radius: 6px; padding: 4px 6px; font-size: 11px; line-height: 1.3; cursor: pointer; color: #303133; }
.demo-item:hover { border-color: #005a9c; background: #f0f7ff; }
.demo-item b { font-weight: 600; color: #005a9c; }
.demo-item { flex-wrap: wrap; }
.demo-name { white-space: nowrap; }
.demo-dept { flex-basis: 100%; font-style: normal; color: #909399; font-size: 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.demo-item code { margin-left: auto; color: #909399; }
</style>
