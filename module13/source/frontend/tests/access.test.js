import { test } from 'node:test';
import assert from 'node:assert/strict';
import { canVisit, visibleNavigation, safeReturnPath } from '../src/auth/access.js';

const navigation = [{ name: 'home' }, { name: 'awards', services: [{ id: 'scholarship' }, { id: 'honors' }] },
  { name: 'admission', services: [{ id: 'registration' }] }];
const teacher = { role: 'TEACHER', menus: [{ name: 'home', services: [] }, { name: 'awards', services: ['scholarship'] }] };

test('only server-granted menus and services are visible', () => {
  assert.deepEqual(visibleNavigation(navigation, teacher).map(m => [m.name, m.services?.map(s => s.id)]),
    [['home', undefined], ['awards', ['scholarship']]]);
  assert.deepEqual(visibleNavigation(navigation, null), []);
});
test('role-specific labels keep the service identity and authorization unchanged', () => {
  const menus = [{ name: 'training', services: ['supervisor'] }];
  const source = [{ name: 'training', services: [{ id: 'supervisor', label: '导师信息', roleLabels: { TEACHER: '学生指导' } }] }];
  assert.equal(visibleNavigation(source, { role: 'TEACHER', menus })[0].services[0].label, '学生指导');
  assert.equal(visibleNavigation(source, { role: 'STUDENT', menus })[0].services[0].label, '导师信息');
  assert.equal(source[0].services[0].label, '导师信息');
  assert.equal(canVisit(source, { role: 'TEACHER', menus }, { name: 'training', params: { service: 'supervisor' } }), true);
});
test('typing a known unauthorized module or service is denied', () => {
  assert.equal(canVisit(navigation, teacher, { name: 'admission', params: {} }), false);
  assert.equal(canVisit(navigation, teacher, { name: 'awards', params: { service: 'honors' } }), false);
  assert.equal(canVisit(navigation, teacher, { name: 'awards', params: { service: 'scholarship' } }), true);
});
test('unknown addresses retain the normal not-found flow', () => {
  assert.equal(canVisit(navigation, teacher, { name: 'awards', params: { service: 'missing' } }), true);
  assert.equal(canVisit(navigation, teacher, { name: 'not-found' }), true);
});
test('login return address cannot redirect outside this app or back to login', () => {
  for (const value of ['https://evil.invalid', '//evil.invalid', '/\\evil.invalid', '/login?redirect=/login', '/\nevil', null])
    assert.equal(safeReturnPath(value), '/');
  assert.equal(safeReturnPath('/training/plan?tab=status'), '/training/plan?tab=status');
});
