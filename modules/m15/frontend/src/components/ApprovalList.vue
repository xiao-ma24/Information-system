<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({ items: { type: Array, default: () => [] } })
const emit = defineEmits(['done'])

const show = ref(false)
const cur = ref(null)
const opinion = ref('')
const matShow = ref(false)
const mat = ref(null)

function open(item) { cur.value = item; opinion.value = ''; show.value = true }
function openMaterial(m) { mat.value = m; matShow.value = true }
function decide(result) {
  if (result === '打回' && !opinion.value) { ElMessage.warning('打回请填写审核意见'); return }
  ElMessage.success(result === '通过' ? '已审核通过' : '已打回')
  emit('done', cur.value, result, opinion.value)
  show.value = false; cur.value = null
}
</script>

<template>
  <div>
    <el-table :data="items" stripe>
      <el-table-column prop="id" label="编号" width="150" />
      <el-table-column prop="type" label="事项" width="180" />
      <el-table-column prop="applicant" label="申请人" width="130" />
      <el-table-column prop="applicantNo" label="学号/工号" width="140" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }"><el-button size="small" type="primary" @click="open(row)">查看并审核</el-button></template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!items.length" description="暂无待审核事项" />

    <el-dialog v-model="show" :title="cur?.type" width="720px" top="5vh">
      <el-descriptions v-if="cur" :column="2" border size="small">
        <el-descriptions-item v-for="[k, v] in cur.fields" :key="k" :label="k" :span="k.length > 6 ? 2 : 1">{{ v }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="cur?.materials?.length" style="margin-top: 14px">
        <div style="font-weight: 600; margin-bottom: 8px">申请材料（点击查看附件）</div>
        <div v-for="m in cur.materials" :key="m" class="mat-item" @click="openMaterial(m)">
          <el-icon><Document /></el-icon>
          <span class="mat-name">{{ m }}</span>
          <el-button size="small" type="primary" text>查看</el-button>
        </div>
      </div>
      <el-input v-model="opinion" type="textarea" :rows="2" placeholder="审核意见（打回时必填）" style="margin-top: 14px" />
      <template #footer>
        <el-button @click="show = false">关闭</el-button>
        <el-button type="danger" @click="decide('打回')">打回</el-button>
        <el-button type="success" @click="decide('通过')">审核通过</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="matShow" :title="'附件预览：' + mat" width="640px" top="8vh">
      <el-empty description="附件内容（PDF/图片，联调后接入文件服务在线预览）" />
      <template #footer><el-button @click="matShow = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.mat-item { display: flex; align-items: center; gap: 8px; padding: 8px 12px; border: 1px solid #e4e7ed; border-radius: 8px; margin-bottom: 8px; cursor: pointer; transition: all 0.2s; }
.mat-item:hover { border-color: #409eff; background: #ecf5ff; }
.mat-name { flex: 1; color: #303133; }
</style>