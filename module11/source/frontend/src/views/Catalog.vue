<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '../api'
import { store } from '../store'

const q = ref('')
const classNo = ref('')
const rows = ref([])
const loading = ref(false)
const detail = reactive({ show: false, book: {}, items: [], rule: {} })

async function search() {
  loading.value = true
  try {
    rows.value = await get(`/api/catalog/search?q=${encodeURIComponent(q.value)}&classNo=${encodeURIComponent(classNo.value)}`)
  } catch (e) { ElMessage.error(e.message) } finally { loading.value = false }
}
onMounted(async () => { await search(); await loadPending() })

async function open(row) {
  try {
    const data = await get(`/api/catalog/book/${row.book_id}`)
    detail.book = data.book; detail.items = data.items; detail.rule = data.rule
    detail.show = true
  } catch (e) { ElMessage.error(e.message) }
}

async function reserve() {
  try {
    const d = await post('/api/circ/reserve', { bookId: detail.book.book_id })
    ElMessage.success('预约成功，单号 ' + d.reserveNo)
    open(detail.book)
  } catch (e) { ElMessage.error(e.message) }
}

async function borrow(barcode) {
  try {
    const d = await post('/api/circ/borrow', { barcode })
    ElMessage.success('借阅成功，单号 ' + d.borrowNo)
    open(detail.book); search()
  } catch (e) { ElMessage.error(e.message) }
}

const statusText = { 0: '在架', 1: '借出', 2: '预约', 3: '遗失', 4: '剔旧', 5: '加工中' }
const typeName = { 1: '本科生', 2: '研究生', 3: '教师', 4: '职工', 5: '校外', 6: '其他' }


const isStaff = computed(() => ['staff', 'admin'].includes(store.user?.role))
const pending = ref([])
const edit = reactive({ show: false, row: {}, classNo: '', callNo: '', author: '', publisher: '', subject: '' })

async function loadPending() {
  if (!isStaff.value) return
  try { pending.value = await get('/api/catalog/pending') }
  catch (e) { ElMessage.error(e.message) }
}
function openEdit(row) {
  edit.row = row
  edit.classNo = row.class_no || ''
  edit.callNo = row.class_no ? row.class_no + '/' : ''
  edit.author = row.author || ''
  edit.publisher = row.publisher || ''
  edit.subject = row.subject || ''
  edit.show = true
}
async function completeCatalog() {
  if (!edit.classNo.trim() || !edit.callNo.trim()) return ElMessage.warning('分类号和索书号不能为空')
  try {
    const d = await post('/api/catalog/complete', {
      bookId: edit.row.book_id,
      classNo: edit.classNo.trim(),
      callNo: edit.callNo.trim(),
      author: edit.author,
      publisher: edit.publisher,
      subject: edit.subject
    })
    ElMessage.success(`编目完成，${d.items} 册已上架`)
    edit.show = false
    await loadPending()
    await search()
  } catch (e) { ElMessage.error(e.message) }
}

</script>

