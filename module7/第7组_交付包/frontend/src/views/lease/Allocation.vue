<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">ALLOCATION</div>
        <h1>住房分配登记</h1>
        <p class="page-desc">
          按“工号核验 → 选择空闲房源 → 登记入住”的顺序办理。系统自动校验在职状态、人才资格与名下租约，
          分配成功后立即生成租约并将房源置为已租。
        </p>
      </div>
      <div class="page-actions">
        <el-tag type="success" effect="light" round>空闲房源 {{ vacant.length }} 套</el-tag>
        <el-tag type="warning" effect="light" round>可分配教师 {{ eligible.length }} 人</el-tag>
      </div>
    </div>

    <div class="alloc-grid">
      <section class="panel">
        <div class="panel-head with-border">
          <div>
            <h3 class="panel-title"><span class="step-no">1</span>教师资格核验</h3>
            <div class="panel-sub">输入工号，系统自动读取人事信息与人才档案</div>
          </div>
        </div>
        <div class="panel-body">
          <div class="search-row">
            <el-input
              v-model="empId"
              size="large"
              placeholder="请输入教师工号，如 E2026014"
              clearable
              @keyup.enter="lookup"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
            </el-input>
            <el-button type="primary" size="large" :loading="looking" @click="lookup">核验资格</el-button>
          </div>

          <div class="quick-picks" v-if="eligible.length">
            <span class="muted-sm">可快速选择：</span>
            <button
              v-for="item in eligible.slice(0, 4)"
              :key="item.empId"
              class="quick-chip"
              @click="pickEmployee(item)"
            >
              {{ item.empName }} · {{ item.empId }}
            </button>
          </div>

          <template v-if="profile">
            <div class="teacher-card">
              <div class="teacher-avatar">{{ profile.employee.empName.slice(0, 1) }}</div>
              <div class="teacher-main">
                <div class="teacher-name">
                  {{ profile.employee.empName }}
                  <span class="status-tag" :class="profile.eligible ? 'pass' : 'reject'">
                    {{ profile.eligible ? '资格有效' : '不可分配' }}
                  </span>
                </div>
                <div class="teacher-sub">
                  {{ profile.employee.dept }} · {{ profile.employee.title }} ·
                  {{ profile.hireTypeText }}
                </div>
                <div class="teacher-tags">
                  <span class="level-tag" :class="'level-' + (profile.talent?.talentLevel || 'd').toLowerCase()">
                    {{ profile.talentLevelText || '未定级' }}
                  </span>
                  <span class="plain-tag mono">{{ profile.employee.empId }}</span>
                  <span class="plain-tag">{{ profile.empStatusText }}</span>
                </div>
              </div>
            </div>

            <el-descriptions :column="2" size="small" class="teacher-desc">
              <el-descriptions-item label="最高学历">{{ profile.employee.education }}</el-descriptions-item>
              <el-descriptions-item label="人才状态">{{ profile.talentStatusText || '无档案' }}</el-descriptions-item>
              <el-descriptions-item label="入职日期">{{ date(profile.employee.hireDate) }}</el-descriptions-item>
              <el-descriptions-item label="联系电话">{{ profile.employee.phone || '—' }}</el-descriptions-item>
            </el-descriptions>

            <el-alert
              :type="profile.eligible ? 'success' : 'error'"
              :closable="false"
              show-icon
              class="check-alert"
            >
              <template #title>{{ profile.eligible ? '资格核验通过' : '资格核验未通过' }}</template>
              {{ profile.reason }}
            </el-alert>

            <div v-if="profile.activeLease" class="soft-box active-lease">
              <div class="soft-title">
                <el-icon><Tickets /></el-icon>当前在租租约
              </div>
              <div class="lease-mini">
                <span>{{ profile.activeLease.leaseNo }}</span>
                <b>{{ profile.activeLease.building }} {{ profile.activeLease.roomNo }} 室</b>
                <em>{{ profile.activeLease.leaseYears }} 年</em>
              </div>
            </div>
          </template>

          <div v-else class="empty-holder">
            <el-icon class="empty-icon"><UserFilled /></el-icon>
            <b>等待资格核验</b>
            <span>输入新入职教师或引进人才工号，核验通过后可分配房源</span>
            <span class="hint-ids">
              试试：E2026014 沈亦舟（待核验） · E2025018 贺子涵（可分配）
            </span>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head with-border">
          <div>
            <h3 class="panel-title"><span class="step-no">2</span>选择房源并登记入住</h3>
            <div class="panel-sub">仅展示状态为空闲的周转住房</div>
          </div>
        </div>
        <div class="panel-body">
          <el-form label-position="top" :disabled="!profile?.eligible">
            <el-form-item label="分配房源">
              <el-select
                v-model="form.spaceId"
                placeholder="请选择空闲房源"
                filterable
                style="width: 100%"
                size="large"
                :disabled="!vacant.length || !profile?.eligible"
              >
                <el-option-group v-for="group in roomGroups" :key="group.building" :label="group.building">
                  <el-option
                    v-for="room in group.rooms"
                    :key="room.spaceId"
                    :label="`${room.roomNo} 室 · ${room.area} ㎡ · ${room.region}`"
                    :value="room.spaceId"
                  />
                </el-option-group>
              </el-select>
            </el-form-item>

            <div v-if="selectedRoom" class="room-card">
              <div class="room-card-head">
                <div>
                  <b>{{ selectedRoom.building }} {{ selectedRoom.roomNo }} 室</b>
                  <span>{{ selectedRoom.spaceId }}</span>
                </div>
                <span class="status-tag free">空闲</span>
              </div>
              <div class="room-metrics">
                <div class="rm">
                  <span>建筑面积</span>
                  <b>{{ selectedRoom.area }} <small>㎡</small></b>
                </div>
                <div class="rm">
                  <span>楼层 / 朝向</span>
                  <b>{{ selectedRoom.floor }} 层 · {{ selectedRoom.orientation }}</b>
                </div>
                <div class="rm">
                  <span>装修</span>
                  <b>{{ selectedRoom.decoration }}</b>
                </div>
                <div class="rm">
                  <span>年基准租金</span>
                  <b>¥ {{ plain(roomPrice?.basePrice) }}</b>
                </div>
              </div>
              <div class="room-card-foot">
                <span>首年按 50% 档位计收，预计月租金</span>
                <b>¥ {{ plain(Number(roomPrice?.basePrice || 0) * 0.5 / 12) }}</b>
              </div>
            </div>

            <div class="form-grid">
              <el-form-item label="入住日期">
                <el-date-picker
                  v-model="form.checkInDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="选择入住日期"
                  :disabled-date="disableFuture"
                  style="width: 100%"
                />
              </el-form-item>
              <el-form-item label="租约备注">
                <el-input v-model="form.remark" placeholder="如：引进人才周转住房" maxlength="200" />
              </el-form-item>
            </div>

            <div class="alloc-tips">
              <el-icon><InfoFilled /></el-icon>
              <div>
                分配成功后系统自动生成租约编号（L 开头）并将房源状态更新为“已租”；
                该租约将立即纳入年度租金核算范围。
              </div>
            </div>

            <el-button
              class="confirm-btn"
              type="primary"
              size="large"
              :loading="submitting"
              :disabled="!profile?.eligible || !form.spaceId"
              @click="submit"
            >
              <el-icon><Check /></el-icon>确认分配并生成租约
            </el-button>
          </el-form>

          <div v-if="!vacant.length" class="no-vacancy">
            <el-icon><WarningFilled /></el-icon>
            <div>
              <b>暂无空闲房源</b>
              <span>可为该教师办理轮候登记，待房源释放后优先分配。</span>
            </div>
            <el-button
              size="small"
              type="warning"
              plain
              :disabled="!profile?.eligible"
              @click="enqueue"
            >
              加入轮候
            </el-button>
          </div>
        </div>
      </section>
    </div>

    <section class="panel">
      <div class="panel-head with-border">
        <div>
          <h3 class="panel-title"><span class="bar"></span>轮候队列</h3>
          <div class="panel-sub">已通过资格核验、等待房源匹配的教师</div>
        </div>
        <el-tag effect="plain" round>{{ waitlist.length }} 人</el-tag>
      </div>
      <div class="panel-body flush">
        <el-table :data="waitlist" size="small" empty-text="暂无轮候教师">
          <el-table-column prop="waitId" label="轮候编号" width="136">
            <template #default="{ row }"><span class="mono">{{ row.waitId }}</span></template>
          </el-table-column>
          <el-table-column label="教师" min-width="160">
            <template #default="{ row }">
              <b>{{ row.empName }}</b> <span class="muted-sm">{{ row.empId }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="dept" label="院系" min-width="190" />
          <el-table-column label="申请日期" width="120">
            <template #default="{ row }">{{ date(row.applyDate) }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="260" show-overflow-tooltip />
        </el-table>
      </div>
    </section>

    <el-dialog v-model="resultVisible" width="540px" :show-close="false" class="result-dialog">
      <div class="result-box">
        <div class="result-icon"><el-icon><Check /></el-icon></div>
        <h2>分配成功</h2>
        <p>租约已生成，房源状态已更新为已租</p>

        <div class="result-card">
          <div class="result-row">
            <span>租约编号</span>
            <b class="mono">{{ result?.lease?.leaseNo }}</b>
          </div>
          <div class="result-row">
            <span>承租人</span>
            <b>{{ result?.employee?.empName }} · {{ result?.employee?.dept }}</b>
          </div>
          <div class="result-row">
            <span>分配房源</span>
            <b>{{ result?.space?.building }} {{ result?.space?.roomNo }} 室</b>
          </div>
          <div class="result-row">
            <span>入住日期</span>
            <b>{{ date(result?.lease?.checkInDate) }}</b>
          </div>
          <div class="result-row">
            <span>本年度应收租金</span>
            <b class="text-danger">¥ {{ plain(result?.currentAmount) }}</b>
          </div>
        </div>

        <div class="result-actions">
          <el-button @click="resetAll">继续分配</el-button>
          <el-button type="primary" @click="viewContract">查看电子合同</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addWaitlist,
  allocateLease,
  getEligibleEmployees,
  getEmployeeProfile,
  getPriceCalc,
  getVacantSpaces,
  getWaitlist
} from '@/api/lease'
import { date, plain } from '@/utils/format'

