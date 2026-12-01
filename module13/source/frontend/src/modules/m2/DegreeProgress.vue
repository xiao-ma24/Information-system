<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "../../components/AppIcon.vue";
import { makeProgress } from "./progress.js";
const props = defineProps({ detail: { type:Object, required:true }, inDetail:Boolean });
const track = computed(() => makeProgress(props.detail));
const latest = computed(() => props.detail.history.at(-1));
defineEmits(["locate"]);
const expanded = ref("");
watch(() => props.detail, () => { expanded.value=""; });
const opened = computed(() => track.value.phases.find(p => p.label === expanded.value));
const destination = computed(() => ({
  name:"degree",
  params:{service:track.value.service},
  query:{paper:props.detail.thesis.id},
}));
const actionLabel = computed(() => props.detail.actions?.length ? "去办理" : "查看详情");
</script>
<template>
  <section class="track" aria-label="学位评审进度">
    <header><div><span class="caption"><AppIcon name="graduation" :size="18"/>学位评审进度</span>
      <h2>{{ detail.thesis.title }}</h2></div><span class="current">{{ track.stage }}</span></header>
    <ol><li v-for="phase in track.phases" :key="phase.label" :class="{ active:phase.active, done:phase.state==='已办理' }" :aria-current="phase.active?'step':undefined">
      <component :is="phase.active && !inDetail ? 'RouterLink' : 'button'"
        :to="phase.active && !inDetail ? destination : undefined"
        :disabled="!phase.active && !phase.records.length"
        :aria-label="phase.label + ' · ' + (phase.active ? actionLabel : phase.state)"
        @click="phase.active && inDetail ? $emit('locate') : expanded=expanded===phase.label?'':phase.label">
      <span class="node"><AppIcon :name="phase.state==='已办理'?'check':phase.icon" :size="19"/></span>
      <strong>{{ phase.label }}</strong><small>{{ phase.active ? actionLabel + ' →' : phase.state }}</small></component></li></ol>
    <div v-if="opened && !opened.active" class="events"><strong>{{ opened.label }}办理记录</strong><p v-for="(r,i) in opened.records" :key="i">{{ String(r.created_at).replace('T',' ').slice(0,16) }} · {{ r.stage_after }} · {{ r.opinion }}</p></div>
    <footer><div><strong>当前办理</strong><span>{{ track.instruction }}</span></div>
      <div v-if="latest"><strong>最近记录</strong><span>{{ String(latest.created_at).replace('T',' ').slice(0,16) }} · {{ latest.opinion }}</span></div></footer>
  </section>
</template>
<style scoped>
.track{color:var(--ink);border:1px solid var(--blue-line);border-radius:14px;overflow:hidden;background:linear-gradient(122deg,var(--blue-wash),#fff 60%);box-shadow:0 4px 16px #17395810;margin:0 0 20px}
header{display:flex;align-items:center;justify-content:space-between;gap:16px;padding:22px 24px 10px}.caption{display:inline-flex;align-items:center;gap:8px;font-size:.86rem;font-weight:650;color:var(--blue)}
h2{margin:6px 0 0;font-size:clamp(1.15rem,2vw,1.5rem);overflow-wrap:anywhere}.current{background:var(--blue-deep);color:white;border-radius:20px;padding:6px 12px;font-size:.82rem;flex-shrink:0}
ol{list-style:none;display:flex;padding:8px 15px 20px;margin:0}li{flex:1;text-align:center;position:relative;display:grid;justify-items:center;align-content:start;gap:4px;color:var(--muted)}
li button,li a{position:relative;display:grid;justify-items:center;gap:4px;align-content:start;font:inherit;color:inherit;text-decoration:none;background:none;border:0;padding:0;cursor:pointer}li button:disabled{cursor:default}li a:hover strong,li button:not(:disabled):hover strong{text-decoration:underline}.events{padding:8px 24px 16px;font-size:.9rem}.events p{margin:6px 0;overflow-wrap:anywhere}
li::before{content:"";position:absolute;height:2px;background:var(--blue-line);top:18px;left:-50%;right:50%}li:first-child::before{display:none}
.node{display:grid;place-items:center;width:38px;height:38px;border-radius:50%;border:1px solid var(--line-strong);background:#fff;z-index:1}
strong{font-size:.89rem}small{font-size:.75rem}.done .node{background:var(--blue-soft);color:var(--blue)}.active .node{background:var(--blue);color:white;box-shadow:0 0 0 4px var(--blue-soft)}.active strong{color:var(--blue-deep)}
footer{display:grid;gap:8px;background:var(--blue-wash);padding:14px 24px}footer div{display:flex;gap:13px;align-items:baseline}footer strong{white-space:nowrap}footer span{font-size:.89rem;overflow-wrap:anywhere}
@media(max-width:760px){header{align-items:start;padding:18px 14px}ol{display:grid;grid-template-columns:repeat(3,1fr);row-gap:14px}li::before{display:none}footer{padding:12px 14px}}
</style>
