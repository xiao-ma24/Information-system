<script setup>
import { computed } from 'vue'
import {
  ACTIVITY_STATUS,
  ASSESSMENT_STATUS,
  AUDIT_RESULT,
  HOUR_STATUS,
  JOIN_STATUS,
  REGISTRATION_STATUS,
} from '../constants'

const props = defineProps({
  value: { type: [Number, String, null], default: null },
  kind: { type: String, default: 'activity' },
})

const maps = {
  activity: ACTIVITY_STATUS,
  audit: AUDIT_RESULT,
  join: JOIN_STATUS,
  hour: HOUR_STATUS,
  assessment: ASSESSMENT_STATUS,
  registration: REGISTRATION_STATUS,
  club: {
    active: { label: '正常运营', type: 'success' },
    pending: { label: '待审核', type: 'warning' },
    cancelling: { label: '注销审核中', type: 'warning' },
    cancelled: { label: '已注销', type: 'info' },
    rejected: { label: '未通过', type: 'danger' },
  },
}

const status = computed(
  () =>
    maps[props.kind]?.[props.value] || {
      label: String(props.value ?? '未知'),
      type: 'info',
    },
)
</script>

<template>
  <el-tag
    class="status-tag"
    :type="status.type"
    effect="light"
    round
    disable-transitions
  >
    <span class="status-dot" />
    {{ status.label }}
  </el-tag>
</template>

<style scoped>
.status-tag {
  --el-tag-border-radius: 999px;
  display: inline-flex;
  height: auto;
  min-height: 32px;
  width: auto;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  padding: 4px 13px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.25;
  white-space: nowrap;
}

.status-tag.el-tag--success {
  border-color: #91c8ad !important;
  color: #145b3e !important;
  background: #e3f4eb !important;
}

.status-tag.el-tag--warning {
  border-color: #dfbd70 !important;
  color: #774b06 !important;
  background: #fff1ce !important;
}

.status-tag.el-tag--danger {
  border-color: #e5abab !important;
  color: #982f2f !important;
  background: #fde9e9 !important;
}

.status-tag.el-tag--info {
  border-color: #c8d4ce !important;
  color: #40544a !important;
  background: #edf2ef !important;
}

.status-tag.el-tag--primary {
  border-color: #a9c4e8 !important;
  color: #24558c !important;
  background: #e8f1fd !important;
}

.status-dot {
  display: inline-block;
  width: 5px;
  height: 5px;
  margin-right: 6px;
  border-radius: 50%;
  background: currentColor;
  vertical-align: 1px;
}
</style>
