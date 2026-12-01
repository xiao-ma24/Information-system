<template>
  <div class="page">
    <div class="panel">
      <div class="toolbar no-print">
        <h3>应收账单汇总</h3>
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                        start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" />
        <el-button type="primary" @click="load">生成汇总表</el-button>
        <el-button :disabled="!data" @click="print">打印 / 另存为 PDF</el-button>
      </div>

      <div v-if="data" id="print-area" class="sheet">
        <h2 class="org">北京科技大学后勤管理处</h2>
        <h1 class="title">应收账单汇总表</h1>
        <p class="meta">
          <span>期间：{{ data.dateFrom || '全部' }} 至 {{ data.dateTo || '全部' }}</span>
          <span>制表日期：{{ today }}</span>
        </p>
        <table class="tbl">
          <thead>
            <tr><th>收费项目</th><th>笔数</th><th>应收（元）</th><th>已收（元）</th><th>欠费（元）</th></tr>
          </thead>
          <tbody>
            <tr v-for="r in data.items" :key="r.charge_item">
              <td>{{ r.charge_item }}</td>
              <td>{{ r.cnt }}</td>
              <td class="num">{{ money(r.receivable) }}</td>
              <td class="num">{{ money(r.paid) }}</td>
              <td class="num">{{ money(Number(r.receivable) - Number(r.paid)) }}</td>
            </tr>
            <tr class="total">
              <td>合计</td>
              <td>{{ data.count }}</td>
              <td class="num">{{ money(data.receivable) }}</td>
              <td class="num">{{ money(data.paid) }}</td>
              <td class="num">{{ money(data.unpaid) }}</td>
            </tr>
          </tbody>
        </table>
        <div class="sign">
          <span>制表人：____________</span>
          <span>审核：____________</span>
          <span>负责人：____________</span>
        </div>
      </div>
      <el-empty v-else description="选择日期后点击「生成汇总表」" class="no-print" />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { chargeApi } from '../api'

const range = ref(null)
const data = ref(null)
const today = new Date().toLocaleDateString('zh-CN')
const money = (v) => Number(v || 0).toFixed(2)

async function load() {
  try {
    data.value = await chargeApi.summary({
      dateFrom: range.value?.[0], dateTo: range.value?.[1]
    })
  } catch (e) { ElMessage.error(e.message) }
}
function print() { window.print() }
</script>

<style scoped>
.page { display: grid; gap: 20px; }
.panel { background: #fff; border-radius: 8px; padding: 24px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; margin-bottom: 18px; }
.toolbar h3 { margin: 0 auto 0 0; }
.sheet { max-width: 820px; margin: 0 auto; color: #000; }
.org { text-align: center; font-size: 16px; margin: 0 0 6px; font-weight: 600; }
.title { text-align: center; font-size: 22px; margin: 0 0 14px; letter-spacing: 2px; }
.meta { display: flex; justify-content: space-between; font-size: 13px; margin: 0 0 10px; }
.tbl { width: 100%; border-collapse: collapse; font-size: 13px; }
.tbl th, .tbl td { border: 1px solid #333; padding: 8px; text-align: center; }
.tbl .num { text-align: right; }
.tbl .total { font-weight: 600; }
.sign { display: flex; justify-content: space-between; margin-top: 40px; font-size: 13px; }
</style>

<style>
@media print {
  body * { visibility: hidden; }
  #print-area, #print-area * { visibility: visible; }
  #print-area { position: absolute; left: 0; top: 0; width: 100%; }
  .no-print { display: none !important; }
  @page { size: A4; margin: 18mm; }
}
</style>
