import test from 'node:test'
import assert from 'node:assert/strict'
import { createSubmissionGuard } from '../../ui/duplicate-submission.mjs'

test('rapid enable, disable and ranking changes are distinct submissions', t => {
  t.mock.timers.enable({ apis: ['setTimeout'] })
  const duplicate = createSubmissionGuard()
  const change = { url: '/knowledge/1/status', method: 'put', params: { enabled: 0 } }
  assert.equal(duplicate(change), false)
  assert.equal(duplicate({ ...change, method: 'get' }), false)
  assert.equal(duplicate(change), true)
  assert.equal(duplicate({ ...change, params: { enabled: 1 } }), false)
  assert.equal(duplicate(change), false)
  assert.equal(duplicate({ ...change, method: 'post' }), false)
  assert.equal(duplicate({ ...change, params: { rank: 1 } }), false)
  assert.equal(duplicate({ ...change, params: { rank: 2 } }), false)
  assert.equal(duplicate({ ...change, data: { status: 1 } }), false)
  assert.equal(duplicate({ ...change, data: { status: 2 } }), false)
  t.mock.timers.tick(999)
  assert.equal(duplicate({ ...change, data: { status: 2 } }), true)
  t.mock.timers.tick(1)
  assert.equal(duplicate({ ...change, data: { status: 2 } }), false)
})

test('uploads are not reduced to an empty JSON object', () => {
  const duplicate = createSubmissionGuard()
  const upload = { url: '/upload', method: 'post', data: new FormData() }
  assert.equal(duplicate(upload), false)
  assert.equal(duplicate(upload), false)
})
