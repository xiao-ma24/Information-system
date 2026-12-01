<script setup>
import { degreeLevels, degreeTypes } from './trainingPlans.js';
defineProps({ scheme: { type: Object, required: true } });
</script>
<template>
  <section class="plan-scheme">
    <h4>{{ scheme.definition.title }} · {{ scheme.definition.versionLabel }}</h4>

    <p class="academic-meta">{{ scheme.definition.major }} · {{ scheme.definition.batchId }}级 · {{ degreeLevels[scheme.definition.degreeLevel] }} · {{ degreeTypes[scheme.definition.degreeType] }}</p>
    <p>课程至少 {{ scheme.definition.minimumCredits }} 学分，其中学位课至少 {{ scheme.definition.minimumDegreeCredits }} 学分；学期范围：1—{{ scheme.definition.maxSemester }}。</p>

    <div class="plan-table-wrap"><table class="plan-table"><caption>方案课程</caption><thead><tr><th scope="col">课程代码</th><th scope="col">名称</th><th scope="col">类别</th><th scope="col">学分</th><th scope="col">要求</th></tr></thead><tbody><tr v-for="course in scheme.definition.courses" :key="course.code"><td>{{ course.code }}</td><td>{{ course.name }}</td><td>{{ course.category }}</td><td>{{ course.credits }}</td><td>{{ course.required ? '必修' : '选修' }}{{ course.degreeCourse ? ' · 学位课' : '' }}</td></tr></tbody></table></div>
    <p v-if="scheme.definition.milestones.length">培养环节：{{ scheme.definition.milestones.map(m => `${m.name}（${m.required ? '必选' : '选做'}）`).join('、') }}。</p>
  </section>
</template>
