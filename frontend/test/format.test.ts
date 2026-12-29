import assert from 'node:assert/strict'
import { test } from 'node:test'
import { formatAmount, monthRange, periodName, shiftPeriod, total } from '../src/format.ts'

test('amounts use Indian digit groups', () => {
  assert.equal(formatAmount(125000.5), '₹1,25,000.50')
})

test('totals are exact', () => {
  assert.equal(total([{ amount: 0.1 }, { amount: 0.2 }]), 0.3)
})

test('a month ends on its real last day', () => {
  assert.deepEqual(monthRange('2028-02'), { from: '2028-02-01', to: '2028-02-29' })
  assert.deepEqual(monthRange(''), { from: '', to: '' })
})

test('moving between periods never skips a short month', () => {
  assert.equal(shiftPeriod('MONTH', '2026-01-31', 1), '2026-02-01')
  assert.equal(shiftPeriod('DAY', '2026-12-31', 1), '2027-01-01')
  assert.equal(shiftPeriod('QUARTER', '2026-11-15', -1), '2026-08-01')
})

test('quarters start in January', () => {
  assert.equal(periodName('QUARTER', '2026-03-31'), 'Q1 2026 (Jan–Mar)')
  assert.equal(periodName('QUARTER', '2026-10-01'), 'Q4 2026 (Oct–Dec)')
})
