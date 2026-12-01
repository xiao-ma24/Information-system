<script setup>
import { computed, onMounted, ref } from "vue";
import M4Fields from "./M4Fields.vue";
import M4ScopeBar from "./M4ScopeBar.vue";
import { masterMaterialTypes } from "./masterMaterialTypes.js";
import { useM4Workspace } from "./useM4Workspace.js";
import "./workflow.css";

const emit = defineEmits(["received"]);
const { scopes, scopeIndex, busy, message, error, api, run, can, loadGrants } = useM4Workspace();
const catalogs = ref([]);
const received = ref({});
const descriptions = ref({});
const form = ref({ catalogEntryId: "", category: "MASTER_FIRST", sourceApplicationNo: "", candidateId: "",
  retestConfirmedAt: "", materialVersion: 1, materialRef: "" });

const fields = computed(() => [
  { key: "catalogEntryId", label: "现行招生目录", emptyLabel: "选择目录", options: catalogs.value.map((item) =>
    [item.catalog_entry_id, item.major_name + " · 版本 " + item.version_no]) },
  { key: "category", label: "选拔类别", options: [["MASTER_FIRST", "一志愿"], ["MASTER_EXEMPT", "推免"], ["MASTER_TRANSFER", "调剂"]] },
  { key: "sourceApplicationNo", label: "来源志愿编号", maxlength: 64 },
  { key: "candidateId", label: "来源考生标识", maxlength: 32 },
  ...(form.value.category === "MASTER_FIRST" ? [] :
    [{ key: "retestConfirmedAt", label: "复试确认时间", type: "datetime-local", required: false }]),
  { key: "materialVersion", label: "资格材料版本", type: "number", min: 1 },
  { key: "materialRef", label: "来源名单与资格材料索引", maxlength: 255 },
]);
function reload() {
  return run(async () => {
    catalogs.value = [];
    form.value.catalogEntryId = "";
    if (await loadGrants("MASTER_RECEIVE")) {
      catalogs.value = await api("/published-catalog", { params: { level: "MASTER" } });
    }
  });
}
function receive() {
  return run(async () => {
    const info = { ...form.value, retestConfirmedAt: form.value.category === "MASTER_FIRST" ? null : form.value.retestConfirmedAt || null };
    const submittedMaterials = masterMaterialTypes.filter(([type]) => received.value[type])
      .map(([type]) => ({ type, description: descriptions.value[type] || null }));
    if (submittedMaterials.length) info.submittedMaterials = submittedMaterials;
    await api("/master/applications/import", { method: "POST", json: info });
    received.value = {};
    descriptions.value = {};
    message.value = "已接收复试名单记录及材料版本。";
    emit("received");
  });
}
onMounted(reload);
</script>

<template>
  <section class="m4-workspace">
    <M4ScopeBar v-model="scopeIndex" :scopes :busy :message :error @refresh="reload" />
    <form v-if="can('MASTER_RECEIVE')" class="m4-form" @submit.prevent="receive">
      <M4Fields v-model="form" :fields :disabled="busy" />
      <fieldset class="m4-span m4-form">
        <legend>考生提交材料</legend>
        <div class="m4-material-check" v-for="[type, label] in masterMaterialTypes" :key="type">
          <label><input v-model="received[type]" type="checkbox" :disabled="busy" />已收到{{ label }}</label>
          <label v-if="received[type]">{{ label }}摘要（选填）
            <input v-model.trim="descriptions[type]" maxlength="255" :disabled="busy" />
          </label>
        </div>
      </fieldset>
      <button type="submit" class="action-button action-button--primary" :disabled="busy || !catalogs.length">接收名单或补正材料</button>
    </form>
  </section>
</template>
