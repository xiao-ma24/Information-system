<script setup>
defineProps({ fields: { type: Array, required: true }, disabled: Boolean });
const values = defineModel({ type: Object, required: true });
</script>

<template>
  <label v-for="field in fields" :key="field.key" :class="{ 'm4-span': field.wide }">
    {{ field.label }}
    <select v-if="field.options" v-model="values[field.key]" :required="field.required !== false" :disabled="disabled">
      <option v-if="field.emptyLabel" value="">{{ field.emptyLabel }}</option>
      <option v-for="[value, label] in field.options" :key="value" :value="value">{{ label }}</option>
    </select>
    <textarea v-else-if="field.type === 'textarea'" v-model="values[field.key]" :rows="field.rows || 2"
      :required="field.required !== false" :maxlength="field.maxlength" :disabled="disabled" />
    <input v-else v-model="values[field.key]" :type="field.type || 'text'" :required="field.required !== false"
      :step="field.step" :min="field.min" :max="field.max" :maxlength="field.maxlength" :disabled="disabled" />
  </label>
</template>
