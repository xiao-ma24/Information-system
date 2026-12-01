<script setup>
defineProps({
  eyebrow: { type: String, default: '' },
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
</script>

<template>
  <header class="page-heading">
    <div class="page-heading-copy">
      <p v-if="eyebrow" class="page-eyebrow">{{ eyebrow }}</p>
      <h1>{{ title }}</h1>
      <p v-if="description" class="page-description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="page-heading-actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 24px;
}

.page-heading-copy {
  min-width: 0;
}

.page-eyebrow {
  margin: 0 0 8px;
  color: #167a55;
  font-size: 15px;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: #10231c;
  font-size: clamp(26px, 2.6vw, 34px);
  font-weight: 760;
  letter-spacing: -0.045em;
  line-height: 1.18;
}

.page-description {
  max-width: 740px;
  margin: 10px 0 0;
  color: #6d7c75;
  font-size: 16px;
  line-height: 1.7;
}

.page-heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

@media (max-width: 720px) {
  .page-heading {
    align-items: flex-start;
    flex-direction: column;
    gap: 16px;
  }

  .page-heading-actions {
    width: 100%;
  }

  .page-heading-actions :deep(.el-button) {
    flex: 1;
  }
}
</style>
