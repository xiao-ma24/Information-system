<script setup>
import { computed } from "vue";
import { useRoute } from "vue-router";
import AppIcon from "../../components/AppIcon.vue";
import DegreeDesk from "./DegreeDesk.vue";
import MyDegreeProgress from "./MyDegreeProgress.vue";
import { session } from "../../auth/session.js";
import services from "./services.js";
const route = useRoute();
const service = computed(() => services.find(s => s.id === route.params.service));
</script>
<template>
  <div class="degree-module">
    <header class="degree-cover">
      <img class="university-wordmark" src="../../assets/school-logo.png" alt="北京科技大学">
      <RouterLink v-if="service" to="/degree"><AppIcon name="back" :size="15"/> 学位管理</RouterLink>
      <h1>{{ service?.label || '学位管理' }}</h1>
      <p>{{ service?.description || '从论文草稿到学位授予，按当前阶段进入相应事项。' }}</p>
    </header>
    <DegreeDesk v-if="service" :key="service.id" :service="service.id" />
    <MyDegreeProgress v-if="!service && session.user?.role==='STUDENT'" />
    <nav v-if="!service" class="service-directory" aria-label="学位办理事项">
      <RouterLink v-for="item in services" :key="item.id" :to="'/degree/'+item.id">
        <AppIcon :name="item.icon"/><span><strong>{{ item.label }}</strong><small>{{ item.description }}</small></span><AppIcon name="chevron"/>
      </RouterLink>
    </nav>
  </div>
</template>
<style scoped>
.degree-module{min-width:0;color:var(--ink)}
.degree-cover{padding:clamp(20px,3vw,36px);border:1px solid var(--blue-line);border-top:4px solid var(--blue);
  border-radius:12px;background:linear-gradient(92deg,white 15%,rgba(255,255,255,.97) 40%,rgba(255,255,255,.65) 61%,transparent 85%),url('../../assets/campus.png') right center/cover;
  color:var(--blue-deep);margin-bottom:18px}
.university-wordmark{display:block;width:clamp(148px,15vw,200px);height:auto;margin-bottom:14px}
.degree-cover a{display:inline-flex;align-items:center;gap:6px;color:var(--blue);font-size:.84rem;text-decoration:none}
.degree-cover h1{font-size:clamp(1.65rem,3vw,2.5rem);margin:.22em 0 .18em}
.degree-cover p{margin:0;line-height:1.7;max-width:min(44ch,55%);color:var(--ink)}
@media(max-width:650px){.degree-cover{background-image:linear-gradient(90deg,rgba(255,255,255,.99),rgba(255,255,255,.93) 70%,rgba(255,255,255,.65)),url('../../assets/campus.png')}.degree-cover p{max-width:100%}}
.service-directory{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,19rem),1fr));gap:12px}.service-directory a{display:flex;align-items:center;gap:12px;padding:20px;background:white;border:1px solid var(--line);border-radius:12px;text-decoration:none;color:var(--blue)}.service-directory span{flex:1}.service-directory small{display:block;margin-top:6px;color:var(--muted);line-height:1.65}
</style>
