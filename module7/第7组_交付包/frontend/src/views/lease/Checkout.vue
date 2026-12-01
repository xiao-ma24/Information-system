<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">CHECK-OUT</div>
        <h1>退租办理与验房</h1>
        <p class="page-desc">
          左侧选择在租租约，右侧登记验房情况并确认退租。提交后租约状态更新为已退租，房源同步释放回空闲池。
        </p>
      </div>
      <div class="page-actions">
        <el-button @click="$router.push('/lease/leases')">
          <el-icon><Tickets /></el-icon>租约列表
        </el-button>
      </div>
    </div>

    <div class="checkout-grid">
      <section class="panel lease-list-panel">
        <div class="panel-head with-border">
          <div>
            <h3 class="panel-title"><span class="bar"></span>在租租约</h3>
            <div class="panel-sub">共 {{ leases.length }} 份，点击选择</div>
          </div>
        </div>
        <div class="list-search">
          <el-input
            v-model="keyword"
            placeholder="搜索姓名 / 房源 / 租约"
            clearable
            :prefix-icon="Search"
          />
        </div>
        <el-scrollbar class="list-scroll">
          <div class="lease-list" v-if="filtered.length">
            <button
              v-for="item in filtered"
              :key="item.leaseId"
              class="lease-item"
              :class="{ active: selected?.leaseId === item.leaseId, warning: item.warning }"
              @click="select(item)"
            >
              <div class="li-top">
                <b>{{ item.building }} {{ item.roomNo }} 室</b>
                <span v-if="item.warning" class="status-tag warn">满 {{ item.leaseYears }} 年</span>
                <span v-else class="status-tag rented">{{ item.leaseYears }} 年</span>
              </div>
              <div class="li-sub">
                <span>{{ item.empName }}</span>
                <span class="mono">{{ item.leaseNo }}</span>
              </div>
              <div class="li-foot">
                <span>{{ date(item.checkInDate) }} 入住</span>
                <span>{{ item.amount ? money(item.amount) : '待核算' }}</span>
              </div>
            </button>
          </div>
          <el-empty v-else description="没有符合条件的在租租约" :image-size="72" />
        </el-scrollbar>
      </section>

      <section class="panel detail-panel">
        <template v-if="selected">
          <div class="detail-head">
            <div>
              <div class="detail-title">
                <span class="mono">{{ selected.leaseNo }}</span>
                <span class="status-tag rented">在租</span>
                <span v-if="selected.warning" class="status-tag warn">满 {{ selected.leaseYears }} 年预警</span>
              </div>
              <div class="detail-sub">{{ selected.empName }} · {{ selected.dept }}</div>
            </div>
            <div class="head-amount">
              <span>本年度应收</span>
              <b>¥ {{ selected.amount ? plain(selected.amount) : '待核算' }}</b>
            </div>
          </div>

          <el-alert
            v-if="selected.warning"
            type="error"
            :closable="false"
            show-icon
            title="该租户已连续租住满 6 年"
            description="根据周转住房管理办法，满 6 年应启动退租程序。请完成验房并办理退租，释放房源。"
          />

          <el-descriptions :column="3" border size="small" class="checkout-desc">
            <el-descriptions-item label="承租人">{{ selected.empName }}</el-descriptions-item>
            <el-descriptions-item label="工号">{{ selected.empId }}</el-descriptions-item>
            <el-descriptions-item label="院系">{{ selected.dept }}</el-descriptions-item>
            <el-descriptions-item label="房源">
              {{ selected.building }} {{ selected.roomNo }} 室
            </el-descriptions-item>
            <el-descriptions-item label="建筑面积">{{ selected.area }} ㎡</el-descriptions-item>
            <el-descriptions-item label="入住日期">{{ date(selected.checkInDate) }}</el-descriptions-item>
            <el-descriptions-item label="租住年限">{{ leaseYearsText(selected.leaseYears) }}</el-descriptions-item>
            <el-descriptions-item label="房源编号">{{ selected.spaceId }}</el-descriptions-item>
            <el-descriptions-item label="缴费状态">
              {{ selected.payStatus === 1 ? '本年度已缴' : selected.payStatus === 0 ? '本年度未缴' : '待核算' }}
            </el-descriptions-item>
          </el-descriptions>

          <div class="checkout-form">
            <div class="form-title">
              <span class="bar"></span>验房情况记录
              <em>必填</em>
            </div>
            <div class="quick-notes">
              <span class="muted-sm">快速填入：</span>
              <button v-for="note in quickNotes" :key="note" class="note-chip" @click="appendNote(note)">
                + {{ note }}
              </button>
            </div>
            <el-input
              v-model="form.inspectionNote"
              type="textarea"
              :rows="4"
              maxlength="500"
              show-word-limit
              placeholder="请记录房屋及室内设施验收情况，例如：墙面、地面完好，门窗正常，水电燃气已结清，钥匙已收回。"
            />
            <div class="form-grid">
              <div class="field">
                <label>退租日期</label>
                <el-date-picker
                  v-model="form.checkOutDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :disabled-date="disableFuture"
                  style="width: 100%"
                />
              </div>
              <div class="field">
                <label>费用结算</label>
                <div class="settle-line">
                  <el-icon><CircleCheck /></el-icon>
                  水电、物业费用需在退租前结清
                </div>
              </div>
            </div>
          </div>

          <div class="checkout-actions">
            <div class="action-tip">
              <el-icon><InfoFilled /></el-icon>
              退租成功后房源状态将自动更新为“空闲”，可重新分配
            </div>
            <el-button @click="selected = null">取消选择</el-button>
            <el-button
              type="danger"
              size="large"
              :loading="submitting"
              :disabled="!form.inspectionNote.trim()"
              @click="submit"
            >
              <el-icon><SwitchButton /></el-icon>确认退租并释放房源
            </el-button>
          </div>
        </template>

        <div v-else-if="lastResult" class="result-panel">
          <div class="result-icon"><el-icon><Check /></el-icon></div>
          <h2>退租办理成功</h2>
          <p>房源已释放至可分配池，租约状态更新为已退租</p>
          <div class="result-card">
            <div class="result-row">
              <span>租约编号</span>
              <b class="mono">{{ lastResult.lease.leaseNo }}</b>
            </div>
            <div class="result-row">
              <span>承租人</span>
              <b>{{ lastResult.employee?.empName }}</b>
            </div>
            <div class="result-row">
              <span>释放房源</span>
              <b>{{ lastResult.space?.building }} {{ lastResult.space?.roomNo }} 室</b>
            </div>
            <div class="result-row">
              <span>退租日期</span>
              <b>{{ date(lastResult.lease.checkOutDate) }}</b>
            </div>
          </div>
          <el-button type="primary" @click="continueNext">继续办理下一户</el-button>
        </div>

        <div v-else class="empty-panel">
          <el-icon class="empty-icon"><House /></el-icon>
          <b>请选择左侧在租租约</b>
          <span>选中后可查看承租人、房源与计费信息，并登记验房情况</span>
          <div class="empty-stats">
            <div><b>{{ leases.length }}</b><span>在租租约</span></div>
            <div><b>{{ warningCount }}</b><span>满 6 年</span></div>
            <div><b>{{ vacantCount }}</b><span>空闲房源</span></div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { checkoutLease, getLeases, getSpaces } from '@/api/lease'
