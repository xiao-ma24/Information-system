<template>
  <div v-if="result && (result.errorCount > 0 || result.warnCount > 0)" class="selfcheck-box">
    <!-- 有问题时 -->
    <el-alert
      v-if="result.errorCount > 0"
      type="error"
      :closable="false"
      show-icon
      class="check-alert"
    >
      <template #title>
        当前申请有问题，共 {{ result.errorCount }} 项必须修正
      </template>
    </el-alert>

    <el-alert
      v-else
      type="warning"
      :closable="false"
      show-icon
      class="check-alert"
    >
      <template #title>
        有 {{ result.warnCount }} 项提醒，可继续提交
      </template>
    </el-alert>

    <!-- 逐条列出 -->
    <ul class="issue-list">
      <li
        v-for="(item, idx) in result.issues"
        :key="idx"
        class="issue-item"
        :class="item.level"
      >
        <el-icon class="issue-icon">
          <CircleCloseFilled v-if="item.level === 'error'" />
          <WarningFilled v-else />
        </el-icon>
        <span class="issue-text">{{ item.message }}</span>
      </li>
    </ul>
  </div>

  <div v-else-if="result && result.pass && result.warnCount === 0 && showPass" class="selfcheck-pass">
    <el-icon><CircleCheckFilled /></el-icon>
    <span>自检通过，可以提交</span>
  </div>
</template>

<script setup>
import { CircleCloseFilled, WarningFilled, CircleCheckFilled } from '@element-plus/icons-vue'

defineProps({
  /** 预检结果 { pass, errorCount, warnCount, issues } */
  result: { type: Object, default: null },
  /** 通过时是否显示「自检通过」 */
  showPass: { type: Boolean, default: false }
})
</script>

<style scoped>
.selfcheck-box {
  margin-bottom: 14px;
}

.check-alert {
  margin-bottom: 8px;
}

.issue-list {
  margin: 0;
  padding: 10px 14px;
  list-style: none;
  background: #fafafa;
  border: 1px solid #ebeef5;
  border-radius: 6px;
}

.issue-item {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 5px 0;
  font-size: 13px;
  line-height: 1.6;
}

.issue-item + .issue-item {
  border-top: 1px dashed #ebeef5;
}

.issue-item.error .issue-icon { color: #f56c6c; }
.issue-item.error .issue-text { color: #f56c6c; }

.issue-item.warn .issue-icon { color: #e6a23c; }
.issue-item.warn .issue-text { color: #b88230; }

.issue-icon {
  font-size: 15px;
  flex-shrink: 0;
  margin-top: 2px;
}

.issue-text {
  flex: 1;
}

.selfcheck-pass {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 13px;
  margin-bottom: 14px;
  background: #f0f9eb;
  border: 1px solid #c2e7b0;
  border-radius: 6px;
  font-size: 13px;
  color: #67c23a;
}
</style>