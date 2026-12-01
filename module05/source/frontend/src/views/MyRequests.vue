<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>我的单据</h1>
        <p class="page-sub">报销单与奖助申请的自助填报、提交、进度跟踪与撤回；审核与制单由财务岗完成。</p>
      </div>
      <el-button type="primary" @click="openCreate">新建单据</el-button>
    </header>

    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="query.type" placeholder="单据类型" clearable style="width: 150px" @change="load">
          <el-option label="报销单" value="01" />
          <el-option label="奖助申请" value="02" />
        </el-select>
        <el-select v-model="query.status" placeholder="单据状态" clearable style="width: 160px" @change="load">
          <el-option v-for="s in STATUS" :key="s" :label="s" :value="s" />
        </el-select>
        <el-button @click="load">刷新</el-button>
        <span class="filter-hint">共 {{ rows.length }} 张</span>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="还没有单据，点击右上角新建">
        <el-table-column prop="id" label="单据编号" width="155" class-name="doc-id" />
        <el-table-column label="类型" width="85">
          <template #default="{ row }">{{ row.type === '02' ? '奖助申请' : '报销单' }}</template>
        </el-table-column>
        <el-table-column prop="summary" label="事由 / 项目" min-width="100" show-overflow-tooltip />
        <el-table-column v-if="!isNarrow" prop="dept" label="部门" width="120" />
        <el-table-column label="金额" width="100" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="createdAt" label="创建时间" width="145" />
        <el-table-column label="操作" width="120" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="showDetail(row)">详情</el-button>
            <el-button v-if="row.status === '草稿'" link type="primary" size="small" @click="submitDoc(row)">提交</el-button>
            <el-button v-if="['草稿', '待签批'].includes(row.status)" link type="danger" size="small" @click="withdraw(row)">撤回</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新建单据：主表 + 明细 + 校验提示 + 五键 -->
    <el-dialog v-model="createVisible" title="新建单据" width="780px" destroy-on-close top="6vh">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="doc-form">
        <el-form-item label="单据类型">
          <el-radio-group v-model="form.type">
            <el-radio label="01">报销单</el-radio>
            <el-radio label="02">奖助申请</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="部门" prop="dept">
              <el-input v-model="form.dept" placeholder="如 计算机学院" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="金额" prop="amount">
              <el-input-number v-model="form.amount" :min="0" :max="50000" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="事由 / 项目" prop="summary">
          <el-input v-model="form.summary" maxlength="60" show-word-limit placeholder="简要说明用途" />
        </el-form-item>

        <template v-if="form.type === '01'">
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="预算账号" prop="account">
                <el-input v-model="form.account" placeholder="16 位，YS 开头" maxlength="16" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="入库单号" prop="inboundNo">
                <el-input v-model="form.inboundNo" placeholder="物资采购必填" maxlength="16" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="发票号码" prop="invoiceNo">
                <el-input v-model="form.invoiceNo" placeholder="8 位数字" maxlength="8" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="物资入库金额">
                <el-input-number v-model="form.assetAmount" :min="0" :precision="2" :controls="false" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>
        </template>

        <el-form-item label="费用明细">
          <div class="detail-wrap">
            <el-table :data="form.items" size="small" border>
              <el-table-column label="费用科目" width="180">
                <template #default="{ row }">
                  <el-input v-model="row.subject" placeholder="如 材料费" />
                </template>
              </el-table-column>
              <el-table-column label="摘要" min-width="200">
                <template #default="{ row }">
                  <el-input v-model="row.note" placeholder="明细说明" />
                </template>
              </el-table-column>
              <el-table-column label="金额" width="140">
                <template #default="{ row }">
                  <el-input-number v-model="row.amount" :min="0" :precision="2" :controls="false" size="small" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column width="60" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" size="small" @click="form.items.splice($index, 1)">删</el-button>
                </template>
              </el-table-column>
            </el-table>
            <div class="detail-foot">
              <el-button size="small" @click="addItem">增行</el-button>
              <span>明细合计 {{ money(itemTotal) }}　主表金额 {{ money(form.amount) }}</span>
            </div>
          </div>
        </el-form-item>
      </el-form>

      <div class="check-list">
        <div class="check-title">提交前校验（对应设计报告七类校验中的六类，服务端复核）</div>
        <div v-for="c in checks" :key="c.name" class="check-row">
          <span class="check-dot" :class="c.ok ? 'ok' : 'no'" />
          <span class="check-name">{{ c.name }}</span>
          <span class="check-msg">{{ c.msg }}</span>
        </div>
      </div>

      <template #footer>
        <div class="five-keys">
          <el-button @click="saveDraft">保存</el-button>
          <el-button type="primary" :disabled="!allOk" @click="saveAndSubmit">提交</el-button>
          <el-tooltip content="审核由财务审核岗在审核页完成，制单人与审核人不得为同一人">
            <span><el-button disabled>审核</el-button></span>
          </el-tooltip>
          <el-button @click="printDoc">打印</el-button>
          <el-button @click="createVisible = false">退出</el-button>
        </div>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="单据详情" size="520px">
      <div v-if="detail" class="detail-body">
        <div class="detail-head">
          <div class="detail-id">{{ detail.id }}</div>
          <el-tag :type="statusType(detail.status)" effect="plain">{{ detail.status }}</el-tag>
        </div>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="类型">{{ detail.type === '02' ? '奖助申请' : '报销单' }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ detail.applicant }}（{{ detail.applicantNo }}）</el-descriptions-item>
          <el-descriptions-item label="部门">{{ detail.dept || '—' }}</el-descriptions-item>
          <el-descriptions-item label="事由 / 项目">{{ detail.summary }}</el-descriptions-item>
          <el-descriptions-item label="金额">{{ money(detail.amount) }}</el-descriptions-item>
          <el-descriptions-item label="预算账号">{{ detail.account || '—' }}</el-descriptions-item>
          <el-descriptions-item label="入库单号">{{ detail.inboundNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="发票号码">{{ detail.invoiceNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="物资入库金额">{{ detail.assetAmount != null ? money(detail.assetAmount) : '—' }}</el-descriptions-item>
        </el-descriptions>
        <h3 class="detail-sub">流转记录</h3>
        <el-timeline>
          <el-timeline-item v-for="(h, i) in detail.history" :key="i" :timestamp="h.time" placement="top">
            <b>{{ h.node }}</b>　{{ h.by }}
            <div v-if="h.opinion" class="detail-opinion">意见：{{ h.opinion }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </el-drawer>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { docApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const route = useRoute()

const STATUS = ['草稿', '待签批', '待审核', '待制单', '待付款', '已付款', '已退回', '已作废']
const loading = ref(false)
const rows = ref([])
const query = reactive({ type: '', status: '' })
const createVisible = ref(false)
const detailVisible = ref(false)
const detail = ref(null)
const formRef = ref(null)

const blank = () => ({
  type: '01',
  dept: '',
  summary: '',
  amount: 0,
  account: '',
  inboundNo: '',
  invoiceNo: '',
  assetAmount: 0,
  items: [{ subject: '', note: '', amount: 0 }]
})

const form = reactive(blank())

const rules = {
  dept: [{ required: true, message: '请填写部门', trigger: 'blur' }],
  summary: [{ required: true, message: '请填写事由', trigger: 'blur' }],
  amount: [{ required: true, message: '请填写金额', trigger: 'change' }],
  account: [
    {
      validator: (r, v, cb) => {
        if (form.type === '02') return cb()
        if (!/^YS\d{14}$/.test(v || '')) return cb(new Error('预算账号为 16 位、YS 开头'))
        cb()
      },
      trigger: 'blur'
    }
  ],
  invoiceNo: [
    {
      validator: (r, v, cb) => {
        if (form.type === '02' || !v) return cb()
        if (!/^\d{8}$/.test(v)) return cb(new Error('发票号码为 8 位数字'))
        cb()
      },
      trigger: 'blur'
    }
  ]
}

const money = (n) => '¥' + Number(n || 0).toFixed(2)
const itemTotal = computed(() => form.items.reduce((s, i) => s + Number(i.amount || 0), 0))
const allOk = computed(() => checks.value.every((c) => c.ok))

const checks = computed(() => {
  const list = []
  list.push({
    name: '类型校验',
    ok: Number(form.amount) > 0 && Number.isFinite(Number(form.amount)),
    msg: Number(form.amount) > 0 ? '金额为有效数值' : '金额必须大于 0'
  })
  list.push({
    name: '格式校验',
    ok: form.type === '02' || (/^YS\d{14}$/.test(form.account) && (!form.invoiceNo || /^\d{8}$/.test(form.invoiceNo))),
    msg: form.type === '02' ? '奖助申请无需预算账号' : '预算账号 16 位、发票号 8 位数字'
  })
  list.push({
    name: '界限校验',
    ok: Number(form.amount) <= 50000,
    msg: Number(form.amount) <= 50000 ? '单笔不超过 5 万元' : '单笔超过 5 万元需分管领导审批'
  })
  list.push({
    name: '记录个数校验',
    ok: form.items.length >= 1 && form.items.length <= 20 && form.items.every((i) => i.subject && Number(i.amount) > 0),
    msg: form.items.length < 1 ? '至少 1 条明细' : form.items.length > 20 ? '最多 20 条明细' : '明细须填科目与金额'
  })
  list.push({
    name: '平衡校验',
    ok: Math.abs(itemTotal.value - Number(form.amount)) < 0.005,
    msg: Math.abs(itemTotal.value - Number(form.amount)) < 0.005 ? '明细合计与主表金额一致' : `明细合计 ${money(itemTotal.value)} ≠ 主表 ${money(form.amount)}`
  })
  list.push({
    name: '入库单校验',
    ok: form.type === '02' || (!!form.inboundNo && (!form.assetAmount || Number(form.amount) <= Number(form.assetAmount))),
    msg:
      form.type === '02'
        ? '奖助申请不涉及物资入库'
        : !form.inboundNo
          ? '物资采购须填入库单号'
          : Number(form.assetAmount) && Number(form.amount) > Number(form.assetAmount)
            ? '报销金额不得超过入库金额'
            : '入库单号已填，金额未超入库额'
  })
  return list
})

function statusType(s) {
  return { 草稿: 'info', 待签批: 'warning', 待审核: 'warning', 待制单: 'primary', 待付款: 'primary', 已付款: 'success', 已退回: 'danger', 已作废: 'info' }[s] || 'info'
}

async function load() {
  loading.value = true
  try {
    rows.value = await docApi.list(query)
  } catch (e) {
    ElMessage.error(e.message || '单据加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, blank())
  createVisible.value = true
}

function addItem() {
  if (form.items.length >= 20) return ElMessage.warning('最多 20 条明细')
  form.items.push({ subject: '', note: '', amount: 0 })
}

async function create(submit) {
  try {
    await formRef.value.validate()
  } catch {
    return null
  }
  if (submit && !allOk.value) {
    ElMessage.warning('校验未全部通过，不能提交')
    return null
  }
  try {
    return await docApi.create({ ...form })
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
    return null
  }
}

async function saveDraft() {
  const doc = await create(false)
  if (!doc) return
  ElMessage.success('已保存为草稿，可稍后提交')
  createVisible.value = false
  await load()
}

async function saveAndSubmit() {
  const doc = await create(false)
  if (!doc) return
  await ElMessageBox.confirm('提交后进入部门签批，确认提交？', '提交确认', { type: 'warning' })
  try {
    await docApi.submit(doc.id)
    ElMessage.success('已提交，状态：待签批')
    createVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  }
}

function printDoc() {
  ElMessage.info('打印任务将调用打印中心模板（U0.3），接入打印服务后输出 PDF')
}

async function submitDoc(row) {
  try {
    await docApi.submit(row.id)
    ElMessage.success('已提交')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  }
}

async function withdraw(row) {
  await ElMessageBox.confirm('撤回后单据回到已撤回状态，可重新创建。确认撤回？', '撤回确认', { type: 'warning' })
  try {
    await docApi.withdraw(row.id)
    ElMessage.success('已撤回')
    await load()
  } catch (e) {
    ElMessage.error(e.message || '撤回失败')
  }
}

async function showDetail(row) {
  try {
    detail.value = await docApi.detail(row.id)
    detailVisible.value = true
  } catch (e) {
    ElMessage.error(e.message || '详情加载失败')
  }
}

onMounted(load)

onMounted(() => {
  // 支持从工作台直接进入新建（/requests?create=1）
  if (route.query.create === '1') openCreate()
})
</script>
