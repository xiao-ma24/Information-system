<script setup>
import { computed } from 'vue'
import StaffCare from './StaffCare.vue'
import StaffDispense from './StaffDispense.vue'
import StaffExam from './StaffExam.vue'
import StaffBilling from './StaffBilling.vue'
import StaffSchedule from './StaffSchedule.vue'
import StaffVaccinations from './StaffVaccinations.vue'

const props = defineProps({ page: String })
const route = computed(() => ({
  dispense: StaffDispense, exams: StaffExam, billing: StaffBilling, schedule: StaffSchedule,
  vaccinations: StaffVaccinations,
}[props.page] || StaffCare))
</script>

<template><component :is="route" :page="page" /></template>
