<template>
  <div class="page">
    <!-- 当前住宿情况 -->
    <div class="panel">
      <h3 class="panel-title"><el-icon><House /></el-icon> 我的住宿</h3>
      <el-empty v-if="!living" description="当前没有在住记录，可以提交住宿申请" :image-size="80" />
      <el-descriptions v-else :column="4" border>
        <el-descriptions-item label="楼栋房间">{{ living.dorm_no }}</el-descriptions-item>
        <el-descriptions-item label="床位号">{{ living.bed_no }}</el-descriptions-item>
        <el-descriptions-item label="入住日期">{{ formatDate(living.checkin_date) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small" type="success" effect="plain">在住</el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <div class="actions">
        <el-button type="primary" :icon="Plus" :disabled="!!living" @click="openApply(1)">
          申请住宿
        </el-button>
        <el-button type="warning" :icon="Right" :disabled="!living" @click="openApply(2)">
          申请退宿
        </el-button>
        <span class="muted small">
          {{ living ? '已入住，可提交退宿申请' : '尚未入住，可提交住宿申请' }}
        </span>
      </div>
    </div>

    <!-- 申请记录 -->
    <div class="panel">
      <div class="filter-bar">
        <el-select v-model="query.status" placeholder="全部状态" clearable>
          <el-option v-for="(v, k) in APPLY_STATUS" :key="k" :label="v.label" :value="Number(k)" />
        </el-select>
        <el-select v-model="query.type" placeholder="全部类型" clearable>
          <el-option label="住宿申请" :value="1" />
          <el-option label="退宿申请" :value="2" />
        </el-select>
        <el-date-picker
          v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="申请起" end-placeholder="申请止"
          style="width: 250px"
        />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" stripe style="width: 100%"
                empty-text="还没有提交过申请">
        <el-table-column prop="apply_no" label="申请单号" width="160" />
        <el-table-column label="类型" width="105">
          <template #default="{ row }">
            <el-tag size="small" :type="row.apply_type === 1 ? 'primary' : 'warning'" effect="plain">
              {{ APPLY_TYPE[row.apply_type] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="semester" label="学期" width="115" />
        <el-table-column label="期望入住" width="110">
          <template #default="{ row }">{{ formatDate(row.expect_checkin_date) }}</template>
        </el-table-column>
        <el-table-column label="期望退宿" width="110">
          <template #default="{ row }">{{ formatDate(row.expect_checkout_date) }}</template>
        </el-table-column>
        <el-table-column label="分配床位" width="140">
          <template #default="{ row }">
            {{ row.dorm_no ? `${row.dorm_no}-${row.bed_no}` : '待分配' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <StatusTag :value="row.approve_status" :map="APPLY_STATUS" />
          </template>
        </el-table-column>
        <el-table-column prop="approve_opinion" label="审批意见" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.approve_opinion || '—' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="150">
          <template #default="{ row }">{{ formatDateTime(row.created_at) }}</template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 申请弹窗 -->
    <el-dialog v-model="applyVisible" :title="applyForm.applyType === 1 ? '申请住宿' : '申请退宿'"
               width="520px" destroy-on-close>
      <el-form ref="applyRef" :model="applyForm" :rules="applyRules" label-width="110px">
        <el-form-item label="申请类型">
          <el-radio-group v-model="applyForm.applyType">
            <el-radio :value="1" :disabled="!!living">住宿申请</el-radio>
            <el-radio :value="2" :disabled="!living">退宿申请</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="学期">
          <el-input v-model="applyForm.semester" placeholder="如 2026-2027-1" />
        </el-form-item>
        <el-form-item v-if="applyForm.applyType === 1" label="期望入住日期" prop="expectCheckinDate">
          <el-date-picker v-model="applyForm.expectCheckinDate" type="date"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item v-else label="期望退宿日期" prop="expectCheckoutDate">
          <el-date-picker v-model="applyForm.expectCheckoutDate" type="date"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item v-if="applyForm.applyType === 1" label="房型需求">
          <el-select v-model="applyForm.roomType" clearable style="width: 100%">
            <el-option label="四人间" value="四人间" />
            <el-option label="六人间" value="六人间" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请原因" prop="applyReason">
          <el-input v-model="applyForm.applyReason" type="textarea" :rows="3"
                    maxlength="200" show-word-limit placeholder="请说明申请理由" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>

    <el-alert type="info" :closable="false" class="tip">
      提交后由公寓管理员（物业服务中心·宿管岗）审批并分配床位；
      审批通过后宿舍管理员会办理入住，入住成功即可在「我的住宿」看到床位信息。
    </el-alert>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Right, Search } from '@element-plus/icons-vue'
import StatusTag from '../components/StatusTag.vue'
import { dormApi } from '../api'
import { APPLY_STATUS, APPLY_TYPE } from '../utils/dict'
import { formatDate, formatDateTime } from '../utils/format'
import { session } from '../utils/session'

const user = computed(() => session.user)

const loading = ref(false)
const submitting = ref(false)
const rows = ref([])
const living = ref(null)
const dateRange = ref(null)
const query = reactive({ status: null, type: null })

async function load() {
  loading.value = true
  try {
    const data = await dormApi.applies({
      status: query.status ?? undefined,
      type: query.type ?? undefined,
      dateFrom: dateRange.value?.[0],
      dateTo: dateRange.value?.[1],
      page: 1,
      size: 50
    })
    rows.value = data.list || []
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadLiving() {
  try {
    const list = await dormApi.checkins(user.value?.personId)
    living.value = (list || []).find((c) => c.status === 1) || null
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function reset() {
  query.status = null
  query.type = null
  dateRange.value = null
  load()
}

// ---------------- 申请 ----------------
const applyVisible = ref(false)
const applyRef = ref(null)
const applyForm = reactive({
  applyType: 1, semester: '2026-2027-1', roomType: '四人间',
  expectCheckinDate: '', expectCheckoutDate: '', applyReason: ''
})
const applyRules = {
  expectCheckinDate: [{ required: true, message: '请选择期望入住日期', trigger: 'change' }],
  applyReason: [{ required: true, message: '请填写申请原因', trigger: 'blur' }]
}

function openApply(type) {
  applyForm.applyType = type
  applyForm.semester = '2026-2027-1'
  applyForm.roomType = '四人间'
  applyForm.expectCheckinDate = ''
  applyForm.expectCheckoutDate = ''
  applyForm.applyReason = ''
  applyVisible.value = true
}

async function submitApply() {
  if (applyForm.applyType === 2 && !applyForm.expectCheckoutDate) {
    ElMessage.warning('请选择期望退宿日期')
    return
  }
  if (!applyForm.applyReason.trim()) {
    ElMessage.warning('请填写申请原因')
    return
  }
  submitting.value = true
  try {
    const d = await dormApi.submitApply({ ...applyForm })
    ElMessage.success(`申请已提交：${d.apply_no}`)
    applyVisible.value = false
    load()
    loadLiving()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  loadLiving()
})
</script>

<style scoped>
.panel-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0 0 14px;
  font-size: 15px;
  font-weight: 600;
}
.actions {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 12px;
}
.spacer { flex: 1; }
.small { font-size: 12px; }
.tip { margin-top: 12px; }
</style>
