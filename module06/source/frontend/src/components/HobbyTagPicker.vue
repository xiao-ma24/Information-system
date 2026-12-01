<script setup>
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import {
  HOBBY_TAGS,
  HOBBY_TAG_META,
  MAX_HOBBY_TAGS,
} from '../constants'

const props = defineProps({
  modelValue: {
    type: Array,
    default: () => [],
  },
  max: {
    type: Number,
    default: MAX_HOBBY_TAGS,
  },
})

const emit = defineEmits(['update:modelValue'])
const selected = computed(() => props.modelValue)

function toggleTag(tag) {
  if (selected.value.includes(tag.code)) {
    emit(
      'update:modelValue',
      selected.value.filter((code) => code !== tag.code),
    )
    return
  }
  if (selected.value.length >= props.max) {
    ElMessage.warning(`最多选择 ${props.max} 个兴趣标签`)
    return
  }
  emit('update:modelValue', [...selected.value, tag.code])
}

function selectedTag(code) {
  return HOBBY_TAG_META[code]
}
</script>

<template>
  <div class="hobby-picker">
    <button
      v-for="tag in HOBBY_TAGS"
      :key="tag.code"
      type="button"
      class="hobby-option"
      :class="{ selected: selected.includes(tag.code) }"
      :aria-pressed="selected.includes(tag.code)"
      @click="toggleTag(tag)"
    >
      <span class="hobby-option-mark">{{ tag.label.slice(0, 1) }}</span>
      <span class="hobby-option-copy">
        <strong>{{ tag.label }}</strong>
        <small>{{ tag.description }}</small>
      </span>
      <span class="hobby-option-check">
        {{ selected.includes(tag.code) ? '✓' : '+' }}
      </span>
    </button>

    <div v-if="selected.length" class="hobby-selected-strip">
      <span>已选 {{ selected.length }}/{{ max }}</span>
      <button
        v-for="code in selected"
        :key="code"
        type="button"
        @click="toggleTag(selectedTag(code))"
      >
        {{ selectedTag(code)?.label || code }}
        <i>×</i>
      </button>
    </div>
  </div>
</template>
