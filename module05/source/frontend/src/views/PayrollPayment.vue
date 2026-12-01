<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>工资发放</h1>
        <p class="page-sub">
          已核定批次登记校领导审批后生成银行代发文件；发放完成自动生成工资条，回单归档后批次只读。
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
      </div>
    </header>

    <div class="card-grid card-grid-4">
      <div class="stat-card">
        <div class="stat-label">待登记审批</div>
        <div class="stat-value">{{ approvedPending }} 个</div>
        <div class="stat-hint">已核定但未登记审批</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待发放</div>
        <div class="stat-value">{{ readyToPay }} 个</div>
        <div class="stat-hint">已核定且审批已登记</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已发放</div>
        <div class="stat-value">{{ paidCount }} 个</div>
        <div class="stat-hint">工资条已生成</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">发放金额</div>
        <div class="stat-value">{{ money(paidAmount) }}</div>
        <div class="stat-hint">已发放批次实发合计</div>
      </div>
    </div>

    <el-tabs v-model="tab" class="panel payroll-tabs">
      <el-tab-pane label="发放批次" name="batches">
        <div class="panel-head">
          <h2>已核定与已发放批次</h2>
          <span class="panel-hint">共 {{ batches.length }} 个</span>
        </div>
        <el-table v-loading="loading" :data="batches" stripe empty-text="暂无已核定批次">
          <el-table-column prop="batchNo" label="批次号" width="105" />
          <el-table-column label="月份" width="80">
            <template #default="{ row }">{{ monthShort(row.payMonth) }}</template>
          </el-table-column>
          <el-table-column v-if="!isNarrow" prop="scope" label="范围" width="85" />
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="headCount" label="人数" width="55" align="center" />
          <el-table-column label="实发" width="100" align="right">
            <template #default="{ row }">{{ money(row.totalNet) }}</template>
          </el-table-column>
          <el-table-column label="审批" width="100">
            <template #default="{ row }">
              <span v-if="row.approvedAt" class="muted">{{ row.approvedAt }}</span>
              <el-tag v-else size="small" type="warning" effect="plain">未登记</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="165" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openBatch(row)">查看</el-button>
              <el-button v-if="row.status === '已核定' && !row.approvedAt" link type="warning" size="small" @click="openApprove(row)">登记审批</el-button>
              <el-button v-if="row.status === '已核定' && row.approvedAt" link type="success" size="small" @click="pay(row)">发放</el-button>
              <el-button v-if="row.status === '已发放' || row.status === '已归档'" link type="primary" size="small" @click="downloadBank(row)">银行文件</el-button>
              <el-button v-if="row.status === '已发放'" link type="info" size="small" @click="archive(row)">归档</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="调整补发" name="adjustments">
        <div class="panel-head">
          <h2>补发与补扣</h2>
          <el-button type="primary" size="small" @click="openAdjustment">新增调整单</el-button>
        </div>
        <el-table :data="adjustments" size="small" stripe empty-text="暂无调整单">
          <el-table-column prop="id" label="编号" width="160" />
          <el-table-column prop="targetMonth" label="目标月份" width="100" />
          <el-table-column prop="name" label="姓名" width="90" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.type === 'ADD' ? 'success' : 'warning'" effect="plain">{{ row.type === 'ADD' ? '补发' : '补扣' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="110" align="right">
            <template #default="{ row }">{{ money(row.amount) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
          <el-table-column prop="createdBy" label="创建人" width="90" />
          <el-table-column prop="status" label="状态" width="90" />
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="工资异议" name="appeals">
        <div class="panel-head">
          <h2>工资条异议</h2>
          <span class="panel-hint">共 {{ appeals.length }} 条</span>
        </div>
        <el-table :data="appeals" size="small" stripe empty-text="暂无工资异议">
          <el-table-column prop="createdAt" label="提交时间" width="150" />
          <el-table-column prop="name" label="姓名" width="90" />
          <el-table-column prop="payMonth" label="月份" width="100" />
          <el-table-column prop="reason" label="异议原因" min-width="220" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === '已回复' ? 'success' : 'warning'" effect="plain">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="reply" label="财务回复" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="90" align="center">
            <template #default="{ row }">
              <el-button v-if="row.status !== '已回复'" link type="primary" size="small" @click="openReply(row)">回复</el-button>
              <span v-else class="muted">已完成</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="visible" title="批次发放详情" size="min(960px, 94vw)" destroy-on-close>
      <div v-if="batch.id">
        <div class="payroll-batch-head">
          <div>
            <div class="detail-id">{{ batch.batchNo }}</div>
            <div class="review-sub">{{ monthLabel(batch.payMonth) }} · {{ batch.scope }} · {{ batch.headCount }} 人</div>
          </div>
          <el-tag :type="statusType(batch.status)" effect="plain">{{ batch.status }}</el-tag>
        </div>

        <el-descriptions :column="3" border size="small" style="margin-top: 14px">
          <el-descriptions-item label="应发合计">{{ money(batch.totalGross) }}</el-descriptions-item>
          <el-descriptions-item label="社保公积金">{{ money(Number(batch.totalSocial || 0) + Number(batch.totalHousing || 0)) }}</el-descriptions-item>
          <el-descriptions-item label="个税">{{ money(batch.totalTax) }}</el-descriptions-item>
          <el-descriptions-item label="实发合计">{{ money(batch.totalNet) }}</el-descriptions-item>
          <el-descriptions-item label="复核人">{{ batch.reviewedBy || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审批时间">{{ batch.approvedAt || '未登记' }}</el-descriptions-item>
          <el-descriptions-item label="审批意见" :span="3">{{ batch.approvalOpinion || '—' }}</el-descriptions-item>
        </el-descriptions>

        <div class="panel" style="margin-top: 14px">
          <div class="panel-head"><h2>部门汇总</h2></div>
          <el-table :data="summary.departments" size="small" stripe>
            <el-table-column prop="dept" label="部门" width="130" />
            <el-table-column prop="headCount" label="人数" width="70" align="center" />
            <el-table-column label="应发" width="110" align="right">
              <template #default="{ row }">{{ money(row.gross) }}</template>
            </el-table-column>
            <el-table-column label="社保公积金" width="120" align="right">
              <template #default="{ row }">{{ money(Number(row.social || 0) + Number(row.housing || 0)) }}</template>
            </el-table-column>
            <el-table-column label="个税" width="100" align="right">
              <template #default="{ row }">{{ money(row.tax) }}</template>
            </el-table-column>
            <el-table-column label="实发" width="110" align="right">
              <template #default="{ row }"><b>{{ money(row.net) }}</b></template>
            </el-table-column>
          </el-table>
        </div>

        <div class="panel" style="margin-top: 14px">
          <div class="panel-head"><h2>项目汇总</h2></div>
          <el-table :data="summary.items" size="small" stripe>
            <el-table-column prop="code" label="编码" width="70" />
            <el-table-column prop="name" label="项目" width="140" />
            <el-table-column prop="direction" label="方向" width="100" />
            <el-table-column label="金额" align="right">
              <template #default="{ row }">{{ signed(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="panel" style="margin-top: 14px">
          <div class="panel-head"><h2>人员明细</h2></div>
          <el-table :data="details" size="small" stripe>
            <el-table-column prop="no" label="工号" width="105" />
            <el-table-column prop="name" label="姓名" width="85" />
            <el-table-column prop="dept" label="部门" width="100" />
            <el-table-column label="应发" width="100" align="right">
              <template #default="{ row }">{{ money(row.gross) }}</template>
            </el-table-column>
            <el-table-column label="实发" width="100" align="right">
              <template #default="{ row }"><b>{{ money(row.net) }}</b></template>
            </el-table-column>
            <el-table-column label="银行卡" width="110">
              <template #default="{ row }">{{ maskBank(row.bankAccount) }}</template>
            </el-table-column>
            <el-table-column prop="deptStatus" label="状态" width="90" />
          </el-table>
        </div>

        <div class="payroll-actions">
          <el-button @click="visible = false">关闭</el-button>
          <el-button v-if="batch.status === '已核定' && !batch.approvedAt" type="warning" @click="openApprove(batch)">登记审批</el-button>
          <el-button v-if="batch.status === '已核定' && batch.approvedAt" type="success" @click="pay(batch)">发放</el-button>
          <el-button v-if="batch.status === '已发放' || batch.status === '已归档'" type="primary" @click="downloadBank(batch)">下载银行文件</el-button>
          <el-button v-if="batch.status === '已发放'" type="info" @click="archive(batch)">归档</el-button>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="approveVisible" title="登记校领导审批" width="500px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="审批意见">
          <el-input v-model="approveForm.opinion" type="textarea" :rows="3" maxlength="100" show-word-limit
                    placeholder="如：同意 2026 年 12 月工资发放" />
        </el-form-item>
        <el-form-item label="签批单/附件">
          <el-input v-model="approveForm.attachment" maxlength="80" placeholder="如：签批单-202612.pdf" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">校领导审批为线下签批，财务在此登记意见与附件，登记后才能发放。</p>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="approveRecord">保存审批</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="adjustVisible" title="新增调整补发" width="500px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="人员账号">
          <el-input v-model="adjustForm.username" placeholder="如 t001" />
        </el-form-item>
        <el-form-item label="目标月份">
          <el-input v-model="adjustForm.targetMonth" placeholder="如 202612" maxlength="6" />
        </el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="adjustForm.type">
            <el-radio label="ADD">补发</el-radio>
            <el-radio label="DEDUCT">补扣</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="金额">
          <el-input-number v-model="adjustForm.amount" :min="0.01" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="adjustForm.reason" maxlength="80" placeholder="如：补发上月课时费" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="createAdjustment">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="replyVisible" title="回复工资异议" width="480px" destroy-on-close>
      <p class="payroll-tip">异议人：{{ currentAppeal?.name }}　月份：{{ currentAppeal?.payMonth }}</p>
      <p class="payroll-tip">原因：{{ currentAppeal?.reason }}</p>
      <el-input v-model="replyText" type="textarea" :rows="3" maxlength="100" show-word-limit placeholder="填写复核结果与回复" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="replyAppeal">提交回复</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { payrollApi } from '../api'

const tab = ref('batches')
const loading = ref(false)
const busy = ref(false)
const allBatches = ref([])
const batches = computed(() => allBatches.value.filter((b) => ['已核定', '已发放', '已归档'].includes(b.status)))
const adjustments = ref([])
const appeals = ref([])
const visible = ref(false)
const isNarrow = ref(window.innerWidth < 1200)
const onResize = () => { isNarrow.value = window.innerWidth < 1200 }
const batch = ref({})
const details = ref([])
const summary = reactive({ departments: [], items: [] })
const approveVisible = ref(false)
const approveForm = reactive({ opinion: '', attachment: '' })
const adjustVisible = ref(false)
const adjustForm = reactive({ username: '', targetMonth: nextMonth(), type: 'ADD', amount: 0, reason: '' })
const replyVisible = ref(false)
const currentAppeal = ref(null)
const replyText = ref('')

const approvedPending = computed(() => batches.value.filter((b) => b.status === '已核定' && !b.approvedAt).length)
const readyToPay = computed(() => batches.value.filter((b) => b.status === '已核定' && b.approvedAt).length)
const paidCount = computed(() => batches.value.filter((b) => b.status === '已发放' || b.status === '已归档').length)
const paidAmount = computed(() => batches.value.filter((b) => b.status === '已发放' || b.status === '已归档')
  .reduce((s, b) => s + Number(b.totalNet || 0), 0))

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const signed = (n) => (Number(n) < 0 ? '-¥' : '+¥') + Math.abs(Number(n || 0)).toFixed(2)
const monthLabel = (m) => `${String(m).slice(0, 4)} 年 ${String(m).slice(4)} 月`
const monthShort = (m) => `${String(m).slice(0, 4)}-${String(m).slice(4)}`
const maskBank = (v) => (v ? '**** ' + String(v).slice(-4) : '—')
const statusType = (s) => ({
  '已核定': 'success',
  '已发放': 'success',
  '已归档': 'info'
}[s] || 'info')

function nextMonth() {
  const d = new Date()
  const n = new Date(d.getFullYear(), d.getMonth() + 1, 1)
  return `${n.getFullYear()}${String(n.getMonth() + 1).padStart(2, '0')}`
}

async function load() {
  loading.value = true
  try {
    allBatches.value = await payrollApi.batches()
    adjustments.value = await payrollApi.adjustments()
    appeals.value = await payrollApi.appeals()
  } catch (e) {
    ElMessage.error(e.message || '工资发放数据加载失败')
  } finally {
    loading.value = false
  }
}

async function openBatch(row) {
  try {
    const [detailData, summaryData] = await Promise.all([payrollApi.batch(row.id), payrollApi.summary(row.id)])
    batch.value = detailData.batch
    details.value = detailData.details || []
    summary.departments = summaryData.departments || []
    summary.items = summaryData.items || []
    visible.value = true
  } catch (e) {
    ElMessage.error(e.message || '批次详情加载失败')
  }
}

async function refreshBatch() {
  if (!batch.value.id) return
  await openBatch(batch.value)
  await load()
}

function openApprove(row) {
  batch.value = row
  approveForm.opinion = row.approvalOpinion || '同意工资发放'
  approveForm.attachment = row.approvalAttachment || ''
  approveVisible.value = true
}

async function approveRecord() {
  busy.value = true
  try {
    await payrollApi.approveRecord(batch.value.id, approveForm.opinion, approveForm.attachment)
    approveVisible.value = false
    ElMessage.success('审批已登记')
    await refreshBatch()
  } catch (e) {
    ElMessage.error(e.message || '审批登记失败')
  } finally {
    busy.value = false
  }
}

async function pay(row) {
  try {
    await ElMessageBox.confirm(`确认发放 ${row.batchNo}？发放后将生成工资条，批次不可直接修改。`, '工资发放', { type: 'warning' })
    busy.value = true
    await payrollApi.pay(row.id)
    ElMessage.success('发放完成，工资条已生成')
    if (batch.value.id === row.id) await refreshBatch()
    else await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '发放失败')
  } finally {
    busy.value = false
  }
}

async function downloadBank(row) {
  try {
    const data = await payrollApi.bankFile(row.id)
    const blob = new Blob(['\ufeff' + data.content], { type: 'text/csv;charset=utf-8' })
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = data.filename || '工资代发.csv'
    a.click()
    URL.revokeObjectURL(a.href)
    ElMessage.success('银行代发文件已下载')
  } catch (e) {
    ElMessage.error(e.message || '银行文件生成失败')
  }
}

async function archive(row) {
  try {
    await ElMessageBox.confirm('归档后批次转为只读，确认归档？', '工资归档', { type: 'warning' })
    busy.value = true
    await payrollApi.archive(row.id)
    ElMessage.success('批次已归档')
    if (batch.value.id === row.id) await refreshBatch()
    else await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '归档失败')
  } finally {
    busy.value = false
  }
}

