import { isLoginState, safeReturnPath, workspaceUrl } from './workspaces.mjs'

export const workspace = __SHOP_WORKSPACE__
export const isStorefront = __SHOP_WORKSPACE__ === 'user'
export const isAuthWorkspace = __SHOP_WORKSPACE__ === 'auth'
export const homePath = workspace === 'merchant' ? '/merchant/products' : '/index'

export function storefrontUrl(path = '/index') {
  return workspaceUrl(window.location, 'user', path)
}

export function authUrl(path = '/login', role = workspace, redirect, expired = false) {
  const query = { role: role === 'merchant' ? 'merchant' : 'user' }
  const destination = safeReturnPath(redirect)
  if (destination) query.redirect = destination
  if (expired) query.expired = '1'
  return workspaceUrl(window.location, 'auth', path, query)
}

export function continueLogin(role, state, redirect) {
  if (!isLoginState(state)) throw new Error('登录交接已失效')
  const destination = safeReturnPath(redirect)
  const query = destination ? { redirect: destination } : {}
  window.location.replace(workspaceUrl(window.location, role, '/session', query) + '#' + state)
}
