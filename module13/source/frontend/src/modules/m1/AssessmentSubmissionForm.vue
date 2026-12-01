<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';
import ActionButton from '../../components/ActionButton.vue';
import { stages, assessmentApi, downloadAssessmentMaterial, todayInShanghai } from './assessments.js';

const props = defineProps({ stage: { type: String, required: true }, initial: { type: Object, default: null }, proposals: { type: Array, default: () => [] } });
const emit = defineEmits(['saved', 'cancel', 'busy']);
const config = stages[props.stage], api = assessmentApi(props.stage), today = todayInShanghai();
const savedId = ref(props.initial?.record.submissionId || '');
const materials = ref(props.initial?.materials.slice() || []), files = ref([]);
const busy = ref(false), error = ref(''), formElement = ref(null);
const form = reactive(props.initial ? { ...props.initial.record.content } : { topicTitle: '', reportDate: '', summary: '', nextPlan: '', proposalId: null });
const canStart = computed(() => props.stage === 'proposal' || props.proposals.length > 0);
const proposal = computed(() => props.proposals.find(item => item.record.submissionId === form.proposalId)?.record);
watch(busy, value => emit('busy', value), { flush: 'sync' });
let active = true;
onBeforeUnmount(() => { active = false; });
function chooseProposal() {
  if (proposal.value && !form.topicTitle) form.topicTitle = proposal.value.content.topicTitle;
}
function choose(event, kind) {
  const chosen = [...event.target.files]; event.target.value = '';
  if (chosen.some(file => !/\.(pdf|png|jpe?g)$/i.test(file.name) || !file.size || file.size > 5 * 1024 * 1024)) { error.value = '请选择5MB以内的PDF、JPG或PNG文件。'; return; }
  if (chosen.length + files.value.length + materials.value.length > 5) { error.value = '每份申报最多5份材料。'; return; }
  files.value.push(...chosen.map(file => ({ file, kind }))); error.value = '';
}
async function remove(material) {
  busy.value = true; error.value = '';
  try { await api.removeMaterial(savedId.value, material.materialId); materials.value = materials.value.filter(item => item.materialId !== material.materialId); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function download(material) { try { await downloadAssessmentMaterial(props.stage, material); } catch (e) { error.value = e.message; } }
async function save(submit) {
  if (busy.value || !formElement.value.reportValidity()) return;
  busy.value = true; error.value = '';
  try {
    const saved = await api.save(savedId.value, { ...form }); savedId.value = saved.record.submissionId;
    while (files.value.length) {
      const item = files.value[0]; materials.value.push(await api.upload(savedId.value, item.kind, item.file)); files.value.shift();
    }
    if (submit) await api.submit(savedId.value);
    busy.value = false;
    if (active) emit('saved', submit ? '已提交导师审阅。' : '草稿已保存。');
  } catch (e) { if (active) error.value = e.message + (savedId.value ? ' 已保存的内容仍保留。' : ''); }
  finally { busy.value = false; }
}
</script>

<template>
  <section v-if="!canStart" class="academic-empty"><h4>请先完成开题考核</h4><p>开题通过后，可以关联该记录提交中期材料。</p><RouterLink class="text-button" to="/training/proposal">前往开题管理</RouterLink></section>
  <form v-else ref="formElement" class="academic-form" @submit.prevent="save(true)">
    <h3>{{ savedId ? '编辑' : '新增' }}{{ config.name }}申报</h3>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <fieldset :disabled="busy" class="academic-grid">
      <label v-if="stage === 'midterm'" class="wide">关联开题 *<select v-model="form.proposalId" required @change="chooseProposal"><option :value="null" disabled>请选择已通过的开题记录</option><option v-for="item in proposals" :key="item.record.submissionId" :value="item.record.submissionId">{{ item.record.content.topicTitle }} · {{ item.record.submissionId }}</option></select></label>
      <label class="wide">论文题目 *<input v-model="form.topicTitle" required maxlength="300" /></label>
      <label>报告日期 *<input v-model="form.reportDate" type="date" required :min="proposal?.assessedOn" :max="today" /></label>
      <label class="wide">{{ config.summaryLabel }} *<textarea v-model="form.summary" required maxlength="10000" rows="6"></textarea></label>
      <label class="wide">{{ config.planLabel }} *<textarea v-model="form.nextPlan" required maxlength="10000" rows="5"></textarea></label>
      <section class="academic-materials wide">
        <h4>申报材料</h4><p class="academic-meta">{{ stage === 'proposal' ? '开题报告和文献总结各至少1份。' : '中期报告至少1份。' }}支持PDF、JPG、PNG，每份不超过5MB，合计最多5份。</p>
        <div class="academic-grid"><label v-for="(label, kind) in config.materials" :key="kind" class="upload-label">上传{{ label }}<input type="file" accept=".pdf,.jpg,.jpeg,.png" multiple @change="choose($event, kind)" /></label></div>
        <ul v-if="materials.length || files.length" class="material-list">
          <li v-for="material in materials" :key="material.materialId"><button type="button" class="text-button" @click="download(material)">{{ material.fileName }}</button><span class="academic-meta">{{ config.materials[material.kind] }} · 已上传</span><button type="button" class="text-button" :aria-label="`移除${material.fileName}`" @click="remove(material)">移除</button></li>
          <li v-for="(item, index) in files" :key="index"><span>{{ item.file.name }}</span><span class="academic-meta">{{ config.materials[item.kind] }} · 待上传</span><button type="button" class="text-button" :aria-label="`移除${item.file.name}`" @click="files.splice(index,1)">移除</button></li>
        </ul>
      </section>
    </fieldset>
    <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">提交审阅</ActionButton><ActionButton :disabled="busy" @click="save(false)">保存草稿</ActionButton><ActionButton :disabled="busy" @click="emit('cancel')">返回记录</ActionButton></div>
  </form>
</template>
