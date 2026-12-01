<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>人员信息</span>
          <el-button type="primary" :icon="Refresh" @click="load" :loading="loading">
            刷新
          </el-button>
        </div>
      </template>

      <div class="tip">
        数据来源：<code>t_employee</code> 表（公共底座，由人事系统提供）
      </div>

      <el-table
        :data="list"
        v-loading="loading"
        border
        stripe
        style="width: 100%; margin-top: 12px"
        empty-text="暂无数据（t_employee 表还没有记录，属于正常现象）"
      >
        <el-table-column prop="empId" label="工号" width="140" />
        <el-table-column prop="empName" label="姓名" width="120" />
        <el-table-column prop="deptId" label="所属部门编号" width="150" />
        <el-table-column prop="title" label="职称" width="120" />
        <el-table-column prop="hireType" label="人员类别" width="110">
          <template #default="{ row }">
            {{ hireTypeText(row.hireType) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="在职状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '在职' : '离职' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { listEmployees } from '@/api/person'

const list = ref([])
const loading = ref(false)

const hireTypeText = (v) => {
  const map = { 1: '在岗', 2: '新入职', 3: '引进人才', 4: '外派回校' }
  return map[v] || '—'
}

const load = async () => {
  loading.value = true
  try {
    const res = await listEmployees()
    list.value = res.data || []
  } catch (e) {
    // 错误提示已由 request 拦截器统一处理
    list.value = []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: bold;
}

.tip {
  font-size: 13px;
  color: #909399;
}

.tip code {
  background: #f4f4f5;
  padding: 2px 6px;
  border-radius: 3px;
  color: #c7254e;
}
</style>