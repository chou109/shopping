import router from './router'
import store from './store'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { requiresAuthentication } from '@/router/access.mjs'

NProgress.configure({ showSpinner: false })

function loginFor(route) {
  return {
    path: '/login',
    query: { redirect: route.fullPath, ...(route.meta.merchant ? { role: 'merchant' } : {}) },
    replace: true
  }
}

router.beforeEach(async to => {
  NProgress.start()
  if (!getToken()) return requiresAuthentication(to) ? loginFor(to) : true

  if (store.getters.roles.length === 0) {
    try {
      await store.dispatch('GetInfo')
    } catch {
      await store.dispatch('FedLogOut')
      return requiresAuthentication(to) ? loginFor(to) : true
    }
  }

  const merchant = store.getters.roles.includes('shang')
  if (merchant && !to.meta.merchant) return { path: '/merchant/products' }
  if (!merchant && to.meta.merchant) return { path: '/401' }
  if (to.path === '/login' || to.path === '/register') return { path: '/index' }
  return true
})

router.afterEach(() => NProgress.done())
