<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px">
      <div class="w-title">欢迎访问北京科技大学对外交流系统</div>
      <div class="w-sub">访客可查看教务处发布的公告，并提交交流生、留学生等申请材料。</div>
    </el-card>
    <el-row :gutter="16">
      <el-col :span="12">
        <el-card shadow="hover" class="entry" @click="router.push('/visitor/announcements')">
          <el-icon :size="40" color="#1a5ba8"><Bell /></el-icon>
          <div class="e-title">查看公告</div>
          <div class="e-sub">交流生项目公告、录取名单、招生简章、招聘公告等</div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="hover" class="entry" @click="router.push('/visitor/apply')">
          <el-icon :size="40" color="#1a5ba8"><EditPen /></el-icon>
          <div class="e-title">提交申请材料</div>
          <div class="e-sub">国内交流生 / 来华留学生 在线申请</div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.w-title { font-size: 20px; font-weight: 600; }
.w-sub { color: #909399; margin-top: 6px; }
.entry { text-align: center; cursor: pointer; padding: 12px; transition: transform 0.2s; }
.entry:hover { transform: translateY(-3px); }
.e-title { font-size: 17px; font-weight: 600; margin-top: 12px; }
.e-sub { font-size: 13px; color: #909399; margin-top: 6px; line-height: 1.6; }
</style>