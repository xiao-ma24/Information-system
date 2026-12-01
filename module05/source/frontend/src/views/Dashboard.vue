<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>{{ greeting }}，{{ auth.user?.name }}</h1>
        <p class="page-sub">
          {{ auth.user?.roleName }} · 账号 {{ auth.user?.no }} · 今天是 {{ today }}
        </p>
      </div>
      <el-button v-if="auth.can('bill.pay')" type="primary" @click="$router.push('/bills')">去缴费</el-button>
      <el-button v-else-if="auth.can('doc.read')" type="primary" @click="$router.push({ path: '/requests', query: { create: '1' } })">新建单据</el-button>
      <el-button v-else-if="auth.can('review.finance')" type="primary" @click="$router.push('/review')">处理待审核</el-button>
    </header>

    <div v-loading="loading" class="card-grid" :class="{ 'card-grid--five': data.cards.length === 5 }">
      <div v-for="c in data.cards" :key="c.label" class="stat-card">
        <div class="stat-label">{{ c.label }}</div>
        <div class="stat-value" :class="{ 'stat-value--compact': String(c.value).length > 9 }">{{ c.value }}</div>
        <div class="stat-hint">{{ c.hint }}</div>
      </div>
    </div>

    <div class="panel-grid">
      <div class="panel">
        <div class="panel-head">
          <h2>待办事项</h2>
          <span class="panel-hint">{{ data.todos.length }} 项</span>
        </div>
        <el-table :data="data.todos" size="small" empty-text="当前没有待办">
          <el-table-column prop="title" label="事项" min-width="220" show-overflow-tooltip />
          <el-table-column prop="kind" label="类型" width="88" />
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }">{{ row.amount != null ? money(row.amount) : '—' }}</template>
          </el-table-column>
          <el-table-column prop="due" label="时间" width="160" />
          <el-table-column label="操作" width="96" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="gotoTodo(row)">处理</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="panel">
        <div class="panel-head"><h2>快捷入口</h2></div>
        <div class="quick-grid">
          <button v-for="q in quicks" :key="q.path" class="quick" @click="$router.push(q.path)">
            <span class="quick-title">{{ q.title }}</span>
            <span class="quick-desc">{{ q.desc }}</span>
          </button>
        </div>
      </div>
    </div>

    <div class="panel notice">
      <div class="panel-head"><h2>使用提示</h2></div>
      <p>
        数据统一由后端接口提供，页面不直连数据库。单据状态共八态：草稿、待签批、待审核、待制单、待付款、已付款、已退回、已作废；
        审核与发放（A/P）不得由同一人完成，系统按权限码强制分离。
      </p>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { dashboardApi } from '../api'
import { auth } from '../store/auth'

const router = useRouter()
const loading = ref(false)
const data = reactive({ cards: [], todos: [] })

const today = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', weekday: 'long' })

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 11) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const ALL_QUICK = [
  { path: '/bills', title: '在线缴费', desc: '学费、住宿费等账单查询与支付', perm: 'bill.pay' },
  { path: '/requests', title: '报销与奖助申请', desc: '填单、提交、查看进度', perm: 'doc.create' },
  { path: '/payslips', title: '工资条', desc: '按月查看应发、代扣、实发', perm: 'payslip.read' },
  { path: '/payroll', title: '工资核算', desc: '批次试算、明细核对、提交确认', perm: 'payroll.prepare' },
  { path: '/payroll/rules', title: '工资规则', desc: '工资项目、费率与薪资标准', perm: 'payroll.rule' },
  { path: '/payroll/confirm', title: '工资确认', desc: '本部门工资明细确认与退回', perm: 'payroll.confirm' },
  { path: '/payroll/payment', title: '工资发放', desc: '审批登记、银行代发、工资条生成', perm: 'payroll.pay' },
  { path: '/approvals', title: '部门签批', desc: '签批本科室报销与奖助', perm: 'approve.dept' },
  { path: '/review', title: '财务审核', desc: '按校验清单判定通过或退回', perm: 'review.finance' },
  { path: '/payments', title: '到账核销', desc: '银行流水与收费记录对账', perm: 'pay.manage' },
  { path: '/unpaid', title: '未缴费名单', desc: '按学生汇总欠费与逾期情况', perm: 'pay.manage' },
  { path: '/analytics', title: '预算动态', desc: '月度额度花费与实时执行趋势', perm: 'ledger.read' },
  { path: '/accounts', title: '预算账号', desc: '额度、已用、结存查询', perm: 'ledger.read' },
  { path: '/budget/apply', title: '预算建账申请', desc: '按年度与项目提交额度申请', perm: 'ledger.apply' },
  { path: '/budget/review', title: '预算账号审核', desc: '审核申请并生成预算账号', perm: 'ledger.review' },
  { path: '/demo-data', title: '测试数据', desc: '批量生成、修改和删除演示数据', perm: 'pay.manage' },
  { path: '/users', title: '用户与权限', desc: '账号角色、权限码分配', perm: 'admin.user' }
]

const quicks = computed(() => ALL_QUICK.filter((q) => auth.can(q.perm)))

function money(n) {
  return '¥' + Number(n).toFixed(2)
}

function gotoTodo(row) {
  if (row.kind === '缴费') router.push('/bills')
  else if (row.kind === '签批') router.push('/approvals')
  else if (row.kind === '审核') router.push('/review')
  else if (row.kind === '预算申请') router.push('/budget/apply')
  else if (row.kind === '预算审核') router.push('/budget/review')
  else router.push('/requests')
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await dashboardApi.summary()
    data.cards = res.cards || []
    data.todos = res.todos || []
  } catch (e) {
    ElMessage.error(e.message || '工作台加载失败')
  } finally {
    loading.value = false
  }
})
</script>
