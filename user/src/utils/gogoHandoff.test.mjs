import test from 'node:test'
import assert from 'node:assert/strict'
import { createGogoHandoffContext, formatGogoHandoffDraft, getGogoHandoffReplyStatus } from './gogoHandoff.mjs'

test('creates human handoff context from the latest completed user turn', () => {
  const context = createGogoHandoffContext([
    { type: 'user', content: '旧问题' }, { type: 'ai', content: '旧答复' },
    { type: 'user', content: '怎么申请退款？', productName: '示例商品' },
    { type: 'ai', content: '请到订单页提交售后申请。', sources: [{ title: '售后政策' }, { title: '退款流程' }] }
  ])
  assert.deepEqual(context, {
    productName: '示例商品',
    question: '怎么申请退款？',
    answer: '请到订单页提交售后申请。',
    sources: ['售后政策', '退款流程']
  })
  const draft = formatGogoHandoffDraft(context)
  assert.match(draft, /咨询商品：示例商品/)
  assert.match(draft, /我的问题：怎么申请退款？/)
  assert.match(draft, /逛逛答复：请到订单页提交售后申请。/)
  assert.match(draft, /参考资料：售后政策、退款流程/)
})

test('handoff from an older response uses the question from that same turn', () => {
  const selected = { type: 'ai', content: '旧答复' }
  const context = createGogoHandoffContext([
    { type: 'user', content: '旧问题' }, selected,
    { type: 'user', content: '新问题' }, { type: 'ai', content: '新答复' }
  ], selected)
  assert.equal(context.question, '旧问题')
  assert.equal(context.answer, '旧答复')
})

test('keeps the question available for human support when the model has not answered', () => {
  assert.equal(createGogoHandoffContext([]), null)
  const context = createGogoHandoffContext([{ type: 'user', content: '还有现货吗？' }])
  const uncompleted = formatGogoHandoffDraft(context)
  assert.match(uncompleted, /我的问题：还有现货吗？/)
  assert.doesNotMatch(uncompleted, /逛逛答复：/)
})

test('interrupted handoffs exclude partial answers and later turns', () => {
  const failed = { type: 'ai', content: '不完整答复', interrupted: true }
  const turns = [
    { type: 'user', content: '原问题' }, failed,
    { type: 'user', content: '后续问题' }, { type: 'ai', content: '后续答复' }
  ]
  for (const message of [failed, { type: 'ai', content: '', interrupted: true }]) {
    turns[1] = message
    const draft = formatGogoHandoffDraft(createGogoHandoffContext(turns, message))
    assert.match(draft, /我的问题：原问题/)
    assert.doesNotMatch(draft, /不完整|后续|逛逛答复/)
  }
})

test('bounds user-submitted handoff drafts to the message limit', () => {
  const draft = formatGogoHandoffDraft({ question: '问题'.repeat(400), answer: '答复'.repeat(1200), sources: ['政策'] })
  assert.equal(draft.length, 500)
  assert.ok(draft.startsWith('逛逛转人工咨询'))
})

test('recognizes pending and replied human handoffs from the message history', () => {
  const messages = [
    { id: 10, senderType: 1, content: '较早的问题' },
    { id: 11, senderType: 2, content: '较早的回复' },
    { id: 12, senderType: 1, content: '逛逛转人工咨询\n我的问题：问题摘要' },
    { id: 13, senderType: 2, content: '客服已查看' }
  ]
  assert.equal(getGogoHandoffReplyStatus(messages), 'replied')
  assert.equal(getGogoHandoffReplyStatus(messages.slice(0, 3)), 'waiting')
  assert.equal(getGogoHandoffReplyStatus(messages.slice(0, 2)), '')
  assert.equal(getGogoHandoffReplyStatus(null), '')
})
