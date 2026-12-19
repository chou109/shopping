import test from 'node:test'
import assert from 'node:assert/strict'
import { comparisonIds, comparisonBudget, priceGap } from './productComparison.mjs'

test('only keep up to three unique regular product ids in selection order', () => {
  assert.deepEqual(comparisonIds('7,0,7,1.1,-3,,9999,8,1,9007199254740995'), [7, 8, 1])
  assert.deepEqual(comparisonIds('3,4,5,6'), [3, 4, 5])
  assert.deepEqual(comparisonIds(null), [])
})

test('a blank budget means unlimited and invalid limits are blocked', () => {
  assert.equal(comparisonBudget(''), null)
  assert.equal(comparisonBudget('560.50'), 560.5)
  for (const raw of ['e5', '0', '-10', '0.001', '100000000']) assert.ok(Number.isNaN(comparisonBudget(raw)))
})

test('compute price gap in cents, never treating missing prices as zero', () => {
  assert.equal(priceGap([{ price: '120.10' }, { price: 122.4 }, { price: null }]), '2.30')
  assert.equal(priceGap([{ price: 11 }, {}]), null)
})
