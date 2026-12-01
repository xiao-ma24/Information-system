import { computed, ref } from "vue";
import { session } from "../../auth/session.js";
import { request } from "../../api/request.js";

export function useM4Workspace() {
  const scopes = computed(() => (session.user?.managementScopes ?? []).filter((item) => item.module === "M4"));
  const scopeIndex = ref(0);
  const scope = computed(() => scopes.value[scopeIndex.value]);
  const busy = ref(false);
  const message = ref("");
  const error = ref("");
  const grants = ref(new Set());

  async function run(action) {
    if (busy.value || !scope.value) return;
    busy.value = true;
    error.value = "";
    message.value = "";
    try {
      await action();
    } catch (problem) {
      error.value = problem.message;
    } finally {
      busy.value = false;
    }
  }

  function api(path, { params, ...options } = {}) {
    const { unitId, batchId } = scope.value;
    return request("/api/m4" + path + "?" + new URLSearchParams({ unitId, batchId, ...params }), options);
  }

  const can = (operation) => grants.value.has(operation);

  async function loadGrants(required) {
    grants.value = new Set();
    grants.value = new Set(await api("/operation-grants"));
    if (required && !can(required)) {
      error.value = "当前账号无此业务环节的办理权限。";
      return false;
    }
    return true;
  }

  return { scopes, scopeIndex, scope, busy, message, error, run, api, can, loadGrants };
}