const router = useRouter()
const loading = ref(false)
const looking = ref(false)
const submitting = ref(false)
const empId = ref('')
const profile = ref(null)
const vacant = ref([])
const eligible = ref([])
const waitlist = ref([])
const priceRows = ref([])
const result = ref(null)
const resultVisible = ref(false)

const todayLocal = () => {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const form = reactive({
  spaceId: '',
  checkInDate: todayLocal(),
  remark: ''
})

const roomGroups = computed(() => {
  const map = new Map()
  for (const room of vacant.value) {
    if (!map.has(room.building)) map.set(room.building, [])
    map.get(room.building).push(room)
  }
  return [...map.entries()].map(([building, rooms]) => ({ building, rooms }))
})

const selectedRoom = computed(() => vacant.value.find((room) => room.spaceId === form.spaceId))
const roomPrice = computed(() => priceRows.value.find((row) => row.spaceId === form.spaceId))

const disableFuture = (time) => time.getTime() > Date.now()

async function lookup() {
  if (!empId.value.trim()) {
    ElMessage.warning('请输入教师工号')
    return
  }
  looking.value = true
  try {
    profile.value = await getEmployeeProfile(empId.value.trim())
    form.spaceId = ''
    if (!profile.value.eligible) {
      ElMessage.warning('该教师暂不符合分配条件，请查看核验原因')
    }
  } catch {
    profile.value = null
  } finally {
    looking.value = false
  }
}

function pickEmployee(item) {
  empId.value = item.empId
  lookup()
}

async function submit() {
  if (!profile.value?.eligible) {
    ElMessage.warning('请先完成教师资格核验')
    return
  }
  if (!form.spaceId) {
    ElMessage.warning('请选择分配房源')
    return
  }
  const room = selectedRoom.value
  try {
    await ElMessageBox.confirm(
      `确认为 ${profile.value.employee.empName} 分配 ${room.building} ${room.roomNo} 室，并于 ${form.checkInDate} 登记入住？`,
      '确认分配',
      { confirmButtonText: '确认分配', cancelButtonText: '再检查一下', type: 'warning' }
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    result.value = await allocateLease({
      empId: profile.value.employee.empId,
      spaceId: form.spaceId,
      checkInDate: form.checkInDate,
      remark: form.remark
    })
    resultVisible.value = true
    ElMessage.success('分配成功，租约已生成')
    await refreshBase()
  } finally {
    submitting.value = false
  }
}

async function enqueue() {
  if (!profile.value) return
  try {
    await addWaitlist({
      empId: profile.value.employee.empId,
      remark: '暂无空闲房源，申请进入轮候队列'
    })
    ElMessage.success('已加入轮候队列')
    await loadWaitlist()
  } catch {
    // 拦截器已提示
  }
}

function viewContract() {
  resultVisible.value = false
  router.push({ path: '/lease/leases', query: { id: result.value?.lease?.leaseId } })
}

function resetAll() {
  resultVisible.value = false
  result.value = null
  profile.value = null
  empId.value = ''
  form.spaceId = ''
  form.remark = ''
  form.checkInDate = todayLocal()
}

async function loadWaitlist() {
  waitlist.value = await getWaitlist()
}

async function refreshBase() {
  const [vac, elig, prices] = await Promise.all([
    getVacantSpaces(),
    getEligibleEmployees(),
    getPriceCalc(new Date().getFullYear())
  ])
  vacant.value = vac
  eligible.value = elig
  priceRows.value = prices
  await loadWaitlist()
}

onMounted(async () => {
  loading.value = true
  try {
    await refreshBase()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.alloc-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.06fr);
  gap: 16px;
}

.step-no {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  display: inline-grid;
  place-items: center;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  background: linear-gradient(145deg, #4f7ee8, #2f5fd0);
  margin-right: 8px;
}

.search-row {
  display: flex;
  gap: 10px;
}

.search-row .el-input {
  flex: 1;
}

.quick-picks {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 12px;
}

.quick-chip {
  border: 1px dashed #c9d7f5;
  background: #f7faff;
  color: #47617f;
  font-size: 11.5px;
  border-radius: 7px;
  padding: 4px 9px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}

.quick-chip:hover {
  border-color: var(--brand);
  color: var(--brand);
  background: #eef4ff;
}

.teacher-card {
  display: flex;
  gap: 14px;
  align-items: center;
  margin-top: 20px;
  padding: 17px;
  border-radius: 14px;
  background:
    radial-gradient(240px 120px at 100% 0%, rgba(47, 95, 208, 0.08), transparent 70%),
    linear-gradient(120deg, #f7faff, #fdfefe);
  border: 1px solid #e7eefb;
}

.teacher-avatar {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  font-size: 20px;
  font-weight: 700;
  color: #24478f;
  background: #fff;
  box-shadow: 0 10px 24px -16px rgba(18, 42, 92, 0.6);
  flex: none;
}

.teacher-main {
  min-width: 0;
  flex: 1;
}

.teacher-name {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.3px;
  flex-wrap: wrap;
}

.teacher-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--muted);
}

.teacher-tags {
  display: flex;
  gap: 7px;
  align-items: center;
  margin-top: 9px;
  flex-wrap: wrap;
}

.plain-tag {
  font-size: 11px;
  color: #5b6b83;
  background: #f0f4fa;
  border-radius: 5px;
  padding: 2px 7px;
}

.teacher-desc {
  margin-top: 14px;
}

.check-alert {
  margin-top: 14px;
}

.active-lease {
  margin-top: 14px;
}

.soft-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--muted);
  margin-bottom: 9px;
}

.soft-title .el-icon {
  color: var(--brand);
}

.lease-mini {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12.5px;
}

.lease-mini span {
  color: var(--muted);
  font-family: "Cascadia Mono", Consolas, monospace;
}

.lease-mini b {
  font-weight: 600;
}

.lease-mini em {
  margin-left: auto;
  font-style: normal;
  color: var(--danger);
  font-weight: 600;
}

.empty-holder {
  margin-top: 20px;
  min-height: 256px;
  border: 1px dashed #dbe5f4;
  border-radius: 13px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 7px;
  text-align: center;
  padding: 26px;
  background: #fbfcff;
}

.empty-icon {
  font-size: 34px;
  color: #b9c7de;
  margin-bottom: 3px;
}

.empty-holder b {
  font-size: 14px;
}

.empty-holder span {
  font-size: 12px;
  color: var(--muted);
  max-width: 320px;
  line-height: 1.6;
}

.hint-ids {
  margin-top: 8px;
  font-size: 10.5px !important;
  color: #9aa8bd !important;
  background: #f5f8ff;
  border-radius: 6px;
  padding: 5px 8px;
}

.room-card {
  border: 1px solid #e2ebfa;
  border-radius: 12px;
  padding: 15px 16px;
  background: #fbfcff;
  margin-bottom: 16px;
}

.room-card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
}

