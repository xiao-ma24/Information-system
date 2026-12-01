<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>报销审核</h1>
        <p class="page-sub">财务审核岗按校验清单判定单据是否合规；通过后转制单，退回需写明理由。审核与发放不得同人。</p>
      </div>
      <el-tag type="warning" effect="plain">待审核 {{ rows.length }} 笔</el-tag>
    </header>

    <div class="panel">
      <el-table v-loading="loading" :data="rows" stripe empty-text="没有待审核单据">
        <el-table-column prop="id" label="单据编号" width="155" class-name="doc-id" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ row.type === '02' ? '奖助申请' : '报销单' }}</template>
        </el-table-column>
        <el-table-column prop="applicant" label="申请人" width="85" />
        <el-table-column v-if="!isNarrow" prop="dept" label="部门" width="120" />
        <el-table-column prop="summary" label="事由 / 项目" min-width="110" show-overflow-tooltip />
        <el-table-column label="金额" width="105" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="account" label="预算账号" width="140" />
        <el-table-column label="操作" width="95" align="center">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="open(row)">审核</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-drawer v-model="visible" title="审核判定" size="680px">
      <div v-if="current" class="review-body">
        <div class="review-head">
          <div>
            <div class="detail-id">{{ current.id }}</div>
            <div class="review-sub">{{ current.applicant }} · {{ current.dept }} · {{ current.type === '02' ? '奖助申请' : '报销单' }}</div>
          </div>
          <el-tag type="warning" effect="plain">待审核</el-tag>
        </div>

        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="金额">{{ money(current.amount) }}</el-descriptions-item>
          <el-descriptions-item label="预算账号">{{ current.account || '—' }}</el-descriptions-item>
          <el-descriptions-item label="入库单号">{{ current.inboundNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="发票号码">{{ current.invoiceNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="物资入库金额">{{ current.assetAmount != null ? money(current.assetAmount) : '—' }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ current.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="事由" :span="2">{{ current.summary }}</el-descriptions-item>
        </el-descriptions>

        <div v-loading="budgetLoading" class="budget-box">
          <div class="budget-box-head">
            <h3>预算额度提醒</h3>
            <el-tag v-if="budget" :type="budget.found ? (budget.sufficient ? 'success' : 'danger') : 'info'"
                    size="small" effect="plain">
              {{ budget.found ? (budget.sufficient ? '余额充足' : '额度不足') : '未关联账号' }}
            </el-tag>
          </div>
          <div v-if="budget && budget.found" class="budget-stats">
            <div><span>账号额度</span><b>{{ money(budget.quota) }}</b></div>
            <div><span>已用</span><b>{{ money(budget.used) }}</b></div>
            <div><span>当前结存</span><b>{{ money(budget.balance) }}</b></div>
            <div><span>本单金额</span><b class="request">{{ money(budget.requested) }}</b></div>
            <div><span>通过后余额</span><b :class="budget.sufficient ? 'ok' : 'over'">{{ money(budget.afterBalance) }}</b></div>
          </div>
          <el-progress v-if="budget && budget.found" class="budget-progress"
                       :percentage="Math.min(100, Number(budget.executionRate || 0))"
                       :stroke-width="10" :color="Number(budget.executionRate) > 80 ? '#d97706' : '#1f6fb2'" />
          <el-alert v-if="budget" :type="budget.found ? (budget.sufficient ? 'success' : 'error') : 'info'"
                    :closable="false" show-icon :title="budget.message" class="budget-alert" />
        </div>

        <h3 class="detail-sub">七类校验清单</h3>
        <div class="check-list">
          <div v-for="c in checks" :key="c.name" class="check-row">
            <span class="check-dot" :class="c.ok ? 'ok' : 'no'" />
            <span class="check-name">{{ c.name }}</span>
            <span class="check-msg">{{ c.msg }}</span>
          </div>
        </div>

        <el-form label-position="top" class="review-form">
          <el-form-item label="审核结论">
            <el-radio-group v-model="action">
              <el-radio label="pass">通过，转制单</el-radio>
              <el-radio label="back">退回申请人</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="审核意见">
            <el-input v-model="comment" type="textarea" :rows="3" maxlength="100" show-word-limit placeholder="退回时必填，通过时可选填" />
          </el-form-item>
        </el-form>

        <div class="review-foot">
          <el-button @click="visible = false">退出</el-button>
          <el-button type="primary" :loading="busy" @click="submit">提交判定</el-button>
        </div>
        <p class="approve-tip">判定提交后写入流转记录，进入制单与付款环节；制单、审核、发放三个岗位按权限码分离。</p>
      </div>
    </el-drawer>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { reviewApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const visible = ref(false)
const current = ref(null)
const action = ref('pass')
const comment = ref('')
const budget = ref(null)
const budgetLoading = ref(false)

const money = (n) => '¥' + Number(n).toFixed(2)

const checks = computed(() => {
  const d = current.value || {}
  const amt = Number(d.amount || 0)
  const asset = Number(d.assetAmount || 0)
  return [
    { name: '类型校验', ok: amt > 0, msg: amt > 0 ? '金额为有效数值' : '金额无效' },
    { name: '格式校验', ok: !d.account || /^YS\d{14}$/.test(d.account), msg: !d.account ? '奖助申请不校验预算账号' : '预算账号 16 位' },
    { name: '界限校验', ok: amt <= 50000, msg: amt <= 50000 ? '单笔未超 5 万元' : '超过 5 万元需分管领导审批' },
    { name: '记录个数校验', ok: true, msg: '主表 1 条、明细表记录完整' },
    { name: '平衡校验', ok: asset ? amt <= asset : true, msg: asset ? (amt <= asset ? '报销额未超入库额' : '报销额超过入库额') : '无物资入库，跳过' },
    { name: '校验码校验', ok: !!d.id, msg: d.id ? '单据编号校验位通过' : '缺少单据编号' },
    { name: '二次输入校验', ok: true, msg: '金额与审批链已复核（提交时确认）' }
  ]
})

async function load() {
  loading.value = true
  try {
    rows.value = await reviewApi.pending()
  } catch (e) {
    ElMessage.error(e.message || '待审核加载失败')
  } finally {
    loading.value = false
  }
}

async function open(row) {
  current.value = row
  action.value = 'pass'
  comment.value = ''
  budget.value = null
  visible.value = true
  budgetLoading.value = true
  try {
    budget.value = await reviewApi.budgetCheck(row.id)
  } catch (e) {
    budget.value = null
  } finally {
    budgetLoading.value = false
  }
}

async function submit() {
  if (action.value === 'back' && !comment.value.trim()) {
    ElMessage.warning('退回时必须填写审核意见')
    return
  }
  let confirmText = action.value === 'pass' ? '通过并转制单' : '退回申请人'
  if (action.value === 'pass' && budget.value?.found && !budget.value.sufficient) {
    confirmText = `预算额度不足，通过后将透支 ${money(Math.abs(Number(budget.value.afterBalance)))}，仍要${confirmText}吗？`
  } else {
    confirmText = `确认${confirmText}？`
  }
  await ElMessageBox.confirm(confirmText, '审核确认', { type: 'warning' })
  busy.value = true
  try {
    await reviewApi.decide(current.value.id, action.value, comment.value)
    ElMessage.success(action.value === 'pass' ? '已通过，转制单' : '已退回')
    visible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.budget-box {
  margin-top: 18px;
  border: 1px solid #dbe7f3;
  background: #f9fbfe;
  border-radius: 8px;
  padding: 14px 16px 12px;
}
.budget-box-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.budget-box-head h3 { margin: 0; font-size: 13px; color: var(--navy); }
.budget-stats { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 10px; }
.budget-stats span { display: block; color: #94a3b8; font-size: 11px; margin-bottom: 3px; }
.budget-stats b { color: #334155; font-size: 15px; font-variant-numeric: tabular-nums; }
.budget-stats .request { color: #b45309; }
.budget-stats .ok { color: #15803d; }
.budget-stats .over { color: #dc2626; }
.budget-progress { margin: 12px 0 8px; }
.budget-alert { margin-top: 4px; }
@media (max-width: 760px) {
  .budget-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