<template>
  <div class="catalog-search">
    <div class="catalog-search-inner"><div class="search-tab">书目检索</div>
    <div class="bar">
      <el-input v-model="q" placeholder="书名 / 著者 / ISBN" style="width: 280px" @keyup.enter="search" />
      <el-input v-model="classNo" placeholder="中图法类号，如 TP" style="width: 180px" @keyup.enter="search" />
      <el-button type="primary" @click="search">检索</el-button>
    </div>
    <div class="quick-links" v-if="store.user?.role === 'reader'"><router-link to="/my-library">我的图书馆</router-link><router-link to="/seat">座位预约</router-link><router-link to="/my-seats">我的预约</router-link><router-link to="/recommend">读者荐购</router-link><router-link to="/services">服务工单</router-link></div></div>
  </div>
  <el-card shadow="never" class="catalog-results">
    <div class="catalog-heading"><div><h3>书目检索</h3></div><span>共 {{ rows.length }} 种书目</span></div>
    <el-table :data="rows" v-loading="loading" size="small" @row-click="open">
      <el-table-column prop="reader_title" label="书名" min-width="220" />
      <el-table-column prop="author" label="著者" width="150" />
      <el-table-column prop="publisher" label="出版社" width="160" />
      <el-table-column prop="class_no" label="分类号" width="100" />
      <el-table-column prop="isbn" label="ISBN" width="150" />
      <el-table-column label="在架/复本" width="115">
        <template #default="s">{{ s.row.total_cnt ? `${s.row.available_cnt}/${s.row.total_cnt}` : '无馆藏副本' }}</template>
      </el-table-column>
    </el-table>
  </el-card>


  <el-card v-if="isStaff" shadow="never" class="catalog-results">
    <div class="catalog-heading"><div><h3>编目管理（验收后加工中）</h3><p>验收只登记实物；分类号、索书号在此确定，完成后馆藏状态转为在架。</p></div><span>待编目 {{ pending.length }} 种</span></div>
    <el-table :data="pending" size="small">
      <el-table-column prop="reader_title" label="书名" min-width="220" />
      <el-table-column prop="isbn" label="ISBN" width="150" />
      <el-table-column prop="author" label="著者" width="130" />
      <el-table-column prop="publisher" label="出版社" width="150" />
      <el-table-column prop="class_no" label="分类号" width="100" />
      <el-table-column prop="pending_cnt" label="待编目册数" width="100" />
      <el-table-column label="操作" width="90"><template #default="s"><el-button size="small" type="primary" @click="openEdit(s.row)">编目</el-button></template></el-table-column>
    </el-table>
    <el-empty v-if="!pending.length" description="暂无待编目馆藏" :image-size="70" />
  </el-card>

  <el-dialog v-model="edit.show" title="编目完成并上架" width="520px">
    <el-form label-width="80px" size="small">
      <el-form-item label="书名"><el-input :model-value="edit.row.reader_title" disabled /></el-form-item>
      <el-form-item label="分类号"><el-input v-model="edit.classNo" placeholder="如 TP312" maxlength="30" /></el-form-item>
      <el-form-item label="索书号"><el-input v-model="edit.callNo" placeholder="如 TP312/4743" maxlength="50" /></el-form-item>
      <el-form-item label="著者"><el-input v-model="edit.author" maxlength="100" /></el-form-item>
      <el-form-item label="出版社"><el-input v-model="edit.publisher" maxlength="100" /></el-form-item>
      <el-form-item label="主题词"><el-input v-model="edit.subject" maxlength="100" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="edit.show = false">取消</el-button><el-button type="primary" @click="completeCatalog">完成编目并上架</el-button></template>
  </el-dialog>
  <el-dialog v-model="detail.show" :title="detail.book.reader_title" width="640px">
    <el-descriptions :column="2" size="small" border>
      <el-descriptions-item label="ISBN">{{ detail.book.isbn }}</el-descriptions-item>
      <el-descriptions-item label="著者">{{ detail.book.author }}</el-descriptions-item>
      <el-descriptions-item label="出版社">{{ detail.book.publisher }}</el-descriptions-item>
      <el-descriptions-item label="分类号">{{ detail.book.class_no }}</el-descriptions-item>
      <el-descriptions-item label="主题">{{ detail.book.subject }}</el-descriptions-item>
      <el-descriptions-item v-if="store.user && store.user.role === 'reader' && detail.rule.max_borrow" label="您的规则">
        最多{{ detail.rule.max_borrow }}册 / 借期{{ detail.rule.loan_days }}天 / 续借{{ detail.rule.renew_limit }}次
      </el-descriptions-item>
    </el-descriptions>
    <el-table :data="detail.items" empty-text="无馆藏副本" size="small" class="items">
      <el-table-column prop="barcode" label="条码" width="150" />
      <el-table-column prop="call_no" label="索书号" width="130" />
      <el-table-column prop="location_id" label="馆藏地" width="100" />
      <el-table-column label="状态" width="90">
        <template #default="s">
          <el-tag size="small" :type="s.row.book_status === '0' ? 'success' : 'info'">{{ statusText[s.row.book_status] }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="80">
        <template #default="s">
          <el-button v-if="store.user.role === 'reader' && s.row.book_status === '0'" size="small" type="primary" @click="borrow(s.row.barcode)">借阅</el-button>
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button v-if="store.user?.role === 'reader' && detail.items.length && !detail.items.some(item => item.book_status === '0')" type="warning" @click="reserve">预约本书</el-button>
      <el-button @click="detail.show = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.catalog-search { background: #326a98 url('/library-banner.jpg') center / cover no-repeat; padding: 58px 24px; }
.catalog-search-inner { max-width: 850px; margin: auto; background: #eef3f9; }
.search-tab { display: inline-block; padding: 14px 34px; color: #fff; background: #0864a8; font-size: 14px; }
.catalog-search .bar { padding: 28px 30px; margin: 0; }
.catalog-search .bar .el-input:first-child { flex: 1; min-width: 180px; }
.quick-links { display: flex; flex-wrap: wrap; background: #fff; border-top: 1px solid #c8d6e4; }
.quick-links a { flex: 1; min-width: 125px; padding: 16px 12px; text-align: center; color: #0864a8; border-right: 1px solid #dbe5ed; text-decoration: none; font-size: 14px; }
.quick-links a:hover { background: #eef5fa; }
.catalog-results { margin-top: 20px; }
.catalog-heading { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 20px; }.catalog-heading h3 { margin: 0; font-size: 15px; color: #243b34; }.catalog-heading p { margin: 6px 0 0; font-size: 12px; color: #8a9a94; }.catalog-heading > span { font-size: 12px; color: #8a9a94; white-space: nowrap; }
.bar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 18px; }
@media (max-width: 600px) { .catalog-search { padding: 24px 12px; } .catalog-search .bar { padding: 20px 16px; } .bar .el-input { width: 100% !important; } .quick-links a { min-width: 33%; } }
.items { margin-top: 12px; }
.catalog-results p { margin: 6px 0 0; font-size: 12px; color: #8a9a94; }
</style>
