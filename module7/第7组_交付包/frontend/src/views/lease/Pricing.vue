<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <div>
        <div class="page-eyebrow">PRICING &amp; VALUATION</div>
        <h1>房屋计价</h1>
        <p class="page-desc">
          维护各片区年度市场指导单价，系统按「建筑面积 × 当年市场指导单价」自动测算房屋年基准价，
          作为租金档位计费的唯一依据。
        </p>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="openPriceDialog()">
          <el-icon><Plus /></el-icon>维护指导价
        </el-button>
      </div>
    </div>

    <div class="price-note">
      <div class="note-icon"><el-icon><TrendCharts /></el-icon></div>
      <div class="note-main">
        <b>2026 年学院路周边租金参考</b>
        <span>
          学院路 30 号院 / 展春园约 110 元/㎡·月，志新约 100 元/㎡·月，二里庄约 95 元/㎡·月，
          塔院约 105 元/㎡·月，北太平庄约 115 元/㎡·月。系统按年单价折算入库，以上为课程演示口径。
        </span>
      </div>
      <div class="note-tag">元 / ㎡ · 年</div>
    </div>

    <section class="panel">
      <el-tabs v-model="activeTab" class="price-tabs" @tab-change="onTabChange">
        <el-tab-pane label="市场指导价" name="market">
          <div class="tab-toolbar">
            <div class="year-switch">
              <button
                v-for="y in years"
                :key="y"
                class="year-btn"
                :class="{ active: year === y }"
                @click="changeYear(y)"
              >
                {{ y }} 年
              </button>
            </div>
            <div class="spacer"></div>
            <span class="muted-sm">共 {{ prices.length }} 条片区指导价</span>
          </div>

          <el-table :data="prices" empty-text="该年度尚未维护市场指导价">
            <el-table-column label="片区" min-width="150">
              <template #default="{ row }">
                <div class="region-cell">
                  <span class="region-pin"></span>
                  <b>{{ row.region }}</b>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="价格年度" width="110" align="center">
              <template #default="{ row }">{{ row.priceYear }} 年</template>
            </el-table-column>
            <el-table-column label="市场指导单价" width="180" align="right">
              <template #default="{ row }">
                <b class="money">{{ plain(row.unitPrice) }}</b>
                <span class="muted-sm"> 元/㎡·年</span>
              </template>
            </el-table-column>
            <el-table-column label="折合月单价" width="150" align="right">
              <template #default="{ row }">
                <span class="money">{{ (Number(row.unitPrice) / 12).toFixed(2) }}</span>
                <span class="muted-sm"> 元/㎡·月</span>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="定价依据" min-width="280" show-overflow-tooltip />
            <el-table-column label="操作" width="90" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPriceDialog(row)">调整</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="房屋基准价测算" name="calc">
          <div class="tab-toolbar">
            <div class="year-switch">
              <button
                v-for="y in years"
                :key="y"
                class="year-btn"
                :class="{ active: year === y }"
                @click="changeYear(y)"
              >
                {{ y }} 年
              </button>
            </div>
            <div class="spacer"></div>
            <span class="rule-formula">基准价 = 建筑面积 × 当年市场指导单价</span>
          </div>

          <div class="calc-summary">
            <div class="calc-cell">
              <span>测算房源</span>
              <b>{{ calcRows.length }} <small>套</small></b>
            </div>
            <div class="calc-cell">
              <span>年基准租金合计</span>
              <b>¥ {{ moneyShort(totalBase) }}</b>
            </div>
            <div class="calc-cell">
              <span>月基准租金合计</span>
              <b>¥ {{ moneyShort(totalBase / 12) }}</b>
            </div>
            <div class="calc-cell">
              <span>单位面积均价</span>
              <b>{{ avgUnit }} <small>元/㎡·年</small></b>
            </div>
          </div>

          <el-table :data="calcRows" max-height="560">
            <el-table-column label="房源编号" width="140">
              <template #default="{ row }"><span class="mono">{{ row.spaceId }}</span></template>
            </el-table-column>
            <el-table-column label="楼座 / 房号" min-width="180">
              <template #default="{ row }">
                <div class="room-line">
                  <b>{{ row.building }}</b>
                  <span>{{ row.roomNo }} 室</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="region" label="片区" width="132" />
            <el-table-column label="面积" width="96" align="right">
              <template #default="{ row }">{{ row.area }} ㎡</template>
            </el-table-column>
            <el-table-column label="市场年单价" width="140" align="right">
              <template #default="{ row }">{{ plain(row.unitPrice) }}</template>
            </el-table-column>
            <el-table-column label="年基准价" width="150" align="right">
              <template #default="{ row }">
                <b class="money">¥ {{ plain(row.basePrice) }}</b>
              </template>
            </el-table-column>
            <el-table-column label="折合月基准价" width="150" align="right">
              <template #default="{ row }">
                <span class="money">¥ {{ plain(row.monthlyBase) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="计费提示" min-width="190">
              <template #default="{ row }">
                <span class="muted-sm">
                  首年五折约 ¥ {{ plain(Number(row.basePrice) * 0.5 / 12) }} / 月
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog v-model="dialogVisible" title="维护市场指导价" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="104px">
        <el-form-item label="所属片区" prop="region">
          <el-select
            v-model="form.region"
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入片区"
            style="width: 100%"
          >
            <el-option v-for="r in regions" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="价格年度" prop="priceYear">
          <el-input-number v-model="form.priceYear" :min="2020" :max="2100" style="width: 100%" />
        </el-form-item>
        <el-form-item label="年单价" prop="unitPrice">
          <el-input-number
            v-model="form.unitPrice"
            :min="1"
            :precision="2"
            :step="60"
            :controls="false"
            style="width: 100%"
          />
          <div class="field-hint">
            单位：元/㎡·年；折合月单价约
            <b>{{ monthlyPreview }}</b>
            元/㎡·月
          </div>
        </el-form-item>
        <el-form-item label="定价依据">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            placeholder="如：参考周边同类住宅市场租金，按年折算"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePriceRow">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getPriceCalc, getPrices, getRegions, savePrice } from '@/api/lease'
import { moneyShort, plain } from '@/utils/format'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('market')
const year = ref(new Date().getFullYear())
const years = [2024, 2025, 2026, 2027]
const prices = ref([])
const calcRows = ref([])
const regions = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const form = reactive({
  priceId: null,
  region: '',
  priceYear: new Date().getFullYear(),
  unitPrice: null,
  remark: ''
})

const rules = {
  region: [{ required: true, message: '请选择片区', trigger: 'change' }],
  priceYear: [{ required: true, message: '请填写价格年度', trigger: 'change' }],
  unitPrice: [{ required: true, message: '请填写年单价', trigger: 'blur' }]
}

const totalBase = computed(() =>
  calcRows.value.reduce((sum, row) => sum + Number(row.basePrice || 0), 0)
)

const avgUnit = computed(() => {
  if (!calcRows.value.length) return '—'
  const totalArea = calcRows.value.reduce((sum, row) => sum + Number(row.area || 0), 0)
  return totalArea ? (totalBase.value / totalArea).toFixed(2) : '—'
})

const monthlyPreview = computed(() =>
  form.unitPrice ? (Number(form.unitPrice) / 12).toFixed(2) : '0.00'
)

async function load(yearValue = year.value) {
  loading.value = true
  try {
    const [priceList, calcList] = await Promise.all([getPrices(yearValue), getPriceCalc(yearValue)])
    prices.value = priceList
    calcRows.value = calcList
  } finally {
    loading.value = false
  }
}

function changeYear(value) {
  year.value = value
  load(value)
}

function onTabChange(name) {
  if (name === 'calc' && !calcRows.value.length) {
    load(year.value)
  }
}

function openPriceDialog(row) {
  Object.assign(form, {
    priceId: row?.priceId || null,
    region: row?.region || '',
    priceYear: row?.priceYear || year.value,
    unitPrice: row ? Number(row.unitPrice) : null,
    remark: row?.remark || ''
  })
  dialogVisible.value = true
}

async function savePriceRow() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await savePrice({ ...form })
    ElMessage.success('市场指导价已保存')
    dialogVisible.value = false
    year.value = form.priceYear
    await load(form.priceYear)
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await load()
  try {
    regions.value = await getRegions()
  } catch {
    regions.value = [...new Set(prices.value.map((item) => item.region))]
  }
})
</script>

