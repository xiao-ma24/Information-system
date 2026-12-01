<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>待我签批</h1>
        <p class="page-sub">部门负责人对本部门报销单、奖助申请做真实性签批；签批通过后转财务审核，不通过则退回申请人。</p>
      </div>
      <el-tag type="warning" effect="plain">待签批 {{ rows.length }} 笔</el-tag>
    </header>

    <div class="panel">
      <el-table v-loading="loading" :data="rows" stripe empty-text="没有待签批单据">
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
        <el-table-column v-if="!isNarrow" label="提交时间" width="145">
          <template #default="{ row }">{{ row.createdAt }}</template>
        </el-table-column>
        <el-table-column label="操作" width="95" align="center">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="open(row)">签批</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" title="部门签批" width="620px" destroy-on-close>
      <div v-if="current" class="approve-box">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="单据编号">{{ current.id }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ current.type === '02' ? '奖助申请' : '报销单' }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ current.applicant }}</el-descriptions-item>
          <el-descriptions-item label="部门">{{ current.dept }}</el-descriptions-item>
          <el-descriptions-item label="金额">{{ money(current.amount) }}</el-descriptions-item>
          <el-descriptions-item label="预算账号">{{ current.account || '—' }}</el-descriptions-item>
          <el-descriptions-item label="事由" :span="2">{{ current.summary }}</el-descriptions-item>
        </el-descriptions>

        <div class="approve-checks">
          <div v-for="(c, i) in checks" :key="i" class="approve-check">
            <span :class="['check-dot', c.ok ? 'ok' : 'warn']" />
            <span>{{ c.text }}</span>
          </div>
        </div>

        <el-form label-position="top">
          <el-form-item label="签批意见">
            <el-input v-model="comment" type="textarea" :rows="3" maxlength="100" show-word-limit placeholder="不同意时请写明原因" />
          </el-form-item>
        </el-form>
        <p class="approve-tip">签批仅确认业务真实性与预算归属；票据合规由财务审核岗判定，审核与发放不得同人。</p>
      </div>
      <template #footer>
        <el-button @click="visible = false">退出</el-button>
        <el-button type="danger" plain :loading="busy" @click="decide('back')">退回</el-button>
        <el-button type="primary" :loading="busy" @click="decide('pass')">同意并转审核</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { approvalApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const visible = ref(false)
const current = ref(null)
const comment = ref('')

const money = (n) => '¥' + Number(n).toFixed(2)

const checks = computed(() => {
  const d = current.value || {}
  return [
    { text: '申请人属于本部门，单据编号符合 16 位规则', ok: !!d.id },
    { text: '事由与预算项目相符', ok: !!d.account || d.type === '02' },
    { text: '金额在部门负责人审批权限内（≤ 5 万元）', ok: Number(d.amount || 0) <= 50000 },
    { text: '物资采购已关联入库单号', ok: d.type === '02' || !!d.inboundNo },
    { text: '同一事项未重复申报', ok: true }
  ]
})

async function load() {
  loading.value = true
  try {
    rows.value = await approvalApi.pending()
  } catch (e) {
    ElMessage.error(e.message || '待办加载失败')
  } finally {
    loading.value = false
  }
}

function open(row) {
  current.value = row
  comment.value = ''
  visible.value = true
}

async function decide(action) {
  if (action === 'back' && !comment.value.trim()) {
    ElMessage.warning('退回时必须填写意见')
    return
  }
  const text = action === 'pass' ? '同意并转财务审核' : '退回申请人'
  await ElMessageBox.confirm(`确认${text}？`, '签批确认', { type: 'warning' })
  busy.value = true
  try {
    await approvalApi.decide(current.value.id, action, comment.value)
    ElMessage.success(action === 'pass' ? '已同意，转财务审核' : '已退回申请人')
    visible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '签批失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>
