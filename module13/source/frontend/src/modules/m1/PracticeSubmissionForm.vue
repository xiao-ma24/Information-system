<script setup>
import { onBeforeUnmount, reactive, ref, watch } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { materialKinds, savePractice, submitPractice, uploadPracticeMaterial, removePracticeMaterial, downloadPracticeMaterial } from './practice.js';

const props = defineProps({ initial: { type: Object, default: null } });
const emit = defineEmits(['saved', 'cancel', 'busy']);
const savedId = ref(props.initial?.record.submissionId || '');
const materials = ref(props.initial?.materials.slice() || []), files = ref([]);
const busy = ref(false), error = ref(''), formElement = ref(null);
const blankSegment = () => ({ organization: '', position: '', startDate: '', endDate: '', workContent: '' });
const form = reactive(props.initial ? { ...props.initial.record.content, segments: props.initial.record.content.segments.map(segment => ({ ...segment })) } : { title: '', summary: '', segments: [blankSegment()] });
const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
watch(busy, value => emit('busy', value), { flush: 'sync' });
let active = true;
onBeforeUnmount(() => { active = false; });
function choose(event, kind) {
  const chosen = [...event.target.files]; event.target.value = '';
  if (chosen.some(file => !/\.(pdf|png|jpe?g)$/i.test(file.name) || !file.size || file.size > 5 * 1024 * 1024)) { error.value = '请选择5MB以内的PDF、JPG或PNG文件。'; return; }
  if (chosen.length + files.value.length + materials.value.length > 5) { error.value = '每份申报最多5份材料。'; return; }
  files.value.push(...chosen.map(file => ({ file, kind }))); error.value = '';
}
async function remove(material) {
  busy.value = true; error.value = '';
  try { await removePracticeMaterial(savedId.value, material.materialId); materials.value = materials.value.filter(item => item.materialId !== material.materialId); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function download(material) { try { await downloadPracticeMaterial(material); } catch (e) { error.value = e.message; } }
async function save(submit) {
  if (busy.value || !formElement.value.reportValidity()) return;
  busy.value = true; error.value = '';
  try {
    const saved = await savePractice(savedId.value, { ...form, segments: form.segments.map(segment => ({ ...segment })) });
    savedId.value = saved.record.submissionId;
    while (files.value.length) {
      const item = files.value[0];
      materials.value.push(await uploadPracticeMaterial(savedId.value, item.kind, item.file)); files.value.shift();
    }
    if (submit) await submitPractice(savedId.value);
    busy.value = false;
    if (active) emit('saved', submit ? '已提交导师审核。' : '草稿已保存。');
  } catch (e) { if (active) error.value = e.message + (savedId.value ? ' 已保存的内容仍保留。' : ''); }
  finally { busy.value = false; }
}
</script>

<template>
  <form ref="formElement" class="academic-form" @submit.prevent="save(true)">
    <h3>{{ savedId ? '编辑实践申报' : '新增实践申报' }}</h3>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <fieldset :disabled="busy">
      <label>实践主题 *<input v-model="form.title" required maxlength="300" /></label>
      <section v-for="(segment, index) in form.segments" :key="index" class="practice-segment" :aria-label="`第${index + 1}段实践`">
        <div class="academic-heading"><h4>第 {{ index + 1 }} 段实践</h4><ActionButton v-if="form.segments.length > 1" :aria-label="`移除第${index + 1}段实践`" @click="form.segments.splice(index,1)">移除此段</ActionButton></div>
        <div class="academic-grid">
          <label>实践单位 *<input v-model="segment.organization" required maxlength="200" /></label>
          <label>实践岗位 *<input v-model="segment.position" required maxlength="100" /></label>
          <label>开始日期 *<input v-model="segment.startDate" type="date" required :max="segment.endDate || today" /></label>
          <label>结束日期 *<input v-model="segment.endDate" type="date" required :min="segment.startDate" :max="today" /></label>
          <label class="wide">实践工作内容 *<textarea v-model="segment.workContent" required maxlength="2000" rows="3"></textarea></label>
        </div>
      </section>
      <ActionButton :disabled="form.segments.length >= 20" @click="form.segments.push(blankSegment())">添加一段实践</ActionButton>
      <label class="practice-summary">实践总结 *<textarea v-model="form.summary" required maxlength="10000" rows="6"></textarea></label>
      <section class="academic-materials">
        <h4>实践材料</h4><p class="academic-meta">报告和证明各至少1份；PDF、JPG、PNG，每份不超过5MB，合计最多5份。</p>
        <div class="academic-grid"><label v-for="(label, kind) in materialKinds" :key="kind" class="upload-label">上传{{ label }}<input type="file" accept=".pdf,.jpg,.jpeg,.png" multiple @change="choose($event, kind)" /></label></div>
        <ul v-if="materials.length || files.length" class="material-list">
          <li v-for="material in materials" :key="material.materialId"><button type="button" class="text-button" @click="download(material)">{{ material.fileName }}</button><span class="academic-meta">{{ materialKinds[material.kind] }} · 已上传</span><button type="button" class="text-button" :aria-label="`移除${material.fileName}`" @click="remove(material)">移除</button></li>
          <li v-for="(item, index) in files" :key="index"><span>{{ item.file.name }}</span><span class="academic-meta">{{ materialKinds[item.kind] }} · 待上传</span><button type="button" class="text-button" :aria-label="`移除${item.file.name}`" @click="files.splice(index,1)">移除</button></li>
        </ul>
      </section>
    </fieldset>
    <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">提交审核</ActionButton><ActionButton :disabled="busy" @click="save(false)">保存草稿</ActionButton><ActionButton :disabled="busy" @click="emit('cancel')">返回记录</ActionButton></div>
  </form>
</template>

<style scoped>
.practice-segment { margin:24px 0; padding:20px 0; border-top:1px solid var(--line); }
.practice-segment .academic-heading { margin:0 0 20px; }
.practice-summary { margin-top:28px; }
</style>
