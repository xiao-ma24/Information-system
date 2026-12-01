<script setup>
import { ref } from "vue";
import AppIcon from "../../components/AppIcon.vue";
defineProps({ label:{type:String,required:true}, optional:Boolean });
const emit=defineEmits(["selected"]);
const problem=ref("");
function choose(e) {
  const file=e.target.files[0];
  problem.value="";
  if (file && (!/\.(pdf|docx)$/i.test(file.name) || !file.size || file.size>5*1024*1024)) {
    e.target.value="";
    problem.value="请选择 PDF 或 DOCX 文件，大小应大于 0 且不超过 5 MB。";
  }
  emit("selected",e.target.files[0] || null);
}
</script>
<template>
  <div class="upload"><label><span><AppIcon name="file" :size="20"/> {{ label }}</span>
    <input type="file" accept=".pdf,.docx" :required="!optional" @change="choose"></label>
    <small>PDF 或 Word（.docx），单份最大 5 MB。</small>
    <p v-if="problem" role="alert">{{ problem }}</p>
  </div>
</template>
<style scoped>
.upload{grid-column:1/-1;border:1px dashed var(--focus);border-radius:9px;background:var(--blue-wash);padding:16px}.upload label{display:grid;gap:10px;font-weight:600}.upload span{display:flex;align-items:center;gap:7px}.upload input{width:100%;font:inherit}.upload input::file-selector-button{background:white;border:1px solid var(--line-strong);color:var(--blue-deep);padding:7px 12px;border-radius:6px;margin-right:8px;cursor:pointer}small{display:block;color:var(--muted);margin-top:6px}.upload p{color:var(--rust)}
</style>
