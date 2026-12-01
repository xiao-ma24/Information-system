const ALLOWED_TEXT_RE = /^[\u4e00-\u9fa5a-zA-Z0-9\s，。、；：！？（）【】“”‘’,.!?:;()\-/+·]+$/
const EFFECTIVE_LETTER_RE = /[\u4e00-\u9fa5a-zA-Z]/g

/**
 * 规则 A：允许中英文文字、常用标点与少量数字（如“2号机位示波器故障”），
 * 禁止纯数字、纯符号、表情及非法特殊字符，且至少包含 2 个有效文字。
 */
export function validateDescriptiveText(
  value: string | null | undefined,
  label: string,
  required = true,
): string | null {
  const text = (value ?? '').trim()
  if (!text) {
    return required ? `请填写${label}` : null
  }
  if (!ALLOWED_TEXT_RE.test(text)) {
    return `${label}仅支持中英文文字、常用标点及少量数字，不能包含非法特殊符号或表情`
  }
  const letters = text.match(EFFECTIVE_LETTER_RE)
  if (!letters || letters.length < 2) {
    return `${label}不能为纯数字或纯符号，请填写具体的文字说明`
  }
  return null
}