import { date, leaseYearsText, money, plain } from '@/utils/format'

const route = useRoute()
const loading = ref(false)
const submitting = ref(false)
const leases = ref([])
const vacantCount = ref(0)
const keyword = ref('')
const selected = ref(null)
const lastResult = ref(null)

const todayLocal = () => {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const form = reactive({
  checkOutDate: todayLocal(),
  inspectionNote: ''
})

const quickNotes = ['墙面地面完好', '门窗锁具正常', '水电燃气已结清', '家电家具齐全', '钥匙已收回']

const warningCount = computed(() => leases.value.filter((item) => item.warning).length)

const filtered = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return leases.value
  return leases.value.filter((item) =>
    `${item.empName}${item.dept}${item.building}${item.roomNo}${item.leaseNo}`.includes(kw)
  )
})

const disableFuture = (time) => time.getTime() > Date.now()

function appendNote(note) {
  const current = form.inspectionNote.trim()
  if (current.includes(note)) return
  form.inspectionNote = current ? `${current}；${note}` : note
}

function select(item) {
  selected.value = item
  lastResult.value = null
  form.inspectionNote = ''
  form.checkOutDate = todayLocal()
}

async function load() {
  loading.value = true
  try {
    const [activeLeases, spaces] = await Promise.all([getLeases({ status: 1 }), getSpaces()])
    leases.value = activeLeases
    vacantCount.value = spaces.filter((space) => space.status === 0).length
  } finally {
    loading.value = false
  }
}

