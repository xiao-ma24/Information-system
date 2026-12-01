<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ChatDotRound,
  Delete,
  Picture,
  Promotion,
  Star,
} from '@element-plus/icons-vue'
import EmptyState from './EmptyState.vue'
import { api } from '../api'
import { useAuthStore } from '../stores/auth'
import { formatDateTime } from '../utils/format'
import { activityImageUrl } from '../utils/deployment'

const auth = useAuthStore()
const loading = ref(true)
const submitting = ref(false)
const likingPostId = ref(null)
const replyingPostId = ref(null)
const replySubmittingId = ref(null)
const deletingKey = ref('')
const uploadFiles = ref([])
const uploadRef = ref()
const posts = ref([])
const replyDrafts = reactive({})
const form = reactive({
  title: '',
  content: '',
})

const maxImages = 3
const maxImageSize = 5 * 1024 * 1024
const allowedImageTypes = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/gif',
  'image/webp',
])

async function loadPosts() {
  loading.value = true
  try {
    posts.value = await api.activityPlaza.posts()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function handleImageChange(uploadFile, uploadFilesValue) {
  const raw = uploadFile.raw
  if (!raw) return
  if (!allowedImageTypes.has(String(raw.type).toLowerCase())) {
    ElMessage.warning('仅支持 JPG、PNG、GIF 或 WebP 图片')
    uploadFilesValue.splice(uploadFilesValue.indexOf(uploadFile), 1)
    return
  }
  if (raw.size > maxImageSize) {
    ElMessage.warning('单张图片不能超过 5MB')
    uploadFilesValue.splice(uploadFilesValue.indexOf(uploadFile), 1)
  }
}

function handleImageExceed() {
  ElMessage.warning(`每篇帖子最多上传 ${maxImages} 张图片`)
}

function readAsBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => {
      const result = String(reader.result || '')
      resolve(result.slice(result.indexOf(',') + 1))
    }
    reader.onerror = () => reject(new Error(`读取图片“${file.name}”失败`))
    reader.readAsDataURL(file)
  })
}

async function imagePayloads() {
  return Promise.all(
    uploadFiles.value.map(async (file) => {
      const raw = file.raw
      let contentType = String(raw?.type || '').toLowerCase()
      if (contentType === 'image/jpg') contentType = 'image/jpeg'
      return {
        file_name: raw?.name || file.name || 'image',
        content_type: contentType,
        data_base64: await readAsBase64(raw),
      }
    }),
  )
}

function resetComposer() {
  form.title = ''
  form.content = ''
  uploadFiles.value = []
  uploadRef.value?.clearFiles()
}

