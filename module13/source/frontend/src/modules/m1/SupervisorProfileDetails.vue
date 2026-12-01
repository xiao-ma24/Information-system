<script setup>
defineProps({ profile: { type: Object, required: true } });
</script>
<template>
  <section class="supervisor-detail" aria-label="导师详情">
    <header class="profile-heading"><div><h2>{{ profile.name }}</h2><p>{{ profile.title }} · {{ profile.supervisorType }}</p></div><span>{{ profile.teacherId }}</span></header>
    <dl class="profile-facts"><div><dt>学院</dt><dd>{{ profile.department }}</dd></div><div><dt>专业</dt><dd>{{ profile.major }}</dd></div><div class="wide"><dt>研究方向</dt><dd>{{ profile.researchDirections }}</dd></div><div><dt>电子邮箱</dt><dd><a :href="`mailto:${profile.email}`">{{ profile.email }}</a></dd></div><div><dt>办公电话</dt><dd>{{ profile.phone }}</dd></div><div class="wide"><dt>办公地点</dt><dd>{{ profile.office }}</dd></div></dl>
    <section class="profile-introduction"><h3>导师简介</h3><p>{{ profile.introduction }}</p></section>
  </section>
</template>
<style scoped>
.profile-heading { display:flex; justify-content:space-between; gap:24px; align-items:flex-start; padding-bottom:24px; border-bottom:1px solid var(--line); }
.profile-heading h2 { font-size:26px; color:var(--blue-deep); margin:0 0 10px; }
.profile-heading p { margin:0; color:var(--muted); }
.profile-heading > span { color:var(--muted); font-size:14px; }
.profile-facts { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:24px 40px; margin:28px 0; }
.wide { grid-column:1/-1; }
.profile-facts dt { font-size:13px; color:var(--muted); margin-bottom:8px; }
.profile-facts dd { margin:0; overflow-wrap:anywhere; line-height:1.7; }
.profile-facts a { color:var(--blue); }
.profile-introduction { border-top:1px solid var(--line); padding-top:24px; }
.profile-introduction h3 { font-size:17px; margin:0 0 14px; }
.profile-introduction p { max-width:72ch; line-height:1.9; white-space:pre-wrap; margin:0; }
</style>
