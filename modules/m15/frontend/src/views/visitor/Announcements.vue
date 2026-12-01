<script setup>
import { ref, onMounted, computed } from 'vue'
import { get } from '../../api/request'
const list = ref([])
const keyword = ref('')
const current = ref(null)
const filtered = computed(() => list.value.filter((a) => !keyword.value || a.title.includes(keyword.value) || a.type.includes(keyword.value)))
onMounted(async () => { const r = await get('/api/v1/base/announcements'); list.value = r.data || [] })
</script>
<template>
  <div>
    <el-card shadow="never" style="margin-bottom:16px"><el-input v-model="keyword" placeholder="按标题 / 类型搜索" clearable style="width:300px" /></el-card>
    <el-card shadow="never">
      <el-timeline>
        <el-timeline-item v-for="a in filtered" :key="a.id" :timestamp="String(a.date || '').slice(0, 10) + ' · ' + a.org" placement="top">
          <el-card shadow="hover" @click="current = a" style="cursor:pointer"><div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap"><el-tag size="small">{{ a.type }}</el-tag><span style="font-size:15px;font-weight:600">{{ a.title }}</span></div></el-card>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-if="!filtered.length" description="暂无公告" />
    </el-card>
    <el-dialog v-model="current" :title="current?.title" width="660px" top="5vh">
      <p style="color:#909399;font-size:13px;margin-bottom:12px">{{ current?.org }} · {{ String(current?.date || '').slice(0, 10) }}</p>
      <p style="line-height:1.8;color:#303133;margin-bottom:14px">{{ current?.content }}</p>
      <el-descriptions v-if="current?.details" :column="1" border size="small">
        <el-descriptions-item v-for="(v, k) in current.details" :key="k" :label="k">{{ v }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>