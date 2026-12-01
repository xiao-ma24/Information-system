import test from 'node:test';
import assert from 'node:assert/strict';
import { courseLines, completion } from '../src/modules/m1/progress.js';

test('current completion distinguishes missing and unknown requirements', () => {
  assert.deepEqual(completion([{status:'SATISFIED'}, {status:'MISSING'}, {status:'FAILED'}, {status:'UNKNOWN'}]),
    {completed:1, missing:2, unknown:1, status:'UNKNOWN'});
  assert.equal(completion([{status:'SATISFIED'}]).status, 'COMPLETE');
  assert.equal(completion([{status:'FAILED'}]).status, 'INCOMPLETE');
  assert.equal(completion([]).status, 'UNKNOWN');
});

test('course entry accepts decimal-free source conclusions with Chinese separators and blank lines', () => {
  assert.deepEqual(courseLines(' C01 PASSED\n\nC02，FAILED\r\n C03,PENDING '), [
    { code: 'C01', result: 'PASSED' }, { code: 'C02', result: 'FAILED' }, { code: 'C03', result: 'PENDING' },
  ]);
  assert.deepEqual(courseLines(' \n'), []);
});
test('ambiguous grades and extra pasted fields are rejected before registration', () => {
  for (const text of ['C01 80', 'C01', 'C01 PASSED 3', 'C01 pass']) assert.throws(() => courseLines(text));
});
