<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>工资核算</h1>
        <p class="page-sub">
          按月编制工资批次：带出薪资标准与月度入力，自动计算应发、社保公积金、个税与实发；部门确认后由财务复核。
        </p>
      </div>
      <div class="head-actions">
        <el-button v-if="canPrepare" type="primary" @click="openCreate">新建批次</el-button>
        <el-button @click="load">刷新</el-button>
      </div>
    </header>

    <div class="card-grid card-grid-4">
      <div class="stat-card">
        <div class="stat-label">批次数量</div>
        <div class="stat-value">{{ rows.length }} 个</div>
        <div class="stat-hint">含草稿、在途与已归档</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">本月应发合计</div>
        <div class="stat-value">{{ money(totalGross) }}</div>
        <div class="stat-hint">当前列表全部批次</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">本月实发合计</div>
        <div class="stat-value">{{ money(totalNet) }}</div>
        <div class="stat-hint">应发减社保、公积金、个税</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待处理批次</div>
        <div class="stat-value">{{ pendingCount }} 个</div>
        <div class="stat-hint">草稿、待确认、待复核</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>核算批次</h2>
        <span class="panel-hint">共 {{ rows.length }} 个批次</span>
      </div>
      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无工资批次，请先新建">
        <el-table-column prop="batchNo" label="批次号" width="105" />
        <el-table-column label="核算月份" width="80">
          <template #default="{ row }">{{ monthShort(row.payMonth) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="scope" label="范围" width="85" />
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="headCount" label="人数" width="55" align="center" />
        <el-table-column label="应发" width="100" align="right">
          <template #default="{ row }">{{ money(row.totalGross) }}</template>
        </el-table-column>
        <el-table-column label="实发" width="100" align="right">
          <template #default="{ row }">{{ money(row.totalNet) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="createdBy" label="编制人" width="75" />
        <el-table-column label="操作" width="170" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openBatch(row)">查看</el-button>
            <el-button v-if="canPrepare && row.status === '草稿'" link type="primary" size="small" @click="calculate(row)">试算</el-button>
            <el-button v-if="canPrepare && row.status === '草稿'" link type="success" size="small" @click="submit(row)">提交</el-button>
            <el-button v-if="canReview && (row.status === '待部门确认' || row.status === '待财务复核')" link type="warning" size="small" @click="openReview(row)">复核</el-button>
            <el-button v-if="canPay && (row.status === '已核定' || row.status === '已发放')" link type="primary" size="small" @click="$router.push('/payroll/payment')">去发放</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="createVisible" title="新建工资批次" width="480px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="核算月份">
          <el-input v-model="createForm.payMonth" placeholder="如 202612" maxlength="6" />
        </el-form-item>
        <el-form-item label="核算范围">
          <el-select v-model="createForm.scope" style="width: 100%">
            <el-option v-for="s in scopeOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="createForm.remark" maxlength="80" placeholder="如：2026 年 12 月工资" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">同月份、同范围只能存在一个有效批次；创建后先试算，再提交部门确认。</p>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="createBatch">创建</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="batchVisible" title="工资批次明细" size="min(1080px, 94vw)" destroy-on-close>
      <div v-if="currentBatch.id" class="payroll-detail">
        <div class="payroll-batch-head">
          <div>
            <div class="detail-id">{{ currentBatch.batchNo }}</div>
            <div class="review-sub">
              {{ monthLabel(currentBatch.payMonth) }} · {{ currentBatch.scope }} · 编制人 {{ currentBatch.createdBy }}
            </div>
          </div>
          <el-tag :type="statusType(currentBatch.status)" effect="plain">{{ currentBatch.status }}</el-tag>
        </div>

        <div class="card-grid card-grid-4">
          <div class="stat-card">
            <div class="stat-label">应发合计</div>
            <div class="stat-value">{{ money(currentBatch.totalGross) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">社保 + 公积金</div>
            <div class="stat-value">{{ money(Number(currentBatch.totalSocial || 0) + Number(currentBatch.totalHousing || 0)) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">个人所得税</div>
            <div class="stat-value">{{ money(currentBatch.totalTax) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">实发合计</div>
            <div class="stat-value">{{ money(currentBatch.totalNet) }}</div>
            <div class="stat-hint">{{ currentBatch.headCount }} 人</div>
          </div>
        </div>

        <div class="panel">
          <div class="panel-head">
            <h2>人员明细</h2>
            <span class="panel-hint">点击行展开项目快照</span>
          </div>
          <el-table :data="details" size="small" stripe empty-text="尚未试算，请先点击试算">
            <el-table-column type="expand">
              <template #default="{ row }">
                <div class="payroll-items">
                  <el-table :data="row.items" size="small" border>
                    <el-table-column prop="code" label="编码" width="70" />
                    <el-table-column prop="name" label="项目" width="130" />
                    <el-table-column prop="direction" label="方向" width="90" />
                    <el-table-column label="金额" width="130" align="right">
                      <template #default="{ row: item }">{{ signed(item.amount) }}</template>
                    </el-table-column>
                    <el-table-column prop="formula" label="计算说明" min-width="220" show-overflow-tooltip />
                  </el-table>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="no" label="工号" width="110" />
            <el-table-column prop="name" label="姓名" width="90" />
            <el-table-column v-if="!isNarrow" prop="dept" label="部门" width="100" />
            <el-table-column label="应发" width="100" align="right">
              <template #default="{ row }">{{ money(row.gross) }}</template>
            </el-table-column>
            <el-table-column label="社保" width="95" align="right">
              <template #default="{ row }">{{ money(row.social) }}</template>
            </el-table-column>
            <el-table-column label="公积金" width="95" align="right">
              <template #default="{ row }">{{ money(row.housing) }}</template>
            </el-table-column>
            <el-table-column label="个税" width="95" align="right">
              <template #default="{ row }">{{ money(row.tax) }}</template>
            </el-table-column>
            <el-table-column v-if="!isNarrow" label="其他扣款" width="100" align="right">
              <template #default="{ row }">{{ money(row.otherDeduct) }}</template>
            </el-table-column>
            <el-table-column label="实发" width="105" align="right">
              <template #default="{ row }"><b>{{ money(row.net) }}</b></template>
            </el-table-column>
            <el-table-column v-if="!isNarrow" label="确认" width="105">
              <template #default="{ row }">
                <el-tag size="small" :type="row.deptStatus === '已确认' ? 'success' : row.deptStatus === '待确认' ? 'warning' : 'info'" effect="plain">
                  {{ row.deptStatus }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="!isNarrow" label="异常" width="80" align="center">
              <template #default="{ row }">
                <el-tooltip v-if="row.warnings?.length" :content="row.warnings.join('；')" placement="top">
                  <el-tag size="small" type="danger" effect="plain">{{ row.warnings.length }} 项</el-tag>
                </el-tooltip>
                <span v-else class="muted">正常</span>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="payroll-actions">
          <el-button @click="batchVisible = false">关闭</el-button>
          <el-button v-if="canPrepare && currentBatch.status === '草稿'" type="primary" :loading="busy" @click="calculate(currentBatch)">试算</el-button>
          <el-button v-if="canPrepare && currentBatch.status === '草稿'" type="success" :loading="busy" @click="submit(currentBatch)">提交部门确认</el-button>
          <el-button v-if="canReview && (currentBatch.status === '待部门确认' || currentBatch.status === '待财务复核')" type="warning" :loading="busy" @click="openReview(currentBatch)">财务复核</el-button>
          <el-button v-if="canPay && (currentBatch.status === '已核定' || currentBatch.status === '已发放')" type="primary" @click="$router.push('/payroll/payment')">去发放</el-button>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="reviewVisible" title="财务复核" width="500px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="复核结论">
          <el-radio-group v-model="reviewForm.action">
            <el-radio label="pass">通过并核定</el-radio>
            <el-radio label="back">退回修改</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="复核意见">
          <el-input v-model="reviewForm.comment" type="textarea" :rows="3" maxlength="100" show-word-limit
                    placeholder="退回时必填；通过时可选填" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">通过后批次锁定为“已核定”，发放前还需登记校领导审批。</p>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="doReview">提交复核</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { payrollApi } from '../api'
import { auth } from '../store/auth'

const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const standards = ref([])
const batchVisible = ref(false)
const currentBatch = ref({})
const details = ref([])
const createVisible = ref(false)
const reviewVisible = ref(false)
const reviewTarget = ref(null)
const isNarrow = ref(window.innerWidth < 1200)
const onResize = () => { isNarrow.value = window.innerWidth < 1200 }

const createForm = reactive({ payMonth: nextMonth(), scope: '教务处', remark: '' })
const reviewForm = reactive({ action: 'pass', comment: '' })

const canPrepare = computed(() => auth.can('payroll.prepare'))
const canReview = computed(() => auth.can('payroll.review'))
const canPay = computed(() => auth.can('payroll.pay'))

const totalGross = computed(() => rows.value.reduce((s, r) => s + Number(r.totalGross || 0), 0))
const totalNet = computed(() => rows.value.reduce((s, r) => s + Number(r.totalNet || 0), 0))
const pendingCount = computed(() => rows.value.filter((r) => ['草稿', '待部门确认', '待财务复核'].includes(r.status)).length)
const scopeOptions = computed(() => {
  const depts = [...new Set(standards.value.map((s) => s.dept).filter(Boolean))]
  return ['全部', ...depts]
})

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const signed = (n) => (Number(n) < 0 ? '-¥' : '+¥') + Math.abs(Number(n || 0)).toFixed(2)
const monthLabel = (m) => `${String(m).slice(0, 4)} 年 ${String(m).slice(4)} 月`
const monthShort = (m) => `${String(m).slice(0, 4)}-${String(m).slice(4)}`
const maskBank = (v) => (v ? '**** ' + String(v).slice(-4) : '—')
const statusType = (s) => ({
  '草稿': 'info',
  '待部门确认': 'warning',
  '待财务复核': 'warning',
  '已核定': 'success',
  '已发放': 'success',
  '已归档': 'info',
  '已作废': 'danger'
}[s] || 'info')

function nextMonth() {
  const d = new Date()
  const n = new Date(d.getFullYear(), d.getMonth() + 1, 1)
  return `${n.getFullYear()}${String(n.getMonth() + 1).padStart(2, '0')}`
}

async function load() {
  loading.value = true
  try {
    const [batchRows, stdRows] = await Promise.all([payrollApi.batches(), payrollApi.standards()])
    rows.value = batchRows || []
    standards.value = stdRows || []
    if (!scopeOptions.value.includes(createForm.scope)) createForm.scope = scopeOptions.value[0] || '全部'
  } catch (e) {
    ElMessage.error(e.message || '工资批次加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  createForm.payMonth = nextMonth()
  createForm.scope = scopeOptions.value[0] || '全部'
  createForm.remark = ''
  createVisible.value = true
}

async function createBatch() {
  if (!/^\d{6}$/.test(createForm.payMonth)) {
    ElMessage.warning('月份格式应为 yyyyMM，如 202612')
    return
  }
  busy.value = true
  try {
    const b = await payrollApi.createBatch({ ...createForm })
    createVisible.value = false
    ElMessage.success('批次已创建，请先试算')
    await load()
    await openBatch(b)
  } catch (e) {
    ElMessage.error(e.message || '批次创建失败')
  } finally {
    busy.value = false
  }
}

async function openBatch(row) {
  try {
    const data = await payrollApi.batch(row.id)
    currentBatch.value = data.batch
    details.value = data.details || []
    batchVisible.value = true
  } catch (e) {
    ElMessage.error(e.message || '批次明细加载失败')
  }
}

async function refreshBatch() {
  if (!currentBatch.value.id) return
  const data = await payrollApi.batch(currentBatch.value.id)
  currentBatch.value = data.batch
  details.value = data.details || []
  await load()
}

async function calculate(row) {
  busy.value = true
  try {
    const b = await payrollApi.calculate(row.id)
    ElMessage.success(`试算完成：${b.headCount} 人，实发合计 ${money(b.totalNet)}`)
    if (currentBatch.value.id === row.id) await refreshBatch()
    else await load()
  } catch (e) {
    ElMessage.error(e.message || '试算失败')
  } finally {
    busy.value = false
  }
}

async function submit(row) {
  busy.value = true
  try {
    await ElMessageBox.confirm('提交后将进入部门确认，当前批次明细不可直接修改，确认提交？', '提交部门确认', { type: 'warning' })
    const b = await payrollApi.submit(row.id)
    ElMessage.success(`已提交，当前状态：${b.status}`)
    if (currentBatch.value.id === row.id) await refreshBatch()
    else await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '提交失败')
  } finally {
    busy.value = false
  }
}

function openReview(row) {
  reviewTarget.value = row
  reviewForm.action = 'pass'
  reviewForm.comment = ''
  reviewVisible.value = true
}

async function doReview() {
  if (reviewForm.action === 'back' && !reviewForm.comment.trim()) {
    ElMessage.warning('退回时必须填写复核意见')
    return
  }
  busy.value = true
  try {
    const b = await payrollApi.review(reviewTarget.value.id, reviewForm.action, reviewForm.comment)
    reviewVisible.value = false
    ElMessage.success(reviewForm.action === 'pass' ? '复核通过，批次已核定' : '已退回修改')
    if (currentBatch.value.id === b.id) await refreshBatch()
    else await load()
  } catch (e) {
    ElMessage.error(e.message || '复核失败')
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
.payroll-detail { display: flex; flex-direction: column; gap: 14px; }
.payroll-batch-head { display: flex; align-items: center; justify-content: space-between; }
.payroll-items { padding: 8px 18px 12px 48px; background: #f8fafc; }
.payroll-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 6px; }
.payroll-tip { margin: 0; color: #64748b; font-size: 12px; line-height: 1.7; }
</style>
