<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>工资规则</h1>
        <p class="page-sub">
          维护工资项目、社保公积金费率、个税级距与教职工薪资标准；试算时按生效日期取最新标准。
        </p>
      </div>
      <div class="head-actions">
        <el-button @click="load">刷新</el-button>
      </div>
    </header>

    <el-tabs v-model="tab" class="panel payroll-tabs">
      <el-tab-pane label="工资项目" name="items">
        <div class="panel-head">
          <h2>工资项目定义</h2>
          <span class="panel-hint">项目方向与计税标记由数据库配置，修改后需重新试算</span>
        </div>
        <el-table :data="items" size="small" stripe>
          <el-table-column prop="code" label="编码" width="70" />
          <el-table-column prop="name" label="项目" width="140" />
          <el-table-column prop="direction" label="方向" width="100" />
          <el-table-column prop="calcType" label="计算方式" width="120" />
          <el-table-column label="计税" width="80" align="center">
            <template #default="{ row }">{{ row.taxable ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="社保基数" width="100" align="center">
            <template #default="{ row }">{{ row.socialBase ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="sortNo" label="排序" width="70" align="center" />
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="费率与个税" name="rate">
        <div class="panel-head">
          <h2>社保、公积金与个税参数</h2>
          <span class="panel-hint">比例填写小数，如 0.08 表示 8%</span>
        </div>
        <el-form label-position="top" class="payroll-form-grid">
          <el-form-item label="生效日期">
            <el-input v-model="rateForm.effectiveFrom" placeholder="yyyy-MM-dd" />
          </el-form-item>
          <el-form-item label="养老个人比例">
            <el-input-number v-model="rateForm.pensionRate" :min="0" :max="1" :step="0.001" :precision="4" />
          </el-form-item>
          <el-form-item label="医疗个人比例">
            <el-input-number v-model="rateForm.medicalRate" :min="0" :max="1" :step="0.001" :precision="4" />
          </el-form-item>
          <el-form-item label="失业个人比例">
            <el-input-number v-model="rateForm.unemploymentRate" :min="0" :max="1" :step="0.001" :precision="4" />
          </el-form-item>
          <el-form-item label="公积金个人比例">
            <el-input-number v-model="rateForm.housingRate" :min="0" :max="1" :step="0.001" :precision="4" />
          </el-form-item>
          <el-form-item label="个税起征点">
            <el-input-number v-model="rateForm.taxThreshold" :min="0" :step="100" :precision="2" />
          </el-form-item>
          <el-form-item label="月计薪天数">
            <el-input-number v-model="rateForm.workDays" :min="1" :step="0.25" :precision="2" />
          </el-form-item>
          <el-form-item label="社保基数下限">
            <el-input-number v-model="rateForm.socialMin" :min="0" :step="100" :precision="2" />
          </el-form-item>
          <el-form-item label="社保基数上限">
            <el-input-number v-model="rateForm.socialMax" :min="0" :step="100" :precision="2" />
          </el-form-item>
          <el-form-item label="公积金基数下限">
            <el-input-number v-model="rateForm.housingMin" :min="0" :step="100" :precision="2" />
          </el-form-item>
          <el-form-item label="公积金基数上限">
            <el-input-number v-model="rateForm.housingMax" :min="0" :step="100" :precision="2" />
          </el-form-item>
        </el-form>
        <div class="payroll-actions">
          <el-button type="primary" :loading="busy" @click="saveRate">保存费率</el-button>
        </div>

        <div class="panel-head payroll-subhead">
          <h2>个税级距</h2>
          <span class="panel-hint">月度简化累进，税率表只读</span>
        </div>
        <el-table :data="brackets" size="small" stripe>
          <el-table-column label="应纳税所得额上限" width="180" align="right">
            <template #default="{ row }">{{ money(row.upperLimit) }}</template>
          </el-table-column>
          <el-table-column label="税率" width="100" align="right">
            <template #default="{ row }">{{ (Number(row.rate) * 100).toFixed(1) }}%</template>
          </el-table-column>
          <el-table-column label="速算扣除数" align="right">
            <template #default="{ row }">{{ money(row.quickDeduction) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="薪资标准" name="standards">
        <div class="panel-head">
          <h2>教职工薪资标准</h2>
          <span class="panel-hint">按工号维护，试算时取生效日期最新的一条；可按十级标准一键套用</span>
          <el-button type="primary" size="small" @click="openStandard()">新增标准</el-button>
        </div>
        <el-table :data="standards" size="small" stripe empty-text="暂无薪资标准">
          <el-table-column prop="username" label="账号" width="90" />
          <el-table-column prop="name" label="姓名" width="90" />
          <el-table-column v-if="!isNarrow" prop="dept" label="部门" width="100" />
          <el-table-column label="等级" width="90">
            <template #default="{ row }">
              <el-tag size="small" effect="plain" type="info">{{ gradeName(row.gradeLevel) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="基本工资" width="100" align="right">
            <template #default="{ row }">{{ money(row.baseSalary) }}</template>
          </el-table-column>
          <el-table-column label="岗位工资" width="100" align="right">
            <template #default="{ row }">{{ money(row.postSalary) }}</template>
          </el-table-column>
          <el-table-column v-if="!isNarrow" label="绩效基数" width="100" align="right">
            <template #default="{ row }">{{ money(row.performanceBase) }}</template>
          </el-table-column>
          <el-table-column label="课时单价" width="100" align="right">
            <template #default="{ row }">{{ money(row.hourlyRate) }}</template>
          </el-table-column>
          <el-table-column label="社保基数" width="100" align="right">
            <template #default="{ row }">{{ money(row.socialBase) }}</template>
          </el-table-column>
          <el-table-column v-if="!isNarrow" prop="effectiveFrom" label="生效日期" width="110" />
          <el-table-column v-if="!isNarrow" label="状态" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === '有效' ? 'success' : 'info'" effect="plain">{{ row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openStandard(row)">编辑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="十级工资标准" name="grades">
        <div class="panel-head">
          <h2>十级工资标准</h2>
          <span class="panel-hint">1—10 级标准值；人员薪资标准可套用等级后再按个人情况微调</span>
        </div>
        <el-table :data="grades" size="small" stripe empty-text="暂无等级标准" class="grade-table">
          <el-table-column label="等级" width="64">
            <template #default="{ row }">
              <span class="grade-chip" :class="`g${row.gradeLevel}`">{{ row.gradeName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="基本工资" width="74" align="right">
            <template #default="{ row }">{{ money(row.baseSalary) }}</template>
          </el-table-column>
          <el-table-column label="岗位工资" width="74" align="right">
            <template #default="{ row }">{{ money(row.postSalary) }}</template>
          </el-table-column>
          <el-table-column label="薪级工资" width="74" align="right">
            <template #default="{ row }">{{ money(row.gradeSalary) }}</template>
          </el-table-column>
          <el-table-column label="绩效基数" width="74" align="right">
            <template #default="{ row }">{{ money(row.performanceBase) }}</template>
          </el-table-column>
          <el-table-column label="课时单价" width="74" align="right">
            <template #default="{ row }">{{ money(row.hourlyRate) }}</template>
          </el-table-column>
          <el-table-column label="职称系数" width="64" align="right">
            <template #default="{ row }">{{ Number(row.titleCoef || 0).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="津贴" width="64" align="right">
            <template #default="{ row }">{{ money(row.allowance) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="54" align="center">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openGrade(row)">编辑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="stdVisible" title="薪资标准" width="760px" destroy-on-close>
      <el-form label-position="top" class="payroll-form-grid">
        <el-form-item label="账号">
          <el-input v-model="stdForm.username" placeholder="如 t001" :disabled="stdForm.id !== null" />
        </el-form-item>
        <el-form-item label="工资等级">
          <div class="grade-select-row">
            <el-select v-model="stdForm.gradeLevel" style="width: 130px" @change="applyGrade">
              <el-option v-for="g in grades" :key="g.gradeLevel" :label="g.gradeName" :value="g.gradeLevel" />
            </el-select>
            <el-button size="small" plain @click="applyGrade(stdForm.gradeLevel)">套用标准</el-button>
          </div>
        </el-form-item>
        <el-form-item label="生效日期">
          <el-input v-model="stdForm.effectiveFrom" placeholder="yyyy-MM-dd" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="stdForm.status" style="width: 100%">
            <el-option label="有效" value="有效" />
            <el-option label="停用" value="停用" />
          </el-select>
        </el-form-item>
        <el-form-item label="基本工资">
          <el-input-number v-model="stdForm.baseSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="岗位工资">
          <el-input-number v-model="stdForm.postSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="薪级工资">
          <el-input-number v-model="stdForm.gradeSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="绩效基数">
          <el-input-number v-model="stdForm.performanceBase" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="课时单价">
          <el-input-number v-model="stdForm.hourlyRate" :min="0" :step="10" :precision="2" />
        </el-form-item>
        <el-form-item label="职称系数">
          <el-input-number v-model="stdForm.titleCoef" :min="0" :max="3" :step="0.1" :precision="2" />
        </el-form-item>
        <el-form-item label="津贴补贴">
          <el-input-number v-model="stdForm.allowance" :min="0" :step="50" :precision="2" />
        </el-form-item>
        <el-form-item label="社保基数">
          <el-input-number v-model="stdForm.socialBase" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="公积金基数">
          <el-input-number v-model="stdForm.housingBase" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="专项附加扣除">
          <el-input-number v-model="stdForm.specialDeduction" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="银行卡号">
          <el-input v-model="stdForm.bankAccount" maxlength="32" placeholder="用于银行代发文件" />
        </el-form-item>
      </el-form>
      <p class="payroll-tip">社保/公积金基数填 0 时按基本工资 + 岗位工资 + 薪级工资计算，再受上下限约束。</p>
      <template #footer>
        <el-button @click="stdVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="saveStandard">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="gradeVisible" title="十级工资标准" width="660px" destroy-on-close>
      <el-form label-position="top" class="payroll-form-grid">
        <el-form-item label="等级">
          <el-input :model-value="gradeForm.gradeName" disabled />
        </el-form-item>
        <el-form-item label="基本工资">
          <el-input-number v-model="gradeForm.baseSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="岗位工资">
          <el-input-number v-model="gradeForm.postSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="薪级工资">
          <el-input-number v-model="gradeForm.gradeSalary" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="绩效基数">
          <el-input-number v-model="gradeForm.performanceBase" :min="0" :step="100" :precision="2" />
        </el-form-item>
        <el-form-item label="课时单价">
          <el-input-number v-model="gradeForm.hourlyRate" :min="0" :step="10" :precision="2" />
        </el-form-item>
        <el-form-item label="职称系数">
          <el-input-number v-model="gradeForm.titleCoef" :min="0" :max="3" :step="0.1" :precision="2" />
        </el-form-item>
        <el-form-item label="津贴补贴">
          <el-input-number v-model="gradeForm.allowance" :min="0" :step="50" :precision="2" />
        </el-form-item>
        <el-form-item label="生效日期">
          <el-input v-model="gradeForm.effectiveFrom" placeholder="yyyy-MM-dd" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="gradeForm.status" style="width: 100%">
            <el-option label="有效" value="有效" />
            <el-option label="停用" value="停用" />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="payroll-tip">保存等级标准只影响之后新套用的人员标准，不会自动改写已有薪资标准。</p>
      <template #footer>
        <el-button @click="gradeVisible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="saveGrade">保存等级标准</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { payrollApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const tab = ref('items')
const loading = ref(false)
const busy = ref(false)
const items = ref([])
const brackets = ref([])
const standards = ref([])
const grades = ref([])
const stdVisible = ref(false)
const gradeVisible = ref(false)

const rateForm = reactive({
  effectiveFrom: '',
  pensionRate: 0.08,
  medicalRate: 0.02,
  unemploymentRate: 0.005,
  housingRate: 0.12,
  taxThreshold: 5000,
  socialMin: 4000,
  socialMax: 30000,
  housingMin: 4000,
  housingMax: 30000,
  workDays: 21.75
})

const stdForm = reactive({
  id: null,
  username: '',
  gradeLevel: 1,
  effectiveFrom: today(),
  status: '有效',
  baseSalary: 0,
  postSalary: 0,
  gradeSalary: 0,
  performanceBase: 0,
  hourlyRate: 0,
  titleCoef: 1,
  allowance: 0,
  socialBase: 0,
  housingBase: 0,
  specialDeduction: 0,
  bankAccount: ''
})

const gradeForm = reactive({
  gradeLevel: 1,
  gradeName: '',
  baseSalary: 0,
  postSalary: 0,
  gradeSalary: 0,
  performanceBase: 0,
  hourlyRate: 0,
  titleCoef: 1,
  allowance: 0,
  effectiveFrom: today(),
  status: '有效'
})

const money = (n) => '¥' + Number(n || 0).toFixed(2)

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

async function load() {
  loading.value = true
  try {
    const [itemRows, rateData, stdRows, gradeRows] = await Promise.all([
      payrollApi.items(),
      payrollApi.rate(),
      payrollApi.standards(),
      payrollApi.grades()
    ])
    items.value = itemRows || []
    brackets.value = rateData?.brackets || []
    Object.assign(rateForm, rateData?.rate || {})
    standards.value = stdRows || []
    grades.value = gradeRows || []
  } catch (e) {
    ElMessage.error(e.message || '工资规则加载失败')
  } finally {
    loading.value = false
  }
}

async function saveRate() {
  busy.value = true
  try {
    await payrollApi.saveRate({ ...rateForm })
    ElMessage.success('费率已保存')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '费率保存失败')
  } finally {
    busy.value = false
  }
}

function openStandard(row) {
  if (row) {
    Object.assign(stdForm, { ...row, id: row.username, gradeLevel: row.gradeLevel || 1 })
  } else {
    Object.assign(stdForm, {
      id: null,
      username: '',
      gradeLevel: 1,
      effectiveFrom: today(),
      status: '有效',
      baseSalary: 0,
      postSalary: 0,
      gradeSalary: 0,
      performanceBase: 0,
      hourlyRate: 0,
      titleCoef: 1,
      allowance: 0,
      socialBase: 0,
      housingBase: 0,
      specialDeduction: 0,
      bankAccount: ''
    })
  }
  stdVisible.value = true
}

function gradeName(level) {
  return grades.value.find((g) => Number(g.gradeLevel) === Number(level))?.gradeName || '未定级'
}

function applyGrade(level) {
  const grade = grades.value.find((g) => Number(g.gradeLevel) === Number(level))
  if (!grade) return
  Object.assign(stdForm, {
    gradeLevel: grade.gradeLevel,
    baseSalary: Number(grade.baseSalary),
    postSalary: Number(grade.postSalary),
    gradeSalary: Number(grade.gradeSalary),
    performanceBase: Number(grade.performanceBase),
    hourlyRate: Number(grade.hourlyRate),
    titleCoef: Number(grade.titleCoef),
    allowance: Number(grade.allowance)
  })
  ElMessage.success(`已套用${grade.gradeName}标准，可按个人情况继续微调`)
}

function openGrade(row) {
  Object.assign(gradeForm, {
    ...row,
    baseSalary: Number(row.baseSalary),
    postSalary: Number(row.postSalary),
    gradeSalary: Number(row.gradeSalary),
    performanceBase: Number(row.performanceBase),
    hourlyRate: Number(row.hourlyRate),
    titleCoef: Number(row.titleCoef),
    allowance: Number(row.allowance)
  })
  gradeVisible.value = true
}

async function saveGrade() {
  busy.value = true
  try {
    await payrollApi.saveGrade(gradeForm.gradeLevel, { ...gradeForm })
    gradeVisible.value = false
    ElMessage.success('十级工资标准已保存')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '等级标准保存失败')
  } finally {
    busy.value = false
  }
}

async function saveStandard() {
  if (!stdForm.username.trim()) {
    ElMessage.warning('请填写账号')
    return
  }
  busy.value = true
  try {
    const payload = {
      username: stdForm.username,
      gradeLevel: stdForm.gradeLevel,
      effectiveFrom: stdForm.effectiveFrom,
      status: stdForm.status,
      baseSalary: stdForm.baseSalary,
      postSalary: stdForm.postSalary,
      gradeSalary: stdForm.gradeSalary,
      performanceBase: stdForm.performanceBase,
      hourlyRate: stdForm.hourlyRate,
      titleCoef: stdForm.titleCoef,
      allowance: stdForm.allowance,
      socialBase: stdForm.socialBase,
      housingBase: stdForm.housingBase,
      specialDeduction: stdForm.specialDeduction,
      bankAccount: stdForm.bankAccount
    }
    await payrollApi.saveStandard(payload)
    stdVisible.value = false
    ElMessage.success('薪资标准已保存')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '薪资标准保存失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.payroll-tabs { padding: 18px 20px 20px; }
.payroll-form-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 2px 18px; }
.payroll-form-grid :deep(.el-input-number) { width: 100%; }
.payroll-actions { display: flex; justify-content: flex-end; margin: 4px 0 18px; }
.payroll-subhead { margin-top: 8px; }
.payroll-tip { margin: 0; color: #64748b; font-size: 12px; line-height: 1.7; }
.grade-select-row { display: flex; align-items: center; gap: 8px; width: 100%; }
.grade-chip {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
  color: #1f6fb2;
  background: #e8f1fa;
}
.grade-chip.g9, .grade-chip.g10 { color: #9a5b00; background: #fff3db; }
.grade-chip.g1, .grade-chip.g2 { color: #64748b; background: #f1f5f9; }
</style>
