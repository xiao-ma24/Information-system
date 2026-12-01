<script setup>
import { computed } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { caseItem } from './cases.js';
const props = defineProps({
  service: String,
  record: Object,
  studentName: String,
  busy: Boolean,
});
defineEmits(['back']);
const item = computed(() =>
  caseItem(props.service, props.record, [
    {
      studentId: props.record.studentId,
      studentName: props.studentName || props.record.studentId,
    },
  ]),
);
</script>
<template>
  <div class="m3-toolbar">
    <div>
      <p class="m3-muted">
        {{ item.moduleLabel }} · {{ item.studentName }} ·
        {{ record.studentId }} · {{ record.period }}
      </p>
      <h3>{{ item.title }}</h3>
      <span class="m3-status">{{ item.statusLabel }}</span>
      <span v-if="record.revision" class="m3-test"
        >第 {{ record.revision }} 版</span
      >
    </div>
    <ActionButton :disabled="busy" @click="$emit('back')"
      >返回事项列表</ActionButton
    >
  </div>
</template>
