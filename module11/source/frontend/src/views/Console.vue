<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post, put } from '../api'

const tab = ref('rule')
const rules = ref([])
const users = ref([])
const logs = ref([])
const logQuery = reactive({ account: '', type: null })
const userForm = reactive({ account: '', name: '', bindId: '', userType: 1, isAdmin: 0, password: '' })
const perms = ref([])

async function loadRules() { rules.value = await get('/api/admin/rules') }
async function loadUsers() { users.value = await get('/api/admin/users') }
async function loadLogs() { logs.value = await get(`/api/admin/logs?account=${encodeURIComponent(logQuery.account)}${logQuery.type ? '&type=' + logQuery.type : ''}`) }
async function loadPerms() {
  try { perms.value = await get('/api/admin/perms') } catch (e) { ElMessage.error(e.message) }
}
async function togglePerm(row) {
  try {
    await put(`/api/admin/perms/${row.perm_key}`, { enabled: row.enabled })
    ElMessage.success('权限已更新')
  } catch (e) { ElMessage.error(e.message); loadPerms() }
}
onMounted(() => { loadRules(); loadUsers(); loadLogs(); loadPerms() })

async function saveRule(row) {
  try {
    await put(`/api/admin/rules/${row.reader_type}`, {
      maxBorrow: row.max_borrow, loanDays: row.loan_days, renewLimit: row.renew_limit,
      renewDays: row.renew_days, fineRate: row.fine_rate, enabled: row.enabled
    })
    ElMessage.success('规则已保存')
  } catch (e) { ElMessage.error(e.message) }
}
async function createUser() {
  if (!userForm.account) return ElMessage.warning('账号必填')
  try {
    await post('/api/admin/users', { ...userForm, userType: Number(userForm.userType), isAdmin: Number(userForm.isAdmin) })
    ElMessage.success('已创建'); loadUsers()
    userForm.account = userForm.name = userForm.bindId = userForm.password = ''
  } catch (e) { ElMessage.error(e.message) }
}
async function resetPwd(row) {
  try {
    const v = await ElMessagePrompt(row)
    if (v) { await put(`/api/admin/users/${row.user_id}`, { userType: row.user_type, isAdmin: row.is_admin, status: row.status, password: v }); ElMessage.success('密码已重置') }
  } catch (e) { /* cancelled */ }
}
import { ElMessageBox } from 'element-plus'
async function ElMessagePrompt(row) {
  try { const r = await ElMessageBox.prompt(`重置 ${row.account} 的密码`, '重置密码', { inputValue: 'Lib@123' }); return r.value }
  catch (e) { return null }
}
const opType = { 1: '新增', 2: '修改', 3: '删除', 4: '导出', 5: '登录' }
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="借阅规则" name="rule">
        <el-table :data="rules" size="small">
          <el-table-column label="读者类型" width="110">
            <template #default="s">{{ ['', '本科生', '研究生', '教师', '职工', '校外', '其他'][s.row.reader_type] }}</template>
          </el-table-column>
          <el-table-column label="在借上限" width="140"><template #default="s"><el-input-number v-model="s.row.max_borrow" size="small" :min="1" /></template></el-table-column>
          <el-table-column label="借期(天)" width="130"><template #default="s"><el-input-number v-model="s.row.loan_days" size="small" :min="1" /></template></el-table-column>
          <el-table-column label="续借次数" width="130"><template #default="s"><el-input-number v-model="s.row.renew_limit" size="small" :min="0" /></template></el-table-column>
          <el-table-column label="续借天数" width="130"><template #default="s"><el-input-number v-model="s.row.renew_days" size="small" :min="0" /></template></el-table-column>
          <el-table-column label="费率(元/天)" width="140"><template #default="s"><el-input-number v-model="s.row.fine_rate" size="small" :min="0" :step="0.05" :precision="2" /></template></el-table-column>
          <el-table-column label="启用" width="80"><template #default="s"><el-switch v-model="s.row.enabled" :active-value="1" :inactive-value="0" /></template></el-table-column>
          <el-table-column label="操作" width="90"><template #default="s"><el-button size="small" type="primary" @click="saveRule(s.row)">保存</el-button></template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="用户管理" name="user">
        <el-form :inline="true" size="small" class="bar">
          <el-form-item><el-input v-model="userForm.account" placeholder="账号" style="width: 110px" /></el-form-item>
          <el-form-item><el-input v-model="userForm.name" placeholder="姓名" style="width: 110px" /></el-form-item>
          <el-form-item><el-input v-model="userForm.bindId" placeholder="学号/工号" style="width: 130px" /></el-form-item>
          <el-form-item>
            <el-select v-model="userForm.userType" style="width: 100px"><el-option label="读者" :value="1" /><el-option label="馆员" :value="2" /></el-select>
          </el-form-item>
          <el-form-item><el-input v-model="userForm.password" placeholder="初始密码" style="width: 120px" /></el-form-item>
          <el-form-item><el-button type="primary" @click="createUser">新建</el-button></el-form-item>
        </el-form>
        <el-table :data="users" size="small">
          <el-table-column prop="account" label="账号" width="110" />
          <el-table-column prop="user_name" label="姓名" width="110" />
          <el-table-column label="身份" width="110"><template #default="s">{{ s.row.is_admin ? '管理员' : (s.row.user_type === 2 ? '馆员' : '读者') }}</template></el-table-column>
          <el-table-column prop="bind_id" label="证件号" width="130" />
          <el-table-column prop="last_login" label="最近登录" min-width="150" />
          <el-table-column label="操作" width="100"><template #default="s"><el-button size="small" @click="resetPwd(s.row)">重置密码</el-button></template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="操作日志" name="log">
        <el-form :inline="true" size="small" class="bar">
          <el-form-item><el-input v-model="logQuery.account" placeholder="账号" style="width: 130px" /></el-form-item>
          <el-form-item>
            <el-select v-model="logQuery.type" placeholder="类型" clearable style="width: 110px">
              <el-option v-for="(v, k) in opType" :key="k" :label="v" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item><el-button @click="loadLogs">查询</el-button></el-form-item>
        </el-form>
        <el-table :data="logs" size="small">
          <el-table-column prop="log_id" label="#" width="70" />
          <el-table-column prop="op_account" label="账号" width="110" />
          <el-table-column label="类型" width="80"><template #default="s">{{ opType[s.row.op_type] }}</template></el-table-column>
          <el-table-column prop="biz_no" label="业务号" width="150" />
          <el-table-column prop="op_time" label="时间" width="160" />
          <el-table-column label="结果" width="70"><template #default="s"><el-tag size="small" :type="s.row.op_result ? 'success' : 'danger'">{{ s.row.op_result ? '成' : '败' }}</el-tag></template></el-table-column>
          <el-table-column prop="op_ip" label="IP" min-width="110" />
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="角色权限" name="perm">
        <p class="perm-tip">控制普通馆员可执行的操作；有管理权限的馆员始终拥有全部权限。</p>
        <el-table :data="perms" size="small">
          <el-table-column prop="perm_name" label="功能" min-width="160" />
          <el-table-column prop="perm_key" label="权限标识" min-width="170" />
          <el-table-column label="普通馆员" width="110">
            <template #default="s"><el-switch v-model="s.row.enabled" :active-value="1" :inactive-value="0" @change="togglePerm(s.row)" /></template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </el-card>
</template>

<style scoped>.bar { margin-bottom: 6px; }.perm-tip { color: #6a7781; font-size: 12px; margin: 0 0 12px; }</style>
