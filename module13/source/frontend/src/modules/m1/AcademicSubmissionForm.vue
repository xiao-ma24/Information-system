<script setup>
import { onBeforeUnmount, reactive, ref, watch } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { categories, types, roles, languages, publications, saveSubmission, uploadMaterial, removeMaterial, submitSubmission, downloadMaterial } from './academic.js';
const props = defineProps({ initial: { type: Object, default: null } });
const emit = defineEmits(['saved', 'cancel', 'busy']);
const savedId = ref(props.initial?.record.submissionId || '');
const materials = ref(props.initial?.materials.slice() || []);
const files = ref([]), busy = ref(false), error = ref(''), formElement = ref(null);
watch(busy, value => emit('busy', value), { flush: 'sync' });
const form = reactive({ category: 'ACTIVITY', title: '', occurredOn: '', summary: '', activityType: 'LECTURE', participationRole: 'ATTENDEE', languageCode: 'ZH', venue: '', authors: '', publicationStatus: 'ACCEPTED', doi: '', ...props.initial?.record.content });
const today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
let active = true;
onBeforeUnmount(() => { active = false; });
function choose(event) {
  const selected = [...event.target.files]; event.target.value = '';
  if (selected.some(f => !/\.(pdf|png|jpe?g)$/i.test(f.name) || f.size === 0 || f.size > 5 * 1024 * 1024)) { error.value = '请选择5MB以内的PDF、JPG或PNG文件。'; return; }
  if (selected.length + files.value.length + materials.value.length > 5) { error.value = '每份申报最多5份材料。'; return; }
  files.value.push(...selected); error.value = '';
}
async function remove(material) {
  busy.value = true; error.value = '';
  try { await removeMaterial(savedId.value, material.materialId); materials.value = materials.value.filter(m => m.materialId !== material.materialId); }
  catch (e) { error.value = e.message; } finally { busy.value = false; }
}
async function download(material) { try { await downloadMaterial(material); } catch (e) { error.value = e.message; } }
async function save(submit) {
  if (busy.value || !formElement.value.reportValidity()) return;
  busy.value = true; error.value = '';
  try {
    const content = { ...form };
    if (form.category === 'ACTIVITY') { content.venue = null; content.authors = null; content.publicationStatus = null; content.doi = null; }
    else { content.activityType = null; content.participationRole = null; content.languageCode = null; }
    const saved = await saveSubmission(savedId.value, content);
    savedId.value = saved.record.submissionId;
    while (files.value.length) {
      const uploaded = await uploadMaterial(savedId.value, files.value[0]);
      materials.value.push(uploaded); files.value.shift();
    }
    if (submit) await submitSubmission(savedId.value);
    busy.value = false;
    if (active) emit('saved', submit ? '申报已提交导师审核。' : '草稿已保存。');
  } catch (e) {
    if (active) error.value = e.message + (savedId.value ? ' 已保存的内容仍保留，可继续操作。' : '');
  } finally { busy.value = false; }
}
</script>
<template>
  <form ref="formElement" class="academic-form" @submit.prevent="save(true)">
    <h3>{{ savedId ? '编辑申报' : '新增申报' }}</h3>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <fieldset :disabled="busy">
      <div class="academic-grid">
        <label>申报类别 *<select v-model="form.category" required><option v-for="(label,key) in categories" :key="key" :value="key">{{ label }}</option></select></label>
        <label>{{ form.category === 'ACTIVITY' ? '活动日期' : '录用 / 发表日期' }} *<input v-model="form.occurredOn" type="date" required :max="today" /></label>
        <label class="wide">{{ form.category === 'ACTIVITY' ? '活动名称' : '论文题目' }} *<input v-model="form.title" required maxlength="300" /></label>
        <template v-if="form.category === 'ACTIVITY'">
          <label>活动类型 *<select v-model="form.activityType" required><option v-for="(label,key) in types" :key="key" :value="key">{{ label }}</option></select></label>
          <label>参与方式 *<select v-model="form.participationRole" required><option v-for="(label,key) in roles" :key="key" :value="key">{{ label }}</option></select></label>
          <label>活动语言 *<select v-model="form.languageCode" required><option v-for="(label,key) in languages" :key="key" :value="key">{{ label }}</option></select></label>
        </template>
        <template v-else>
          <label>{{ form.category === 'JOURNAL_PAPER' ? '期刊名称' : '会议名称' }} *<input v-model="form.venue" required maxlength="300" /></label>
          <label>发表状态 *<select v-model="form.publicationStatus" required><option v-for="(label,key) in publications" :key="key" :value="key">{{ label }}</option></select></label>
          <label class="wide">作者及署名顺序 *<input v-model="form.authors" required maxlength="1000" placeholder="按论文实际署名顺序填写" /></label>
          <label class="wide">DOI / 检索编号<input v-model="form.doi" maxlength="200" /></label>
        </template>
        <label class="wide">{{ form.category === 'ACTIVITY' ? '活动内容与收获' : '论文摘要与成果说明' }} *<textarea v-model="form.summary" required maxlength="10000" rows="6"></textarea></label>
      </div>
      <section class="academic-materials">
        <h4>证明材料</h4>
        <p class="academic-meta">PDF、JPG、PNG，每份不超过5MB，最多5份；提交审核前至少上传1份。</p>
        <label class="upload-label">选择材料<input type="file" accept=".pdf,.jpg,.jpeg,.png" multiple @change="choose" /></label>
        <ul v-if="materials.length || files.length" class="material-list">
          <li v-for="m in materials" :key="m.materialId"><button type="button" class="text-button" @click="download(m)">{{ m.fileName }}</button><span class="academic-meta">已上传</span><button type="button" class="text-button" @click="remove(m)">移除</button></li>
          <li v-for="(f,i) in files" :key="i"><span>{{ f.name }}</span><span class="academic-meta">待上传</span><button type="button" class="text-button" @click="files.splice(i,1)">移除</button></li>
        </ul>
      </section>
    </fieldset>
    <div class="academic-actions">
      <ActionButton type="submit" variant="primary" :loading="busy">提交审核</ActionButton>
      <ActionButton :disabled="busy" @click="save(false)">保存草稿</ActionButton>
      <ActionButton :disabled="busy" @click="emit('cancel')">返回记录</ActionButton>
    </div>
  </form>
</template>
