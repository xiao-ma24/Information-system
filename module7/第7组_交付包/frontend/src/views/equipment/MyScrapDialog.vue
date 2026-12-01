<template>
  <!-- ============ 教师版：我的报废申请 ============ -->
  <el-dialog
    v-model="visible"
    title="资产报废申请"
    width="880px"
    top="8vh"
    destroy-on-close
    @open="loadMine"
  >
    <el-alert type="info" :closable="false" show-icon class="tip">
      <template #title>
        设备无法继续使用时，可在此提交报废申请。申请提交后由资产管理人员审批，
        批准后设备状态将变更为「报废」。
      </template>
    </el-alert>

    <div class="toolbar">
      <span class="count">共 {{ myTotal }} 条申请</span>
      <div class="spacer" />
      <el-button type="primary" size="small" @click="openApply">
        <el-icon><Plus /></el-icon> 申请报废
      </el-button>
    </div>

    <el-table :data="myRecords" v-loading="loading" border stripe size="small"
              empty-text="还没有提交过报废申请">
      <el-table-column label="资产" min-width="180">
        <template #default="{ row }">
          <div class="asset-cell">
            <span class="asset-name">{{ row.assetName }}</span>
            <span class="asset-no">{{ row.assetNo }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="scrapReason" label="报废原因" min-width="200" show-overflow-tooltip />
      <el-table-column label="申请时间" width="150">
        <template #default="{ row }">{{ fmtTime(row.applyTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.auditStatus)">{{ row.auditStatusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="审批意见" min-width="180">
        <template #default="{ row }">
          <span v-if="row.auditStatus === '0'" class="muted">等待管理人员审批</span>
          <span v-else>{{ row.auditOpinion || '—' }}</span>
        </template>
      </el-table-column>
    </el-table>

    <!-- 申请弹窗 -->
    <el-dialog v-model="applyVisible" title="申请报废" width="620px" append-to-body>
      <el-form label-width="90px">
        <el-form-item label="选择资产" required>
          <el-select v-model="applyForm.assetId" filterable remote
                     :remote-method="searchAssets" :loading="assetLoading"
                     placeholder="输入名称或编号搜索（仅显示本人相关的资产）"
                     style="width: 100%">
            <el-option v-for="a in assetOptions" :key="a.assetId" :value="a.assetId"
                       :label="`${a.assetName}（${a.assetNo}）`">
              <div class="opt-row">
                <span>{{ a.assetName }}</span>
                <span class="opt-sub">{{ a.assetNo }} · {{ a.assetStatusText }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item label="报废原因" required>
          <el-input v-model="applyForm.reason" type="textarea" :rows="3"
                    maxlength="500" show-word-limit
                    placeholder="请说明无法继续使用的原因，如：设备老化无法修复、主要部件损坏且无配件等（至少 5 个字）" />
        </el-form-item>
      </el-form>

      <el-alert type="warning" :closable="false" show-icon>
        <template #title>
          借出中的设备不能申请报废，需先归还；同一台设备不能重复提交。
        </template>
      </el-alert>

      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { pageMyScraps, scrapableAssets, applyScrap } from '@/api/scrap'

const props = defineProps({
  modelValue: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
watch(() => props.modelValue, (v) => { visible.value = v })
watch(visible, (v) => { emit('update:modelValue', v) })

const myRecords = ref([])
const myTotal = ref(0)
const loading = ref(false)

const applyVisible = ref(false)
const applyForm = ref({ assetId: '', reason: '' })
const assetOptions = ref([])
const assetLoading = ref(false)
const submitting = ref(false)

function statusTag(s) {
  return s === '0' ? 'warning' : s === '1' ? 'success' : 'danger'
}

function fmtTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').substring(0, 16)
}

async function loadMine() {
  loading.value = true
  try {
    const res = await pageMyScraps({ pageNum: 1, pageSize: 50 })
    myRecords.value = res.data.records || []
    myTotal.value = res.data.total || 0
  } catch (e) {
    myRecords.value = []
    myTotal.value = 0
  } finally {
    loading.value = false
  }
}

function openApply() {
  applyForm.value = { assetId: '', reason: '' }
  assetOptions.value = []
  applyVisible.value = true
  searchAssets('')
}

async function searchAssets(kw) {
  assetLoading.value = true
  try {
    const res = await scrapableAssets(kw)
    assetOptions.value = res.data || []
  } catch (e) {
    assetOptions.value = []
  } finally {
    assetLoading.value = false
  }
}

async function submitApply() {
  const f = applyForm.value
  if (!f.assetId) return ElMessage.warning('请选择要报废的资产')
  if (!f.reason || f.reason.trim().length < 5) {
    return ElMessage.warning('请填写报废原因，至少 5 个字')
  }

  submitting.value = true
  try {
    const res = await applyScrap(f.assetId, f.reason.trim())
    ElMessage.success(res.data?.message || '报废申请已提交')
    applyVisible.value = false
    await loadMine()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.tip { margin-bottom: 12px; }

.toolbar {
  display: flex;
  align-items: center;
  margin-bottom: 10px;
}
.spacer { flex: 1; }
.count { font-size: 13px; color: #909399; }

.asset-cell { display: flex; flex-direction: column; }
.asset-name { font-size: 13px; font-weight: 500; }
.asset-no { font-size: 11px; color: #909399; }

.opt-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.opt-sub { font-size: 12px; color: #909399; }

.muted { color: #c0c4cc; font-size: 12px; }
</style>