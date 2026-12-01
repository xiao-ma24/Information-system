<script setup>
defineProps({
  title: { type: String, default: '暂无数据' },
  description: { type: String, default: '当前条件下没有可展示的内容。' },
})
</script>

<template>
  <div class="empty-state">
    <div class="empty-orbit">
      <span />
      <span />
      <i />
    </div>
    <strong>{{ title }}</strong>
    <p>{{ description }}</p>
    <slot />
  </div>
</template>

<style scoped>
.empty-state {
  display: flex;
  align-items: center;
  flex-direction: column;
  padding: 48px 20px;
  color: #86938d;
  text-align: center;
}

.empty-orbit {
  position: relative;
  width: 58px;
  height: 58px;
  margin-bottom: 15px;
  border: 1px solid #d7e3dc;
  border-radius: 50%;
}

.empty-orbit::before {
  content: '';
  position: absolute;
  inset: 13px;
  border-radius: 50%;
  background: #edf5f1;
}

.empty-orbit span {
  position: absolute;
  z-index: 1;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #62b88e;
}

.empty-orbit span:first-child {
  top: 7px;
  left: 15px;
}

.empty-orbit span:nth-child(2) {
  right: 7px;
  bottom: 15px;
  background: #f1c76c;
}

.empty-orbit i {
  position: absolute;
  z-index: 1;
  top: 24px;
  left: 24px;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  background: #167a55;
  transform: rotate(45deg);
}

.empty-state strong {
  color: #36453e;
  font-size: 16px;
}

.empty-state p {
  margin: 7px 0 18px;
  font-size: 15px;
}
</style>
