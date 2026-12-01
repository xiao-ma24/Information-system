<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, put } from '../api'

const tab = ref('items')
const items = ref([])
const books = ref([])
const loading = ref(false)
const filter = reactive({ q: '', status: '', location: '' })
const bookQuery = ref('')
const edit = reactive({ show: false, isbn: '', title: '', author: '', publisher: '', classNo: '', subject: '' })

const statusText = { 0: '在架', 1: '借出', 2: '预约', 3: '遗失', 4: '剔旧', 5: '加工中' }
const statusTag = { 0: 'success', 1: 'warning', 2: 'warning', 3: 'danger', 4: 'info', 5: 'info' }

async function loadItems() {
  loading.value = true
  try {
    items.value = await get(`/api/holdings?q=${encodeURIComponent(filter.q)}&status=${filter.status}&location=${encodeURIComponent(filter.location)}`)
  } catch (e) { ElMessage.error(e.message) } finally { loading.value = false }
}
async function loadBooks() {
  try { books.value = await get(`/api/holdings/books?q=${encodeURIComponent(bookQuery.value)}`) }
  catch (e) { ElMessage.error(e.message) }
}
onMounted(() => { loadItems(); loadBooks() })

async function transfer(row) {
  try {
    const r = await ElMessageBox.prompt('新馆藏地编号（如 SR2F-B）', `调拨 ${row.barcode}`, {
      inputValue: row.location_id,
      inputValidator: v => (v && v.trim() && v.trim().length <= 12) ? true : '编号不能为空且不超过12个字符'
    })
    await put(`/api/holdings/${row.barcode}/location`, { locationId: r.value.trim() })
    ElMessage.success('调拨完成'); loadItems()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || String(e)) }
}

async function setStatus(row, target) {
  try {
    const warn = target === '4' ? '剔旧后不可恢复，确认继续？' : `确认将 ${row.barcode} 置为「${statusText[target]}」？`
    await ElMessageBox.confirm(warn, '变更馆藏状态', { type: target === '4' ? 'warning' : 'info' })
    await put(`/api/holdings/${row.barcode}/status`, { status: String(target) })
    ElMessage.success('状态已更新'); loadItems()
  } catch (e) { if (e !== 'cancel' && e !== 'close') ElMessage.error(e.message || String(e)) }
}

function openEdit(row) {
  Object.assign(edit, { show: true, isbn: row.isbn, title: row.reader_title, author: row.author, publisher: row.publisher, classNo: row.class_no, subject: row.subject })
}
async function saveEdit() {
  if (!edit.title.trim()) return ElMessage.warning('书名不能为空')
  try {
    await put(`/api/holdings/book/${encodeURIComponent(edit.isbn)}`, {
      title: edit.title, author: edit.author, publisher: edit.publisher, classNo: edit.classNo, subject: edit.subject
    })
    ElMessage.success('书目已更新'); edit.show = false; loadBooks(); loadItems()
  } catch (e) { ElMessage.error(e.message) }
}
</script>

<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <el-tab-pane label="馆藏维护" name="items">
        <div class="bar">
          <el-input v-model="filter.q" placeholder="条码 / ISBN / 书名" style="width: 220px" clearable @keyup.enter="loadItems" />
          <el-select v-model="filter.status" placeholder="状态" clearable style="width: 120px">
            <el-option v-for="(v, k) in statusText" :key="k" :label="v" :value="k" />
          </el-select>
          <el-input v-model="filter.location" placeholder="馆藏地" style="width: 130px" clearable @keyup.enter="loadItems" />
          <el-button type="primary" @click="loadItems">查询</el-button>
        </div>
        <el-table :data="items" v-loading="loading" size="small">
          <el-table-column prop="barcode" label="条码" width="150" />
          <el-table-column prop="reader_title" label="书名" min-width="160" />
          <el-table-column prop="call_no" label="索书号" width="110" />
          <el-table-column prop="location_id" label="馆藏地" width="100" />
          <el-table-column label="状态" width="90">
            <template #default="s"><el-tag size="small" :type="statusTag[s.row.book_status]">{{ statusText[s.row.book_status] }}</el-tag></template>
          </el-table-column>
          <el-table-column label="在借" width="70">
            <template #default="s">{{ s.row.active_borrow > 0 ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="操作" min-width="230">
            <template #default="s">
              <template v-if="!['1', '2', '4'].includes(String(s.row.book_status))">
                <el-button size="small" text type="primary" @click="transfer(s.row)">调拨</el-button>
                <el-button v-if="s.row.book_status === '0'" size="small" text @click="setStatus(s.row, 5)">加工</el-button>
                <el-button v-if="['0', '5'].includes(String(s.row.book_status))" size="small" text type="warning" @click="setStatus(s.row, 3)">遗失</el-button>
                <el-button v-if="['3', '5'].includes(String(s.row.book_status))" size="small" text type="success" @click="setStatus(s.row, 0)">恢复在架</el-button>
                <el-button size="small" text type="danger" @click="setStatus(s.row, 4)">剔旧</el-button>
              </template>
              <span v-else class="muted">{{ s.row.book_status === '4' ? '已剔旧' : '借阅流程中' }}</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="书目编目" name="books">
        <div class="bar">
          <el-input v-model="bookQuery" placeholder="ISBN / 书名" style="width: 240px" clearable @keyup.enter="loadBooks" />
          <el-button type="primary" @click="loadBooks">查询</el-button>
        </div>
        <el-table :data="books" size="small">
          <el-table-column prop="isbn" label="ISBN" width="150" />
          <el-table-column prop="reader_title" label="书名" min-width="170" />
          <el-table-column prop="author" label="著者" width="130" />
          <el-table-column prop="publisher" label="出版社" width="150" />
          <el-table-column prop="class_no" label="分类号" width="90" />
          <el-table-column prop="copies" label="复本" width="70" />
          <el-table-column label="操作" width="90">
            <template #default="s"><el-button size="small" text type="primary" @click="openEdit(s.row)">编辑</el-button></template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <el-dialog v-model="edit.show" :title="'编目 · ' + edit.isbn" width="560px">
      <el-form label-width="80px">
        <el-form-item label="书名"><el-input v-model="edit.title" maxlength="200" /></el-form-item>
        <el-form-item label="著者"><el-input v-model="edit.author" maxlength="100" /></el-form-item>
        <el-form-item label="出版社"><el-input v-model="edit.publisher" maxlength="100" /></el-form-item>
        <el-form-item label="分类号"><el-input v-model="edit.classNo" maxlength="20" /></el-form-item>
        <el-form-item label="主题"><el-input v-model="edit.subject" maxlength="100" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="edit.show = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.bar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.muted { color: #98a4ad; font-size: 12px; }
@media (max-width: 600px) { .bar .el-input, .bar .el-select { width: 100% !important; } }
</style>
