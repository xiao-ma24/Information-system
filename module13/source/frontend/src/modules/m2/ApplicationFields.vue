<script setup>
import { computed } from "vue";
import { session } from "../../auth/session.js";
const props=defineProps({form:Object,initial:Boolean,heading:String,level:String});
const profile=computed(()=>session.user?.profile || {});
const words=computed(()=>String(props.form.keywords || "").split(/[,，;；\n]/).map(v=>v.trim()).filter(Boolean));
</script>
<template>
  <div class="sheet">
    <header><span class="university-seal" aria-hidden="true"></span><div><h2>{{ heading }}</h2><p>{{ initial ? '填写论文信息并提交审核材料。' : '请核对从上一轮带入的论文信息，修改后将随本轮材料归档。' }}</p></div></header>
    <div class="identity">
      <div v-for="(value,label) in {'申请人':profile.name,'学号':session.user?.businessId,'培养单位':profile.department,'专业':profile.major}" :key="label">
        <small>{{ label }}</small><strong>{{ value || '未登记' }}</strong></div>
    </div>
    <fieldset><legend>论文信息</legend>
      <div class="grid">
        <label class="wide">中文论文题目<input v-model.trim="form.title" maxlength="500" required placeholder="填写论文封面上的完整中文题名"></label>
        <label class="wide">英文论文题目（选填）<input v-model.trim="form.titleEn" maxlength="500" lang="en" placeholder="English thesis title"></label>
        <label v-if="initial">培养层次<select v-model="form.level" required><option>硕士</option><option>博士</option></select></label>
        <label v-else>培养层次<input :value="level || '以原申请为准'" readonly></label>
        <label>论文类型<input v-model.trim="form.type" maxlength="100" required placeholder="填写培养单位的论文类型编码"></label>
        <label>选题来源<input v-model.trim="form.source" maxlength="100" required placeholder="填写培养单位的选题来源编码"></label>
        <label class="wide">关键词<textarea v-model="form.keywords" required rows="2" placeholder="按论文顺序填写，多个关键词用分号分隔"></textarea></label>
        <div v-if="words.length" class="tags wide"><span v-for="(w,i) in words" :key="i">{{ w }}</span></div>
      </div>
    </fieldset>
  </div>
</template>
<style scoped>
.university-seal{width:48px;height:48px;flex:none;border-radius:50%;background:white url('../../assets/school-logo.png') left center/auto 100% no-repeat;box-shadow:0 0 0 3px #ffffff40}
.sheet{grid-column:1/-1;border:1px solid var(--blue-line);border-radius:12px;overflow:hidden;color:var(--ink);background:white}
header{display:flex;align-items:center;gap:16px;padding:20px 22px;background:linear-gradient(110deg,var(--blue-deep),var(--blue));color:white}header h2{margin:0;font-size:1.4rem;letter-spacing:.04em}header p{color:var(--blue-soft);margin:5px 0 0;font-size:.89rem;line-height:1.6}
.identity{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;padding:16px 22px;background:var(--blue-wash)}.identity small,.identity strong{display:block;overflow-wrap:anywhere}.identity small{color:var(--muted);margin-bottom:4px}
fieldset{border:0;margin:12px 0;padding:0 22px 12px;min-width:0}legend{font-weight:700;font-size:1.08rem;padding:6px 0 14px}.grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px}.wide{grid-column:1/-1}
label{display:grid;gap:5px;font-weight:600;font-size:.9rem}input,select,textarea{width:100%;box-sizing:border-box;min-width:0;border:1px solid var(--line-strong);border-radius:6px;background:white;color:var(--ink);padding:10px;font:inherit;font-weight:400}input[readonly]{background:var(--blue-wash)}.tags{display:flex;flex-wrap:wrap;gap:6px}.tags span{background:var(--blue-soft);color:var(--blue-deep);border-radius:4px;padding:3px 7px;font-size:.8rem}
@media(max-width:650px){.identity{grid-template-columns:1fr 1fr}.grid{grid-template-columns:minmax(0,1fr)}fieldset{padding:0 13px 12px}}
</style>
