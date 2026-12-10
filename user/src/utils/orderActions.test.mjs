import test from 'node:test'
import assert from 'node:assert/strict'

import { getOrderActions } from './orderActions.mjs'

const actionIds = order => getOrderActions(order).map(action => action.id)

test('keeps the allowed action set aligned with each persisted order state', () => {
  assert.deepEqual(actionIds({ status: 10 }), ['cancel', 'pay', 'delete', 'detail'])
  assert.deepEqual(actionIds({ status: 20, paymentType: 4 }), ['detail', 'refund'])
  assert.deepEqual(actionIds({ status: 30 }), ['confirm-receipt', 'logistics', 'detail'])
  assert.deepEqual(actionIds({ status: 40 }), ['review', 'detail'])
  assert.deepEqual(actionIds({ status: 50 }), ['detail', 'delete'])
  assert.deepEqual(actionIds({ status: 60 }), ['delete', 'detail'])
  assert.deepEqual(actionIds({ status: 999 }), ['detail'])
  assert.deepEqual(actionIds({ status: '10' }), ['detail'])
})

test('prevents refund actions for blind-box orders and labels their payment action', () => {
  const blindBoxOrder = {
    status: 20,
    isBlindBox: true,
    orderDetails: [{ productName: '【盲盒】神秘奖品' }]
  }
  const pendingPayment = getOrderActions({ ...blindBoxOrder, status: 10 })

  assert.deepEqual(actionIds(blindBoxOrder), ['detail', 'blind-box-refund-not-allowed'])
  assert.equal(pendingPayment.find(action => action.id === 'pay').label, '继续付款')
})

test('blocks receipt and review while the buyer is waiting for an after-sales decision', () => {
  assert.deepEqual(actionIds({ status: 30, paymentType: 4, refund: { refundStatus: 1 } }), ['logistics', 'detail', 'request-platform'])
  assert.deepEqual(actionIds({ status: 40, paymentType: 4, refund: { refundStatus: 2, platformRequestedAt: 'date' } }), ['detail'])
  assert.deepEqual(actionIds({ status: 30, paymentType: 4 }), ['confirm-receipt', 'logistics', 'detail', 'refund'])
  assert.deepEqual(actionIds({ status: 20, paymentType: 4, refund: { refundStatus: 5 } }), ['detail', 'request-platform'])
})
