import test from 'node:test';
import assert from 'node:assert/strict';
import {
  canDecide,
  editable,
  parseDates,
  hasActiveJobApplication,
  jobApplicationLabel,
  caseStatuses,
} from '../src/modules/m3/api.js';

test('同岗拒绝或撤销后可重申，历史记录不掩盖新的待审批或聘任', () => {
  const old = ['REJECTED', 'WITHDRAWN'].map((status) => ({
    record: { jobId: 'job', status },
  }));
  assert.equal(hasActiveJobApplication(old, 'job'), false);
  assert.equal(jobApplicationLabel(old, 'job'), '再次申请');
  assert.equal(jobApplicationLabel(old, 'other'), '申请岗位');
  const pending = [...old, { record: { jobId: 'job', status: 'APPLIED' } }];
  assert.equal(hasActiveJobApplication(pending, 'job'), true);
  assert.equal(jobApplicationLabel(pending, 'job'), '申请待审批');
  const hired = [...old, { record: { jobId: 'job', status: 'HIRED' } }];
  assert.equal(hasActiveJobApplication(hired, 'job'), true);
  assert.equal(jobApplicationLabel(hired, 'job'), '已聘任');
  assert.equal('WITHDRAWN' in caseStatuses, false);
});

test('导师只处理待导师意见的国奖，不能进入个人评优或管理节点', () => {
  assert.equal(
    canDecide({ category: 'SCHOLARSHIP', status: 'WAIT_TEACHER' }, 'TEACHER'),
    true,
  );
  assert.equal(
    canDecide({ category: 'HONOR', status: 'WAIT_TEACHER' }, 'TEACHER'),
    false,
  );
  assert.equal(
    canDecide({ category: 'SCHOLARSHIP', status: 'WAIT_UNIT' }, 'TEACHER'),
    false,
  );
  assert.equal(
    canDecide({ category: 'SCHOLARSHIP', status: 'WAIT_TEACHER' }, 'ADMIN'),
    false,
  );
  assert.equal(
    canDecide({ category: 'SCHOLARSHIP', status: 'WAIT_UNIT' }, 'STUDENT'),
    false,
  );
});
test('仅草稿和退回申请允许本人编辑，公示与结果不开放编辑', () => {
  for (const status of ['DRAFT', 'RETURNED'])
    assert.equal(editable({ status }), true);
  for (const status of [
    'WAIT_TEACHER',
    'WAIT_UNIT',
    'UNIT_PUBLICITY',
    'CONFIRMED',
    'REJECTED',
  ])
    assert.equal(editable({ status }), false);
});
test('公示日历输入允许中英文分隔、去重，拒绝不存在的日期', () => {
  assert.deepEqual(parseDates('2026-10-01，2026-10-02 2026-10-01'), [
    '2026-10-01',
    '2026-10-02',
  ]);
  assert.deepEqual(parseDates(''), []);
  assert.throws(() => parseDates('2026-02-30'), /YYYY-MM-DD/);
  assert.throws(() => parseDates('下周一'), /YYYY-MM-DD/);
});
