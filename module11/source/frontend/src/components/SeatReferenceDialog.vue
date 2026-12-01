<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({ modelValue: Boolean, floor: Number, building: String })
const emit = defineEmits(['update:modelValue'])

const references = [
  { building: '西楼', floor: 1, name: '一楼南区', image: 1 },
  { building: '西楼', floor: 1, name: '一楼北区', image: 2 },
  { building: '西楼', floor: 2, name: '二楼南区', image: 3 },
  { building: '西楼', floor: 2, name: '二楼北区', image: 4 },
  { building: '西楼', floor: 3, name: '三楼南区', image: 5 },
  { building: '西楼', floor: 3, name: '三楼北区', image: 6 },
  { building: '西楼', floor: 3, name: '三楼中厅', image: 7 },
  { building: '东楼', floor: 3, name: '三楼301', image: 8 },
  { building: '西楼', floor: 4, name: '四楼南区', image: 9 },
  { building: '西楼', floor: 4, name: '四楼中厅', image: 10 },
  { building: '西楼', floor: 4, name: '四楼北区', image: 11 }
]
const selectedImage = ref(1)
const current = computed(() => references.find(item => item.image === selectedImage.value))
watch(() => props.modelValue, open => {
  if (!open) return
  selectedImage.value = (references.find(item => item.floor === Number(props.floor) && item.building === props.building) || references[0]).image
})
</script>

<template>
  <el-dialog :model-value="modelValue" title="图书馆座位图参考" width="min(1100px, 96vw)" destroy-on-close @update:model-value="emit('update:modelValue', $event)">
    <div class="reference-controls">
      <label for="reference-area">区域</label>
      <el-select id="reference-area" v-model="selectedImage" aria-label="选择参考图区域">
        <el-option v-for="item in references" :key="item.image" :value="item.image" :label="item.building + item.name" />
      </el-select>
    </div>
    <p class="reference-notice" role="note">学校选座界面截图，座位状态为截图时的历史状态，不能在此预约；当前系统座位编号与位置尚未对应。</p>
    <div class="reference-viewport">
      <img v-if="current" :src="`/m11/seat-reference/image${current.image}.png`" :alt="current.building + current.name + '座位图截图'" />
    </div>
  </el-dialog>
</template>

<style scoped>
.reference-controls { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.reference-controls label { color: #425b52; font-size: 13px; }
.reference-controls .el-select { width: min(240px, 100%); }
.reference-notice { margin: 0 0 12px; color: #7a5425; font-size: 13px; line-height: 1.5; }
.reference-viewport { max-height: 65vh; overflow: auto; border: 1px solid #e1e7e4; background: #f7f9f8; }
.reference-viewport img { display: block; width: 100%; min-width: 640px; height: auto; margin: 0 auto; }
</style>
