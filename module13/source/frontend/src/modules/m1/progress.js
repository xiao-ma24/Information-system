import { request } from '../../api/request.js';
export const progressBase = '/api/m1/progress';
export const progressEvents = { COLLECT: '汇集培养记录', RECHECK: '重新汇集复核', PUBLISH: '发布核对结果', SEND_DEGREE: '摘要送达学位管理', CORRECTION_CREATE: '保存补正草稿', UPLOAD: '上传补正证明', SUBMIT: '提交补正复核', WITHDRAW: '撤回补正', GUIDE: '导师指导', ACCEPT: '接收补正材料', RETURN: '退回重新补正' };
export const progressLabels = { DRAFT: '待逐项核对', WITHDRAWN: '已撤回', COMPLETE: '已覆盖项目满足要求', INCOMPLETE: '存在缺项', UNKNOWN: '待核实', STALE: '来源已更新 · 需复核', SATISFIED: '已满足', MISSING: '缺项', FAILED: '未通过', SUBMITTED: '待复核', ACCEPTED: '材料已接收', RETURNED: '请重新补正' };
export const progressStudents = () => request(`${progressBase}/students`);
export const progressOverview = id => request(`${progressBase}/students/${encodeURIComponent(id)}`);
export const progressDetail = id => request(`${progressBase}/checks/${encodeURIComponent(id)}`);
export const progressSummary = id => request(`${progressBase}/checks/${encodeURIComponent(id)}/summary`);
export const progressPost = (path, json) => request(`${progressBase}${path}`, { method: 'POST', json });
export const progressUpload = (check, correction, file) => { const body = new FormData(); body.append('file', file); return request(`${progressBase}/checks/${check}/corrections/${correction}/materials`, { method: 'POST', body }); };
export function completion(items) {
  const completed = items.filter(i => i.status === 'SATISFIED').length;
  const unknown = items.filter(i => i.status === 'UNKNOWN').length;
  return { completed, unknown, missing: items.length - completed - unknown,
    status: items.length && completed === items.length ? 'COMPLETE' : unknown || !items.length ? 'UNKNOWN' : 'INCOMPLETE' };
}
export function courseLines(text) {
  return text.split(/\r?\n/).map(s => s.trim()).filter(Boolean).map(line => {
    const [code, result, ...extra] = line.split(/[,，\s]+/);
    if (!code || !['PASSED', 'FAILED', 'PENDING'].includes(result) || extra.length) throw new Error('每行填写：课程代码 PASSED（通过）、FAILED（未通过）或 PENDING（待定）');
    return { code, result };
  });
}
