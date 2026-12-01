import { afterEach, mock, test } from 'node:test';
import assert from 'node:assert/strict';
import { applyForSupervisor, supervisorResumeUrl } from '../src/modules/m1/supervisors.js';

afterEach(() => mock.restoreAll());

test('supervisor application sends the original resume as multipart with current CSRF', async () => {
  const file = new File(['%PDF-1.4\nresume'], '个人简历.pdf', { type: 'application/pdf' });
  const fetch = mock.method(globalThis, 'fetch', async (path) => new Response(JSON.stringify({
    code: 'OK', message: '成功', data: path === '/api/auth/csrf'
      ? { headerName: 'X-CSRF-TOKEN', token: 'current-token' } : { applicationId: 'one' },
  }), { headers: { 'Content-Type': 'application/json' } }));
  assert.deepEqual(await applyForSupervisor('E202600001', file), { applicationId: 'one' });
  const [path, options] = fetch.mock.calls[1].arguments;
  assert.equal(path, '/api/m1/supervisors/applications');
  assert.equal(options.body.get('teacherId'), 'E202600001');
  assert.equal(options.body.get('resume').name, file.name);
  assert.equal(await options.body.get('resume').text(), await file.text());
  assert.equal(options.body.has('message'), false);
  assert.equal(options.headers.has('Content-Type'), false);
  assert.equal(options.headers.get('X-CSRF-TOKEN'), 'current-token');
  assert.equal(options.credentials, 'same-origin');
  assert.equal(supervisorResumeUrl('one'), '/api/m1/supervisors/applications/one/resume');
});
