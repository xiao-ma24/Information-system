<script setup>
import { computed } from "vue";

const props = defineProps({ code: String });
const groups = {
  positive: new Set(["VALID", "PASSED", "APPROVED", "PRECHECKED", "PUBLISHED", "SHORTLISTED", "NOMINATED", "CONFIRMED", "ARRIVED", "QUALIFIED", "FROZEN"]),
  pending: new Set(["PENDING", "SUBMITTED", "PREVIEW", "NEEDS_CORRECTION", "NOT_ARRIVED"]),
  negative: new Set(["FAILED", "RETURNED", "REVOKED", "WITHDRAWN", "NOT_SHORTLISTED", "NOT_QUALIFIED", "ABSENT", "VOID"]),
};
const tone = computed(() => Object.keys(groups).find((name) => groups[name].has(props.code)) ?? "neutral");
</script>

<template>
  <span :class="['m4-status', `m4-status--${tone}`]"><slot /></span>
</template>
