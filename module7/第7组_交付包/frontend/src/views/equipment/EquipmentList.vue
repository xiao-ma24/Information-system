<template>
  <div class="page">
    <!-- ============ 概览 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">设备资产概览</span>
          <div>
            <el-button size="small" type="warning" plain @click="scrapVisible = true">
              <el-icon><Delete /></el-icon> 资产报废
            </el-button>
            <el-button size="small" @click="openRates">租金费率</el-button>
            <el-button size="small" @click="doRefreshOverdue">刷新逾期</el-button>
            <el-button size="small" :icon="Refresh" @click="loadAll">刷新</el-button>
          </div>
        </div>
      </template>

      <div class="stat-bar">
        <div class="stat-item">
          <div class="stat-name">在册资产</div>
          <div class="stat-num"><span class="big">{{ stat.assetTotal }}</span> 件</div>
        </div>
        <div class="stat-item">
          <div class="stat-name">可借出</div>
          <div class="stat-num"><span class="big free">{{ stat.available }}</span> 件</div>
        </div>
        <div class="stat-item">
          <div class="stat-name">借出中</div>
          <div class="stat-num"><span class="big lent">{{ stat.lent }}</span> 件</div>
        </div>
        <div class="stat-item" :class="{ audit: stat.pendingAudit > 0 }">
          <div class="stat-name">待审核</div>
          <div class="stat-num"><span class="big audit-num">{{ stat.pendingAudit }}</span> 笔</div>
          <div class="rate">校外借用申请</div>
        </div>
        <div class="stat-item" :class="{ 'danger-item': stat.overdue > 0 }">
          <div class="stat-name">已逾期</div>
          <div class="stat-num"><span class="big overdue">{{ stat.overdue }}</span> 件</div>
          <div class="rate" v-if="stat.overdue > 0">原值 {{ stat.overdueValue }} 元</div>
        </div>
      </div>

      <!-- 校外租金 -->
      <div class="rent-bar" v-if="stat.offsiteCount > 0">
        <span class="rent-label">校外借用租金</span>
        <span class="rent-item">共 {{ stat.offsiteCount }} 笔</span>
        <span class="rent-item">应收合计 <b>{{ fmt(stat.rentTotal) }}</b> 元</span>
        <span class="rent-item warn">未收 <b>{{ fmt(stat.rentUnpaid) }}</b> 元</span>
      </div>

      <!-- 按类别 -->
      <div class="type-bar">
        <div v-for="t in typeStats" :key="t.assetType" class="type-item"
             :class="{ active: query.assetType === t.assetType }"
             @click="filterType(t.assetType)">
          <span class="type-name">{{ t.typeName }}</span>
          <span class="type-num">{{ t.count }}</span>
          <span class="type-sub">借出 {{ t.lent }}</span>
        </div>
        <div class="type-item" :class="{ active: !query.assetType }" @click="filterType(null)">
          <span class="type-name">全部</span>
          <span class="type-num">{{ stat.assetTotal }}</span>
        </div>
      </div>
    </el-card>

    <!-- ============ 资产台账 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">资产台账</span>
          <div class="filters">
            <el-select v-model="query.assetStatus" placeholder="全部状态" clearable
                       size="small" style="width: 110px" @change="reloadAssets">
              <el-option label="在用" value="1" />
              <el-option label="闲置" value="2" />
              <el-option label="借出" value="4" />
              <el-option label="报废" value="3" />
            </el-select>
            <el-input v-model="query.keyword" placeholder="搜索名称/编号" clearable
                      size="small" style="width: 180px" @keyup.enter="reloadAssets" />
            <el-button size="small" type="primary" @click="reloadAssets">查询</el-button>
          </div>
        </div>
      </template>

      <el-table :data="assets" v-loading="assetLoading" stripe border size="small">
        <el-table-column prop="assetNo" label="资产编号" width="140" />
        <el-table-column prop="assetName" label="资产名称" min-width="145" />
        <el-table-column prop="typeName" label="类别" width="95" align="center" />
        <el-table-column label="原值" width="110" align="right">
          <template #default="{ row }">{{ fmt(row.origValue) }} 元</template>
        </el-table-column>
        <el-table-column label="日费率" width="90" align="center">
          <template #default="{ row }">
            <span class="rate-tag">{{ row.rateText }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.assetStatus)" size="small">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="借用情况" min-width="170">
          <template #default="{ row }">
            <div v-if="row.borrowed" class="borrow-cell">
              <el-tag :type="row.borrowScope === '1' ? 'danger' : 'primary'"
                      size="small" effect="plain">
                {{ row.scopeName }}
              </el-tag>
              <span class="who">{{ row.empName }}</span>
              <el-tag v-if="row.borrowScope === '1' && row.auditStatus !== '2'"
                      type="warning" size="small">{{ row.auditStatusName }}</el-tag>
              <span v-if="row.overdue" class="danger">已逾期</span>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" align="center">
          <template #default="{ row }">
            <template v-if="row.canBorrow">
              <el-button link type="primary" size="small" @click="openBorrow(row)">校内借出</el-button>
              <el-button link type="danger" size="small" @click="openOffsite(row)">校外借用</el-button>
            </template>
            <el-button link type="info" size="small" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
        :total="assetTotal" :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper" size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadAssets" @size-change="reloadAssets" />
    </el-card>

    <!-- ============ 借用记录 ============ -->
    <el-card shadow="never" class="section">
      <template #header>
        <div class="card-head">
          <span class="title">借用记录</span>
          <div class="filters">
            <el-radio-group v-model="borrowQuery.borrowScope" size="small" @change="reloadBorrows">
              <el-radio-button label="">全部</el-radio-button>
              <el-radio-button label="1">校外</el-radio-button>
              <el-radio-button label="2">校内</el-radio-button>
            </el-radio-group>
            <el-radio-group v-model="borrowQuery.borrowStatus" size="small" @change="reloadBorrows">
              <el-radio-button label="">不限</el-radio-button>
              <el-radio-button label="1">借出中</el-radio-button>
              <el-radio-button label="3">已逾期</el-radio-button>
              <el-radio-button label="2">已归还</el-radio-button>
            </el-radio-group>
            <el-input v-model="borrowQuery.keyword" placeholder="搜索资产/借用人"
                      clearable size="small" style="width: 160px" @keyup.enter="reloadBorrows" />
          </div>
        </div>
      </template>

      <el-table :data="borrows" v-loading="borrowLoading" stripe border size="small">
        <el-table-column prop="borrowId" label="单号" width="60" align="center" />
        <el-table-column prop="assetName" label="资产" min-width="130" />
        <el-table-column label="范围" width="70" align="center">
          <template #default="{ row }">
            <el-tag :type="row.borrowScope === '1' ? 'danger' : 'primary'"
                    size="small" effect="plain">{{ row.scopeName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="借用人/单位" min-width="140">
          <template #default="{ row }">
            <span v-if="row.borrowScope === '1'">{{ row.borrowerUnit }}</span>
            <span v-else>{{ row.empName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="borrowDate" label="借出" width="100" />
        <el-table-column prop="dueDate" label="应还" width="100" />
        <el-table-column label="租金" width="105" align="right">
          <template #default="{ row }">
            <span v-if="row.borrowScope === '1'">
              <b>{{ fmt(row.rentAmount) }}</b>
              <span v-if="row.rentPayStatus === '1'" class="paid">已缴</span>
            </span>
            <span v-else class="muted">免</span>
          </template>
        </el-table-column>
        <el-table-column label="审核" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.borrowScope === '1'" size="small"
                    :type="auditTag(row.auditStatus)">{{ row.auditStatusName }}</el-tag>
            <span v-else class="muted">免审</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="105" align="center">
          <template #default="{ row }">
            <el-tag :type="borrowTag(row.borrowStatus)" size="small">{{ row.statusName }}</el-tag>
            <span v-if="row.overdueDays" class="danger small">{{ row.overdueDays }}天</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center">
          <template #default="{ row }">
            <template v-if="row.borrowScope === '1' && row.auditStatus === '0'">
              <el-button link type="primary" size="small" @click="openAudit(row, 1)">初审</el-button>
            </template>
            <template v-else-if="row.borrowScope === '1' && row.auditStatus === '1'">
              <el-button link type="warning" size="small" @click="openAudit(row, 2)">终审</el-button>
            </template>
            <el-button v-if="row.borrowStatus !== '2' && (row.borrowScope === '2' || row.auditStatus === '2')"
                       link type="warning" size="small" @click="doReturn(row)">归还</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="borrowQuery.pageNum" v-model:page-size="borrowQuery.pageSize"
        :total="borrowTotal" :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next" size="small"
        style="margin-top: 12px; justify-content: flex-end"
        @current-change="loadBorrows" @size-change="reloadBorrows" />
    </el-card>
    <!-- ============ 资产报废管理弹窗 ============ -->
    <AssetScrapDialog v-model="scrapVisible" />


    <!-- ============ 校内借出弹窗 ============ -->
    <el-dialog v-model="borrowVisible" title="校内借用登记" width="500px" destroy-on-close>
      <el-alert type="success" :closable="false" show-icon style="margin-bottom:12px">
        校内借用免审核、不收费，登记即可借出
      </el-alert>
      <el-form label-width="90px">
        <el-form-item label="资产">
          <el-input :model-value="borrowForm.assetName" disabled />
        </el-form-item>
        <el-form-item label="借用人">
          <el-select v-model="borrowForm.empId" filterable placeholder="选择借用人" style="width:100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="借出日期">
          <el-date-picker v-model="borrowForm.borrowDate" type="date"
                          value-format="YYYY-MM-DD" style="width:100%" />
        </el-form-item>
        <el-form-item label="应还日期">
          <el-date-picker v-model="borrowForm.dueDate" type="date"
                          value-format="YYYY-MM-DD" style="width:100%" />
        </el-form-item>
        <el-form-item label="用途">
          <el-input v-model="borrowForm.purpose" placeholder="如：本科实验教学使用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="borrowVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doBorrow">确认借出</el-button>
      </template>
    </el-dialog>

    <!-- ============ 校外借用弹窗 ============ -->
    <el-dialog v-model="offsiteVisible" title="校外借用申请" width="620px" destroy-on-close>
      <el-alert type="error" :closable="false" show-icon style="margin-bottom:12px">
        校外借用需两级审核（设备管理员初审 → 设备处负责人终审），并按原值比例收取租金
      </el-alert>

      <el-form label-width="105px">
        <el-form-item label="资产">
          <el-input :model-value="`${offsiteForm.assetName}（原值 ${fmt(offsiteForm.origValue)} 元）`" disabled />
        </el-form-item>
        <el-form-item label="借用单位" required>
          <el-input v-model="offsiteForm.borrowerUnit" placeholder="如：北京中科材料研究院" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="offsiteForm.borrowerContact" placeholder="姓名及电话" />
        </el-form-item>
        <el-form-item label="校内申请人">
          <el-select v-model="offsiteForm.empId" filterable placeholder="选择校内担保人" style="width:100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="借出日期">
          <el-date-picker v-model="offsiteForm.borrowDate" type="date" value-format="YYYY-MM-DD"
                          style="width:100%" @change="onRentDateChange" />
        </el-form-item>
        <el-form-item label="应还日期">
          <el-date-picker v-model="offsiteForm.dueDate" type="date" value-format="YYYY-MM-DD"
                          style="width:100%" @change="onRentDateChange" />
        </el-form-item>
        <el-form-item label="借用用途" required>
          <el-input v-model="offsiteForm.purpose" placeholder="如：第三方材料检测服务" />
        </el-form-item>
        <el-form-item label="合同编号">
          <el-input v-model="offsiteForm.contractNo" placeholder="选填，留空自动生成" />
        </el-form-item>
      </el-form>

      <!-- 租金试算 -->
      <div class="rent-preview" v-if="rentPreview">
        <div class="rp-title">租金核算</div>
        <div class="rp-row">
          <span>借用天数</span><b>{{ rentPreview.rentDays }} 天</b>
        </div>
        <div class="rp-row">
          <span>日费率</span><b>{{ ratePercent(rentPreview.unitPrice) }} / 天</b>
        </div>
        <div class="rp-row">
          <span>时长折扣</span><b>{{ rentPreview.discount }}</b>
        </div>
        <div class="rp-row formula">
          <span>算式</span><b>{{ rentPreview.formula }}</b>
        </div>
        <div class="rp-row total">
          <span>预计租金</span><b>{{ fmt(rentPreview.rentAmount) }} 元</b>
        </div>
      </div>
      <el-alert v-else type="info" :closable="false" style="margin-top:8px">
        选择借出与应还日期后自动核算租金
      </el-alert>

      <template #footer>
        <el-button @click="offsiteVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="doOffsite">提交并进入审核</el-button>
      </template>
    </el-dialog>

    <!-- ============ 审核弹窗 ============ -->
    <el-dialog v-model="auditVisible" :title="`校外借用${auditForm.stage === 1 ? '初审' : '终审'}`"
               width="560px" destroy-on-close>
      <el-descriptions :column="2" border size="small" style="margin-bottom:14px">
        <el-descriptions-item label="资产">{{ auditForm.assetName }}</el-descriptions-item>
        <el-descriptions-item label="借用单位">{{ auditForm.borrowerUnit }}</el-descriptions-item>
        <el-descriptions-item label="借出日期">{{ auditForm.borrowDate }}</el-descriptions-item>
        <el-descriptions-item label="应还日期">{{ auditForm.dueDate }}</el-descriptions-item>
        <el-descriptions-item label="借用天数">{{ auditForm.rentDays }} 天</el-descriptions-item>
        <el-descriptions-item label="预计租金">
          <b class="rent-num">{{ fmt(auditForm.rentAmount) }} 元</b>
        </el-descriptions-item>
        <el-descriptions-item label="用途" :span="2">{{ auditForm.purpose }}</el-descriptions-item>
        <el-descriptions-item label="合同编号" :span="2">{{ auditForm.contractNo || '—' }}</el-descriptions-item>
      </el-descriptions>

      <el-alert v-if="auditForm.stage === 1 && auditForm.auditor1Opinion"
                type="success" :closable="false" style="margin-bottom:12px">
        初审意见：{{ auditForm.auditor1Opinion }}
      </el-alert>

      <el-form label-width="90px">
        <el-form-item label="审核人">
          <el-select v-model="auditForm.auditorId" filterable style="width:100%">
            <el-option v-for="e in employees" :key="e.empId"
                       :label="`${e.empName}（${e.employeeTitle}）`" :value="e.empId" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="auditForm.opinion" type="textarea" :rows="2"
                    :placeholder="auditForm.stage === 1 ? '如：材料齐全，同意借用' : '如：符合对外服务规定，批准'" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="doAudit(2)">驳回</el-button>
        <el-button type="primary" :loading="submitting" @click="doAudit(1)">
          {{ auditForm.stage === 1 ? '初审通过' : '终审批准' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- ============ 详情弹窗 ============ -->
    <el-dialog v-model="detailVisible" title="资产详情" width="700px">
      <div v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="资产编号">{{ detail.assetNo }}</el-descriptions-item>
          <el-descriptions-item label="资产名称">{{ detail.assetName }}</el-descriptions-item>
          <el-descriptions-item label="类别">{{ detail.typeName }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusTag(detail.assetStatus)">{{ detail.statusName }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="规格型号" :span="2">{{ detail.spec }}</el-descriptions-item>
          <el-descriptions-item label="原值">{{ fmt(detail.origValue) }} 元</el-descriptions-item>
          <el-descriptions-item label="校外日费率">{{ detail.rateText }}</el-descriptions-item>
        </el-descriptions>

        <div class="history-title">借用历史</div>
        <el-table :data="detail.history" size="small" border max-height="280">
          <el-table-column prop="scopeName" label="范围" width="66" align="center" />
          <el-table-column prop="empName" label="借用人/单位" min-width="130" show-overflow-tooltip />
          <el-table-column prop="borrowDate" label="借出" width="100" />
          <el-table-column prop="dueDate" label="应还" width="100" />
          <el-table-column label="租金" width="95" align="right">
            <template #default="{ row }">
              <span v-if="row.borrowScope === '1'">{{ fmt(row.rentAmount) }}</span>
              <span v-else class="muted">免</span>
            </template>
          </el-table-column>
          <el-table-column prop="statusName" label="状态" width="85" align="center" />
        </el-table>
        <el-empty v-if="!detail.history.length" description="暂无借用记录" :image-size="50" />
      </div>
    </el-dialog>

    <!-- ============ 费率表弹窗 ============ -->
    <el-dialog v-model="ratesVisible" title="校外借用租金费率" width="480px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px">
        租金 = 资产原值 × 日费率 × 借用天数 × 时长折扣
      </el-alert>
      <el-table :data="ratesList" size="small" border>
        <el-table-column prop="type" label="资产类别" />
        <el-table-column prop="rate" label="日费率（占原值）" align="center" />
      </el-table>
      <div class="discount-note">
        <div class="dn-title">时长折扣</div>
        <div>≤ 7 天：不打折（1.00）</div>
        <div>8 ~ 30 天：8 折（0.80）</div>
        <div>&gt; 30 天：6 折（0.60）</div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {Refresh, Delete } from '@element-plus/icons-vue'
import {
  pageAssets, assetStat, assetDetail, pageBorrows,
  borrowAsset, returnAsset, borrowStat, refreshOverdue,
  applyOffsiteAsset, auditBorrow, previewRent, rentRates
} from '@/api/equipment'
import AssetScrapDialog from '@/views/equipment/AssetScrapDialog.vue'
import { listEmployees } from '@/api/person'

const today = () => new Date().toISOString().slice(0, 10)
const plusDays = (n) => {
  const d = new Date()
  d.setDate(d.getDate() + n)
  return d.toISOString().slice(0, 10)
}
const fmt = (v) => {
  if (v === null || v === undefined || v === '') return '0'
  return Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
const ratePercent = (v) => (Number(v) * 100).toFixed(2) + '%'

// ---------------- 概览 ----------------
const stat = ref({
  assetTotal: 0, available: 0, lent: 0, overdue: 0, returned: 0,
  pendingAudit: 0, offsiteCount: 0, overdueValue: 0, rentTotal: 0, rentUnpaid: 0
})
const typeStats = ref([])
const employees = ref([])

async function loadStat() {
  const [a, b] = await Promise.all([borrowStat(), assetStat()])
  stat.value = a.data || stat.value
  typeStats.value = b.data || []
}

async function loadEmployees() {
  if (employees.value.length) return
  const res = await listEmployees()
  employees.value = res.data || []
}

function statusTag(s) { return { '1': 'success', '2': 'info', '3': 'danger', '4': 'warning' }[s] || 'info' }
function borrowTag(s) { return { '1': 'warning', '2': 'success', '3': 'danger' }[s] || 'info' }
function auditTag(s) { return { '0': 'warning', '1': 'warning', '2': 'success', '3': 'danger' }[s] || 'info' }

function filterType(t) {
  query.assetType = t
  reloadAssets()
}

// ---------------- 资产台账 ----------------
const assets = ref([])
const assetTotal = ref(0)
const assetLoading = ref(false)
const query = reactive({ assetType: null, assetStatus: '', keyword: '', pageNum: 1, pageSize: 20 })

async function loadAssets() {
  assetLoading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.assetType) params.assetType = query.assetType
    if (query.assetStatus) params.assetStatus = query.assetStatus
    if (query.keyword) params.keyword = query.keyword
    const res = await pageAssets(params)
    assets.value = res.data?.records || []
    assetTotal.value = res.data?.total || 0
  } catch (e) {
    assets.value = []
  } finally {
    assetLoading.value = false
  }
}
function reloadAssets() { query.pageNum = 1; loadAssets() }

// ---------------- 借用记录 ----------------
const borrows = ref([])
const borrowTotal = ref(0)
const borrowLoading = ref(false)
const borrowQuery = reactive({ borrowStatus: '', borrowScope: '', keyword: '', pageNum: 1, pageSize: 20 })

async function loadBorrows() {
  borrowLoading.value = true
  try {
    const params = { pageNum: borrowQuery.pageNum, pageSize: borrowQuery.pageSize }
    if (borrowQuery.borrowStatus) params.borrowStatus = borrowQuery.borrowStatus
    if (borrowQuery.borrowScope) params.borrowScope = borrowQuery.borrowScope
    if (borrowQuery.keyword) params.keyword = borrowQuery.keyword
    const res = await pageBorrows(params)
    borrows.value = res.data?.records || []
    borrowTotal.value = res.data?.total || 0
  } catch (e) {
    borrows.value = []
  } finally {
    borrowLoading.value = false
  }
}
function reloadBorrows() { borrowQuery.pageNum = 1; loadBorrows() }

// ---------------- 校内借出 ----------------
const borrowVisible = ref(false)
const submitting = ref(false)

/** 资产报废弹窗 */
const scrapVisible = ref(false)
const borrowForm = reactive({
  assetId: '', assetName: '', empId: '',
  borrowDate: today(), dueDate: plusDays(30), purpose: ''
})

function openBorrow(row) {
  borrowForm.assetId = row.assetId
  borrowForm.assetName = row.assetName
  borrowForm.empId = ''
  borrowForm.borrowDate = today()
  borrowForm.dueDate = plusDays(30)
  borrowForm.purpose = ''
  borrowVisible.value = true
  loadEmployees()
}

async function doBorrow() {
  if (!borrowForm.empId) { ElMessage.warning('请选择借用人'); return }
  submitting.value = true
  try {
    await borrowAsset(borrowForm.assetId, borrowForm.empId, borrowForm.borrowDate,
                      borrowForm.dueDate, borrowForm.purpose)
    ElMessage.success('借出登记成功')
    borrowVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 校外借用 ----------------
const offsiteVisible = ref(false)
const rentPreview = ref(null)
const offsiteForm = reactive({
  assetId: '', assetName: '', origValue: 0,
  borrowerUnit: '', borrowerContact: '', empId: '',
  borrowDate: today(), dueDate: plusDays(15),
  purpose: '', contractNo: ''
})

function openOffsite(row) {
  offsiteForm.assetId = row.assetId
  offsiteForm.assetName = row.assetName
  offsiteForm.origValue = row.origValue
  offsiteForm.borrowerUnit = ''
  offsiteForm.borrowerContact = ''
  offsiteForm.empId = ''
  offsiteForm.borrowDate = today()
  offsiteForm.dueDate = plusDays(15)
  offsiteForm.purpose = ''
  offsiteForm.contractNo = ''
  rentPreview.value = null
  offsiteVisible.value = true
  loadEmployees()
  onRentDateChange()
}

async function onRentDateChange() {
  if (!offsiteForm.borrowDate || !offsiteForm.dueDate) {
    rentPreview.value = null
    return
  }
  try {
    const res = await previewRent(offsiteForm.assetId, offsiteForm.borrowDate, offsiteForm.dueDate)
    rentPreview.value = res.data
  } catch (e) {
    rentPreview.value = null
  }
}

async function doOffsite() {
  if (!offsiteForm.borrowerUnit.trim()) { ElMessage.warning('请填写借用单位'); return }
  if (!offsiteForm.empId) { ElMessage.warning('请选择校内申请人'); return }
  if (!offsiteForm.purpose.trim()) { ElMessage.warning('请填写借用用途'); return }

  submitting.value = true
  try {
    await applyOffsiteAsset(offsiteForm.assetId, offsiteForm.empId,
      offsiteForm.borrowerUnit, offsiteForm.borrowerContact,
      offsiteForm.borrowDate, offsiteForm.dueDate,
      offsiteForm.purpose, offsiteForm.contractNo)
    ElMessage.success('申请已提交，等待设备管理员初审')
    offsiteVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 审核 ----------------
const auditVisible = ref(false)
const auditForm = reactive({
  borrowId: null, stage: 1, assetName: '', borrowerUnit: '',
  borrowDate: '', dueDate: '', rentDays: 0, rentAmount: 0,
  purpose: '', contractNo: '', auditor1Opinion: '',
  auditorId: '', opinion: ''
})

function openAudit(row, stage) {
  auditForm.borrowId = row.borrowId
  auditForm.stage = stage
  auditForm.assetName = row.assetName
  auditForm.borrowerUnit = row.borrowerUnit
  auditForm.borrowDate = row.borrowDate
  auditForm.dueDate = row.dueDate
  auditForm.rentDays = row.rentDays
  auditForm.rentAmount = row.rentAmount
  auditForm.purpose = row.purpose
  auditForm.contractNo = row.contractNo
  auditForm.auditor1Opinion = row.auditor1Opinion || ''
  auditForm.auditorId = ''
  auditForm.opinion = ''
  auditVisible.value = true
  loadEmployees()
}

async function doAudit(result) {
  if (!auditForm.auditorId) { ElMessage.warning('请选择审核人'); return }
  if (result === '2' && !auditForm.opinion.trim()) {
    ElMessage.warning('驳回必须填写原因'); return
  }
  submitting.value = true
  try {
    const res = await auditBorrow(auditForm.borrowId, auditForm.stage, result,
                                  auditForm.auditorId, auditForm.opinion)
    ElMessage.success(res.data?.canLend ? '终审通过，可正式借出' : '审核完成')
    auditVisible.value = false
    loadAll()
  } finally {
    submitting.value = false
  }
}

// ---------------- 归还 ----------------
async function doReturn(row) {
  const msg = row.overdueDays
    ? `该资产已逾期 ${row.overdueDays} 天，确认办理归还？`
    : `确认归还「${row.assetName}」？`
  try {
    await ElMessageBox.confirm(msg, '归还确认', { type: 'warning' })
  } catch { return }
  await returnAsset(row.borrowId, today())
  ElMessage.success('归还登记成功')
  loadAll()
}

// ---------------- 详情 ----------------
const detailVisible = ref(false)
const detail = ref(null)

async function openDetail(row) {
  const res = await assetDetail(row.assetId)
  detail.value = res.data
  detailVisible.value = true
}

// ---------------- 费率表 ----------------
const ratesVisible = ref(false)
const ratesList = ref([])

async function openRates() {
  const res = await rentRates()
  ratesList.value = Object.entries(res.data || {}).map(([type, rate]) => ({ type, rate }))
  ratesVisible.value = true
}

// ---------------- 逾期刷新 ----------------
async function doRefreshOverdue() {
  const res = await refreshOverdue()
  ElMessage.success(`已刷新 ${res.data} 条逾期记录`)
  loadAll()
}

// ---------------- 初始化 ----------------
function loadAll() {
  loadStat()
  loadAssets()
  loadBorrows()
}

onMounted(() => {
  loadEmployees()
  loadAll()
})
</script>

<style scoped>
.page { padding: 4px; }
.section { margin-bottom: 14px; }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.title { font-weight: 600; font-size: 15px; }
.filters { display: flex; gap: 8px; align-items: center; }

.stat-bar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
.stat-item {
  flex: 1 1 130px; min-width: 120px;
  border: 1px solid #e4e7ed; border-radius: 8px;
  padding: 11px 14px; background: #fafafa;
}
.stat-item.audit { background: #fdf6ec; border-color: #f5dab1; }
.stat-item.danger-item { background: #fef0f0; border-color: #fbc4c4; }
.stat-name { font-size: 12px; color: #606266; margin-bottom: 5px; }
.stat-num { font-size: 11px; color: #909399; }
.stat-num .big { font-size: 22px; font-weight: 600; color: #303133; margin-right: 3px; }
.stat-num .big.free { color: #67c23a; }
.stat-num .big.lent { color: #409eff; }
.stat-num .big.audit-num { color: #e6a23c; }
.stat-num .big.overdue { color: #f56c6c; }
.rate { font-size: 11px; color: #e6a23c; margin-top: 2px; }

.rent-bar {
  display: flex; align-items: center; gap: 18px;
  padding: 10px 16px; margin-bottom: 12px;
  background: #fef0f0; border: 1px solid #fbc4c4; border-radius: 8px;
  font-size: 13px;
}
.rent-label { font-weight: 600; color: #f56c6c; }
.rent-item b { color: #f56c6c; font-size: 15px; }
.rent-item.warn b { color: #e6a23c; }

.type-bar { display: flex; flex-wrap: wrap; gap: 8px; }
.type-item {
  display: flex; align-items: baseline; gap: 6px;
  padding: 7px 14px; border: 1px solid #e4e7ed; border-radius: 18px;
  cursor: pointer; background: #fff; transition: all .18s;
}
.type-item:hover { border-color: #409eff; background: #f0f7ff; }
.type-item.active { border-color: #409eff; background: #ecf5ff; }
.type-name { font-size: 13px; color: #606266; }
.type-num { font-size: 15px; font-weight: 600; color: #303133; }
.type-sub { font-size: 11px; color: #c0c4cc; }

.borrow-cell { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.who { font-size: 12px; color: #303133; }
.rate-tag { font-size: 11px; color: #909399; }

.rent-preview {
  margin-top: 12px; padding: 14px 16px;
  background: #fef0f0; border: 1px solid #fbc4c4; border-radius: 8px;
}
.rp-title { font-size: 13px; font-weight: 600; color: #f56c6c; margin-bottom: 10px; }
.rp-row {
  display: flex; justify-content: space-between;
  font-size: 12px; color: #606266; padding: 3px 0;
}
.rp-row.formula b { font-size: 11px; color: #909399; font-weight: normal; }
.rp-row.total {
  border-top: 1px dashed #fbc4c4; margin-top: 8px; padding-top: 8px;
}
.rp-row.total b { font-size: 18px; color: #f56c6c; }

.rent-num { color: #f56c6c; }

.history-title {
  margin: 16px 0 8px; font-size: 13px; font-weight: 600; color: #606266;
  border-left: 3px solid #409eff; padding-left: 8px;
}

.discount-note {
  margin-top: 14px; padding: 12px 16px;
  background: #f5f7fa; border-radius: 8px;
  font-size: 12px; color: #606266; line-height: 1.9;
}
.dn-title { font-weight: 600; margin-bottom: 4px; }

.muted { color: #c0c4cc; font-size: 12px; }
.danger { color: #f56c6c; font-weight: 600; }
.small { font-size: 11px; margin-left: 3px; }
.paid { font-size: 11px; color: #67c23a; margin-left: 3px; }
</style>