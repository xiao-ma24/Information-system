<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">TALENT VERIFICATION</div>
        <h1>人才资格核验</h1>
        <p class="page-desc">
          对接人事处人才库，对新入职教师与引进人才进行资格核验。核验通过后，教师方可进入周转住房分配流程。
        </p>
      </div>
      <div class="page-actions">
        <el-button @click="policyVisible = true">
          <el-icon><Reading /></el-icon>人才认定标准
        </el-button>
      </div>
    </div>

    <div class="stat-grid compact">
      <div class="mini-stat pending">
        <span>待审核申报</span>
        <b>{{ counts.pending }}</b>
        <em>人</em>
      </div>
      <div class="mini-stat pass">
        <span>核验通过</span>
        <b>{{ counts.pass }}</b>
        <em>人</em>
      </div>
      <div class="mini-stat reject">
        <span>核验驳回</span>
        <b>{{ counts.reject }}</b>
        <em>人</em>
      </div>
      <div class="mini-stat total">
        <span>人才档案总量</span>
        <b>{{ allTalents.length }}</b>
        <em>人</em>
      </div>
    </div>

    <section class="panel">
      <div class="panel-head with-border">
        <div class="filter-pills">
          <button
            v-for="item in statusTabs"
            :key="String(item.value)"
            class="pill"
            :class="{ active: status === item.value }"
            @click="status = item.value"
          >
            {{ item.label }}
            <span>{{ item.count }}</span>
          </button>
        </div>
        <div class="panel-tools">
          <el-input
            v-model="keyword"
            placeholder="搜索工号 / 姓名 / 院系 / 专业"
            clearable
            style="width: 260px"
            :prefix-icon="Search"
          />
        </div>
      </div>

      <div class="panel-body flush">
        <el-table :data="filtered" empty-text="没有符合条件的人才申报">
          <el-table-column label="教师" min-width="172">
            <template #default="{ row }">
              <div class="person-cell">
                <div class="avatar" :class="{ gold: row.verifyStatus === 0 }">
                  {{ row.empName.slice(0, 1) }}
                </div>
                <div class="person-meta">
                  <b>{{ row.empName }}</b>
                  <span class="mono">{{ row.empId }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="院系 / 职称" min-width="210">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.dept }}</b>
                <span>{{ row.titleLevel }} · {{ row.hireTypeText }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="学历 / 院校" min-width="210">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.education }}</b>
                <span>{{ row.gradSchool }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="人才层次" width="132">
            <template #default="{ row }">
              <span class="level-tag" :class="'level-' + (row.talentLevel || 'D').toLowerCase()">
                {{ row.talentLevel }} 类 · {{ levelShort(row.talentLevel) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="申报日期" width="112">
            <template #default="{ row }">{{ date(row.applyDate) }}</template>
          </el-table-column>
          <el-table-column label="核验状态" width="104">
            <template #default="{ row }">
              <span class="status-tag" :class="statusClass(row.verifyStatus)">
                {{ row.verifyStatusText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="核验人 / 时间" min-width="150">
            <template #default="{ row }">
              <template v-if="row.verifyBy">
                <div class="room-line">
                  <b>{{ row.verifyBy }}</b>
                  <span>{{ dateTime(row.verifyTime) }}</span>
                </div>
              </template>
              <span v-else class="muted-sm">待人事处核验</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="128" align="right" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.verifyStatus === 0"
                link
                type="warning"
                @click="openVerify(row)"
              >
                核验
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel-foot table-foot">
        <span>共 {{ filtered.length }} 条申报记录</span>
        <span class="muted-sm">核验通过后自动获得周转住房分配资格</span>
      </div>
    </section>

    <!-- 详情抽屉 -->
    <el-drawer v-model="drawerVisible" size="760px" :with-header="false">
      <div v-if="detail" class="detail-wrap">
        <div class="detail-top">
          <div class="detail-avatar">{{ detail.talent.empName.slice(0, 1) }}</div>
          <div class="detail-id">
            <div class="detail-name">
              {{ detail.talent.empName }}
              <span class="level-tag" :class="'level-' + (detail.talent.talentLevel || 'd').toLowerCase()">
                {{ detail.talentLevelText }}
              </span>
              <span class="status-tag" :class="statusClass(detail.talent.verifyStatus)">
                {{ detail.statusText }}
              </span>
            </div>
            <div class="detail-sub">
              {{ detail.employee?.dept || '—' }} · {{ detail.talent.titleLevel }} ·
              <span class="mono">{{ detail.talent.empId }}</span>
            </div>
          </div>
          <el-button class="close-btn" link @click="drawerVisible = false">
            <el-icon><Close /></el-icon>
          </el-button>
        </div>

        <div class="detail-section">
          <div class="section-title">申报信息</div>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="最高学历">{{ detail.talent.education }}</el-descriptions-item>
            <el-descriptions-item label="学位">{{ detail.talent.degree }}</el-descriptions-item>
            <el-descriptions-item label="毕业院校">{{ detail.talent.gradSchool }}</el-descriptions-item>
            <el-descriptions-item label="所学专业">{{ detail.talent.major }}</el-descriptions-item>
            <el-descriptions-item label="职称">{{ detail.talent.titleLevel }}</el-descriptions-item>
            <el-descriptions-item label="年龄">{{ detail.age }} 岁</el-descriptions-item>
            <el-descriptions-item label="入职类型">{{ hireTypeText(detail.talent.hireType) }}</el-descriptions-item>
            <el-descriptions-item label="申报日期">{{ date(detail.talent.applyDate) }}</el-descriptions-item>
            <el-descriptions-item label="安家补贴">
              {{ detail.talent.subsidy ? (Number(detail.talent.subsidy) / 10000).toFixed(0) + ' 万元' : '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="聘期">{{ detail.talent.contractYears }} 年</el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section" v-if="detail.policy">
          <div class="section-title">人才认定标准</div>
          <div class="policy-card">
            <div class="policy-head">
              <b>{{ detail.policy.talentLevel }} 类 · {{ detail.policy.levelName }}</b>
              <span>住房面积标准 {{ detail.policy.houseArea }}</span>
            </div>
            <p>{{ detail.policy.conditionDesc }}</p>
            <div class="policy-meta">
              <span>安家补贴 {{ (Number(detail.policy.subsidy) / 10000).toFixed(0) }} 万元</span>
              <span>分配优先级 {{ detail.policy.priority }}</span>
            </div>
          </div>
        </div>

        <div class="detail-section">
          <div class="section-title">核验意见</div>
          <el-alert
            v-if="detail.talent.verifyStatus === 2"
            type="error"
            :closable="false"
            show-icon
            :title="detail.talent.verifyRemark || '未填写核验意见'"
          />
          <el-alert
            v-else-if="detail.talent.verifyStatus === 1"
            type="success"
            :closable="false"
            show-icon
            :title="detail.talent.verifyRemark || '核验通过'"
          />
          <el-alert
            v-else
            type="warning"
            :closable="false"
            show-icon
            title="申报材料已收齐，等待人才工作领导小组会评"
          />
        </div>

        <div class="detail-section">
          <div class="section-title">核验流程</div>
          <el-timeline class="timeline">
            <el-timeline-item
              v-for="log in detail.logs"
              :key="log.logId"
              :timestamp="dateTime(log.logTime)"
              :type="log.result === '通过' ? 'success' : log.result === '驳回' ? 'danger' : 'primary'"
              placement="top"
            >
              <div class="log-title">
                {{ log.action }}
                <span class="log-result">{{ log.result }}</span>
              </div>
              <div class="log-remark">{{ log.remark }}</div>
              <div class="log-op">操作人：{{ log.operator }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>

        <div class="drawer-actions" v-if="detail.talent.verifyStatus === 0">
          <el-button type="danger" plain @click="openVerify(detail.talent, false)">驳回申请</el-button>
          <el-button type="primary" @click="openVerify(detail.talent, true)">核验通过</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 核验对话框 -->
    <el-dialog v-model="verifyVisible" title="人才资格核验" width="560px" destroy-on-close>
      <div class="verify-head" v-if="verifyTarget">
        <div class="avatar gold">{{ verifyTarget.empName.slice(0, 1) }}</div>
        <div>
          <b>{{ verifyTarget.empName }}</b>
          <span>{{ verifyTarget.dept || '—' }} · {{ verifyTarget.talentLevelText || levelText(verifyTarget.talentLevel) }}</span>
        </div>
      </div>

      <el-form label-position="top">
        <el-form-item label="核验结论">
          <el-radio-group v-model="verifyForm.pass" class="verify-radio">
            <el-radio :value="true" border>通过核验，纳入住房保障</el-radio>
            <el-radio :value="false" border>驳回申请，补充材料</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="verifyForm.pass ? '核验意见（选填）' : '驳回原因（必填，不少于 5 字）'">
          <el-input
            v-model="verifyForm.remark"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            :placeholder="
              verifyForm.pass
                ? '经核验，申报材料真实有效，符合人才认定条件。'
                : '请具体说明不通过原因，便于教师补充材料后重新申报。'
            "
          />
        </el-form-item>
      </el-form>

      <div class="verify-tip">
        <el-icon><WarningFilled /></el-icon>
        核验结论提交后写入人才档案与核验日志，作为周转住房分配的前置条件。
      </div>

      <template #footer>
        <el-button @click="verifyVisible = false">取消</el-button>
        <el-button type="primary" :loading="verifying" @click="submitVerify">提交核验结论</el-button>
      </template>
    </el-dialog>

    <!-- 认定标准 -->
    <el-dialog v-model="policyVisible" title="人才认定与住房保障标准" width="760px">
      <el-table :data="policies" size="small">
        <el-table-column label="层次" width="142">
          <template #default="{ row }">
            <span class="level-tag" :class="'level-' + row.talentLevel.toLowerCase()">
              {{ row.talentLevel }} 类 · {{ row.levelName }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="conditionDesc" label="认定条件" min-width="320" />
        <el-table-column label="安家补贴" width="112" align="right">
          <template #default="{ row }">{{ (Number(row.subsidy) / 10000).toFixed(0) }} 万</template>
        </el-table-column>
        <el-table-column prop="houseArea" label="住房标准" width="110" align="center" />
        <el-table-column prop="priority" label="优先级" width="80" align="center" />
      </el-table>
      <div class="policy-note">
        说明：以上标准为课程设计模拟数据，仅用于演示人才层次与周转住房面积、补贴的关联关系。
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { getTalentDetail, getTalentPolicies, getTalents, verifyTalent } from '@/api/lease'
import { date, dateTime } from '@/utils/format'

const loading = ref(false)
const verifying = ref(false)
const allTalents = ref([])
const status = ref(null)
const keyword = ref('')

const drawerVisible = ref(false)
const detail = ref(null)

const verifyVisible = ref(false)
const verifyTarget = ref(null)
const verifyForm = reactive({ pass: true, remark: '' })

const policyVisible = ref(false)
const policies = ref([])

const counts = computed(() => ({
  pending: allTalents.value.filter((t) => t.verifyStatus === 0).length,
  pass: allTalents.value.filter((t) => t.verifyStatus === 1).length,
  reject: allTalents.value.filter((t) => t.verifyStatus === 2).length
}))

const statusTabs = computed(() => [
  { label: '全部申报', value: null, count: allTalents.value.length },
  { label: '待审核', value: 0, count: counts.value.pending },
  { label: '已通过', value: 1, count: counts.value.pass },
  { label: '已驳回', value: 2, count: counts.value.reject }
])

const filtered = computed(() => {
  const kw = keyword.value.trim()
  return allTalents.value.filter((item) => {
    if (status.value !== null && item.verifyStatus !== status.value) return false
    if (kw) {
      const text = `${item.empId}${item.empName}${item.dept}${item.major}${item.gradSchool}`
      if (!text.includes(kw)) return false
    }
    return true
  })
})

const levelShort = (level) =>
  ({ A: '领军', B: '拔尖', C: '青年英才', D: '青年骨干' }[level] || '未定级')
const levelText = (level) =>
  ({ A: 'A 类 领军人才', B: 'B 类 拔尖人才', C: 'C 类 青年英才', D: 'D 类 青年骨干' }[level] || '未定级')
const statusClass = (value) => ({ 0: 'pending', 1: 'pass', 2: 'reject' }[value] || '')
const hireTypeText = (value) => (value === 2 ? '引进人才' : '新入职教师')

async function load() {
  loading.value = true
  try {
    allTalents.value = await getTalents()
  } finally {
    loading.value = false
  }
}

async function openDetail(row) {
  drawerVisible.value = true
  detail.value = null
  try {
    detail.value = await getTalentDetail(row.empId)
  } catch {
    drawerVisible.value = false
  }
}

function openVerify(row, pass = true) {
  verifyTarget.value = row
  verifyForm.pass = pass
  verifyForm.remark = pass ? '经核验，申报材料真实有效，符合相应人才层次认定条件。' : ''
  verifyVisible.value = true
}

async function submitVerify() {
  if (!verifyTarget.value) return
  if (!verifyForm.pass && verifyForm.remark.trim().length < 5) {
    ElMessage.warning('驳回时必须填写不少于 5 个字的核验意见')
    return
  }
  verifying.value = true
  try {
    await verifyTalent(verifyTarget.value.empId, {
      pass: verifyForm.pass,
      remark: verifyForm.remark.trim()
    })
    ElMessage.success(verifyForm.pass ? '核验通过，已纳入住房保障范围' : '已驳回该申报')
    verifyVisible.value = false
    await load()
    if (drawerVisible.value && detail.value) {
      detail.value = await getTalentDetail(detail.value.talent.empId)
    }
  } finally {
    verifying.value = false
  }
}

onMounted(async () => {
  await load()
  try {
    policies.value = await getTalentPolicies()
  } catch {
    policies.value = []
  }
})
</script>

<style scoped>
.stat-grid.compact {
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.mini-stat {
  background: #fff;
  border: 1px solid rgba(28, 63, 143, 0.07);
  border-radius: 14px;
  padding: 14px 18px;
  display: flex;
  align-items: baseline;
  gap: 6px;
  box-shadow: var(--shadow-card);
}

.mini-stat span {
  font-size: 12.5px;
  color: var(--muted);
}

.mini-stat b {
  margin-left: auto;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.6px;
}

.mini-stat em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted-2);
}

.mini-stat.pending b {
  color: var(--warning);
}

.mini-stat.pass b {
  color: var(--success);
}

.mini-stat.reject b {
  color: var(--danger);
}

.mini-stat.total b {
  color: var(--brand);
}

.filter-pills {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.pill {
  border: 1px solid transparent;
  background: #f5f7fc;
  color: var(--muted);
  font-size: 12.5px;
  padding: 7px 13px;
  border-radius: 9px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 7px;
  font-family: inherit;
  transition: all 0.18s ease;
}

.pill span {
  font-size: 11px;
  color: #93a0b3;
  background: #fff;
  border-radius: 8px;
  padding: 0 6px;
  line-height: 17px;
}

.pill.active {
  background: var(--brand-soft);
  border-color: #c9d7f5;
  color: var(--brand-deep);
  font-weight: 600;
}

.pill.active span {
  color: var(--brand);
}

.table-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}

.level-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 6px;
  white-space: nowrap;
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

.detail-wrap {
  display: flex;
  flex-direction: column;
  gap: 22px;
  padding: 4px 6px 20px;
}

.detail-top {
  display: flex;
  align-items: center;
  gap: 16px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line-soft);
}

.detail-avatar {
  width: 58px;
  height: 58px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  font-size: 21px;
  font-weight: 700;
  color: #24478f;
  background: linear-gradient(145deg, #e7efff, #f7faff);
  flex: none;
}

.detail-id {
  flex: 1;
  min-width: 0;
}

.detail-name {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.3px;
}

.detail-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--muted);
}

.close-btn {
  font-size: 18px;
  color: #9aa8bd;
}

.detail-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.section-title {
  font-size: 13.5px;
  font-weight: 650;
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-title::before {
  content: "";
  width: 3px;
  height: 13px;
  border-radius: 2px;
  background: linear-gradient(180deg, var(--brand), #89a9ed);
}

.policy-card {
  border: 1px solid #f0e3bf;
  background: linear-gradient(180deg, #fffdf7, #fffaf0);
  border-radius: 12px;
  padding: 15px 17px;
}

.policy-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: baseline;
  flex-wrap: wrap;
}

.policy-head b {
  font-size: 13.5px;
  color: #7a5b10;
}

.policy-head span {
  font-size: 11.5px;
  color: #a8730f;
  background: rgba(201, 162, 39, 0.12);
  border-radius: 20px;
  padding: 2px 9px;
}

.policy-card p {
  margin: 9px 0;
  font-size: 12.5px;
  color: #6d6250;
  line-height: 1.7;
}

.policy-meta {
  display: flex;
  gap: 18px;
  font-size: 11.5px;
  color: #9a8a66;
}

.timeline {
  padding-left: 4px;
  margin-top: 4px;
}

.log-title {
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.log-result {
  font-size: 11px;
  font-weight: 500;
  color: var(--brand);
  background: var(--brand-soft);
  border-radius: 5px;
  padding: 1px 7px;
}

.log-remark {
  margin-top: 5px;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.6;
}

.log-op {
  margin-top: 4px;
  font-size: 11px;
  color: var(--muted-2);
}

.drawer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 8px;
  border-top: 1px solid var(--line-soft);
}

.verify-head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 11px;
  background: #f8faff;
  margin-bottom: 18px;
}

.verify-head b {
  display: block;
  font-size: 14px;
}

.verify-head span {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--muted);
}

.verify-radio {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.verify-radio :deep(.el-radio) {
  margin-right: 0;
  border-radius: 9px;
  height: auto;
  padding: 9px 13px;
}

.verify-tip {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  margin-top: 6px;
  padding: 10px 12px;
  border-radius: 9px;
  background: #fdf8ec;
  font-size: 12px;
  color: #8c742f;
  line-height: 1.6;
}

.verify-tip .el-icon {
  margin-top: 2px;
  flex: none;
}

.policy-note {
  margin-top: 14px;
  font-size: 11.5px;
  color: var(--muted);
  line-height: 1.6;
}

@media (max-width: 1200px) {
  .stat-grid.compact {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