function openAdjustment() {
  adjustForm.username = ''
  adjustForm.targetMonth = nextMonth()
  adjustForm.type = 'ADD'
  adjustForm.amount = 0
  adjustForm.reason = ''
  adjustVisible.value = true
}

async function createAdjustment() {
  if (!adjustForm.username.trim() || !adjustForm.reason.trim() || Number(adjustForm.amount) <= 0) {
    ElMessage.warning('人员、金额、原因均需填写')
    return
  }
  busy.value = true
  try {
    await payrollApi.createAdjustment({ ...adjustForm })
    adjustVisible.value = false
    ElMessage.success('调整单已保存，下一次试算会计入')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '调整单保存失败')
  } finally {
    busy.value = false
  }
}

function openReply(row) {
  currentAppeal.value = row
  replyText.value = row.reply || ''
  replyVisible.value = true
}

async function replyAppeal() {
  if (!replyText.value.trim()) {
    ElMessage.warning('请填写回复内容')
    return
  }
  busy.value = true
  try {
    await payrollApi.replyAppeal(currentAppeal.value.id, replyText.value)
    replyVisible.value = false
    ElMessage.success('异议已回复')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '异议回复失败')
  } finally {
    busy.value = false
  }
}

onMounted(() => {
  window.addEventListener('resize', onResize)
  load()
})
onBeforeUnmount(() => window.removeEventListener('resize', onResize))
</script>

<style scoped>
.payroll-tabs { padding: 18px 20px 20px; }
.payroll-batch-head { display: flex; align-items: center; justify-content: space-between; }
.payroll-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 14px; }
.payroll-tip { margin: 0 0 8px; color: #64748b; font-size: 12px; line-height: 1.7; }
</style>