async function submitPost() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写讨论标题')
    return
  }
  if (!form.content.trim() && !uploadFiles.value.length) {
    ElMessage.warning('请填写讨论正文或上传至少一张图片')
    return
  }
  submitting.value = true
  try {
    await api.activityPlaza.createPost({
      title: form.title.trim(),
      content: form.content.trim(),
      images: await imagePayloads(),
    })
    ElMessage.success('讨论已发布')
    resetComposer()
    await loadPosts()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

async function toggleLike(post) {
  if (!post.can_like || likingPostId.value !== null) return
  likingPostId.value = post.post_id
  try {
    const result = await api.activityPlaza.toggleLike(post.post_id)
    post.liked_by_me = result.liked
    post.like_count = result.like_count
    ElMessage.success(result.liked ? '点赞成功' : '已取消点赞')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    likingPostId.value = null
  }
}

function toggleReply(post) {
  if (replyingPostId.value === post.post_id) {
    replyingPostId.value = null
    return
  }
  replyingPostId.value = post.post_id
  if (!replyDrafts[post.post_id]) replyDrafts[post.post_id] = ''
}

async function submitReply(post) {
  const content = String(replyDrafts[post.post_id] || '').trim()
  if (!content) {
    ElMessage.warning('请填写回复内容')
    return
  }
  replySubmittingId.value = post.post_id
  try {
    await api.activityPlaza.createReply(post.post_id, content)
    replyDrafts[post.post_id] = ''
    replyingPostId.value = null
    ElMessage.success('回复已发布')
    await loadPosts()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    replySubmittingId.value = null
  }
}

async function confirmDeletePost(post) {
  try {
    await ElMessageBox.confirm(
      `删除后，“${post.title}”及其图片、点赞和回复都会一并清除，且无法恢复。`,
      '删除讨论',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    deletingKey.value = `post-${post.post_id}`
    await api.activityPlaza.deletePost(post.post_id)
    ElMessage.success('帖子已删除')
    await loadPosts()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    deletingKey.value = ''
  }
}

async function confirmDeleteReply(post, reply) {
  try {
    await ElMessageBox.confirm(
      `确认删除 ${reply.student_name} 的这条回复吗？`,
      '删除回复',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
      },
    )
    deletingKey.value = `reply-${reply.reply_id}`
    await api.activityPlaza.deleteReply(post.post_id, reply.reply_id)
    ElMessage.success('回复已删除')
    await loadPosts()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  } finally {
    deletingKey.value = ''
  }
}

onMounted(loadPosts)
</script>

<template>
  <section class="discussion-shell">
    <div class="discussion-head">
      <div>
        <span>ACTIVITY PLAZA DISCUSSION</span>
        <h2>活动讨论区</h2>
        <p v-if="auth.isAdmin">
          团委管理员可查看全校讨论并删除帖子或回复，学生发布与互动内容仍会保留在数据库中。
        </p>
        <p v-else>
          分享活动灵感、组队招募与参与感受。支持图片交流，也能给其他同学的帖子点赞和回复。
        </p>
      </div>
      <el-button plain @click="loadPosts" :loading="loading">刷新讨论</el-button>
    </div>

    <section v-if="!auth.isAdmin" class="discussion-composer">
      <div class="discussion-composer-avatar">{{ auth.user?.student_name?.slice(0, 1) }}</div>
      <div class="discussion-composer-main">
        <el-input
          v-model="form.title"
          maxlength="120"
          show-word-limit
          placeholder="写一个清楚的讨论标题"
        />
        <el-input
          v-model="form.content"
          type="textarea"
          :rows="4"
          maxlength="1000"
          show-word-limit
          resize="none"
          placeholder="分享活动想法、招募伙伴或提出讨论问题……"
        />
        <div class="discussion-composer-tools">
          <el-upload
            ref="uploadRef"
            v-model:file-list="uploadFiles"
            action="#"
            accept="image/jpeg,image/jpg,image/png,image/gif,image/webp"
            list-type="picture-card"
            :auto-upload="false"
            :limit="maxImages"
            :on-change="handleImageChange"
            :on-exceed="handleImageExceed"
          >
            <el-icon><Picture /></el-icon>
          </el-upload>
          <span>最多 {{ maxImages }} 张，每张不超过 5MB</span>
          <el-button
            type="primary"
            :icon="Promotion"
            :loading="submitting"
            @click="submitPost"
          >
            发布讨论
          </el-button>
        </div>
      </div>
    </section>

    <el-alert
      v-else
      class="discussion-admin-note"
      title="讨论管理视图"
      description="管理员不参与学生发帖、点赞和回复；点击帖子或回复旁的删除按钮进行内容管理。"
      type="info"
      :closable="false"
      show-icon
    />

    <section v-loading="loading" class="discussion-feed">
      <article
        v-for="post in posts"
        :key="post.post_id"
        class="discussion-post"
      >
        <div class="discussion-post-top">
          <div class="discussion-author">
            <span>{{ post.student_name?.slice(0, 1) }}</span>
            <div>
              <strong>
                {{ post.student_name }}
                <em v-if="post.student_id === auth.user?.student_id">我发布的</em>
              </strong>
              <small>{{ post.college_name }} · {{ formatDateTime(post.create_time) }}</small>
            </div>
          </div>
          <el-button
            v-if="auth.isAdmin"
            type="danger"
            text
            :icon="Delete"
            :loading="deletingKey === `post-${post.post_id}`"
            @click="confirmDeletePost(post)"
          >
            删帖
          </el-button>
        </div>

        <h3>{{ post.title }}</h3>
        <p v-if="post.content" class="discussion-post-content">{{ post.content }}</p>

        <div v-if="post.images?.length" class="discussion-images">
          <el-image
            v-for="(image, index) in post.images"
            :key="image.image_id"
            :src="activityImageUrl(image.image_url)"
            :preview-src-list="post.images.map((item) => activityImageUrl(item.image_url))"
            :initial-index="index"
            fit="cover"
            preview-teleported
          />
        </div>

        <div v-if="!auth.isAdmin" class="discussion-actions">
          <button
            :class="{ active: post.liked_by_me }"
            :disabled="!post.can_like || likingPostId !== null"
            @click="toggleLike(post)"
          >
            <el-icon v-if="likingPostId === post.post_id" class="is-loading"><Star /></el-icon>
            <el-icon v-else><Star /></el-icon>
            {{ post.liked_by_me ? '已赞' : '点赞' }} {{ post.like_count }}
          </button>
          <button @click="toggleReply(post)">
            <el-icon><ChatDotRound /></el-icon>
            回复 {{ post.reply_count }}
          </button>
          <span v-if="post.authored_by_me">自己的帖子不能点赞</span>
        </div>

        <div v-if="post.replies?.length" class="discussion-replies">
          <div
            v-for="reply in post.replies"
            :key="reply.reply_id"
            class="discussion-reply"
          >
            <span class="reply-avatar">{{ reply.student_name?.slice(0, 1) }}</span>
            <div>
              <strong>
                {{ reply.student_name }}
                <small>{{ formatDateTime(reply.create_time) }}</small>
              </strong>
              <p>{{ reply.content }}</p>
            </div>
            <el-button
              v-if="auth.isAdmin"
              type="danger"
              text
              size="small"
              :loading="deletingKey === `reply-${reply.reply_id}`"
              @click="confirmDeleteReply(post, reply)"
            >
              删除回复
            </el-button>
          </div>
        </div>

        <div
          v-if="!auth.isAdmin && replyingPostId === post.post_id"
          class="discussion-reply-composer"
        >
          <el-input
            v-model="replyDrafts[post.post_id]"
            maxlength="500"
            show-word-limit
            placeholder="写下你的回复"
            @keyup.enter.exact="submitReply(post)"
          />
          <el-button
            type="primary"
            :loading="replySubmittingId === post.post_id"
            @click="submitReply(post)"
          >
            发送回复
          </el-button>
        </div>
      </article>

      <EmptyState
        v-if="!loading && !posts.length"
        title="活动讨论区还没有内容"
        :description="auth.isAdmin
          ? '学生发布帖子后会显示在这里，管理员可在同一列表中进行清理。'
          : '发布第一篇讨论，邀请其他同学一起交流活动想法。'"
      />
    </section>
  </section>
</template>

<style scoped>
.discussion-shell {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.discussion-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  padding: 25px 27px;
  border: 1px solid var(--line);
  border-radius: 19px;
  background:
    radial-gradient(circle at 92% 15%, rgba(56, 134, 93, 0.11), transparent 28%),
    #fff;
}

.discussion-head > div > span {
  color: #7a9487;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.discussion-head h2 {
  margin: 7px 0 6px;
  color: #213a2d;
  font-size: 24px;
}

.discussion-head p {
  max-width: 720px;
  margin: 0;
  color: #7d8e85;
  font-size: 13px;
  line-height: 1.7;
}

.discussion-composer {
  display: flex;
  gap: 14px;
  padding: 21px;
  border: 1px solid #dce9e1;
  border-radius: 18px;
  background: linear-gradient(135deg, #fbfefc, #f4faf6);
}

.discussion-composer-avatar,
.discussion-author > span,
.reply-avatar {
  display: grid;
  width: 40px;
  height: 40px;
  flex: 0 0 40px;
  place-items: center;
  border-radius: 50%;
  color: #fff;
  background: linear-gradient(135deg, #286c4f, #74a88e);
  font-size: 15px;
  font-weight: 800;
}

.discussion-composer-main {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 10px;
}

.discussion-composer-tools {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 2px;
}

.discussion-composer-tools :deep(.el-upload--picture-card),
.discussion-composer-tools :deep(.el-upload-list--picture-card .el-upload-list__item) {
  width: 64px;
  height: 64px;
}

.discussion-composer-tools :deep(.el-upload--picture-card) {
  border-color: #c9dcd1;
  border-radius: 11px;
  background: #fff;
}

.discussion-composer-tools > span {
  flex: 1;
  color: #8a9991;
  font-size: 12px;
}

.discussion-admin-note {
  border-radius: 14px;
}

.discussion-feed {
  display: flex;
  min-height: 180px;
  flex-direction: column;
  gap: 13px;
}

.discussion-post {
  padding: 21px 23px;
  border: 1px solid var(--line);
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 8px 25px rgba(32, 68, 49, 0.035);
}

.discussion-post-top,
.discussion-author {
  display: flex;
  align-items: center;
}

.discussion-post-top {
  justify-content: space-between;
  gap: 15px;
}

.discussion-author {
  gap: 11px;
}

.discussion-author > div {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.discussion-author strong {
  color: #2b4135;
  font-size: 14px;
}

.discussion-author em {
  margin-left: 6px;
  padding: 2px 6px;
  border-radius: 99px;
  color: #21704e;
  background: #e8f5ee;
  font-size: 10px;
  font-style: normal;
}

.discussion-author small {
  color: #91a098;
  font-size: 12px;
}

.discussion-post > h3 {
  margin: 17px 0 8px;
  color: #20372a;
  font-size: 19px;
  letter-spacing: -0.02em;
}

.discussion-post-content {
  margin: 0;
  color: #596d61;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.discussion-images {
  display: grid;
  gap: 8px;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-top: 15px;
}

.discussion-images :deep(.el-image) {
  width: 100%;
  height: 180px;
  overflow: hidden;
  border-radius: 12px;
  background: #f3f7f4;
  cursor: zoom-in;
}

.discussion-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
  padding-top: 13px;
  border-top: 1px solid #edf2ee;
}

.discussion-actions button {
  display: inline-flex;
  height: 31px;
  align-items: center;
  gap: 5px;
  padding: 0 11px;
  border: 0;
  border-radius: 8px;
  color: #708177;
  background: #f4f7f5;
  font-size: 12px;
  cursor: pointer;
}

.discussion-actions button.active {
  color: #a66b16;
  background: #fff2dc;
}

.discussion-actions button:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.discussion-actions > span {
  color: #9aa59f;
  font-size: 11px;
}

.discussion-replies {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 14px;
  padding: 12px;
  border-radius: 13px;
  background: #f7faf8;
}

.discussion-reply {
  display: flex;
  align-items: flex-start;
  gap: 9px;
}

.reply-avatar {
  width: 29px;
  height: 29px;
  flex-basis: 29px;
  font-size: 11px;
}

.discussion-reply > div {
  min-width: 0;
  flex: 1;
}

.discussion-reply strong {
  color: #405448;
  font-size: 12px;
}

.discussion-reply strong small {
  margin-left: 6px;
  color: #9aa59f;
  font-size: 10px;
  font-weight: 400;
}

.discussion-reply p {
  margin: 4px 0 0;
  color: #62746a;
  font-size: 13px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
}

.discussion-reply-composer {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 12px;
}

@media (max-width: 720px) {
  .discussion-head,
  .discussion-composer {
    flex-direction: column;
  }

  .discussion-composer-avatar {
    display: none;
  }

  .discussion-composer-tools {
    align-items: flex-end;
    flex-wrap: wrap;
  }

  .discussion-composer-tools > span {
    width: 100%;
    flex-basis: 100%;
  }

  .discussion-images {
    grid-template-columns: 1fr;
  }

  .discussion-images :deep(.el-image) {
    height: 230px;
  }

  .discussion-reply-composer {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
