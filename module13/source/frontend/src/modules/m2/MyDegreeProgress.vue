<script setup>
import { computed, onMounted, ref, watch } from "vue";
import { request } from "../../api/request.js";
import DegreeProgress from "./DegreeProgress.vue";
const props = defineProps({ records: Array });
const fetched = ref([]), detail = ref(null), error = ref(""), pending = ref(false);
const records = computed(() => props.records ?? fetched.value);
const selected = computed(() => records.value[0]?.id);
let generation = 0;
async function loadDetail() {
  const seq = ++generation;
  detail.value = null;
  error.value = "";
  if (!selected.value) { pending.value=false; return; }
  pending.value = true;
  try {
    const result = await request("/api/m2/cases/" + encodeURIComponent(selected.value));
    if (seq === generation) detail.value = result;
  } catch (e) { if (seq === generation) error.value = e.message; }
  finally { if (seq === generation) pending.value = false; }
}
watch([selected,records], loadDetail, { immediate:true });
async function loadList() {
  pending.value = true; error.value = "";
  try { fetched.value = await request("/api/m2/cases"); }
  catch(e) { error.value = e.message; }
  finally { pending.value=false; }
}
onMounted(() => { if (!props.records) loadList(); });
</script>
<template>
  <div class="my-track">
    <p v-if="error" role="alert">{{ error }} <button @click="selected ? loadDetail() : loadList()">重新读取进度</button></p>
    <DegreeProgress v-else-if="detail" :detail="detail"/>
    <p v-else-if="pending" role="status">正在读取你的评审进度…</p>
    <section v-else-if="!records.length" class="start"><h2>提交我的毕业论文</h2><p>先提交草稿，审核通过后再送审。修改稿和正式稿都在同一份论文中办理。</p>
      <RouterLink to="/degree/pre-defense?start=1">提交论文草稿 →</RouterLink></section>
  </div>
</template>
<style scoped>
.start{padding:24px;border:1px solid var(--blue-line);border-radius:12px;background:var(--blue-wash);margin-bottom:16px}.start h2{margin:0}.start p{line-height:1.6}.start a{display:inline-block;background:var(--blue);color:white;font-weight:600;border-radius:7px;padding:10px 16px;text-decoration:none}
</style>
