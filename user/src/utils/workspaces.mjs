export const workspacePorts = { user: 18183, merchant: 18184, auth: 18185 }

const publicRootDomain = 'egoshop.store'

export function workspaceUrl(location, workspace, pathname, query = {}) {
  const url = new URL(location.origin)
  const hostname = location.hostname || url.hostname
  const isLocal = hostname === 'localhost' || hostname === '127.0.0.1' || hostname === '::1'
  if (isLocal) {
    url.port = workspacePorts[workspace]
  } else {
    url.port = ''
    if (workspace === 'merchant') url.hostname = `merchant.${publicRootDomain}`
    if (workspace === 'auth') url.hostname = `auth.${publicRootDomain}`
    if (workspace === 'user') url.hostname = publicRootDomain
  }
  url.pathname = pathname
  url.search = new URLSearchParams(query).toString()
  return url.href
}

export function safeReturnPath(value) {
  if (typeof value !== 'string' || !/^\/(?!\/)/.test(value) || /[\\\x00-\x1f\x7f]/.test(value)) return undefined
  return value
}

export const isLoginState = value => typeof value === 'string' && /^[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(value)
