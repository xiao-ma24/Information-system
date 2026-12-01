<script setup>
import { onMounted, ref } from 'vue';
import { session } from '../../auth/session.js';
import ActionButton from '../../components/ActionButton.vue';
import M3Form from './M3Form.vue';
import { get, post, text, date, money } from './api.js';
const props = defineProps({ type: String, id: String, canManage: Boolean });
const emit = defineEmits(['changed']);
const data = ref(null),
  error = ref(''),
  busy = ref(false),
  mode = ref('');
const handoverFields = [
  text('recipient', '实际接收责任方', 200),
  text('channel', '实际交接渠道', 100),
  text('evidenceRef', '实际交接凭据／文号'),
];
const paymentFields = [
  text('receiptRef', '来源回执唯一编号'),
  { ...money, label: '回执实付金额（元）' },
  date('paidOn', '来源记载的付款日期'),
  text('sourceRef', '实际发放方回执来源／文号'),
];
async function load() {
  error.value = '';
  try {
    data.value = await get(`/resources/${props.type}/${props.id}`);
  } catch (e) {
    error.value = e.message;
  }
}
onMounted(load);
async function save(v) {
  busy.value = true;
  error.value = '';
  try {
    if (mode.value === 'handover')
      await post('/handovers', {
        ...v,
        resourceType: props.type,
        resourceIds: [props.id],
      });
    else
      await post('/payments', {
        ...v,
        resourceType: props.type,
        resourceId: props.id,
      });
    mode.value = '';
    await load();
    emit('changed');
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <section class="m3-history">
    <h4>名单交接与来源回执</h4>
    <p v-if="error" class="m3-error" role="alert">{{ error }}</p>
    <template v-if="data">
      <p v-if="!data.handed">当前版本尚未交接。</p>
      <ul v-if="data.handovers.length">
        <li v-for="h in data.handovers" :key="h.id">
          {{ h.createdAt.replace('T', ' ') }} · {{ h.recipient }} ·
          {{ h.channel }}<br />交接依据：{{ h.evidenceRef }}<br /><small
            >名单版本：{{ h.id }}</small
          >
        </li>
      </ul>
      <p v-if="!data.payments.length">付款状态：暂无匹配的来源回执</p>
      <ul v-else>
        <li v-for="p in data.payments" :key="p.id">
          来源回执 · {{ p.paidOn }} · ¥{{
            Number(p.amount).toFixed(2)
          }}
          · {{ p.receiptRef }}<br />来源：{{ p.sourceRef }}
        </li>
      </ul>
      <div
        v-if="canManage && session.user?.role !== 'STUDENT' && !mode"
        class="m3-actions"
      >
        <ActionButton
          v-if="!data.handed"
          :disabled="busy"
          @click="mode = 'handover'"
          >登记实际交接</ActionButton
        ><ActionButton
          v-if="data.handed"
          :disabled="busy"
          @click="mode = 'payment'"
          >登记来源回执</ActionButton
        >
      </div>
      <M3Form
        v-if="mode"
        :key="mode"
        :title="mode === 'handover' ? '登记实际名单交接' : '引用实际发放方回执'"
        :fields="mode === 'handover' ? handoverFields : paymentFields"
        :busy="busy"
        @submit="save"
        @cancel="mode = ''"
      />
    </template>
  </section>
</template>
