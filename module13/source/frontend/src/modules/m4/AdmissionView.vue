<script setup>
import { computed, ref } from "vue";
import { useRoute } from "vue-router";
import AppIcon from "../../components/AppIcon.vue";
import { session } from "../../auth/session.js";
import AdmissionEntry from "./AdmissionEntry.vue";
import CatalogWorkspace from "./CatalogWorkspace.vue";
import DoctoralCandidates from "./DoctoralCandidates.vue";
import MasterIntake from "./MasterIntake.vue";
import MasterRetest from "./MasterRetest.vue";
import NominationWorkspace from "./NominationWorkspace.vue";
import services from "./services.js";
import "./workflow.css";

const route = useRoute();
const masterReload = ref(0);
const visibleServices = computed(() => {
  const granted = session.user?.menus?.find((item) => item.name === "admission")?.services ?? [];
  return services.filter((item) => granted.includes(item.id));
});
const selected = computed(() => visibleServices.value.find((item) => item.id === route.params.service));
const stageDefinitions = [
  { name: "招生准备", ids: ["qualification"] },
  { name: "招生选拔", ids: ["masters", "doctoral"] },
  { name: "录取确认", ids: ["results"] },
  { name: "入学核验", ids: ["registration"] },
  { name: "迎新衔接", ids: ["handover"] },
];
const stages = computed(() => stageDefinitions.map((stage) => ({
  ...stage, links: visibleServices.value.filter((item) => stage.ids.includes(item.id)),
})).filter((stage) => stage.links.length));
</script>

<template>
  <div class="m4-admission">
    <header class="m4-masthead">
      <div>
        <RouterLink v-if="selected" class="m4-overview-link" :to="{ name: 'admission', params: { service: '' } }">招生与入学工作台</RouterLink>
        <h1 id="m4-title">{{ selected?.label || "招生与入学工作台" }}</h1>
        <p>{{ selected?.description || "从招生目录、考生选拔到新生报到与名单移交。" }}</p>
      </div>
      <span class="m4-demo-label">课程模拟数据</span>
    </header>

    <nav v-if="stages.length" class="m4-stages" aria-label="招生与入学办理导航">
      <ul>
        <li v-for="(stage, index) in stages" :key="stage.name" :class="{ 'm4-stage--active': stage.ids.includes(selected?.id) }">
          <span class="m4-stage-label">{{ stage.name }} <AppIcon v-if="index < stages.length - 1" name="chevron" :size="14" /></span>
          <div class="m4-stage-links">
            <RouterLink v-for="item in stage.links" :key="item.id" :to="{ name: 'admission', params: { service: item.id } }">
              {{ item.label }}
            </RouterLink>
          </div>
        </li>
      </ul>
    </nav>

    <section v-if="selected" :key="selected.id" class="m4-content" aria-labelledby="m4-title">
      <CatalogWorkspace v-if="selected.id === 'qualification'" />
      <template v-else-if="selected.id === 'masters'">
        <MasterRetest :reload-token="masterReload">
          <details class="m4-disclosure">
            <summary>接收名单与资格材料</summary>
            <MasterIntake @received="masterReload++" />
          </details>
        </MasterRetest>
        <NominationWorkspace level="MASTER" />
      </template>
      <template v-else-if="selected.id === 'doctoral'">
        <DoctoralCandidates />
        <NominationWorkspace level="DOCTOR" />
      </template>
      <AdmissionEntry v-else :area="selected.id" />
    </section>
    <section v-else-if="route.params.service || !stages.length" class="m4-workspace">
      <h2>{{ route.params.service ? "未找到此办理事项" : "当前账号没有可办理的招生事项" }}</h2>
      <p v-if="stages.length" class="m4-muted">请从「招生与入学办理导航」选择事项。</p>
    </section>
    <section v-else class="m4-workspace" aria-labelledby="m4-overview-title">
      <h2 id="m4-overview-title">选择办理事项</h2>
      <ul class="m4-directory">
        <li v-for="item in visibleServices" :key="item.id">
          <RouterLink :to="{ name: 'admission', params: { service: item.id } }">
            <strong>{{ item.label }}</strong><AppIcon name="chevron" :size="17" />
            <span>{{ item.description }}</span>
          </RouterLink>
        </li>
      </ul>
    </section>
  </div>
</template>
