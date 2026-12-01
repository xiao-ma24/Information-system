<template>
  <div class="page demo-page">
    <div class="page-head">
      <div>
        <h1>测试数据</h1>
        <p class="page-sub">一键增加演示学生和账单，也可逐条修改金额、状态、截止日，或直接删除；适合答辩前快速扩充数据。</p>
      </div>
      <div class="head-actions">
        <el-select v-model="studentCount" size="small" style="width: 100px">
          <el-option v-for="n in [3, 5, 8, 10]" :key="n" :label="`${n} 名学生`" :value="n" />
        </el-select>
        <el-select v-model="billsPerStudent" size="small" style="width: 100px">
          <el-option v-for="n in [1, 2, 3, 4]" :key="n" :label="`${n} 笔/人`" :value="n" />
        </el-select>
        <el-button size="small" type="primary" :loading="generating" @click="generate">生成测试数据</el-button>
        <el-button size="small" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="card-grid demo-cards">
      <div class="stat-card">
        <div class="stat-label">学生账号</div>
        <div class="stat-value">{{ summary.students ?? '—' }}<span class="unit">人</span></div>
        <div class="stat-hint">含种子学生与演示学生</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">收费账单</div>
        <div class="stat-value">{{ summary.bills ?? '—' }}<span class="unit">笔</span></div>
        <div class="stat-hint">待缴 {{ summary.unpaidBills ?? 0 }} 笔</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">到账流水</div>
        <div class="stat-value">{{ summary.payments ?? '—' }}<span class="unit">条</span></div>
        <div class="stat-hint">缴费后可核销</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">预算账号</div>
        <div class="stat-value">{{ summary.accounts ?? '—' }}<span class="unit">个</span></div>
        <div class="stat-hint">报销与预算演示</div>
      </div>
    </div>

    <el-alert class="demo-tip" type="info" :closable="false" show-icon
              title="演示学生账号统一以 demo 开头，密码 123456；删除学生时只允许删除这类账号，不会误删种子学生。" />

    <div class="panel">
      <div class="panel-head">
        <div>
          <h2>演示学生</h2>
          <div class="panel-hint">只列出批量生成的学生，可单独删除；删除时会同步清理其账单和缴费流水</div>
        </div>
        <span class="muted">{{ students.length }} 人</span>
      </div>
      <el-table v-loading="loading" :data="students" size="small" stripe empty-text="还没有批量生成的演示学生">
        <el-table-column prop="username" label="登录账号" width="110">
          <template #default="{ row }"><span class="mono">{{ row.username }}</span></template>
        </el-table-column>
        <el-table-column prop="no" label="学号" width="120">
          <template #default="{ row }"><span class="mono">{{ row.no }}</span></template>
        </el-table-column>
        <el-table-column prop="name" label="姓名" width="110" />
        <el-table-column prop="dept" label="学院" min-width="130" />
        <el-table-column prop="billCount" label="账单" width="75" align="center" />
        <el-table-column prop="unpaidCount" label="未缴" width="75" align="center">
          <template #default="{ row }">
            <span :class="row.unpaidCount > 0 ? 'warn-text' : 'muted'">{{ row.unpaidCount }}</span>
          </template>
        </el-table-column>
        <el-table-column label="欠费金额" width="115" align="right">
          <template #default="{ row }">{{ money(row.unpaidAmount) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" @click="removeStudent(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel">
      <div class="panel-head">
        <div>
          <h2>账单数据</h2>
          <div class="panel-hint">直接编辑收费项目、所属期、金额、状态和截止日；待缴账单会进入未缴费名单</div>
        </div>
        <span class="muted">共 {{ bills.length }} 笔</span>
      </div>
      <el-table v-loading="loading" :data="bills" size="small" stripe max-height="520">
        <el-table-column prop="id" label="账单号" width="130">
          <template #default="{ row }"><span class="mono">{{ row.id }}</span></template>
        </el-table-column>
        <el-table-column prop="item" label="收费项目" min-width="190" show-overflow-tooltip />
        <el-table-column prop="period" label="所属期" width="95" />
        <el-table-column label="金额" width="105" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === '已缴' ? 'success' : 'warning'" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="due" label="截止日" width="110" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeBill(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="editVisible" title="编辑测试账单" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" label-width="90px">
        <el-form-item label="账单号"><el-input :model-value="form.id" disabled /></el-form-item>
        <el-form-item label="收费项目">
          <el-input v-model="form.item" placeholder="如：学费（演示）" />
        </el-form-item>
        <el-form-item label="所属期"><el-input v-model="form.period" placeholder="如 2026-2027" /></el-form-item>
        <el-form-item label="金额">
          <el-input-number v-model="form.amount" :min="0.01" :precision="2" style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio label="待缴">待缴</el-radio>
            <el-radio label="已缴">已缴</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="截止日">
          <el-date-picker v-model="form.due" type="date" value-format="YYYY-MM-DD" style="width: 180px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { demoApi } from '../api'

const loading = ref(false)
const generating = ref(false)
const saving = ref(false)
const summary = ref({})
const students = ref([])
const bills = ref([])
const studentCount = ref(5)
const billsPerStudent = ref(3)
const editVisible = ref(false)
const form = reactive({ id: '', item: '', period: '', amount: 0, status: '待缴', due: '' })

const money = (value) => `¥${Number(value || 0).toFixed(2)}`

async function load() {
  loading.value = true
  try {
    const [s, st, b] = await Promise.all([demoApi.summary(), demoApi.students(), demoApi.bills()])
    summary.value = s
    students.value = st
    bills.value = b
  } catch (e) {
    ElMessage.error(e.message || '测试数据加载失败')
  } finally {
    loading.value = false
  }
}

async function generate() {
  generating.value = true
  try {
    const result = await demoApi.generate(studentCount.value, billsPerStudent.value)
    summary.value = result
    ElMessage.success(`已生成 ${studentCount.value} 名学生、${studentCount.value * billsPerStudent.value} 笔账单`)
    await load()
  } catch (e) {
    ElMessage.error(e.message || '生成失败')
  } finally {
    generating.value = false
  }
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    item: row.item,
    period: row.period,
    amount: Number(row.amount),
    status: row.status,
    due: row.due || ''
  })
  editVisible.value = true
}

async function saveEdit() {
  saving.value = true
  try {
    await demoApi.updateBill(form.id, {
      item: form.item,
      period: form.period,
      amount: form.amount,
      status: form.status,
      due: form.due,
      payNo: null
    })
    editVisible.value = false
    ElMessage.success('账单已更新')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function removeBill(row) {
  try {
    await ElMessageBox.confirm(`确认删除账单 ${row.id}（${row.item}）？该操作会同步清理关联缴费流水。`, '删除测试数据', { type: 'warning' })
    await demoApi.deleteBill(row.id)
    ElMessage.success('账单已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除失败')
  }
}

async function removeStudent(row) {
  try {
    await ElMessageBox.confirm(`确认删除演示学生 ${row.name}（${row.username}）及其全部账单？`, '删除演示学生', { type: 'warning' })
    await demoApi.deleteStudent(row.username)
    ElMessage.success('演示学生已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.demo-page { max-width: 1400px; }
.demo-cards .stat-value { font-size: 24px; }
.unit { font-size: 12px; color: var(--muted); margin-left: 3px; font-weight: 400; }
.mono { font-family: Consolas, monospace; font-size: 12px; }
.warn-text { color: #b45309; font-weight: 600; }
.demo-tip { margin-bottom: 16px; }
@media (max-width: 760px) {
  .head-actions { flex-wrap: wrap; justify-content: flex-end; }
}
</style>
