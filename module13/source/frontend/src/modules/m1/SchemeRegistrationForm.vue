<script setup>
import { reactive, ref } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { registerScheme, degreeLevels, degreeTypes } from './trainingPlans.js';
const props = defineProps({ students: { type: Array, required: true } });
const emit = defineEmits(['saved', 'cancel', 'busy']);
const busy = ref(false), error = ref(''), studentId = ref('');
const form = reactive({ title: '', unitId: '', batchId: '', major: '', degreeLevel: '', degreeType: '', versionLabel: '', source: '', demonstration: false, minimumCredits: 0, minimumDegreeCredits: 0, maxSemester: 6, courses: [], milestones: [] });
function setScope() {
  const person = props.students.find(v => v.student.studentId === studentId.value);
  if (person) Object.assign(form, { unitId: person.student.unitId, batchId: person.student.batchId, major: person.profile.major, degreeLevel: person.context?.degreeLevel || '', degreeType: person.context?.degreeType || '' });
}
function addCourse() { form.courses.push({ code: '', name: '', category: '', credits: 1, required: false, degreeCourse: false }); }
function addMilestone() { form.milestones.push({ code: '', name: '', required: true }); }
addCourse();
async function save() {
  busy.value = true; emit('busy', true); error.value = '';
  try { await registerScheme({ ...form }); emit('saved'); }
  catch (e) { error.value = e.message; }
  finally { busy.value = false; emit('busy', false); }
}
</script>
<template>
  <form class="academic-form" @submit.prevent="save">
    <h3>登记培养方案版本</h3><p>登记后即可匹配个人计划，课程与要求不再修改。以后调整时请登记新版本。</p>
    <p v-if="error" class="academic-error" role="alert">{{ error }}</p>
    <fieldset class="plan-fieldset" :disabled="busy">
      <label>从管理范围内学生带入适用单位、年级与专业 *<select v-model="studentId" required @change="setScope"><option value="">请选择</option><option v-for="person in students" :key="person.student.studentId" :value="person.student.studentId">{{ person.student.studentName }} · {{ person.profile.major }} · {{ person.student.batchId }}级</option></select></label>
      <p v-if="studentId" class="academic-meta">适用：{{ form.unitId }} · {{ form.batchId }}级 · {{ form.major }}</p>
      <div class="academic-form-grid">
        <label>方案名称 *<input v-model.trim="form.title" required maxlength="200" /></label><label>版本标识 *<input v-model.trim="form.versionLabel" required maxlength="40" /></label>
        <label>培养层次 *<select v-model="form.degreeLevel" required><option value="">请选择</option><option v-for="(label, key) in degreeLevels" :key="key" :value="key">{{ label }}</option></select></label>
        <label>学位类型 *<select v-model="form.degreeType" required><option value="">请选择</option><option v-for="(label, key) in degreeTypes" :key="key" :value="key">{{ label }}</option></select></label>
        <label>课程最低总学分 *<input v-model.number="form.minimumCredits" type="number" required min="0.1" max="200" step="0.1" /></label><label>学位课最低学分 *<input v-model.number="form.minimumDegreeCredits" type="number" required min="0" max="200" step="0.1" /></label>
        <label>最大学期序号 *<input v-model.number="form.maxSemester" type="number" required min="1" max="16" /></label>
        <label class="wide">批准文件编号<textarea v-model.trim="form.source" maxlength="1000" rows="3"></textarea></label>
      </div>
      <h4>方案课程</h4>
      <section v-for="(course, index) in form.courses" :key="index" class="plan-milestone">
        <div class="academic-form-grid"><label>课程代码 *<input v-model.trim="course.code" required maxlength="40" /></label><label>课程名称 *<input v-model.trim="course.name" required maxlength="100" /></label><label>课程类别 *<input v-model.trim="course.category" required maxlength="60" /></label><label>学分 *<input v-model.number="course.credits" type="number" min="0.1" max="30" step="0.1" required /></label><label class="plan-check"><input v-model="course.required" type="checkbox" />必修课程</label><label class="plan-check"><input v-model="course.degreeCourse" type="checkbox" />学位课程</label></div>
        <ActionButton :disabled="form.courses.length === 1" @click="form.courses.splice(index, 1)">移除此课程</ActionButton>
      </section><ActionButton :disabled="form.courses.length >= 80" @click="addCourse">添加课程</ActionButton>
      <h4>培养环节</h4>
      <section v-for="(milestone, index) in form.milestones" :key="index" class="plan-milestone"><div class="academic-form-grid"><label>环节代码 *<input v-model.trim="milestone.code" required maxlength="40" /></label><label>环节名称 *<input v-model.trim="milestone.name" required maxlength="100" /></label><label class="plan-check"><input v-model="milestone.required" type="checkbox" />必选环节</label></div><ActionButton @click="form.milestones.splice(index, 1)">移除此环节</ActionButton></section>
      <ActionButton :disabled="form.milestones.length >= 20" @click="addMilestone">添加培养环节</ActionButton>
    </fieldset>
    <div class="academic-actions"><ActionButton type="submit" variant="primary" :loading="busy">登记并启用此版本</ActionButton><ActionButton :disabled="busy" @click="emit('cancel')">取消</ActionButton></div>
  </form>
</template>
