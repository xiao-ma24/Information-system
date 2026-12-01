import { nextTick } from "vue";

export async function focusM4Target(target, selector) {
  await nextTick();
  const element = selector ? target.value?.querySelector(selector) : target.value;
  element?.focus();
}
