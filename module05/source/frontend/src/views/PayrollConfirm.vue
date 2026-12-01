<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>工资确认</h1>
        <p class="page-sub">
          核对本部门考勤、课时、绩效系数与应发实发；确认后进入财务复核，数据有误请退回财务重算。
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
      </div>
    </header>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">待我确认</div>
        <div class="stat-value">{{ pending.length }} 个</div>
        <div class="stat-hint">本部门工资批次</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待确认人数</div>
        <div class="stat-value">{{ pendingPeople }} 人</div>
        <div class="stat-hint">仅统计待部门确认状态</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待确认实发</div>
        <div class="stat-value">{{ money(pendingNet) }}</div>
        <div class="stat-hint">部门合计</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>本部门工资批次</h2>
        <span class="panel-hint">部门：{{ auth.user?.dept }}</span>
      </div>
      <el-table v-loading="loading" :data="rows" stripe empty-text="本部门暂无工资批次">
        <el-table-column prop="batchNo" label="批次号" width="120" />
        <el-table-column label="月份" width="95">
          <template #default="{ row }">{{ monthShort(row.payMonth) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="scope" label="范围" width="85" />
        <el-table-column label="状态" width="95">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="headCount" label="人数" width="50" align="center" />
        <el-table-column label="应发" width="100" align="right">
          <template #default="{ row }">{{ money(row.totalGross) }}</template>
        </el-table-column>
        <el-table-column label="实发" width="100" align="right">
          <template #default="{ row }">{{ money(row.totalNet) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openBatch(row)">查看</el-button>
            <el-button v-if="row.status === '待部门确认'" link type="success" size="small" @click="openDecision(row)">确认</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-drawer v-model="visible" title="部门工资明细" size="min(960px, 94vw)" destroy-on-close>
      <div v-if="batch.id">
        <div class="payroll-batch-head">
          <div>
            <div class="detail-id">{{ batch.batchNo }}</div>
            <div class="review-sub">{{ monthLabel(batch.payMonth) }} · {{ batch.scope }} · 编制人 {{ batch.createdBy }}</div>
          </div>
          <el-tag :type="statusType(batch.status)" effect="plain">{{ batch.status }}</el-tag>
        </div>

        <div class="card-grid card-grid-3" style="margin-top: 14px">
          <div class="stat-card">
            <div class="stat-label">应发合计</div>
            <div class="stat-value">{{ money(batch.totalGross) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">代扣合计</div>
            <div class="stat-value">{{ money(Number(batch.totalSocial || 0) + Number(batch.totalHousing || 0) + Number(batch.totalTax || 0) + Number(batch.totalOther || 0)) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">实发合计</div>
            <div class="stat-value">{{ money(batch.totalNet) }}</div>
          </div>
        </div>

        <div class="panel" style="margin-top: 14px">
          <div class="panel-head">
            <h2>人员明细</h2>
            <span class="panel-hint">共 {{ details.length }} 人</span>
          </div>
          <el-table :data="details" size="small" stripe>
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
            <el-table-column label="应发" width="105" align="right">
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
            <el-table-column label="实发" width="105" align="right">
              <template #default="{ row }"><b>{{ money(row.net) }}</b></template>
            </el-table-column>
            <el-table-column label="异常" width="90" align="center">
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
          <el-button @click="visible = false">关闭</el-button>
          <el-button v-if="batch.status === '待部门确认'" type="warning" @click="openDecision(batch, 'back')">退回重算</el-button>
          <el-button v-if="batch.status === '待部门确认'" type="primary" @click="openDecision(batch, 'pass')">确认本部门数据</el-button>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="decisionVisible" title="部门确认" width="480px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="处理结果">
          <el-radio-group v-model="decisionForm.action">
            <el-radio label="pass">确认本部门数据</el-radio>
            <el-radio label="back">退回财务重算</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="意见">
          <el-input v-model="decisionForm.comment" type="textarea" :rows="3" maxlength="100" show-word-limit
                    placeholder="退回时必填；确认时可选填" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">确认后本部门明细锁定；如其他部门仍未确认，批次会停留在待部门确认。</p>
      <template #footer>
        <el-button @click="decisionVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="doDecision">提交</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { payrollApi } from '../api'
import { auth } from '../store/auth'

const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const visible = ref(false)
const isNarrow = ref(window.innerWidth < 1200)
const onResize = () => { isNarrow.value = window.innerWidth < 1200 }
const batch = ref({})
const details = ref([])
const decisionVisible = ref(false)
const decisionForm = reactive({ action: 'pass', comment: '' })

const pending = computed(() => rows.value.filter((r) => r.status === '待部门确认'))
const pendingPeople = computed(() => pending.value.reduce((s, r) => s + Number(r.headCount || 0), 0))
const pendingNet = computed(() => pending.value.reduce((s, r) => s + Number(r.totalNet || 0), 0))

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const signed = (n) => (Number(n) < 0 ? '-¥' : '+¥') + Math.abs(Number(n || 0)).toFixed(2)
const monthLabel = (m) => `${String(m).slice(0, 4)} 年 ${String(m).slice(4)} 月`
const monthShort = (m) => `${String(m).slice(0, 4)}-${String(m).slice(4)}`
const statusType = (s) => ({
  '草稿': 'info',
  '待部门确认': 'warning',
  '待财务复核': 'warning',
  '已核定': 'success',
  '已发放': 'success',
  '已归档': 'info'
}[s] || 'info')

async function load() {
  loading.value = true
  try {
    rows.value = await payrollApi.batches()
  } catch (e) {
    ElMessage.error(e.message || '部门工资批次加载失败')
  } finally {
    loading.value = false
  }
}

async function openBatch(row) {
  try {
    const data = await payrollApi.batch(row.id)
    batch.value = data.batch
    details.value = data.details || []
    visible.value = true
  } catch (e) {
    ElMessage.error(e.message || '工资明细加载失败')
  }
}

function openDecision(row, action = 'pass') {
  batch.value = row
  decisionForm.action = action
  decisionForm.comment = ''
  decisionVisible.value = true
}

async function doDecision() {
  if (decisionForm.action === 'back' && !decisionForm.comment.trim()) {
    ElMessage.warning('退回时必须填写意见')
    return
  }
  busy.value = true
  try {
    const b = await payrollApi.deptConfirm(batch.value.id, decisionForm.action, decisionForm.comment)
    decisionVisible.value = false
    ElMessage.success(decisionForm.action === 'pass' ? '本部门已确认' : '已退回财务')
    await load()
    const data = await payrollApi.batch(b.id)
    batch.value = data.batch
    details.value = data.details || []
  } catch (e) {
    ElMessage.error(e.message || '部门确认失败')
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
.payroll-batch-head { display: flex; align-items: center; justify-content: space-between; }
.payroll-items { padding: 8px 18px 12px 48px; background: #f8fafc; }
.payroll-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 14px; }
.payroll-tip { margin: 0; color: #64748b; font-size: 12px; line-height: 1.7; }
</style>
