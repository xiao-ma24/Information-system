<script setup>
import {
  Calendar,
  Clock,
  DataAnalysis,
  DocumentChecked,
  Star,
  UserFilled,
} from '@element-plus/icons-vue'

defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], required: true },
  suffix: { type: String, default: '' },
  hint: { type: String, default: '' },
  icon: { type: String, default: 'chart' },
  tone: { type: String, default: 'green' },
})

const icons = {
  club: Star,
  calendar: Calendar,
  clock: Clock,
  audit: DocumentChecked,
  chart: DataAnalysis,
  members: UserFilled,
}
</script>

<template>
  <article class="metric-card" :class="`tone-${tone}`">
    <div class="metric-icon">
      <el-icon><component :is="icons[icon] || DataAnalysis" /></el-icon>
    </div>
    <div class="metric-copy">
      <p>{{ label }}</p>
      <div class="metric-value">
        <strong>{{ value }}</strong>
        <span>{{ suffix }}</span>
      </div>
      <small>{{ hint }}</small>
    </div>
  </article>
</template>

<style scoped>
.metric-card {
  position: relative;
  min-height: 142px;
  padding: 20px;
  overflow: hidden;
  border: 1px solid #e5ebe7;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 12px 34px rgba(29, 63, 48, 0.045);
}

.metric-card::after {
  content: '';
  position: absolute;
  right: -38px;
  bottom: -50px;
  width: 116px;
  height: 116px;
  border-radius: 50%;
  background: var(--metric-soft);
  opacity: 0.6;
}

.tone-green {
  --metric-color: #167a55;
  --metric-soft: #e2f4eb;
}

.tone-orange {
  --metric-color: #dc772e;
  --metric-soft: #fff0df;
}

.tone-blue {
  --metric-color: #2f6fcb;
  --metric-soft: #e8f1ff;
}

.tone-pink {
  --metric-color: #c95278;
  --metric-soft: #fdebf1;
}

.metric-icon {
  display: grid;
  width: 38px;
  height: 38px;
  margin-bottom: 15px;
  place-items: center;
  border-radius: 12px;
  color: var(--metric-color);
  background: var(--metric-soft);
  font-size: 20px;
}

.metric-copy {
  position: relative;
  z-index: 1;
}

.metric-copy p {
  margin: 0;
  color: #6f7e77;
  font-size: 15px;
  font-weight: 600;
}

.metric-value {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin-top: 5px;
}

.metric-value strong {
  color: #14251e;
  font-family: 'Segoe UI', 'PingFang SC', sans-serif;
  font-size: 32px;
  font-weight: 750;
  letter-spacing: -0.05em;
}

.metric-value span {
  color: #6d7c75;
  font-size: 15px;
}

.metric-copy small {
  display: block;
  margin-top: 5px;
  color: #9aa69f;
  font-size: 14px;
}
</style>