.room-card-head b {
  display: block;
  font-size: 14px;
}

.room-card-head span {
  display: block;
  font-size: 11px;
  color: var(--muted-2);
  font-family: "Cascadia Mono", Consolas, monospace;
  margin-top: 2px;
}

.room-metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-top: 14px;
}

.rm {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.rm span {
  font-size: 10.5px;
  color: var(--muted);
}

.rm b {
  font-size: 13px;
  font-weight: 600;
}

.rm b small {
  font-size: 10px;
  font-weight: 400;
  color: var(--muted);
}

.room-card-foot {
  margin-top: 13px;
  padding-top: 11px;
  border-top: 1px dashed #e3eaf6;
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 11.5px;
  color: var(--muted);
}

.room-card-foot b {
  font-size: 16px;
  color: var(--brand);
  font-weight: 700;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.alloc-tips {
  display: flex;
  gap: 9px;
  align-items: flex-start;
  font-size: 11.5px;
  color: #6f7f96;
  background: #f6f9ff;
  border-radius: 9px;
  padding: 10px 12px;
  line-height: 1.65;
  margin-bottom: 16px;
}

.alloc-tips .el-icon {
  color: var(--brand);
  margin-top: 2px;
  flex: none;
}

.confirm-btn {
  width: 100%;
  height: 46px;
  font-size: 14px;
  letter-spacing: 0.5px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2f5fd0, #1d4295);
  border: none;
}

.no-vacancy {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 14px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #fdf8ec;
  border: 1px solid #f2e4c2;
  font-size: 12px;
  color: #8c742f;
}

.no-vacancy > .el-icon {
  font-size: 18px;
  color: #c9821c;
  flex: none;
}

.no-vacancy b {
  display: block;
  font-size: 12.5px;
}

.no-vacancy span {
  display: block;
  font-size: 11px;
  margin-top: 2px;
}

.no-vacancy .el-button {
  margin-left: auto;
}

.result-box {
  text-align: center;
  padding: 8px 4px 4px;
}

.result-icon {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  margin: 0 auto 14px;
  display: grid;
  place-items: center;
  font-size: 28px;
  color: #fff;
  background: linear-gradient(145deg, #35b07d, #1f9d6b);
  box-shadow: 0 14px 30px -16px rgba(31, 157, 107, 0.8);
}

.result-box h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
}

.result-box > p {
  margin: 6px 0 20px;
  font-size: 12.5px;
  color: var(--muted);
}

.result-card {
  text-align: left;
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  overflow: hidden;
}

.result-row {
  display: flex;
  justify-content: space-between;
  gap: 20px;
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
  text-align: right;
  font-weight: 600;
}

.result-actions {
  display: flex;
  gap: 10px;
  justify-content: center;
  margin-top: 20px;
}

.level-tag {
  display: inline-flex;
  font-size: 11px;
  font-weight: 600;
  padding: 3px 8px;
  border-radius: 6px;
}

.level-a {
  color: #8a5a00;
  background: linear-gradient(135deg, #fdf0c8, #f9e2a0);
}

.level-b {
  color: #5b46b8;
  background: #efebff;
}

.level-c {
  color: #1b6f8f;
  background: #e6f6fb;
}

.level-d {
  color: #51627e;
  background: #eef2f8;
}

@media (max-width: 1200px) {
  .alloc-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .room-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
