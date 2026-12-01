<script setup>
import { ref } from 'vue'
import { approvals } from '../../mock/data'
import ApprovalList from '../../components/ApprovalList.vue'

const items = ref(approvals.filter((a) => a.biz === 'm6'))
function done(item) {
  items.value = items.value.filter((x) => x.id !== item.id)
}
</script>

<template>
  <el-card shadow="never">
    <template #header>外籍专家聘任 · 待审核</template>
    <ApprovalList :items="items" @done="done" />
  </el-card>
</template>