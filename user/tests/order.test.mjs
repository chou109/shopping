import test from 'node:test'
import assert from 'node:assert/strict'
import { getOrderTimeline, orderAmountLabel } from '../src/utils/orderDisplay.mjs'
import { isBlindBoxOrder } from '../src/utils/order.mjs'

test('recognizes blind box orders from the persisted order flag', () => {
  assert.equal(isBlindBoxOrder({ isBlindBox: true, orderDetails: [] }), true)
  assert.equal(isBlindBoxOrder({ isBlindBox: 1, orderDetails: [] }), true)
  assert.equal(isBlindBoxOrder({ isBlindBox: 'true', orderDetails: [] }), true)
})

test('recognizes legacy blind box orders from the reserved product ID', () => {
  assert.equal(isBlindBoxOrder({
    orderDetails: [{ productId: 9999, productName: '盲盒' }]
  }), true)
})

test('does not infer a blind box order from unrelated fields or generic product names', () => {
  assert.equal(isBlindBoxOrder({
    isBlindBox: false,
    remark: '盲盒活动订单',
    attributes: '{"isBlindBox":true}',
    orderDetails: [{ productId: 1234, productName: '【盲盒】主题收纳盒' }]
  }), false)
})

test('returns false for missing or malformed order details', () => {
  assert.equal(isBlindBoxOrder(null), false)
  assert.equal(isBlindBoxOrder({ orderDetails: null }), false)
  assert.equal(isBlindBoxOrder({ orderDetails: [{ productName: null }] }), false)
})

test('unpaid and cancelled orders do not claim that a payment was made', () => {
  assert.equal(orderAmountLabel({ status: 10 }), '应付')
  assert.equal(orderAmountLabel({ status: 60 }), '订单金额')
  const cancelled = getOrderTimeline({ status: 60 })
  assert.deepEqual(cancelled.map(step => step.label), ['下单', '取消'])
  assert.ok(cancelled.every(step => step.done))
})

test('fulfilment pauses for a return and resumes after rejection', () => {
  const order = { status: 30, refund: { refundStatus: 1, platformRequestedAt: '2026-12-02' } }
  const pending = getOrderTimeline(order)
  assert.deepEqual(pending.map(step => step.label), ['下单', '付款', '发货', '售后', '平台介入'])
  assert.ok(pending.every(step => step.done))
  order.refund.refundStatus = 4
  assert.deepEqual(getOrderTimeline(order).map(step => step.done), [true, true, true, false, false])
  assert.ok(getOrderTimeline({ status: 50 }).every(step => step.done))
})

test('a refund and a cancellation share a status code but not the same timeline', () => {
  const order = { status: 60, paymentTime: '2026-12-01', refundTime: '2026-12-02', refund: { refundStatus: 3 } }
  assert.equal(orderAmountLabel(order), '原实付')
  assert.deepEqual(getOrderTimeline(order).map(step => step.label), ['下单', '付款', '售后', '退款'])
  const returned = getOrderTimeline({ ...order, shipTime: '2026-12-01' })
  assert.equal(returned[2].label, '发货')
  assert.equal(returned.at(-1).time, order.refundTime)
})
