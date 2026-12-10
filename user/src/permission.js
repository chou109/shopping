import router from './router'
import store from './store'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { requiresAuthentication } from '@/router/access.mjs'
import { authUrl, homePath, isAuthWorkspace, workspace } from '@/utils/workspaceNavigation'
import { isLoginState, safeReturnPath, workspaceUrl } from '@/utils/workspaces.mjs'

NProgress.configure({ showSpinner: false })

function leaveWorkspace(url) {
  NProgress.done()
  window.location.replace(url)
  return false
}

router.beforeEach(async to => {
  NProgress.start()
  if (isAuthWorkspace) return true
  if (to.meta.authEntry) {
    const role = to.path === '/login' && to.query.role === 'merchant' ? 'merchant' : workspace
    return leaveWorkspace(authUrl(to.path, role, to.query.redirect))
  }

  // Bookmarked merchant URLs on the former shared port continue to the merchant app.
  if (workspace === 'user' && /^\/merchant(?:\/|$)/.test(to.path)) {
    const url = new URL(workspaceUrl(window.location, 'merchant', '/'))
    return leaveWorkspace(url.origin + to.fullPath)
  }
  if (to.meta.sessionEntry) {
    const state = to.hash.slice(1)
    if (!isLoginState(state)) return leaveWorkspace(authUrl('/login', workspace, to.query.redirect, true))
    try {
      await store.dispatch('AcceptLogin', state)
      const requested = safeReturnPath(to.query.redirect)
      const destination = requested && router.resolve(requested)
      if (destination?.matched.length && !destination.meta.authEntry && !destination.meta.sessionEntry
          && !destination.params.pathMatch) {
        return { path: destination.path, query: destination.query, hash: destination.hash, replace: true }
      }
      return { path: homePath, replace: true }
    } catch {
      return leaveWorkspace(authUrl('/login', workspace, to.query.redirect, true))
    }
  }

  if (getToken() && store.getters.roles.length === 0) {
    try {
      await store.dispatch('GetInfo')
    } catch {
      await store.dispatch('FedLogOut')
    }
  }
  if (!getToken() && requiresAuthentication(to)) return leaveWorkspace(authUrl('/login', workspace, to.fullPath))
  return true
})

router.afterEach(() => NProgress.done())
