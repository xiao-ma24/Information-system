<script setup>
import { reactive } from 'vue';
import ActionButton from '../../components/ActionButton.vue';
import { businessText, originalTextIfUnchanged } from './businessCopy.js';
const props = defineProps({
  title: String,
  fields: Array,
  initial: { type: Object, default: () => ({}) },
  busy: Boolean,
  submitLabel: { type: String, default: '保存' },
});
const emit = defineEmits(['submit', 'cancel']);
const values = reactive(
  Object.fromEntries(
    props.fields.map((f) => [
      f.name,
      businessText(props.initial[f.name]) ??
        f.default ??
        (f.type === 'checkbox' ? false : ''),
    ]),
  ),
);
function submit() {
  const output = {};
  for (const f of props.fields) {
    const v = originalTextIfUnchanged(values[f.name], props.initial[f.name]);
    output[f.name] =
      f.type === 'number'
        ? v === ''
          ? null
          : Number(v)
        : typeof v === 'string'
          ? v.trim()
          : v;
  }
  emit('submit', output);
}
</script>
<template>
  <form class="m3-form" @submit.prevent="submit">
    <h3>{{ title }}</h3>
    <fieldset :disabled="busy">
      <div class="m3-grid">
        <label
          v-for="f in fields"
          :key="f.name"
          :class="{ wide: f.type === 'textarea', check: f.type === 'checkbox' }"
        >
          <span
            >{{ f.label
            }}{{
              f.required === false || f.type === 'checkbox' ? '' : ' *'
            }}</span
          >
          <select
            v-if="f.options"
            v-model="values[f.name]"
            :required="f.required !== false"
            :disabled="f.readonly"
          >
            <option disabled value="">请选择</option>
            <option v-for="o in f.options" :key="o.value" :value="o.value">
              {{ o.label }}
            </option>
          </select>
          <textarea
            v-else-if="f.type === 'textarea'"
            v-model="values[f.name]"
            :required="f.required !== false"
            :maxlength="f.max"
            :readonly="f.readonly"
            rows="4"
          ></textarea>
          <input
            v-else-if="f.type === 'checkbox'"
            v-model="values[f.name]"
            type="checkbox"
          />
          <input
            v-else
            v-model="values[f.name]"
            :type="f.type || 'text'"
            :required="f.required !== false"
            :maxlength="f.max"
            :min="f.min"
            :max="f.type === 'number' ? f.max : undefined"
            :step="f.step"
            :readonly="f.readonly"
          />
          <small v-if="f.help">{{ f.help }}</small>
        </label>
      </div>
    </fieldset>
    <div class="m3-actions">
      <ActionButton variant="primary" type="submit" :loading="busy">{{
        submitLabel
      }}</ActionButton
      ><ActionButton :disabled="busy" @click="emit('cancel')"
        >取消</ActionButton
      >
    </div>
  </form>
</template>
