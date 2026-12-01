import test from 'node:test';
import assert from 'node:assert/strict';
import { teacherRequests } from '../src/modules/m3/inbox.js';

test('待办列待导师国奖和本人负责的三类岗位申请，排除无权审批和已处理记录', () => {
  const requests = teacherRequests(
    [
      { id: 'draft', category: 'SCHOLARSHIP', status: 'DRAFT' },
      { id: 'returned', category: 'SCHOLARSHIP', status: 'RETURNED' },
      { id: 'handled', category: 'SCHOLARSHIP', status: 'WAIT_UNIT' },
      { id: 'honor', category: 'HONOR', status: 'WAIT_TEACHER' },
      {
        id: 'pending',
        studentId: 'student-a',
        category: 'SCHOLARSHIP',
        status: 'WAIT_TEACHER',
        period: '2026',
      },
    ],
    [
      {
        record: { id: 'hired', status: 'HIRED' },
        job: { kind: 'RESEARCH' },
        canApprove: false,
      },
      {
        record: { id: 'other-teacher', status: 'APPLIED' },
        job: { kind: 'TEACHING' },
        canApprove: false,
      },
      {
        record: { id: 'rejected', status: 'REJECTED' },
        job: { kind: 'ADMIN' },
        canApprove: false,
      },
      {
        record: { id: 'withdrawn', status: 'WITHDRAWN' },
        job: { kind: 'TEACHING' },
        canApprove: false,
      },
      {
        record: { id: 'teaching', status: 'APPLIED' },
        job: { kind: 'TEACHING' },
        studentName: '甲同学',
        canApprove: true,
      },
      {
        record: { id: 'admin-job', status: 'APPLIED' },
        job: { kind: 'ADMIN' },
        studentName: '甲同学',
        canApprove: true,
      },
      {
        record: {
          id: 'job-request',
          studentId: 'student-b',
          status: 'APPLIED',
        },
        job: { kind: 'RESEARCH', title: '助研岗位' },
        studentName: '乙同学',
        canApprove: true,
      },
    ],
    [{ studentId: 'student-a', studentName: '甲同学' }],
  );
  assert.deepEqual(
    requests.map((r) => [r.id, r.service, r.studentName]),
    [
      ['pending', 'scholarship', '甲同学'],
      ['teaching', 'assistantships', '甲同学'],
      ['admin-job', 'assistantships', '甲同学'],
      ['job-request', 'assistantships', '乙同学'],
    ],
  );
  assert.equal(new Set(requests.map((r) => r.key)).size, 4);
  assert.deepEqual(
    requests.slice(1).map((r) => r.title),
    ['助教岗位 · 待审批', '助管岗位 · 待审批', '助研岗位 · 待审批'],
  );
});

test('提交、办理和退回重提时，待办随最新服务端状态更新', () => {
  const record = {
    id: 'a',
    studentId: 's',
    category: 'SCHOLARSHIP',
    period: '2026',
  };
  const read = (status) => teacherRequests([{ ...record, status }], []);
  assert.equal(read('DRAFT').length, 0);
  assert.equal(read('WAIT_TEACHER').length, 1);
  assert.equal(read('WAIT_UNIT').length, 0);
  assert.equal(read('RETURNED').length, 0);
  assert.equal(read('WAIT_TEACHER').length, 1);
  assert.equal(read('WAIT_TEACHER')[0].studentName, 's');
});
