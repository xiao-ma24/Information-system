<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api'

const mine = ref([])
const form = reactive({ title: '', isbn: '', author: '', publisher: '', publishInfo: '', reason: '' })
const status = { 0: '待审', 1: '已采纳', 2: '未采纳', 3: '已到书' }

async function load() {
  try { mine.value = await get('/api/recommend/my') }
  catch (e) { ElMessage.error(e.message) }
}
onMounted(load)

async function submit() {
  if (!form.title.trim() || !form.author.trim() || !form.publisher.trim()) return ElMessage.warning('题名、责任者、出版信息不能为空')
  try {
    const no = await post('/api/recommend', { ...form, title: form.title })
    ElMessage.success('已提交，单号 ' + no)
    form.title = form.isbn = form.author = form.publisher = form.publishInfo = form.reason = ''
    load()
  } catch (e) { ElMessage.error(e.message) }
}
</script>

<template>
  <el-row :gutter="16">
    <el-col :xs="24" :lg="8" class="recommend-form">
      <el-card shadow="never" header="我要荐购">
        <el-form label-position="top">
          <el-form-item label="题名"><el-input v-model="form.title" maxlength="200" /></el-form-item>
          <el-form-item label="责任者"><el-input v-model="form.author" maxlength="100" /></el-form-item>
          <el-form-item label="出版信息"><el-input v-model="form.publisher" maxlength="100" placeholder="出版社" /><el-input v-model="form.publishInfo" maxlength="200" placeholder="出版地/年份（可选）" style="margin-top: 8px" /></el-form-item>
          <el-form-item label="ISBN（可选）"><el-input v-model="form.isbn" maxlength="20" /></el-form-item>
          <el-form-item label="荐购理由"><el-input v-model="form.reason" type="textarea" :rows="3" maxlength="500" show-word-limit /></el-form-item>
          <el-button type="primary" @click="submit">提交荐购</el-button>
        </el-form>
      </el-card>
    </el-col>
    <el-col :xs="24" :lg="16">
      <el-card shadow="never" header="我的荐购记录">
        <el-table :data="mine" size="small">
          <el-table-column prop="rec_no" label="单号" width="150" />
          <el-table-column prop="reader_title" label="题名" min-width="160" />
          <el-table-column prop="author" label="责任者" width="120" />
          <el-table-column prop="publisher" label="出版社" width="150" />
          <el-table-column prop="reason" label="理由" min-width="140" />
          <el-table-column label="状态" width="90">
            <template #default="s"><el-tag size="small" :type="s.row.rec_status === 1 ? 'success' : s.row.rec_status === 2 ? 'danger' : 'info'">{{ status[s.row.rec_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="rec_date" label="荐购日期" width="150" />
        </el-table>
      </el-card>
    </el-col>
  </el-row>
</template>

<style scoped>
@media (max-width: 1199px) { .recommend-form { margin-bottom: 16px; } }
</style>
