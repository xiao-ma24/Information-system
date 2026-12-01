<script setup>
import { ref } from 'vue';
import { stages, actions, reviewResults, downloadAssessmentMaterial } from './assessments.js';
const props = defineProps({ stage: { type: String, required: true }, item: { type: Object, required: true } });
const error = ref('');
async function download(material) { try { error.value = ''; await downloadAssessmentMaterial(props.stage, material); } catch (e) { error.value = e.message; } }
</script>
<template>
  <div>
    <dl class="academic-facts"><div><dt>申报编号</dt><dd>{{ item.record.submissionId }}</dd></div><div><dt>报告日期</dt><dd>{{ item.record.content.reportDate }}</dd></div><div v-if="item.record.assessedOn"><dt>考核日期</dt><dd>{{ item.record.assessedOn }}</dd></div></dl>
    <h4>{{ stages[stage].summaryLabel }}</h4><p class="academic-summary">{{ item.record.content.summary }}</p>
    <h4>{{ stages[stage].planLabel }}</h4><p class="academic-summary">{{ item.record.content.nextPlan }}</p>
    <section class="academic-materials"><h4>申报材料</h4><p v-if="error" class="academic-error" role="alert">{{ error }}</p><ul v-if="item.materials.length" class="material-list"><li v-for="material in item.materials" :key="material.materialId"><button type="button" class="text-button" @click="download(material)">{{ material.fileName }}</button><span class="academic-meta">{{ stages[stage].materials[material.kind] }} · {{ Math.ceil(material.fileSize / 1024) }} KB</span></li></ul><p v-else class="academic-meta">尚未上传材料</p></section>
    <section v-if="item.reviews.length" class="academic-history"><h4>办理记录</h4><ol><li v-for="record in item.reviews" :key="record.reviewId"><div><strong>{{ actions[record.actionCode] }}</strong><span class="academic-meta">{{ record.actorId }} · {{ record.createdAt.replace('T', ' ') }}</span></div>
      <template v-if="record.details"><p v-if="record.details.committeeMembers">考核小组：{{ record.details.committeeMembers }}</p><dl class="assessment-review-details"><div v-for="check in record.details.checks" :key="check.code"><dt>{{ check.label }} · <span :class="{ 'needs-work': check.result === 'NEEDS_WORK' }">{{ reviewResults[check.result] }}</span></dt><dd>{{ check.comment }}</dd></div></dl></template>
      <p>{{ record.opinion }}</p></li></ol></section>
  </div>
</template>
<style scoped>
.academic-history .assessment-review-details > div { display:block; padding:10px 0; border-bottom:1px solid var(--line); }
.assessment-review-details dt { font-weight:600; font-size:14px; }
.assessment-review-details dd { margin:6px 0 0; white-space:pre-wrap; overflow-wrap:anywhere; line-height:1.8; }
.needs-work { color:var(--rust); }
</style>
