export const workspacePorts = { user: 18183, merchant: 18184, auth: 18185 }

export function workspaceUrl(location, workspace, pathname, query = {}) {
  const url = new URL(location.origin)
  url.port = workspacePorts[workspace]
  url.pathname = pathname
  url.search = new URLSearchParams(query).toString()
  return url.href
}

export function safeReturnPath(value) {
  if (typeof value !== 'string' || !/^\/(?!\/)/.test(value) || /[\\\x00-\x1f\x7f]/.test(value)) return undefined
  return value
}

export const isLoginState = value => typeof value === 'string' && /^[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(value)