async function submit() {
  if (!selected.value) return
  const note = form.inspectionNote.trim()
  if (!note) {
    ElMessage.warning('请填写验房情况记录')
    return
  }
  if (note.length < 5) {
    ElMessage.warning('验房情况记录过短，请至少填写 5 个字')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认办理 ${selected.value.empName} 的退租？退租后 ${selected.value.building} ${selected.value.roomNo} 室将释放为空闲房源。`,
      '确认退租',
      { confirmButtonText: '确认退租', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    lastResult.value = await checkoutLease(selected.value.leaseId, {
      checkOutDate: form.checkOutDate,
      inspectionNote: note
    })
    ElMessage.success('退租办理成功，房源已释放')
    selected.value = null
    form.inspectionNote = ''
    await load()
  } finally {
    submitting.value = false
  }
}

function continueNext() {
  lastResult.value = null
}

onMounted(async () => {
  await load()
  if (route.query.id) {
    const target = leases.value.find((item) => item.leaseId === Number(route.query.id))
    if (target) select(target)
  }
})
</script>

<style scoped>
.checkout-grid {
  display: grid;
  grid-template-columns: 370px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.lease-list-panel {
  display: flex;
  flex-direction: column;
  min-height: 640px;
}

.list-search {
  padding: 14px 16px 10px;
}

.list-scroll {
  flex: 1;
  max-height: 620px;
}

.lease-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 4px 14px 16px;
}

.lease-item {
  text-align: left;
  border: 1px solid #e8eef8;
  background: #fbfcff;
  border-radius: 12px;
  padding: 12px 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s ease;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.lease-item:hover {
  border-color: #c9d7f5;
  transform: translateY(-1px);
}

.lease-item.active {
  border-color: var(--brand);
  background: #f4f8ff;
  box-shadow: 0 10px 24px -20px rgba(47, 95, 208, 0.8);
}

.lease-item.warning {
  border-left: 3px solid #d14949;
}

.li-top {
  display: flex;
  align-items: center;
  gap: 8px;
}

.li-top b {
  font-size: 13.5px;
  font-weight: 650;
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.li-sub {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}

.li-sub .mono {
  font-size: 10.5px;
  color: var(--muted-2);
}

.li-foot {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--muted-2);
  padding-top: 6px;
  border-top: 1px dashed #eef2f8;
}

.detail-panel {
  padding: 22px;
  min-height: 640px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.detail-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 20px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line-soft);
}

.detail-title {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  font-size: 19px;
  font-weight: 700;
}

.detail-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--muted);
}

.head-amount {
  text-align: right;
}

.head-amount span {
  display: block;
  font-size: 11px;
  color: var(--muted);
}

.head-amount b {
  display: block;
  margin-top: 3px;
  font-size: 22px;
  color: var(--danger);
  letter-spacing: -0.5px;
}

.checkout-desc {
  margin-top: -4px;
}

.checkout-form {
  border: 1px solid var(--line-soft);
  border-radius: 13px;
  padding: 17px;
  background: #fcfdff;
}

.form-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 650;
  margin-bottom: 12px;
}

.form-title .bar {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: var(--brand);
}

.form-title em {
  font-style: normal;
  font-size: 10px;
  font-weight: 500;
  color: var(--danger);
  background: #fdeeee;
  border-radius: 4px;
  padding: 1px 6px;
}

.quick-notes {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.note-chip {
  border: 1px dashed #d7e2f5;
  background: #f7faff;
  color: #5a7292;
  font-size: 11px;
  border-radius: 15px;
  padding: 3px 9px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.16s;
}

.note-chip:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 15px;
}

.field label {
  display: block;
  font-size: 12px;
  color: var(--ink-2);
  margin-bottom: 6px;
  font-weight: 500;
}

.settle-line {
  height: 32px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: var(--success);
}

.checkout-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px solid var(--line-soft);
  margin-top: auto;
}

.action-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--muted);
  margin-right: auto;
}

.action-tip .el-icon {
  color: var(--brand);
}

.empty-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
  padding: 40px;
}

.empty-icon {
  font-size: 44px;
  color: #c3cfe2;
  margin-bottom: 6px;
}

.empty-panel b {
  font-size: 15px;
}

.empty-panel > span {
  font-size: 12px;
  color: var(--muted);
}

.empty-stats {
  display: flex;
  gap: 40px;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px dashed #e4ebf6;
}

.empty-stats div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.empty-stats b {
  font-size: 21px;
  color: var(--brand);
  font-weight: 700;
}

.empty-stats span {
  font-size: 11px;
  color: var(--muted);
}

.result-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 30px;
}

.result-icon {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 30px;
  color: #fff;
  background: linear-gradient(145deg, #35b07d, #1f9d6b);
  box-shadow: 0 16px 34px -18px rgba(31, 157, 107, 0.85);
  margin-bottom: 16px;
}

.result-panel h2 {
  margin: 0;
  font-size: 21px;
  font-weight: 700;
}

.result-panel > p {
  margin: 7px 0 22px;
  font-size: 12.5px;
  color: var(--muted);
}

.result-card {
  width: 100%;
  max-width: 460px;
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  overflow: hidden;
  margin-bottom: 20px;
}

.result-row {
  display: flex;
  justify-content: space-between;
  padding: 10px 15px;
  font-size: 12.5px;
  border-bottom: 1px solid var(--line-soft);
}

.result-row:last-child {
  border-bottom: 0;
}

.result-row span {
  color: var(--muted);
}

.result-row b {
  font-weight: 600;
}

@media (max-width: 1200px) {
  .checkout-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .lease-list-panel {
    min-height: auto;
  }

  .list-scroll {
    max-height: 320px;
  }
}

@media (max-width: 720px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
