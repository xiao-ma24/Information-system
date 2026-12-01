<template>
  <section class="page">
    <header class="page-head">
      <div>
        <h1>用户与权限</h1>
        <p class="page-sub">按最小授权原则分配角色与权限码；审核（A）与发放（P）不得授予同一人，变更留痕。</p>
      </div>
      <el-button type="primary" disabled>新增用户（待接入后端）</el-button>
    </header>

    <div class="panel">
      <div class="panel-head">
        <h2>账号列表</h2>
        <span class="panel-hint">接口 GET /admin/users</span>
      </div>
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="username" label="登录账号" width="105" />
        <el-table-column prop="name" label="姓名" width="100" />
        <el-table-column v-if="!isNarrow" prop="no" label="学号 / 工号" width="140" />
        <el-table-column v-if="!isNarrow" prop="dept" label="部门" width="120" />
        <el-table-column prop="roleName" label="角色" width="120">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.roleName }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="权限码" min-width="190">
          <template #default="{ row }">
            <el-tag v-for="p in row.perms" :key="p" size="small" type="info" effect="plain" class="perm-tag">{{ p }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="125" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="showPerms(row)">查看</el-button>
            <el-button link type="primary" size="small" disabled>授权</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel">
      <div class="panel-head"><h2>角色与权限码对照</h2><span class="panel-hint">前端与后端共用同一套码</span></div>
      <el-table :data="matrix" size="small" border>
        <el-table-column prop="role" label="角色" width="110" />
        <el-table-column prop="perm" label="权限码" width="230" />
        <el-table-column prop="scope" label="可访问页面" min-width="300" />
      </el-table>
      <p class="matrix-note">
        权限码说明：doc.read 单据查询、doc.create 制单、approve.dept 部门签批、review.finance 财务审核、pay.manage 发放与到账、
        ledger.read 台账查询、ledger.apply 预算建账申请、ledger.review 预算建账审核、recon.write 核销、payslip.read 工资条、admin.user 用户管理、bill.pay 在线缴费。
      </p>
    </div>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../api'
import { useViewport } from '../composables/useViewport'

const { isNarrow } = useViewport()

const loading = ref(false)
const rows = ref([])

const matrix = [
  { role: '学生', perm: 'doc.read / doc.create / bill.pay', scope: '工作台、我的缴费、我的单据（奖助申请）' },
  { role: '教职工', perm: 'doc.read / doc.create / payslip.read', scope: '工作台、我的单据（报销）、我的工资条' },
  { role: '部门负责人', perm: '+ approve.dept / payroll.confirm / ledger.apply', scope: '增加 待我签批、工资确认、预算建账申请' },
  { role: '财务审核岗', perm: 'review.finance / pay.manage / ledger.read / ledger.review / recon.write / payslip.read', scope: '增加 报销审核、到账与缴费管理、预算账号台账、预算账号审核' },
  { role: '系统管理员', perm: 'admin.user / ledger.read / doc.read', scope: '增加 用户与权限；不含审核与发放' }
]

async function load() {
  loading.value = true
  try {
    rows.value = await adminApi.users()
  } catch (e) {
    ElMessage.error(e.message || '用户加载失败')
  } finally {
    loading.value = false
  }
}

function showPerms(row) {
  ElMessageBox.alert(
    `账号：${row.username}\n姓名：${row.name}\n学号/工号：${row.no}\n角色：${row.roleName}\n权限码：${row.perms.join('、')}`,
    '用户授权详情',
    { confirmButtonText: '关闭' }
  )
}

onMounted(load)
</script>
