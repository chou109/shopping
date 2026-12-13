import test from 'node:test'
import assert from 'node:assert/strict'

import { draftKey, filterSessions, CustomerMessageDataError, readCustomerMessageList } from '../src/utils/customerMessageData.mjs'

test('reads successful session and message lists', () => {
  const rows = [{ sessionId: 'CS_2' }]
  assert.equal(readCustomerMessageList({ code: 200, data: rows }, '会话列表'), rows)
})

test('rejects failed or malformed session and message responses', () => {
  assert.throws(() => readCustomerMessageList({ code: 403, msg: '无权访问会话' }, '会话列表'), /无权访问会话/)
  assert.throws(() => readCustomerMessageList({ code: 200, data: {} }), CustomerMessageDataError)
})

test('filters the platform inbox by request state and user, session or last message', () => {
  const a = { sessionId: 'CS_2', handoff: { state: 'pending' }, userName: 'Buyer', lastMessage: '补货' }
  const b = { sessionId: 'CS_3', handoff: { state: 'resolved' }, userName: 'user' }
  for (const term of [' buyer ', '补货', 'cs_2']) {
    assert.deepEqual(filterSessions([a, b], 'pending', term), [a])
    assert.deepEqual(filterSessions([a, b], 'resolved', term), [])
  }
  assert.deepEqual(filterSessions([a, b], '', ''), [a, b])
})

test('keeps drafts separate across users and reopened requests in the same session', () => {
  const key = (sessionId, requestId) => draftKey({ sessionId, handoff: { requestId } })
  assert.notEqual(key('CS_1', 2), key('CS_2', 2))
  assert.notEqual(key('CS_1', 2), key('CS_1', 3))
  assert.equal(key('CS_1', 2), key('CS_1', 2))
  assert.equal(draftKey(null), '')
})
