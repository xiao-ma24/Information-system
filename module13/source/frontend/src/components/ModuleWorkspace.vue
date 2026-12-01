<script setup>
import { computed } from "vue";
import { useRoute } from "vue-router";
import AppIcon from "./AppIcon.vue";
import ActionButton from "./ActionButton.vue";

const props = defineProps({
  title: { type: String, required: true },
  icon: { type: String, required: true },
  services: { type: Array, required: true },
});
const route = useRoute();
const selected = computed(() =>
  props.services.find((item) => item.id === route.params.service),
);
</script>

<template>
  <header class="business-heading">
    <h1 id="business-title">{{ selected?.label || title }}</h1>
    <span v-if="selected && !selected.implemented" class="preview-label">待开放</span>
  </header>
  <section
    v-if="selected"
    class="workspace-panel"
    aria-labelledby="business-title"
  >
    <slot name="workspace" :service="selected"
      ><div class="empty-workspace">
        <span class="empty-symbol"
          ><AppIcon :name="selected.icon || icon" :size="35"
        /></span>
        <h3>当前事项暂未开放</h3>
        <p>{{ selected.description }}</p>
        <ActionButton variant="primary" disabled>开始办理</ActionButton>
      </div></slot
    >
  </section>
  <section
    v-else-if="!route.params.service"
    class="workspace-panel empty-workspace module-overview"
    aria-labelledby="business-title"
  >
    <span class="empty-symbol"><AppIcon :name="icon" :size="35" /></span>
    <h2>请选择需要办理的业务</h2>
    <p>从左侧「{{ title }}」菜单进入对应业务。</p>
  </section>
  <section v-else class="workspace-panel empty-workspace">
    <AppIcon name="search" :size="35" />
    <h2>未找到这个办理事项</h2>
    <p>请从左侧导航重新选择。</p>
    <RouterLink class="text-link" :to="{ name: route.name }"
      >返回本板块<AppIcon name="arrow" :size="17"
    /></RouterLink>
  </section>
</template>
