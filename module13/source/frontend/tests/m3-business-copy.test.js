import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import {
  businessText,
  originalTextIfUnchanged,
} from '../src/modules/m3/businessCopy.js';

test('现有 M3 初始化文案的显示值不再包含虚构和测试说明', () => {
  const sources = [
    '../../backend/database/m3/002-m3-test-data.sql',
    '../../backend/database/m3/003-m3-test-job-teachers.sql',
  ];
  const descriptions = sources.flatMap((path) =>
    [...readFileSync(new URL(path, import.meta.url), 'utf8').matchAll(/'([^']*)'/g)]
      .map((match) => match[1])
      .filter((value) => /虚构|测试/.test(value)),
  );
  assert.ok(descriptions.length > 15);
  for (const description of descriptions) {
    const displayed = businessText(description);
    assert.ok(displayed.length > 0);
    assert.doesNotMatch(displayed, /虚构|测试|用于验证/);
  }
  assert.equal(
    businessText('TEST-REAPPLY-WITHDRAW：虚构流程验证，原申请被拒绝后重新申请，本次申请随后由本人撤销。'),
    '原申请被拒绝后重新申请，本次申请随后由本人撤销。',
  );
});

test('清理说明保留待核实、授权和付款边界，不生成获奖结论', () => {
  assert.equal(
    businessText('虚构待核资格，未知金额留空，不允许交接。'),
    '待核资格，未知金额留空，不允许交接。',
  );
  assert.equal(
    businessText('仅供测试的500元金额，不代表学校现行标准；未交接、无付款回执。'),
    '未交接、无付款回执。',
  );
  assert.equal(
    businessText('虚构来源结果，仅用于本人查询测试。'),
    '来源结果。',
  );
  assert.match(
    businessText('虚构岗位职责：协助整理研究资料。李华负责岗位，不要求申请人是其指导学生。'),
    /李华负责岗位，不要求申请人是其指导学生/,
  );
});

test('普通业务文字、来源编号和非字符串值保持原样', () => {
  for (const value of [
    '具体名额、兼得规则及金额标准待核实，不启用国奖评审流程。',
    '软件测试岗位', 'TEST-M3-OTHER-RESULT', 'TEST-2026', 'CONFIRMED',
    null, undefined, 500, false,
  ]) assert.equal(businessText(value), value);
});

test('表单显示清理后的说明，未编辑时保存原值，编辑后保存用户输入', () => {
  const original = '虚构待核资格，未知金额留空，不允许交接。';
  const shown = businessText(original);
  assert.equal(originalTextIfUnchanged(shown, original), original);
  assert.equal(originalTextIfUnchanged('资格已核实，按通知办理。', original), '资格已核实，按通知办理。');
  assert.equal(originalTextIfUnchanged('', original), '');
  assert.equal(originalTextIfUnchanged('新增申请', undefined), '新增申请');
});
