<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>我的工资条</h1>
        <p class="page-sub">按月查看应发项目、代扣项目与实发金额；工资条由财务复核后随代发批次生成，仅本人可见。</p>
      </div>
      <div class="head-actions">
        <el-select v-model="month" style="width: 150px" @change="renderCurrent">
          <el-option v-for="m in months" :key="m" :label="label(m)" :value="m" />
        </el-select>
        <el-button @click="printSlip">打印工资条</el-button>
        <el-button v-if="auth.can('payroll.appeal')" type="primary" plain @click="openAppeal">工资异议</el-button>
      </div>
    </header>

    <div v-if="slip" class="slip">
      <div class="slip-head">
        <div>
          <div class="slip-title">{{ label(slip.month) }} 工资条</div>
          <div class="slip-meta">{{ slip.name || auth.user?.name }}　{{ slip.no || auth.user?.no }}　批次 {{ slip.batch }}</div>
        </div>
        <el-tag type="success" effect="plain">已于 {{ slip.paidAt }} 代发</el-tag>
      </div>

      <div class="slip-grid">
        <div class="slip-block">
          <div class="slip-block-title">应发项目</div>
          <div v-for="it in earnItems" :key="it.code" class="slip-line">
            <span>{{ it.code }} {{ it.name }}</span><b>{{ money(it.amount) }}</b>
          </div>
        </div>
        <div class="slip-block">
          <div class="slip-block-title">代扣项目</div>
          <div v-for="it in deductItems" :key="it.code" class="slip-line">
            <span>{{ it.code }} {{ it.name }}</span><b class="minus">{{ money(Math.abs(it.amount)) }}</b>
          </div>
          <div v-if="!deductItems.length" class="slip-line muted">本月无代扣</div>
        </div>
      </div>

      <div class="slip-total">
        <div><span>应发合计</span><b>{{ money(slip.gross) }}</b></div>
        <div><span>代扣合计</span><b>{{ money(slip.social + slip.tax + (slip.other || 0)) }}</b></div>
        <div class="net"><span>实发合计</span><b>{{ money(slip.net) }}</b></div>
      </div>

      <div class="slip-foot">
        说明：工资条数据来源于工资核算与代发批次，个人对金额有疑问请在 30 日内向财务处工资岗提出复核。
        <span v-if="auth.can('payroll.appeal')" class="payroll-link" @click="openAppeal">在线提交异议</span>
      </div>
    </div>

    <el-empty v-else description="本月暂无工资条数据" />

    <div class="panel" v-if="all.length > 1">
      <div class="panel-head"><h2>历史工资条</h2><span class="panel-hint">共 {{ all.length }} 个月</span></div>
      <el-table :data="all" size="small" stripe>
        <el-table-column label="月份" width="100">
          <template #default="{ row }">{{ label(row.month) }}</template>
        </el-table-column>
        <el-table-column prop="batch" v-if="!isNarrow" label="代发批次" width="125" />
        <el-table-column label="应发" width="105" align="right">
          <template #default="{ row }">{{ money(row.gross) }}</template>
        </el-table-column>
        <el-table-column label="代扣" width="100" align="right">
          <template #default="{ row }">{{ money(row.social + row.tax + (row.other || 0)) }}</template>
        </el-table-column>
        <el-table-column label="实发" width="105" align="right">
          <template #default="{ row }">{{ money(row.net) }}</template>
        </el-table-column>
        <el-table-column prop="paidAt" label="发放日期" width="110" />
        <el-table-column label="操作" width="75" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="month = row.month; renderCurrent()">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="appealVisible" title="提交工资异议" width="500px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="工资月份">
          <el-input v-model="appealForm.payMonth" disabled />
        </el-form-item>
        <el-form-item label="异议原因">
          <el-input v-model="appealForm.reason" type="textarea" :rows="4" maxlength="100" show-word-limit
                    placeholder="请说明具体项目与认为正确的金额" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">提交后由财务处工资岗复核，回复会记录在工资异议台账。</p>
      <template #footer>
        <el-button @click="appealVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="submitAppeal">提交</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { payslipApi, payrollApi } from '../api'
import { auth } from '../store/auth'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const all = ref([])
const month = ref('')
const slip = ref(null)
const appealVisible = ref(false)
const busy = ref(false)
const appealForm = reactive({ payMonth: '', reason: '' })

const months = computed(() => all.value.map((s) => s.month))
const earnItems = computed(() => (slip.value?.items || []).filter((i) => Number(i.amount) > 0))
const deductItems = computed(() => (slip.value?.items || []).filter((i) => Number(i.amount) < 0))

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const label = (m) => `${String(m).slice(0, 4)} 年 ${String(m).slice(4)} 月`

async function load() {
  try {
    all.value = await payslipApi.list()
    if (!all.value.length) {
      slip.value = null
      return
    }
    months.value.includes(month.value) || (month.value = months.value[0])
    renderCurrent()
  } catch (e) {
    ElMessage.error(e.message || '工资条加载失败')
  }
}

function renderCurrent() {
  slip.value = all.value.find((s) => s.month === month.value) || null
}

function printSlip() {
  ElMessage.info(`打印任务：${label(month.value)} 工资条，将调用打印中心模板（U2.6）`)
}

function openAppeal() {
  appealForm.payMonth = month.value
  appealForm.reason = ''
  appealVisible.value = true
}

async function submitAppeal() {
  if (!appealForm.reason.trim()) {
    ElMessage.warning('请填写异议原因')
    return
  }
  busy.value = true
  try {
    await payrollApi.createAppeal({ payMonth: appealForm.payMonth, reason: appealForm.reason })
    appealVisible.value = false
    ElMessage.success('异议已提交，财务复核后会记录回复')
  } catch (e) {
    ElMessage.error(e.message || '异议提交失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.payroll-link { margin-left: 8px; color: #2563eb; cursor: pointer; }
.payroll-tip { margin: 0 0 8px; color: #64748b; font-size: 12px; line-height: 1.7; }
</style>
