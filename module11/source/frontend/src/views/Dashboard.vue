<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { get } from '../api'

const days = ref(30)
const borrowRef = ref(null)
const seatRef = ref(null)
const hotRef = ref(null)
const readerRows = ref([])
const exports = ref([])
const format = ref('csv')
const auditMonth = ref(new Date().toISOString().slice(0, 7))
const audit = ref(null)
const auditLoading = ref(false)

async function load() {
  const borrow = await get(`/api/admin/stat/borrow?days=${days.value}`)
  const seat = await get(`/api/admin/stat/seat?days=${days.value}`)
  readerRows.value = await get('/api/admin/stat/reader')
  exports.value = await get('/api/admin/report/records')

  echarts.init(borrowRef.value).setOption({
    title: { text: '近' + days.value + '天借阅趋势', left: 8, textStyle: { fontSize: 14 } },
    tooltip: {}, grid: { left: 40, right: 20, bottom: 30, top: 40 },
    xAxis: { type: 'category', data: borrow.daily.map(r => String(r.d).slice(5)) },
    yAxis: { type: 'value' },
    series: [{ type: 'line', smooth: true, areaStyle: {}, data: borrow.daily.map(r => r.c) }]
  })
  echarts.init(seatRef.value).setOption({
    title: { text: '区域座位使用', left: 8, textStyle: { fontSize: 14 } },
    tooltip: {}, grid: { left: 40, right: 20, bottom: 30, top: 40 },
    xAxis: { type: 'category', data: seat.map(r => r.zone_name) },
    yAxis: { type: 'value' },
    series: [
      { name: '预约', type: 'bar', data: seat.map(r => r.book_cnt) },
      { name: '完成签到', type: 'bar', data: seat.map(r => r.used_cnt) }
    ]
  })
  echarts.init(hotRef.value).setOption({
    title: { text: '热门图书 TOP10', left: 8, textStyle: { fontSize: 14 } },
    tooltip: {}, grid: { left: 150, right: 20, bottom: 25, top: 40 },
    xAxis: { type: 'value' },
    yAxis: { type: 'category', data: borrow.hot.map(r => r.reader_title.slice(0, 12)).reverse() },
    series: [{ type: 'bar', data: borrow.hot.map(r => r.c).reverse() }]
  })
}
onMounted(load)

async function exportReport(type) {
  try {
    const month = type === 'audit' ? '&month=' + auditMonth.value : ''
    const resp = await get(`/api/admin/report/export?type=${type}&format=${format.value}${month}`)
    const blob = await resp.blob()
    const a = document.createElement('a')
    a.href = URL.createObjectURL(blob)
    a.download = `${type}-report${type === 'audit' ? '-' + auditMonth.value : ''}.${format.value}`
    a.click()
    URL.revokeObjectURL(a.href)
    ElMessage.success('导出完成，已留痕')
    exports.value = await get('/api/admin/report/records')
  } catch (e) { ElMessage.error(e.message) }
}
async function loadAudit() {
  auditLoading.value = true
  try { audit.value = await get(`/api/admin/report/audit?month=${auditMonth.value}`) }
  catch (e) { ElMessage.error(e.message) }
  finally { auditLoading.value = false }
}
const opNames = { 1: '新增', 2: '修改', 3: '删除', 4: '导出', 5: '登录' }
</script>