<style scoped>
.price-note {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  border-radius: 14px;
  background: linear-gradient(100deg, #f6f9ff, #fffdf6);
  border: 1px solid #e4ebfa;
}

.note-icon {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: grid;
  place-items: center;
  background: #fff;
  color: var(--brand);
  font-size: 19px;
  box-shadow: 0 8px 18px -14px rgba(47, 95, 208, 0.6);
  flex: none;
}

.note-main {
  flex: 1;
  min-width: 0;
}

.note-main b {
  display: block;
  font-size: 13px;
  margin-bottom: 3px;
}

.note-main span {
  font-size: 12px;
  color: var(--muted);
  line-height: 1.65;
}

.note-tag {
  font-size: 11px;
  letter-spacing: 0.5px;
  color: #a8730f;
  background: #fdf3de;
  border-radius: 20px;
  padding: 5px 12px;
  white-space: nowrap;
}

.price-tabs :deep(.el-tabs__header) {
  margin: 0;
  padding: 0 22px;
  border-bottom: 1px solid var(--line-soft);
}

.price-tabs :deep(.el-tabs__nav-wrap::after) {
  display: none;
}

.price-tabs :deep(.el-tabs__item) {
  height: 52px;
  font-size: 13.5px;
}

.price-tabs :deep(.el-tabs__content) {
  padding: 0;
}

.tab-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 22px;
  flex-wrap: wrap;
}

.tab-toolbar .spacer {
  flex: 1;
}

.year-switch {
  display: flex;
  gap: 4px;
  background: #f4f7fc;
  padding: 3px;
  border-radius: 10px;
}

.year-btn {
  border: 0;
  background: transparent;
  padding: 6px 13px;
  font-size: 12.5px;
  color: var(--muted);
  border-radius: 8px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.18s;
}

.year-btn:hover {
  color: var(--brand);
}

.year-btn.active {
  background: #fff;
  color: var(--brand-deep);
  font-weight: 600;
  box-shadow: 0 4px 12px -8px rgba(18, 42, 92, 0.5);
}

.region-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.region-pin {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--brand);
  box-shadow: 0 0 0 3px #eaf1ff;
}

.calc-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  margin: 0 22px 16px;
  background: var(--line-soft);
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  overflow: hidden;
}

.calc-cell {
  background: #fbfcff;
  padding: 13px 16px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.calc-cell span {
  font-size: 11.5px;
  color: var(--muted);
}

.calc-cell b {
  font-size: 19px;
  letter-spacing: -0.4px;
  font-weight: 700;
}

.calc-cell small {
  font-size: 11px;
  font-weight: 400;
  color: var(--muted);
}

.field-hint {
  margin-top: 5px;
  font-size: 11.5px;
  color: var(--muted);
  line-height: 1.5;
}

.field-hint b {
  color: var(--brand);
}

@media (max-width: 1100px) {
  .calc-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
