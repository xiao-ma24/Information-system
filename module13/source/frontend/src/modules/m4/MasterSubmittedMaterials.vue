<script setup>
import "./workflow.css";

defineProps({ materials: { type: Array, required: true } });
const columns = [
  { label: "复试申请表编号", number: "retest_application_no", description: "retest_application_description" },
  { label: "身份材料编号", number: "identity_material_no", description: "identity_material_description" },
  { label: "学籍证明编号", number: "enrollment_proof_no", description: "enrollment_proof_description" },
];
</script>

<template>
  <div v-if="materials.length" class="m4-scroll" tabindex="0" role="region" aria-label="考生提交材料表格">
    <table class="m4-table">
      <caption>考生提交材料</caption>
      <thead><tr><th v-for="column in columns" :key="column.number" scope="col">{{ column.label }}</th></tr></thead>
      <tbody><tr v-for="item in materials" :key="item.version_no">
        <td v-for="column in columns" :key="column.number">
          <div>{{ item[column.number] || "待接收" }}</div>
          <small v-if="item[column.description]">{{ item[column.description] }}</small>
        </td>
      </tr></tbody>
    </table>
  </div>
</template>

<style scoped>
caption { text-align: left; font-weight: 600; padding-bottom: .5rem; }
td { vertical-align: top; }
td small { display: block; margin-top: .28rem; font-weight: 400; }
</style>
