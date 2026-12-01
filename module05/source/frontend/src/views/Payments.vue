<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>到账与缴费管理</h1>
        <p class="page-sub">银行到账流水与收费应收记录自动匹配；未匹配需人工核销，多缴转挂账。核销后写入缴费记录并生成收据。</p>
      </div>
      <div class="head-actions">
        <el-tag type="info" effect="plain">流水 {{ rows.length }} 条</el-tag>
        <el-tag type="warning" effect="plain">待处理 {{ unmatched.length }} 条</el-tag>
      </div>
    </header>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">到账总额</div>
        <div class="stat-value">{{ money(total) }}</div>
        <div class="stat-hint">本批次全部流水</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已匹配</div>
        <div class="stat-value">{{ matched.length }} 条</div>
        <div class="stat-hint">已生成缴费记录</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">未匹配 / 挂账</div>
        <div class="stat-value">{{ unmatched.length }} 条</div>
        <div class="stat-hint">需人工核销或退回</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>到账流水与核销</h2>
        <el-radio-group v-model="filter" size="small">
          <el-radio-button label="all">全部</el-radio-button>
          <el-radio-button label="todo">待处理</el-radio-button>
          <el-radio-button label="done">已匹配</el-radio-button>
        </el-radio-group>
      </div>
      <el-table v-loading="loading" :data="shown" stripe empty-text="没有符合条件的流水">
        <el-table-column prop="id" label="流水号" width="140" />
        <el-table-column prop="payer" label="付款人" width="90" />
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="time" label="到账时间" width="160" />
        <el-table-column label="匹配结果" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="row.result === '已匹配' ? 'success' : row.result === '多缴挂账' ? 'warning' : 'danger'" effect="plain">
              {{ row.result }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="recordNo" label="关联缴费单号" width="130">
          <template #default="{ row }">{{ row.recordNo || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button v-if="row.result !== '已匹配'" type="primary" size="small" @click="openSettle(row)">核销</el-button>
            <span v-else class="muted">已完成</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="visible" title="人工核销" width="460px" destroy-on-close>
      <div v-if="current" class="pay-box">
        <div class="pay-line"><span>流水号</span><b>{{ current.id }}</b></div>
        <div class="pay-line"><span>付款人</span><b>{{ current.payer }}</b></div>
        <div class="pay-line pay-amount"><span>到账金额</span><b>{{ money(current.amount) }}</b></div>
        <el-form label-position="top">
          <el-form-item label="关联缴费单号">
            <el-input v-model="recordNo" placeholder="如 SF2026110018" maxlength="16" />
          </el-form-item>
        </el-form>
        <p class="pay-tip">
          {{ current.result === '多缴挂账' ? '到账金额大于应收，核销差额转学生预收挂账，后续自动抵扣下一期账单。' : '未找到对应应收记录时，可先挂账再人工匹配。' }}
        </p>
      </div>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="settle">确认核销</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { ledgerApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const loading = ref(false)
const busy = ref(false)
const rows = ref([])
const filter = ref('all')
const visible = ref(false)
const current = ref(null)
const recordNo = ref('')

const money = (n) => '¥' + Number(n).toFixed(2)
const matched = computed(() => rows.value.filter((r) => r.result === '已匹配'))
const unmatched = computed(() => rows.value.filter((r) => r.result !== '已匹配'))
const total = computed(() => rows.value.reduce((s, r) => s + Number(r.amount), 0))
const shown = computed(() => {
  if (filter.value === 'todo') return unmatched.value
  if (filter.value === 'done') return matched.value
  return rows.value
})

async function load() {
  loading.value = true
  try {
    rows.value = await ledgerApi.recon()
  } catch (e) {
    ElMessage.error(e.message || '流水加载失败')
  } finally {
    loading.value = false
  }
}

function openSettle(row) {
  current.value = row
  recordNo.value = row.recordNo || ''
  visible.value = true
}

async function settle() {
  if (!recordNo.value.trim()) {
    ElMessage.warning('请填写关联缴费单号')
    return
  }
  busy.value = true
  try {
    await ledgerApi.settle(current.value.id, recordNo.value.trim())
    ElMessage.success('核销完成，已生成缴费记录')
    visible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message || '核销失败')
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>
