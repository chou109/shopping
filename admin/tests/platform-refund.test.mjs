import test from 'node:test'
import assert from 'node:assert/strict'
import { pending, fetchReview } from '../src/utils/platformRefund.mjs'

const item = { orderNo: 'O1', refundNo: 'R1', refundStatus: 2 }
const getOrder = async () => ({ data: { orderNo: 'O1' } })

test('uses the latest platform decision and corrected return shipment when opening a stale list entry', async () => {
  for (const status of [2, 3, 5]) {
    const current = { ...item, refundStatus: status, returnTrackingNo: 'corrected' }
    const result = await fetchReview(item, getOrder, async params => {
      assert.deepEqual(params, { orderNo: 'O1' })
      return { rows: [{ ...item, refundNo: 'R0' }, current] }
    })
    assert.equal(pending(result.refund), status === 2)
    assert.equal(result.refund.returnTrackingNo, 'corrected')
  }
})

test('cannot review missing or mismatched records', async () => {
  await assert.rejects(fetchReview(item, getOrder, async () => ({ rows: [] })))
  await assert.rejects(fetchReview(item, getOrder, async () => ({ rows: [{ ...item, orderNo: 'O2' }] })))
})
