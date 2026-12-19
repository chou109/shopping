import assert from 'node:assert/strict'
import test from 'node:test'
import { appendReply } from '../../../ui/supportReply.mjs'

test('reply assistance preserves typed drafts verbatim and counts the newline', () => {
  assert.equal(appendReply('手写内容 ', '请稍等'), '手写内容 \n请稍等')
  assert.equal(appendReply('', '请稍等'), '请稍等')
  assert.equal(appendReply('a'.repeat(498), 'b').length, 500)
  assert.equal(appendReply('a'.repeat(499), 'b'), '')
  assert.equal(appendReply('手写内容', null), '')
})
