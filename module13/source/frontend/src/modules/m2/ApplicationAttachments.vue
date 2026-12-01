<script setup>
import { ref } from "vue";
import AppIcon from "../../components/AppIcon.vue";
const files = defineModel({ type: Array, required: true });
const props = defineProps({ mainBytes: { type: Number, default: 0 } });
const problem = ref("");
const accept = ".pdf,.docx,.xlsx,.csv,.pptx,.png,.jpg,.jpeg,.txt,.zip";
function add(event) {
  const selected = Array.from(event.target.files);
  event.target.value = "";
  problem.value = "";
  if (!selected.length) return;
  const next = [...files.value, ...selected];
  if (selected.some(f => !f.size || !accept.split(",").some(ext => f.name.toLowerCase().endsWith(ext)))) {
    problem.value = "请选择下方列出的格式，文件内容不能为空。";
  } else if (next.length > 6) {
    problem.value = "每次申请最多可附 6 份补充材料。";
  } else if (next.reduce((sum,f) => sum + f.size, props.mainBytes) > 5 * 1024 * 1024) {
    problem.value = "论文正文和补充材料合计超过 5 MB。";
  } else {
    files.value = next;
  }
}
function remove(index) {
  files.value = files.value.filter((_,i) => i !== index);
  problem.value = "";
}
</script>
<template>
  <section class="supporting" aria-label="补充材料">
    <label><strong><AppIcon name="file" :size="18"/> 补充材料（选填，可多选）</strong>
      <small>可附数据表（XLSX、CSV）、演示稿（PPTX）、证明图片（PNG、JPG）、文档（PDF、DOCX、TXT）或项目压缩包（ZIP）。</small>
      <input type="file" :accept="accept" multiple @change="add">
    </label>
    <small>已选 {{ files.length }} / 6 份，可分次添加。</small>
    <ul v-if="files.length"><li v-for="(file,i) in files" :key="i">
      <span>{{ file.name }} · {{ Math.ceil(file.size/1024) }} KB</span>
      <button type="button" :aria-label="'移除 '+file.name" @click="remove(i)">移除</button>
    </li></ul>
    <p v-if="problem" role="alert">{{ problem }}</p>
  </section>
</template>
<style scoped>
.supporting{grid-column:1/-1;padding:16px;border:1px solid var(--blue-line);border-radius:9px;background:var(--white)}
.supporting label{display:grid;gap:9px}.supporting strong,.supporting li{display:flex;align-items:center;gap:8px}
.supporting input{max-width:100%}.supporting small{display:block;color:var(--muted);line-height:1.6;margin-block:4px}
.supporting ul{list-style:none;margin:8px 0 0;padding:0}.supporting li{justify-content:space-between;padding-block:6px;border-top:1px solid var(--line);overflow-wrap:anywhere}
.supporting p{color:var(--rust)}
</style>
