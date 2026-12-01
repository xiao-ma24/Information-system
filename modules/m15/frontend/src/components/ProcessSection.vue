<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post } from '../api/request'
import { fl } from '../utils/fields'

const props = defineProps({
  title: String, actionLabel: String,
  pendingUrl: String, pendingIdKey: String, pendingNameKey: String,
  pendingFilter: String, pendingFilterVal: String,
  linkKey: String,
  postUrl: String, postKey: String, postValueKey: String,
  listUrl: String, listIdKey: String, listNameKey: String, listDetailKey: String,
  note: String,
})

const pending = ref([])
const done = ref([])
const cur = ref(null)

const pendingList = computed(() => {
  let arr = pending.value
  if (props.pendingFilter && props.pendingFilterVal) arr = arr.filter((x) => String(x[props.pendingFilter]) === props.pendingFilterVal)
  if (props.linkKey) { const d = new Set(done.value.map((x) => x[props.linkKey])); arr = arr.filter((x) => !d.has(x[props.linkKey])) }
  return arr
})

async function load() {
  const [p, d] = await Promise.all([get(props.pendingUrl), get(props.listUrl)])
  pending.value = p.data || []
  done.value = d.data || []
}
async function doAction(row) {
  try { await ElMessageBox.confirm('确认' + props.actionLabel + '？' + (props.note || ''), props.actionLabel + '确认', { type: 'warning' }) } catch { return }
  await post(props.postUrl, { [props.postKey]: row[props.postValueKey || props.linkKey || props.pendingIdKey] })
  ElMessage.success('已' + props.actionLabel + (props.note ? '（' + props.note + '）' : ''))
  load()
}
function view(row) { cur.value = row }
onMounted(load)
</script>
<template>
  <div style="font-weight:600;margin:14px 0 8px">待{{ actionLabel }}（{{ pendingList.length }}）</div>
  <el-table :data="pendingList" stripe><el-table-column :prop="pendingIdKey" label="编号" width="180" /><el-table-column :prop="pendingNameKey" label="对象" width="150" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="doAction(row)">{{ actionLabel }}</el-button></template></el-table-column></el-table>
  <el-empty v-if="!pendingList.length" :description="'暂无待' + actionLabel + '的记录'" />
  <div style="font-weight:600;margin:14px 0 8px">已{{ actionLabel }}</div>
  <el-table :data="done" stripe><el-table-column :prop="listIdKey" label="编号" width="180" /><el-table-column :prop="listNameKey" label="对象" width="150" /><el-table-column :prop="listDetailKey" label="详情/材料" /><el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" @click="view(row)">查看信息</el-button></template></el-table-column></el-table>
  <el-dialog v-model="cur" :title="title + actionLabel + '详情'" width="680px" top="5vh">
    <el-alert v-if="note" :title="note" type="warning" :closable="false" style="margin-bottom:12px" />
    <el-descriptions v-if="cur" :column="2" border size="small"><el-descriptions-item v-for="(v, k) in cur" :key="k" :label="fl(k)">{{ v }}</el-descriptions-item></el-descriptions>
    <template #footer><el-button @click="cur = null">关闭</el-button></template>
  </el-dialog>
</template>