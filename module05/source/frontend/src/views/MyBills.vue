<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>我的缴费</h1>
        <p class="page-sub">查询本人待缴与已缴账单，选择支付方式完成在线缴费，缴费后自动生成缴费记录。</p>
      </div>
      <el-radio-group v-model="status" size="default">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button label="待缴">待缴</el-radio-button>
        <el-radio-button label="已缴">已缴</el-radio-button>
      </el-radio-group>
    </header>

    <el-alert v-if="fromXj" class="sso-banner" type="warning" :closable="false" show-icon>
      <template #title>
        <div class="sso-banner-title">
          <span>由学籍系统跳转：学籍系统提示你有未缴账单，已为你打开财务缴费页。</span>
          <el-button v-if="returnUrl" link type="primary" @click="returnToSchool">返回学籍系统</el-button>
        </div>
      </template>
      <div class="sso-banner-desc">完成缴费后返回学籍系统即可重新查询缴费状态；票据只对当前学生有效。</div>
    </el-alert>

    <div class="card-grid card-grid-3">
      <div class="stat-card">
        <div class="stat-label">待缴笔数</div>
        <div class="stat-value">{{ unpaid.length }}</div>
        <div class="stat-hint">共 {{ unpaid.length }} 个收费项目</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待缴金额</div>
        <div class="stat-value">{{ money(unpaidTotal) }}</div>
        <div class="stat-hint">请在到期日前完成</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">本年已缴</div>
        <div class="stat-value">{{ money(paidTotal) }}</div>
        <div class="stat-hint">可在下方记录中查看凭证号</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <h2>账单列表</h2>
        <span class="panel-hint">数据来源：收费项目与应收记录</span>
      </div>
      <el-table v-loading="loading" :data="filteredRows" stripe empty-text="没有符合条件的账单">
        <el-table-column prop="item" label="收费项目" min-width="160" show-overflow-tooltip />
        <el-table-column prop="period" label="所属期" width="105" />
        <el-table-column label="金额" width="105" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="due" label="到期日" width="110" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === '已缴' ? 'success' : 'warning'" size="small" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="!isNarrow" prop="payNo" label="缴费单号" width="140">
          <template #default="{ row }">{{ row.payNo || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button v-if="row.status === '待缴'" type="primary" size="small" @click="openPay(row)">缴费</el-button>
            <el-button v-else link type="primary" size="small" @click="showReceipt(row)">查看凭证</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel" v-if="payments.length">
      <div class="panel-head">
        <h2>缴费记录</h2>
        <span class="panel-hint">共 {{ payments.length }} 条</span>
      </div>
      <el-table :data="payments" size="small" stripe>
        <el-table-column prop="no" label="缴费单号" width="150" />
        <el-table-column prop="item" label="项目" min-width="180" show-overflow-tooltip />
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="channel" label="支付方式" width="110" />
        <el-table-column v-if="!isNarrow" prop="time" label="支付时间" width="160" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" type="success" effect="plain">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="payVisible" title="确认缴费" width="440px" destroy-on-close>
      <div v-if="current" class="pay-box">
        <div class="pay-line"><span>收费项目</span><b>{{ current.item }}</b></div>
        <div class="pay-line"><span>所属期</span><b>{{ current.period }}</b></div>
        <div class="pay-line"><span>到期日</span><b>{{ current.due }}</b></div>
        <div class="pay-line pay-amount"><span>应缴金额</span><b>{{ money(current.amount) }}</b></div>
        <el-form label-position="top">
          <el-form-item label="支付方式">
            <el-radio-group v-model="channel">
              <el-radio label="转账">银行转账</el-radio>
              <el-radio label="微信支付">微信支付</el-radio>
              <el-radio label="支付宝">支付宝</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-form>
        <p class="pay-tip">支付结果由后端支付接口回调确认；本页不保存任何支付凭据，仅提交缴费请求。</p>
      </div>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="confirmPay">确认支付</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { billApi, paymentApi } from '../api'
import { authConfig } from '../api/http'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()
const route = useRoute()

const loading = ref(false)
const status = ref('')
const rows = ref([])
const payments = ref([])
const payVisible = ref(false)
const paying = ref(false)
const current = ref(null)
const channel = ref('转账')

const fromXj = computed(() => route.query.from === 'xj')
const returnUrl = ref(authConfig.campus ? '' : sessionStorage.getItem('fs_return_url') || '')

const money = (n) => '¥' + Number(n).toFixed(2)
const unpaid = computed(() => rows.value.filter((r) => r.status === '待缴'))
const unpaidTotal = computed(() => unpaid.value.reduce((s, r) => s + Number(r.amount), 0))
const paidTotal = computed(() => rows.value.filter((r) => r.status === '已缴').reduce((s, r) => s + Number(r.amount), 0))
const filteredRows = computed(() => status.value ? rows.value.filter((r) => r.status === status.value) : rows.value)

async function load() {
  loading.value = true
  try {
    rows.value = await billApi.list()
    payments.value = await paymentApi.list()
  } catch (e) {
    ElMessage.error(e.message || '账单加载失败')
  } finally {
    loading.value = false
  }
}

function openPay(row) {
  current.value = row
  channel.value = '转账'
  payVisible.value = true
}

async function confirmPay() {
  paying.value = true
  try {
    const res = await billApi.pay(current.value.id, channel.value)
    payVisible.value = false
    ElMessage.success(`缴费成功，缴费单号 ${res.payNo}`)
    await load()
  } catch (e) {
    ElMessage.error(e.message || '缴费失败')
  } finally {
    paying.value = false
  }
}

function showReceipt(row) {
  ElMessageBox.alert(
    `缴费单号：${row.payNo || '—'}\n收费项目：${row.item}\n金额：${money(row.amount)}\n所属期：${row.period}\n状态：已缴`,
    '电子缴费凭证',
    { confirmButtonText: '关闭' }
  )
}

function returnToSchool() {
  if (!returnUrl.value) return
  try {
    const url = new URL(returnUrl.value)
    if (url.protocol !== 'http:' && url.protocol !== 'https:') return
    window.location.assign(url.toString())
  } catch (e) {
    ElMessage.warning('学籍系统返回地址无效')
  }
}

onMounted(async () => {
  if (fromXj.value) status.value = '待缴'
  await load()
})
</script>

<style scoped>
.sso-banner { margin-bottom: 16px; }
.sso-banner-title { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.sso-banner-desc { margin-top: 4px; font-size: 12px; opacity: .8; }
</style>
