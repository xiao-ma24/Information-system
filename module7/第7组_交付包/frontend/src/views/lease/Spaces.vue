<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">HOUSING INVENTORY</div>
        <h1>房源台账</h1>
        <p class="page-desc">
          维护周转住房的物理属性与使用状态。房源状态会随住房分配、退租办理自动流转，请勿手工跳过业务流程。
        </p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新增房源
        </el-button>
      </div>
    </div>

    <div class="stat-grid compact">
      <div class="mini-stat">
        <span>房源总数</span>
        <b>{{ allSpaces.length }}</b>
        <em>套</em>
      </div>
      <div class="mini-stat free">
        <span>空闲可分配</span>
        <b>{{ counts.free }}</b>
        <em>套</em>
      </div>
      <div class="mini-stat rented">
        <span>已出租</span>
        <b>{{ counts.rented }}</b>
        <em>套</em>
      </div>
      <div class="mini-stat repair">
        <span>维修中</span>
        <b>{{ counts.repair }}</b>
        <em>套</em>
      </div>
    </div>

    <section class="panel">
      <div class="panel-head with-border">
        <div class="filter-pills">
          <button
            v-for="item in statusTabs"
            :key="item.value"
            class="pill"
            :class="{ active: status === item.value }"
            @click="status = item.value"
          >
            {{ item.label }}
            <span>{{ item.count }}</span>
          </button>
        </div>
        <div class="panel-tools">
          <el-select v-model="building" placeholder="全部楼座" clearable style="width: 176px">
            <el-option v-for="b in buildings" :key="b" :label="b" :value="b" />
          </el-select>
          <el-input
            v-model="keyword"
            placeholder="搜索编号 / 房号 / 片区"
            clearable
            style="width: 216px"
            :prefix-icon="Search"
          />
        </div>
      </div>

      <div class="panel-body flush">
        <el-table :data="filtered" empty-text="没有符合条件的房源">
          <el-table-column label="房源编号" width="146">
            <template #default="{ row }">
              <span class="mono">{{ row.spaceId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="楼座 / 房号" min-width="168">
            <template #default="{ row }">
              <div class="room-line">
                <b>{{ row.building }}</b>
                <span>{{ row.roomNo }} 室 · {{ row.region }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="建筑面积" width="104" align="right">
            <template #default="{ row }">
              <b class="money">{{ row.area }}</b> <span class="muted-sm">㎡</span>
            </template>
          </el-table-column>
          <el-table-column label="楼层 / 朝向" width="120">
            <template #default="{ row }">
              <span>{{ row.floor }} 层</span>
              <span class="muted-sm"> · {{ row.orientation }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="decoration" label="装修" width="86" />
          <el-table-column label="状态" width="102">
            <template #default="{ row }">
              <span class="status-tag" :class="statusClass(row.status)">
                {{ statusText(row.status) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="当前承租人" min-width="190">
            <template #default="{ row }">
              <template v-if="row.tenantName">
                <div class="person-cell">
                  <div class="avatar">{{ row.tenantName.slice(0, 1) }}</div>
                  <div class="person-meta">
                    <b>{{ row.tenantName }}</b>
                    <span>{{ row.leaseNo }} · 已住 {{ row.leaseYears }} 年</span>
                  </div>
                </div>
              </template>
              <span v-else class="muted-sm">—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="122" align="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.leaseNo" link type="primary" @click="goLease(row)">租约</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="panel-foot table-foot">
        <span>共 {{ filtered.length }} 套房源，建筑面积合计 {{ filteredArea }} ㎡</span>
        <span class="muted-sm">房源状态由分配 / 退租流程驱动</span>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editing ? '编辑房源' : '新增房源'"
      width="620px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="房源编号" prop="spaceId">
              <el-input v-model="form.spaceId" :disabled="editing" placeholder="如 ZF-A-0601" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属片区" prop="region">
              <el-select v-model="form.region" placeholder="用于匹配市场指导价" style="width: 100%">
                <el-option v-for="r in regions" :key="r" :label="r" :value="r" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="楼座" prop="building">
              <el-input v-model="form.building" placeholder="如 青年教师公寓A座" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="房号" prop="roomNo">
              <el-input v-model="form.roomNo" placeholder="如 601" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="楼层" prop="floor">
              <el-input-number v-model="form.floor" :min="1" :max="30" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="建筑面积" prop="area">
              <el-input-number
                v-model="form.area"
                :min="10"
                :max="300"
                :precision="2"
                :controls="false"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="朝向">
              <el-select v-model="form.orientation" style="width: 100%">
                <el-option label="朝南" value="朝南" />
                <el-option label="朝北" value="朝北" />
                <el-option label="南北" value="南北" />
                <el-option label="东西" value="东西" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="装修">
              <el-select v-model="form.decoration" style="width: 100%">
                <el-option label="简装" value="简装" />
                <el-option label="精装" value="精装" />
                <el-option label="毛坯" value="毛坯" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="房源状态">
              <el-radio-group v-model="form.status" :disabled="!editing">
                <el-radio-button :value="0">空闲</el-radio-button>
                <el-radio-button :value="1">已租</el-radio-button>
                <el-radio-button :value="2">维修</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="2"
                maxlength="200"
                show-word-limit
                placeholder="户型、配套、维修说明等"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-tip">
          <el-icon><InfoFilled /></el-icon>
          房源新增后默认进入空闲状态；已租房源需通过“住房分配登记”生成租约，不能手工设置。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { createSpace, getBuildings, getPrices, getRegions, getSpaces, updateSpace } from '@/api/lease'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const allSpaces = ref([])
const buildings = ref([])
const regions = ref([])
const status = ref(null)
const building = ref('')
const keyword = ref('')

const dialogVisible = ref(false)
const editing = ref(false)
const formRef = ref()

const emptyForm = () => ({
  spaceId: '',
  building: '',
  region: '',
  roomNo: '',
  floor: 1,
  area: null,
  spaceType: 3,
  status: 0,
  orientation: '朝南',
  decoration: '简装',
  remark: ''
})
const form = reactive(emptyForm())

const rules = {
  spaceId: [{ required: true, message: '请填写房源编号', trigger: 'blur' }],
  region: [{ required: true, message: '请选择所属片区', trigger: 'change' }],
  building: [{ required: true, message: '请填写楼座', trigger: 'blur' }],
  roomNo: [{ required: true, message: '请填写房号', trigger: 'blur' }],
  area: [{ required: true, message: '请填写建筑面积', trigger: 'blur' }]
}

const counts = computed(() => ({
  free: allSpaces.value.filter((s) => s.status === 0).length,
  rented: allSpaces.value.filter((s) => s.status === 1).length,
  repair: allSpaces.value.filter((s) => s.status === 2).length
}))

const statusTabs = computed(() => [
  { label: '全部房源', value: null, count: allSpaces.value.length },
  { label: '空闲', value: 0, count: counts.value.free },
  { label: '已租', value: 1, count: counts.value.rented },
  { label: '维修', value: 2, count: counts.value.repair }
])

const filtered = computed(() => {
  const kw = keyword.value.trim()
  return allSpaces.value.filter((item) => {
    if (status.value !== null && item.status !== status.value) return false
    if (building.value && item.building !== building.value) return false
    if (kw) {
      const text = `${item.spaceId}${item.building}${item.roomNo}${item.region}${item.tenantName || ''}`
      if (!text.includes(kw)) return false
    }
    return true
  })
})

const filteredArea = computed(() =>
  filtered.value.reduce((sum, item) => sum + Number(item.area || 0), 0).toFixed(2)
)

const statusText = (value) => ({ 0: '空闲', 1: '已租', 2: '维修' }[value] || '—')
const statusClass = (value) => ({ 0: 'free', 1: 'rented', 2: 'repair' }[value] || '')

async function load() {
  loading.value = true
  try {
    allSpaces.value = await getSpaces()
    buildings.value = await getBuildings()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = false
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row) {
  editing.value = true
  Object.assign(form, {
    spaceId: row.spaceId,
    building: row.building,
    region: row.region,
    roomNo: row.roomNo,
    floor: row.floor,
    area: Number(row.area),
    spaceType: 3,
    status: row.status,
    orientation: row.orientation,
    decoration: row.decoration,
    remark: row.remark || ''
  })
  dialogVisible.value = true
}

async function save() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { ...form, spaceType: 3 }
    if (editing.value) {
      await updateSpace(form.spaceId, payload)
      ElMessage.success('房源信息已更新')
    } else {
      await createSpace(payload)
      ElMessage.success('房源已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

function goLease(row) {
  router.push({ path: '/lease/leases', query: { keyword: row.leaseNo } })
}

onMounted(async () => {
  await load()
  try {
    regions.value = await getRegions()
  } catch {
    regions.value = [
      '学院路30号院',
      '志新',
      '二里庄',
      '塔院',
      '展春园',
      '北太平庄'
    ]
  }
  if (!regions.value.length) {
    try {
      const prices = await getPrices()
      regions.value = [...new Set(prices.map((p) => p.region))]
    } catch {
      regions.value = []
    }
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
  color: var(--ink);
}

.mini-stat em {
  font-style: normal;
  font-size: 11px;
  color: var(--muted-2);
}

.mini-stat.free b {
  color: var(--success);
}

.mini-stat.rented b {
  color: var(--brand);
}

.mini-stat.repair b {
  color: var(--warning);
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
  transition: all 0.18s ease;
  font-family: inherit;
}

.pill span {
  font-size: 11px;
  color: #93a0b3;
  background: #fff;
  border-radius: 8px;
  padding: 0 6px;
  line-height: 17px;
}

.pill:hover {
  color: var(--brand);
}

.pill.active {
  background: var(--brand-soft);
  border-color: #c9d7f5;
  color: var(--brand-deep);
  font-weight: 600;
}

.pill.active span {
  background: #fff;
  color: var(--brand);
}

.table-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  color: var(--muted);
}

.form-tip {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  padding: 10px 12px;
  border-radius: 9px;
  background: #f5f8ff;
  color: #64748b;
  font-size: 12px;
  line-height: 1.6;
}

.form-tip .el-icon {
  color: var(--brand);
  margin-top: 2px;
  flex: none;
}

@media (max-width: 1200px) {
  .stat-grid.compact {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
