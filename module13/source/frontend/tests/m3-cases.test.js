import test from 'node:test';
import assert from 'node:assert/strict';
import {
  allowedCaseModules,
  caseItem,
  caseStage,
  caseAction,
  filterCases,
} from '../src/modules/m3/cases.js';
import {
  awardMenuServices,
  isServiceActive,
} from '../src/modules/m3/navigation.js';
import { visibleNavigation, canVisit } from '../src/auth/access.js';
import services from '../src/modules/m3/services.js';

test('奖助下拉菜单合并三类入口，详情和分类页面持续选中综合办理', () => {
  const menu = awardMenuServices(services);
  assert.deepEqual(
    menu.map((item) => item.label),
    ['奖助与评优综合办理', '三助管理', '其他奖学金'],
  );
  assert.deepEqual(menu[0].navigationQuery, { view: 'all' });
  for (const id of ['scholarship', 'stipend', 'honors'])
    assert.equal(isServiceActive(menu[0], id), true);
  assert.equal(isServiceActive(menu[0], 'assistantships'), false);
  assert.equal(isServiceActive(menu[1], 'assistantships'), true);
  assert.equal(services.length, 5);
  assert.equal(services[0].label, '国家奖学金');
});

test('合并入口使用已授权的业务作为路由，教师不因此获得评优或助学金权限', () => {
  const source = [{ name: 'awards', services }];
  const teacher = {
    role: 'TEACHER',
    menus: [{ name: 'awards', services: ['scholarship', 'assistantships'] }],
  };
  const teacherMenu = awardMenuServices(
    visibleNavigation(source, teacher)[0].services,
  );
  assert.deepEqual(
    teacherMenu.map((item) => item.id),
    ['scholarship', 'assistantships'],
  );
  assert.deepEqual(teacherMenu[0].activeServiceIds, ['scholarship']);
  assert.equal(
    canVisit(source, teacher, {
      name: 'awards',
      params: { service: 'honors' },
    }),
    false,
  );
  const grantOnly = awardMenuServices(
    services.filter((item) => item.id === 'stipend'),
  );
  assert.equal(grantOnly[0].id, 'stipend');
  assert.deepEqual(grantOnly[0].activeServiceIds, ['stipend']);
  assert.deepEqual(
    awardMenuServices(
      services.filter((item) => item.id === 'assistantships'),
    ).map((item) => item.id),
    ['assistantships'],
  );
});

const students = [{ studentId: 'student-a', studentName: '甲同学' }];
const scholarship = {
  id: 'same-id',
  studentId: 'student-a',
  project: 'NATIONAL',
  period: '2026',
  ruleRef: '通知一',
  status: 'WAIT_TEACHER',
};
const grant = {
  id: 'same-id',
  studentId: 'student-a',
  period: '2026秋季',
  eligibility: 'ELIGIBLE',
  amount: 500,
  revision: 2,
  status: 'DRAFT',
};
const honor = {
  id: 'honor',
  studentId: 'student-b',
  project: 'CADRE',
  period: '2025',
  ruleRef: '通知二',
  status: 'UNIT_PUBLICITY',
};

test('综合工作台只整合服务端授权的三个模块，不把三助混入', () => {
  assert.deepEqual(
    allowedCaseModules({
      menus: [{ name: 'awards', services: ['scholarship', 'assistantships'] }],
    }).map((m) => m.id),
    ['scholarship'],
  );
  assert.deepEqual(
    allowedCaseModules({
      menus: [
        {
          name: 'awards',
          services: [
            'stipend',
            'honors',
            'scholarship',
            'assistantships',
            'other',
          ],
        },
      ],
    }).map((m) => m.id),
    ['scholarship', 'stipend', 'honors'],
  );
  assert.deepEqual(allowedCaseModules(null), []);
});

test('共用事项模型保留业务类别、独立ID、资格金额版本和具体荣誉', () => {
  const award = caseItem('scholarship', scholarship, students, 'TEACHER');
  const aid = caseItem('stipend', grant, students, 'ADMIN');
  const merit = caseItem('honors', honor, students, 'ADMIN');
  assert.notEqual(award.key, aid.key);
  assert.equal(award.moduleLabel, '国家奖学金');
  assert.equal(award.studentName, '甲同学');
  assert.equal(award.title, '国家奖学金');
  assert.equal(aid.moduleLabel, '国家助学金');
  assert.equal(aid.statusLabel, '待核定');
  assert.equal(aid.stage, 'REVIEW');
  assert.match(aid.detail, /符合资格 · ¥500\.00 · 第 2 版/);
  assert.equal(merit.moduleLabel, '个人评优');
  assert.equal(merit.title, '优秀研究生干部');
  assert.equal(merit.studentName, 'student-b');
  assert.equal(merit.stage, 'PUBLICITY');
  const unknown = caseItem('stipend', {
    ...grant,
    amount: null,
    eligibility: 'PENDING',
  });
  assert.match(unknown.detail, /待核实 · 金额待核实/);
});

test('相似流程按通用阶段筛选，助学金待核定仍与申请草稿不同', () => {
  assert.equal(caseStage('scholarship', 'DRAFT'), 'DRAFT');
  assert.equal(caseStage('honors', 'RETURNED'), 'DRAFT');
  assert.equal(caseStage('stipend', 'DRAFT'), 'REVIEW');
  assert.equal(caseStage('scholarship', 'WAIT_CONFIRM'), 'REVIEW');
  assert.equal(caseStage('honors', 'REJECTED'), 'REJECTED');
  assert.equal(caseStage('stipend', 'CONFIRMED'), 'RESULT');
  assert.equal(caseStage('scholarship', 'CONFIRMED'), 'RESULT');
});

test('统一列表可组合按分类、阶段、批次和学生搜索，并保持路由所需业务标识', () => {
  const items = [
    caseItem('scholarship', scholarship, students),
    caseItem('stipend', grant, students),
    caseItem('honors', honor, students),
  ];
  assert.equal(filterCases(items).length, 3);
  assert.deepEqual(
    filterCases(items, { search: '甲同学', stage: 'REVIEW' }).map(
      (i) => i.service,
    ),
    ['scholarship', 'stipend'],
  );
  assert.deepEqual(
    filterCases(items, {
      service: 'stipend',
      period: '2026秋季',
      search: '国家助学金',
    }).map((i) => i.record.id),
    ['same-id'],
  );
  assert.equal(
    filterCases(items, { service: 'scholarship', period: '2025' }).length,
    0,
  );
  assert.equal(
    filterCases(items, { search: ' 优秀研究生干部 ' })[0].service,
    'honors',
  );
  assert.equal(filterCases(items, { search: 'STUDENT-B' }).length, 1);
});

test('共用办理入口保留各角色和业务的下一步，不给学生助学金核定入口', () => {
  assert.equal(
    caseAction('scholarship', scholarship, 'TEACHER'),
    '填写导师意见',
  );
  assert.equal(
    caseAction('honors', { status: 'DRAFT' }, 'STUDENT'),
    '继续填写申请',
  );
  assert.equal(
    caseAction('honors', { status: 'WAIT_UNIT' }, 'ADMIN'),
    '评议／审定',
  );
  assert.equal(
    caseAction('scholarship', { status: 'WAIT_CONFIRM' }, 'ADMIN'),
    '确认来源结果',
  );
  assert.equal(caseAction('stipend', grant, 'ADMIN'), '核验资格与金额');
  assert.equal(caseAction('stipend', grant, 'STUDENT'), '查看核定结果');
});
