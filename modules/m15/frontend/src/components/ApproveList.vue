<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api/request'
import { fl } from '../utils/fields'
import { st } from '../utils/status'

const props = defineProps({
  listUrl: String, approvePrefix: String, action: { type: String, default: 'approve' },
  idKey: String, applicantKey: String, statusKey: String, type: String,
  materials: { type: Array, default: () => [] },
})

const list = ref([])
const cur = ref(null)
const opinion = ref('')
const matShow = ref(false)
const mat = ref(null)

function fmt(k, v) { return /status|result|flag|type|gender/.test(k) ? st(v) : v }
function isPending(row) { return row && ['01', '02'].includes(String(row[props.statusKey])) }
function tagType(row) { const s = String(row[props.statusKey]); return s === '03' || s === '12' ? 'success' : s === '04' ? 'danger' : 'warning' }
function openMaterial(m) { mat.value = m; matShow.value = true }

async function load() { const r = await get(props.listUrl); list.value = r.data || [] }
function open(row) { cur.value = row; opinion.value = '' }
async function decide(result) {
  if (result === '打回' && !opinion.value) { ElMessage.warning('打回请填写审核意见'); return }
  try {
    await post(`${props.approvePrefix}/${cur.value[props.idKey]}/${props.action}`, { result: result === '通过' ? '03' : '04', opinion: opinion.value })
    ElMessage.success(result === '通过' ? '已审核通过' : '已打回')
    cur.value = null; load()
  } catch (e) { ElMessage.error('操作失败：' + e.message) }
}
let timer = null
onMounted(() => { load(); timer = setInterval(load, 10000) })
onBeforeUnmount(() => { if (timer) clearInterval(timer) })
</script>
<template>
  <div style="display:flex;justify-content:flex-end;margin-bottom:10px"><el-button size="small" type="primary" @click="load">刷新</el-button></div>
  <el-table :data="list" stripe>
    <el-table-column :prop="idKey" label="编号" width="180" />
    <el-table-column :prop="applicantKey" label="申请人" width="150" />
    <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="tagType(row)">{{ st(row[statusKey]) }}</el-tag></template></el-table-column>
    <el-table-column label="操作" width="120"><template #default="{ row }"><el-button size="small" type="primary" @click="open(row)">{{ isPending(row) ? '查看并审核' : '查看' }}</el-button></template></el-table-column>
  </el-table>
  <el-empty v-if="!list.length" description="暂无记录" />
  <el-dialog v-model="cur" :title="type" width="720px" top="5vh">
    <el-descriptions v-if="cur" :column="2" border size="small">
      <el-descriptions-item v-for="(v, k) in cur" :key="k" :label="fl(k)" :span="fl(k).length > 5 ? 2 : 1">{{ fmt(k, v) }}</el-descriptions-item>
    </el-descriptions>
    <div v-if="materials.length" style="margin-top:14px">
      <div style="font-weight:600;margin-bottom:8px">申请材料（点击查看附件）</div>
      <div v-for="m in materials" :key="m" class="mat-item" @click="openMaterial(m)">
        <el-icon><Document /></el-icon><span class="mat-name">{{ m }}</span><el-button size="small" type="primary" text>查看</el-button>
      </div>
    </div>
    <el-input v-if="isPending(cur)" v-model="opinion" type="textarea" :rows="2" placeholder="审核意见（打回时必填）" style="margin-top:14px" />
    <template #footer>
      <el-button @click="cur = null">关闭</el-button>
      <el-button v-if="isPending(cur)" type="danger" @click="decide('打回')">打回</el-button>
      <el-button v-if="isPending(cur)" type="success" @click="decide('通过')">审核通过</el-button>
    </template>
  </el-dialog>
  <el-dialog v-model="matShow" :title="'附件预览：' + mat" width="640px" top="8vh">
    <el-empty description="附件内容（PDF/图片，联调后接入文件服务在线预览）" />
    <template #footer><el-button @click="matShow = false">关闭</el-button></template>
  </el-dialog>
</template>
<style scoped>
.mat-item { display:flex; align-items:center; gap:8px; padding:8px 12px; border:1px solid #e4e7ed; border-radius:8px; margin-bottom:8px; cursor:pointer; transition:all 0.2s; }
.mat-item:hover { border-color:#409eff; background:#ecf5ff; }
.mat-name { flex:1; color:#303133; }
</style>