<template>
  <div>
    <div class="row">
      <el-card shadow="never" class="chart"><div ref="borrowRef" class="c" /></el-card>
      <el-card shadow="never" class="chart"><div ref="seatRef" class="c" /></el-card>
    </div>
    <div class="row">
      <el-card shadow="never" class="chart"><div ref="hotRef" class="c" /></el-card>
      <el-card shadow="never" class="chart" header="报表导出">
        <div class="btns">
          <el-radio-group v-model="format" size="small">
            <el-radio-button value="csv">CSV</el-radio-button>
            <el-radio-button value="xlsx">Excel</el-radio-button>
            <el-radio-button value="pdf">PDF</el-radio-button>
          </el-radio-group>
          <el-button @click="exportReport('borrow')">借阅明细</el-button>
          <el-button @click="exportReport('fine')">罚款台账</el-button>
          <el-button @click="exportReport('violation')">违约台账</el-button>
        </div>
        <el-table :data="exports.slice(0, 8)" size="small" class="hist">
          <el-table-column prop="export_no" label="导出编号" width="150" />
          <el-table-column prop="report_type" label="类型" width="80" />
          <el-table-column prop="export_time" label="时间" min-width="140" />
        </el-table>
      </el-card>
    </div>
    <el-card shadow="never" header="读者分析（活跃度/偏好）" class="rd">
      <el-table :data="readerRows" size="small">
        <el-table-column prop="sid" label="证件号" width="130" />
        <el-table-column prop="borrow_cnt" label="借阅次数" width="90" />
        <el-table-column label="活跃度" width="90">
          <template #default="s">{{ ['', '高', '中', '低', '沉睡'][s.row.active_level] }}</template>
        </el-table-column>
        <el-table-column prop="pref_category" label="偏好类目" width="120" />
        <el-table-column label="读者类型" min-width="90">
          <template #default="s">{{ ['', '本科', '研究生', '教师', '职工', '校外', '其他'][s.row.type_id] }}</template>
        </el-table-column>
      </el-table>
    </el-card>
    <el-card shadow="never" header="月度审计报告" class="rd">
      <div class="audit-bar">
        <el-date-picker v-model="auditMonth" type="month" value-format="YYYY-MM" placeholder="选择月份" :clearable="false" />
        <el-button type="primary" :loading="auditLoading" @click="loadAudit">生成审计</el-button>
        <el-button :disabled="!audit" @click="exportReport('audit')">导出审计报告</el-button>
      </div>
      <template v-if="audit">
        <el-descriptions :column="4" border size="small" class="audit-sum">
          <el-descriptions-item label="登录成功">{{ audit.loginSuccess }}</el-descriptions-item>
          <el-descriptions-item label="登录失败">{{ audit.loginFail }}</el-descriptions-item>
          <el-descriptions-item label="罚款合计(元)">{{ audit.fineSum }}</el-descriptions-item>
          <el-descriptions-item label="违约记录">{{ audit.violationCount }}</el-descriptions-item>
        </el-descriptions>
        <div class="audit-cols">
          <div>
            <h4>操作统计</h4>
            <el-table :data="audit.ops" size="small">
              <el-table-column label="类型" width="90"><template #default="s">{{ opNames[s.row.op_type] || '其他' }}</template></el-table-column>
              <el-table-column prop="c" label="次数" width="80" />
              <el-table-column prop="fail" label="失败" width="80" />
            </el-table>
          </div>
          <div>
            <h4>失败操作（最近100条）</h4>
            <el-table :data="audit.failedOps" size="small" max-height="260">
              <el-table-column prop="op_account" label="账号" width="110" />
              <el-table-column label="类型" width="80"><template #default="s">{{ opNames[s.row.op_type] || '其他' }}</template></el-table-column>
              <el-table-column prop="biz_no" label="业务号" min-width="120" />
              <el-table-column prop="op_time" label="时间" min-width="150" />
            </el-table>
          </div>
        </div>
      </template>
    </el-card>
  </div>
</template>

<style scoped>
.row { display: flex; gap: 16px; margin-bottom: 16px; }
.chart { flex: 1; min-width: 0; }
.c { height: 260px; }
.btns { margin-bottom: 10px; display: flex; gap: 8px; }
@media (max-width: 900px) { .row { flex-direction: column; }.btns { flex-wrap: wrap; } }
.hist { margin-top: 4px; }
.audit-bar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.audit-sum { margin-bottom: 14px; }
.audit-cols { display: grid; grid-template-columns: 1fr 2fr; gap: 16px; }
.audit-cols h4 { margin: 0 0 8px; font-size: 13px; color: #24435d; }
@media (max-width: 900px) { .audit-cols { grid-template-columns: 1fr; } }
</style>
