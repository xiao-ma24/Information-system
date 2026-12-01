<script setup>
import { computed, ref } from 'vue'
import PortalCard from './PortalCard.vue'
import PortalModal from './PortalModal.vue'
import { act, data, pending } from './store'
const search = ref('')
const selected = ref(null)
const rows = computed(() => data.value.vaccinations.filter((row) =>
  [row.patient_name, row.campus_id, row.name].some((value) => value.includes(search.value))))
async function complete() {
  if (await act('vaccination-complete', { patient_id: selected.value.patient_id, vaccine_id: selected.value.vaccine_id }, '接种记录已保存')) selected.value = null
}
</script>
<template>
  <header class="staff-heading"><h1>接种登记</h1></header>
  <PortalCard title="患者接种预约与记录">
    <template #actions><input v-model.trim="search" aria-label="搜索接种记录" placeholder="姓名、患者编号或疫苗"></template>
    <div class="portal-table-wrap"><table class="portal-table">
      <thead><tr><th>患者</th><th>患者编号</th><th>疫苗</th><th>预约日期</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="row in rows" :key="row.patient_id + row.vaccine_id">
        <td>{{ row.patient_name }}</td><td>{{ row.campus_id }}</td><td>{{ row.name }}</td><td>{{ row.day }}</td>
        <td>{{ row.completed ? '已接种' : row.day < data.day ? '已过期未接种' : '待接种' }}</td>
        <td><button v-if="!row.completed" class="portal-text-btn" :disabled="row.day !== data.day || pending" @click="selected = row">登记接种</button><span v-else>{{ row.completed_by }}</span></td>
      </tr><tr v-if="!rows.length"><td colspan="6" class="portal-empty">暂无接种预约</td></tr></tbody>
    </table></div>
  </PortalCard>
  <PortalModal v-if="selected" title="确认接种登记" @close="selected = null">
    <p>已核对 {{ selected.patient_name }}（{{ selected.campus_id }}）并完成 {{ selected.name }} 接种？</p>
    <div class="portal-dialog-actions"><button class="portal-btn" @click="selected = null">取消</button><button class="portal-btn primary" :disabled="pending" @click="complete">确认已接种</button></div>
  </PortalModal>
</template>
