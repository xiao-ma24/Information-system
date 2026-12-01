<script setup>
import { onMounted, reactive, ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api'
import { store } from '../store'
import { useRoute } from 'vue-router'

const isReader = computed(() => store.user.role === 'reader')
const route = useRoute()
const tab = ref(['lit', 'grad', 'thesis'].includes(route.query.tab) ? route.query.tab : 'lit')
const mine = ref([])
const queue = ref([])
const gradRows = ref([])
const thesisRows = ref([])
const litForm = reactive({ title: '', doi: '', detail: '' })
const feedbackForm = reactive({ show: false, queryNo: '', resource: '', result: '' })
const gradForm = reactive({ studentId: '', thesisStatus: '1', thesisTitle: '', thesisFile: '' })
const thesisFileName = ref('')
const thesisForm = reactive({ achNo: '', title: '' })

async function load() {
  try {
    if (isReader.value) mine.value = await get('/api/desk/lit/my')
    else {
      queue.value = await get('/api/desk/lit?scope=open')
      gradRows.value = await get('/api/desk/grad')
      thesisRows.value = await get('/api/desk/thesis?scope=open')
    }
  } catch (e) { ElMessage.error(e.message) }
}
onMounted(load)

async function createLit() {
  if (!litForm.title.trim()) return ElMessage.warning('请填写文献题名')
  try {
    const no = await post('/api/desk/lit', { title: litForm.title.trim(), doi: litForm.doi.trim(), detail: litForm.detail.trim() })
    ElMessage.success('已提交工单 ' + no); litForm.title = litForm.doi = litForm.detail = ''; load()
  } catch (e) { ElMessage.error(e.message) }
}
function feedback(row) {
  Object.assign(feedbackForm, { show: true, queryNo: row.query_no, resource: '', result: '' })
}
async function submitFeedback() {
  if (!feedbackForm.resource.trim() || !feedbackForm.result.trim()) return ElMessage.warning('请填写检索资源和反馈结果')
  try {
    await post(`/api/desk/lit/${feedbackForm.queryNo}/feedback`, { resource: feedbackForm.resource.trim(), result: feedbackForm.result.trim() })
    feedbackForm.show = false; ElMessage.success('已反馈'); load()
  } catch (e) { ElMessage.error(e.message) }
}
async function grad() {
  if (!gradForm.studentId) return ElMessage.warning('请填写学号')
  try {
    const d = await post('/api/desk/grad/review', { ...gradForm })
    ElMessage.success(`${d.reviewNo}：欠书核验${d.oweCheck ? '通过' : '未过'}，结论${d.result === 1 ? '通过' : '退回'}`)
    gradForm.thesisFile = ''; thesisFileName.value = ''
    load()
  } catch (e) { ElMessage.error(e.message) }
}
async function uploadThesis(opt) {
  const fd = new FormData()
  fd.append('file', opt.file)
  try {
    const resp = await fetch('/m11/api/desk/grad/upload', { method: 'POST', credentials: 'same-origin', body: fd })
    const json = await resp.json()
    if (!resp.ok || json.code !== 0) throw new Error(json.msg || '上传失败')
    gradForm.thesisFile = json.data.file
    gradForm.thesisStatus = '1'
    thesisFileName.value = json.data.name
    ElMessage.success('论文附件已上传')
  } catch (e) { ElMessage.error(e.message) }
}
async function submitThesis() {
  if (!thesisForm.achNo) return ElMessage.warning('请填写科研端成果号')
  await post('/api/desk/thesis', { achNo: thesisForm.achNo, title: thesisForm.title })
  ElMessage.success('已登记（同号重复提交视为同一单）'); thesisForm.achNo = thesisForm.title = ''; load()
}
async function verify(row, result) {
  await post(`/api/desk/thesis/${row.verify_no}/verify`, { result, db: 'CNKI+WOS', evidence: '元数据比对' + (result === '1' ? '一致' : '存疑') })
  ElMessage.success('已核验'); load()
}
const litStatus = { 0: '待受理', 1: '检索中', 2: '已反馈', 3: '已归档' }
const grade = ['待审', '通过', '退回']
function openFile(row) { window.open(`/m11/api/desk/grad/file?reviewNo=${encodeURIComponent(row.review_no)}`, '_blank') }
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="文献查询" name="lit">
        <template v-if="isReader">
          <el-form label-position="top" class="bar lit-form">
            <el-form-item label="文献题名（必填）"><el-input v-model="litForm.title" maxlength="200" placeholder="所需文献的题名" /></el-form-item>
            <el-form-item label="DOI（如有）"><el-input v-model="litForm.doi" maxlength="100" placeholder="如 10.1000/xyz123" /></el-form-item>
            <el-form-item label="补充说明"><el-input v-model="litForm.detail" type="textarea" :rows="2" maxlength="200" placeholder="用途、时间要求等" /></el-form-item>
            <el-form-item><el-button type="primary" @click="createLit">提交申请</el-button></el-form-item>
          </el-form>
          <el-table :data="mine" size="small">
            <el-table-column prop="query_no" label="工单号" width="150" />
            <el-table-column prop="demand" label="需求" min-width="220" />
            <el-table-column prop="search_resource" label="结果" min-width="180" />
            <el-table-column label="状态" width="90"><template #default="s"><el-tag size="small">{{ litStatus[s.row.query_status] }}</el-tag></template></el-table-column>
            <el-table-column prop="feedback_time" label="反馈时间" width="150" />
          </el-table>
        </template>
        <template v-else>
          <el-table :data="queue" size="small">
            <el-table-column prop="query_no" label="工单号" width="150" />
            <el-table-column prop="applicant" label="申请人" width="120" />
            <el-table-column prop="demand" label="需求" min-width="220" />
            <el-table-column label="状态" width="90"><template #default="s"><el-tag size="small">{{ litStatus[s.row.query_status] }}</el-tag></template></el-table-column>
            <el-table-column label="操作" width="100"><template #default="s"><el-button size="small" type="primary" @click="feedback(s.row)">反馈</el-button></template></el-table-column>
          </el-table>
          <p v-if="!queue.length" class="empty">暂无待处理工单</p>
        </template>
      </el-tab-pane>
      <el-tab-pane v-if="!isReader" label="毕业审核" name="grad">
        <el-form :inline="true" size="small" class="bar">
          <el-form-item><el-input v-model="gradForm.studentId" placeholder="学号" style="width: 150px" /></el-form-item>
          <el-form-item><el-input v-model="gradForm.thesisTitle" placeholder="论文题名（可选）" style="width: 180px" /></el-form-item>
          <el-form-item><el-select v-model="gradForm.thesisStatus" style="width: 130px"><el-option label="论文已上传" value="1" /><el-option label="未上传" value="0" /></el-select></el-form-item>
          <el-form-item>
            <el-upload :http-request="uploadThesis" accept=".pdf" :show-file-list="false">
              <el-button>上传论文PDF</el-button>
            </el-upload>
          </el-form-item>
          <el-form-item v-if="thesisFileName"><span class="file-name">{{ thesisFileName }}</span></el-form-item>
          <el-form-item><el-button type="primary" @click="grad">执行审核</el-button></el-form-item>
        </el-form>
        <el-table :data="gradRows" size="small">
          <el-table-column prop="review_no" label="审核编号" width="150" />
          <el-table-column prop="student_id" label="学号" width="120" />
          <el-table-column label="论文" width="80"><template #default="s">{{ s.row.thesis_status ? '已传' : '未传' }}</template></el-table-column>
          <el-table-column label="附件" width="80">
            <template #default="s"><el-button v-if="s.row.thesis_file" size="small" text type="primary" @click="openFile(s.row)">查看</el-button><span v-else>-</span></template>
          </el-table-column>
          <el-table-column label="欠书核验" width="90"><template #default="s">{{ s.row.owe_check ? '无欠' : '有欠' }}</template></el-table-column>
          <el-table-column label="结论" width="80"><template #default="s"><el-tag size="small" :type="s.row.review_result === 1 ? 'success' : 'danger'">{{ grade[s.row.review_result] }}</el-tag></template></el-table-column>
          <el-table-column prop="review_time" label="审核时间" width="150" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane v-if="!isReader" label="论文核验" name="thesis">
        <el-form :inline="true" size="small" class="bar">
          <el-form-item><el-input v-model="thesisForm.achNo" placeholder="科研端成果号 ACH_NO" style="width: 180px" /></el-form-item>
          <el-form-item><el-input v-model="thesisForm.title" placeholder="论文题名" style="width: 220px" /></el-form-item>
          <el-form-item><el-button type="primary" @click="submitThesis">接收需求</el-button></el-form-item>
        </el-form>
        <el-table :data="thesisRows" size="small">
          <el-table-column prop="verify_no" label="核验编号" width="150" />
          <el-table-column prop="ACH_NO" label="成果号" width="140" />
          <el-table-column prop="ACH_TITLE" label="论文" min-width="200" />
          <el-table-column label="状态" width="100">
            <template #default="s">
              <el-tag size="small" :type="s.row.verify_result === 1 ? 'success' : s.row.verify_result === 2 ? 'danger' : 'warning'">{{ ['待核验', '真实', '存疑'][s.row.verify_result] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160">
            <template #default="s">
              <template v-if="s.row.verify_result === 0">
                <el-button size="small" type="success" @click="verify(s.row, '1')">真实</el-button>
                <el-button size="small" type="danger" @click="verify(s.row, '2')">存疑</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </el-card>
  <el-dialog v-model="feedbackForm.show" title="文献查询反馈" width="min(500px, 92vw)">
    <el-form label-position="top">
      <el-form-item label="检索资源"><el-input v-model="feedbackForm.resource" maxlength="60" placeholder="实际使用的资源或途径" /></el-form-item>
      <el-form-item label="反馈结果"><el-input v-model="feedbackForm.result" type="textarea" :rows="4" maxlength="138" show-word-limit placeholder="填写查询结果和获取方式" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="feedbackForm.show = false">取消</el-button><el-button type="primary" @click="submitFeedback">提交反馈</el-button></template>
  </el-dialog>
</template>

<style scoped>
.bar { margin-bottom: 8px; }
.empty { color: #c0c4cc; font-size: 13px; }
.file-name { font-size: 12px; color: #075da3; max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; display: inline-block; vertical-align: middle; }
</style>
