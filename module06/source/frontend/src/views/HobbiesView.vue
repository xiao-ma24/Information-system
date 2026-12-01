<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, EditPen } from '@element-plus/icons-vue'
import PageHeader from '../components/PageHeader.vue'
import HobbyTagPicker from '../components/HobbyTagPicker.vue'
import { HOBBY_TAG_META, MAX_HOBBY_TAGS } from '../constants'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const savedTags = computed(() =>
  Array.isArray(auth.user?.hobby_tags) ? auth.user.hobby_tags : [],
)
const selected = ref([...savedTags.value])
const saving = ref(false)

const savedLabels = computed(() =>
  savedTags.value.map((code) => HOBBY_TAG_META[code]?.label || code),
)
const changed = computed(
  () =>
    selected.value.length !== savedTags.value.length
    || selected.value.some((code, index) => code !== savedTags.value[index]),
)

function resetSelection() {
  selected.value = [...savedTags.value]
}

async function saveTags() {
  if (!selected.value.length) {
    ElMessage.warning('请至少选择 1 个兴趣标签')
    return
  }
  saving.value = true
  try {
    await auth.updateHobbies(selected.value)
    ElMessage.success('兴趣标签已更新，推荐顺序会同步调整')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="hobbies-page">
    <PageHeader
      eyebrow="INTEREST PROFILE"
      title="兴趣标签"
      description="维护你的爱好标签。社团广场和活动广场会优先展示与你兴趣匹配的内容。"
    >
      <template #actions>
        <el-button plain :icon="ArrowRight" @click="router.push('/activities/plaza')">
          活动广场
        </el-button>
      </template>
    </PageHeader>

    <section class="hobbies-layout">
      <article class="surface-card hobbies-editor">
        <div class="card-heading">
          <div>
            <span>YOUR INTERESTS</span>
            <h3>选择兴趣方向</h3>
          </div>
          <span class="count-badge">{{ selected.length }}/{{ MAX_HOBBY_TAGS }}</span>
        </div>
        <HobbyTagPicker v-model="selected" />
        <div class="hobbies-actions">
          <button
            type="button"
            class="text-button"
            :disabled="!changed"
            @click="resetSelection"
          >
            撤销本次修改
          </button>
          <el-button
            type="primary"
            :loading="saving"
            :disabled="!changed || !selected.length"
            @click="saveTags"
          >
            保存兴趣标签
          </el-button>
        </div>
      </article>

      <aside class="surface-card hobbies-summary">
        <span class="hobbies-summary-icon"><el-icon><EditPen /></el-icon></span>
        <p>当前兴趣</p>
        <div class="hobbies-summary-tags">
          <span v-for="label in savedLabels" :key="label">{{ label }}</span>
        </div>
        <h3>推荐会如何变化？</h3>
        <p>
          标签会匹配社团类别、活动标题和活动介绍。匹配度越高，内容越靠前展示。
        </p>
        <div class="hobbies-summary-links">
          <button @click="router.push('/clubs')">
            查看推荐社团 <el-icon><ArrowRight /></el-icon>
          </button>
          <button @click="router.push('/activities/plaza')">
            查看推荐活动 <el-icon><ArrowRight /></el-icon>
          </button>
        </div>
      </aside>
    </section>
  </div>
</template>
