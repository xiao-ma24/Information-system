<script setup>
import ActionButton from "../../components/ActionButton.vue";

defineProps({ scopes: { type: Array, required: true }, busy: Boolean, error: String, message: String });
const scopeIndex = defineModel({ type: Number, default: 0 });
defineEmits(["refresh"]);
</script>

<template>
  <div v-if="$slots.default || scopes.length" class="m4-toolbar">
    <slot />
    <div v-if="scopes.length" class="m4-scope-controls">
      <label class="m4-inline">办理范围
        <select v-model.number="scopeIndex" :disabled="busy" @change="$emit('refresh')">
          <option v-for="(item, i) in scopes" :key="item.unitId + '/' + item.batchId" :value="i">
            {{ item.unitId }} / {{ item.batchId }} 批次
          </option>
        </select>
      </label>
      <ActionButton icon="refresh" :loading="busy" @click="$emit('refresh')">刷新</ActionButton>
    </div>
  </div>
  <p v-if="error" class="m4-message m4-message--error" role="alert">{{ error }}</p>
  <p v-else-if="message" class="m4-message" role="status">{{ message }}</p>
  <p v-if="busy" class="m4-muted" role="status">正在处理，请稍候…</p>
  <p v-else-if="!scopes.length" class="m4-empty">当前账号没有 M4 办理范围。可联系管理员核对所属单位和批次。</p>
</template>
