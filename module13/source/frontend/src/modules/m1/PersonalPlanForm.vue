<script setup>
import { computed, reactive, ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { savePlan } from './trainingPlans.js';
const props = defineProps({ initial: { type: Object, required: true } });
const emit = defineEmits(['saved', 'cancel', 'busy']);
const definition = props.initial.scheme.definition;
const original = props.initial.record.content;
const form = reactive({ title: original.title, note: original.note,
  courses: definition.courses.map(c => { const previous = original.courses.find(v => v.courseCode === c.code); return { ...c, selected: !!previous, semester: previous?.semester || 1 }; }),
  milestones: definition.milestones.map(m => { const previous = original.milestones.find(v => v.code === m.code); return { ...m, selected: !!previous, semester: previous?.semester || 1, arrangement: previous?.arrangement || '' }; }) });
const busy = ref(false), error = ref('');
const total = computed(() => form.courses.filter(c => c.selected).reduce((sum, c) => sum + Number(c.credits), 0).toFixed(1));
const degree = computed(() => form.courses.filter(c => c.selected && c.degreeCourse).reduce((sum, c) => sum + Number(c.credits), 0).toFixed(1));
async function save() {
  busy.value = true; emit('busy', true); error.value = '';
  try {
    const result = await savePlan(props.initial.record.planId, { revision: props.initial.record.revision, title: form.title.trim(), note: form.note.trim(),
      courses: form.courses.filter(c => c.selected).map(c => ({ courseCode: c.code, semester: c.semester })),
      milestones: form.milestones.filter(m => m.selected).map(m => ({ code: m.code, semester: m.semester, arrangement: m.arrangement.trim() })) });
    emit('saved', result);
  } catch (e) { error.value = e.message; }
  finally { busy.value = false; emit('busy', false); }
}
</script>
<template>
  <form class="academic-form" @submit.prevent="save">
    <h3>编辑第 {{ initial.record.versionNo }} 版计划</h3>
    <p class="academic-meta">{{ initial.studentName }} · {{ definition.title }} · {{ definition.versionLabel }}</p>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <fieldset :disabled="busy" class="plan-fieldset">
      <label>计划名称 *<input v-model="form.title" required maxlength="200" /></label>
      <div class="plan-credits" role="status"><strong>已选 {{ total }} / {{ definition.minimumCredits }} 学分</strong><span>学位课 {{ degree }} / {{ definition.minimumDegreeCredits }} 学分</span></div>
      <div class="plan-table-wrap"><table class="plan-table"><caption>选择课程并安排拟修学期</caption><thead><tr><th scope="col">选择</th><th scope="col">课程</th><th scope="col">学分</th><th scope="col">要求</th><th scope="col">拟修学期</th></tr></thead><tbody><tr v-for="course in form.courses" :key="course.code"><td><input v-model="course.selected" type="checkbox" :aria-label="`选择${course.name}`" /></td><td>{{ course.name }}<small>{{ course.code }} · {{ course.category }}</small></td><td>{{ course.credits }}</td><td>{{ course.required ? '必修' : '选修' }}{{ course.degreeCourse ? ' · 学位课' : '' }}</td><td><input v-model.number="course.semester" type="number" min="1" :max="definition.maxSemester" :required="course.selected" :disabled="!course.selected" :aria-label="`${course.name}拟修学期`" /></td></tr></tbody></table></div>
      <h4>培养环节安排</h4>
      <p v-if="!form.milestones.length" class="academic-meta">该方案未设置培养环节。</p>
      <section v-for="milestone in form.milestones" :key="milestone.code" class="plan-milestone">
        <label class="plan-check"><input v-model="milestone.selected" type="checkbox" />{{ milestone.name }} · {{ milestone.required ? '必选' : '选做' }}</label>
        <div v-if="milestone.selected" class="academic-form-grid"><label>计划学期 *<input v-model.number="milestone.semester" type="number" min="1" :max="definition.maxSemester" required /></label><label>具体安排 *<textarea v-model="milestone.arrangement" required maxlength="1000" rows="2"></textarea></label></div>
      </section>
      <label>计划说明／变更说明<textarea v-model="form.note" maxlength="2000" rows="3"></textarea></label>
    </fieldset>
    <p class="academic-meta">可先保存未完成的草稿。送导师确认前必须满足本方案的必修课程、学分和培养环节要求。</p>
    <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">保存计划</ActionButton><ActionButton :disabled="busy" @click="emit('cancel')">取消编辑</ActionButton></div>
  </form>
</template>
