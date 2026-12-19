export function comparisonIds(raw) {
  return [...new Set(String(raw || '').split(',').filter(id => /^[1-9]\d*$/.test(id))
    .map(Number).filter(id => Number.isSafeInteger(id) && id !== 9999))].slice(0, 3)
}

export function comparisonBudget(value) {
  if (value === '' || value == null) return null
  return /^\d{1,8}(\.\d{1,2})?$/.test(String(value)) && Number(value) > 0 ? Number(value) : NaN
}

export function priceGap(offers) {
  const prices = offers.filter(item => item.price != null && Number.isFinite(Number(item.price)))
    .map(item => Math.round(Number(item.price) * 100))
  return prices.length < 2 ? null : ((Math.max(...prices) - Math.min(...prices)) / 100).toFixed(2)
}
