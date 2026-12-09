const DASHBOARD_ACTION_ROUTES = Object.freeze({
  product: '/platform/recommendations',
  order: '/platform/refunds',
  shop: '/platform/shops',
  user: '/system/user'
})

export function getDashboardActionRoute(action) {
  return DASHBOARD_ACTION_ROUTES[action] || null
}
