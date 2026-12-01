<script setup>
defineProps({
  compact: { type: Boolean, default: false },
  light: { type: Boolean, default: false },
})
</script>

<template>
  <div class="app-logo" :class="{ 'is-compact': compact, 'is-light': light }">
    <div class="logo-mark" aria-hidden="true">
      <span class="logo-glyph">社</span>
    </div>
    <div v-if="!compact" class="logo-type">
      <strong>社团管理</strong>
      <span>Club Management</span>
    </div>
  </div>
</template>

<style scoped>
.app-logo {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  color: #10231c;
}

.logo-mark {
  display: grid;
  width: 36px;
  height: 36px;
  flex: 0 0 36px;
  place-items: center;
  border-radius: 9px;
  color: #fff;
  background: #176b4c;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.18);
}

.logo-glyph {
  font-family: 'Microsoft YaHei', sans-serif;
  font-size: 17px;
  font-weight: 700;
  line-height: 1;
}

.logo-type {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}

.logo-type strong {
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.logo-type span {
  margin-top: 5px;
  color: #708078;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.is-light {
  color: #fff;
}

.is-light .logo-type span {
  color: rgba(255, 255, 255, 0.6);
}

.is-light .logo-mark {
  color: #173229;
  background: #dcebe3;
}
</style>
