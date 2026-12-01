<script setup>
import { computed, ref } from 'vue'
import PortalModal from './PortalModal.vue'
import { act, cash, methods, pending } from './store'

const props = defineProps({ rows: Array, patientId: String, staff: Boolean })
const emit = defineEmits(['close', 'paid'])
const method = ref(methods[0])
const requestId = crypto.randomUUID()
const total = computed(() => props.rows.reduce((sum, row) => sum + row.amount, 0))
const insurance = computed(() => props.staff ? props.rows.reduce((sum, row) => sum + Math.round(row.amount * .7), 0) : 0)

async function pay() {
  const result = await act('pay', { request_id: requestId, ids: props.rows.map((row) => row.id),
    patient_id: props.patientId, method: method.value }, props.staff ? '收费成功' : '支付成功')
  if (result) emit('paid', result.id)
}
</script>

<template>
  <PortalModal :title="staff ? '确认收费' : '确认支付'" @close="emit('close')">
    <form class="portal-form" @submit.prevent="pay">
      <div class="portal-details">
        <p v-for="row in rows" :key="row.id" class="portal-line"><span>{{ row.department }} · {{ row.item }}</span><strong>{{ cash(row.amount) }}</strong></p>
      </div>
      <p v-if="staff">模拟医保报销　{{ cash(insurance) }}</p>
      <p class="portal-line"><span>个人支付</span><strong>{{ cash(total - insurance) }}</strong></p>
      <label>模拟支付方式<select v-model="method"><option v-for="item in methods" :key="item">{{ item }}</option></select></label>
      <div class="portal-dialog-actions">
        <button type="button" class="portal-btn" @click="emit('close')">取消</button>
        <button class="portal-btn primary" :disabled="pending || !rows.length">{{ staff ? '确认模拟收费' : '确认模拟支付' }}</button>
      </div>
    </form>
  </PortalModal>
</template>
