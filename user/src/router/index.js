// router/index.js
import { createWebHistory, createRouter } from 'vue-router'
import { isAuthWorkspace, isStorefront } from '@/utils/workspaceNavigation'

const Layout = () => import('@/layout')
const loginEntry = { authEntry: true, hideQuickNav: true }
const entryRoutes = [
  { path: '/login', component: {}, meta: loginEntry },
  { path: '/register', component: {}, meta: loginEntry },
  { path: '/session', component: {}, meta: { sessionEntry: true, hideQuickNav: true } }
]
const authRoutes = [
  { path: '/', redirect: '/login' },
  {
    path: '/login',
    component: () => import('@/views/login'),
    hidden: true,
    meta: { hideQuickNav: true }
  },
  {
    path: '/register',
    component: () => import('@/views/register'),
    hidden: true,
    meta: { hideQuickNav: true }
  }
]
const errorRoutes = [
  {
    path: '/:pathMatch(.*)*',
    component: () => import('@/views/error/404'),
    hidden: true,
    meta: { hideQuickNav: true }
  },
  {
    path: '/401',
    component: () => import('@/views/error/401'),
    hidden: true,
    meta: { hideQuickNav: true }
  }
]
const merchantRoutes = [
  { path: '/', redirect: '/merchant/products' },
  {
    path: '/merchant',
    component: () => import('@/views/merchant/Workspace.vue'),
    redirect: '/merchant/products',
    meta: { requiresAuth: true, hideQuickNav: true },
    children: [
      { path: 'products', component: () => import('@/views/merchant/Products.vue'), name: 'MerchantProducts' },
      { path: 'shop', component: () => import('@/views/merchant/ShopSettings.vue'), name: 'MerchantShop' },
      { path: 'orders', component: () => import('@/views/merchant/Fulfillment.vue'), name: 'MerchantOrders' },
      { path: 'refunds', component: () => import('@/views/merchant/Fulfillment.vue'), name: 'MerchantRefunds', props: { refunds: true } },
      { path: 'support', component: () => import('@/views/merchant/Support.vue'), name: 'MerchantSupport' }
    ]
  }
]
const storefrontRoutes = [
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      { path: '/redirect/:path(.*)', component: () => import('@/views/redirect/index.vue') }
    ]
  },
  {
    path: '',
    component: Layout,
    redirect: '/index',
    children: [
      {
        path: '/index',
        component: () => import('@/views/index'),
        name: 'Index',
        meta: { title: '首页', icon: 'dashboard', affix: true }
      }
    ]
  },
  // 逛逛页面
  {
    path: '/chat',
    component: Layout,
    children: [
      {
        path: '',
        name: 'Chat',
        component: () => import('@/views/chat/index.vue'),
        meta: {
          title: '逛逛',
          icon: 'chat-dot-round',
          hideQuickNav: true,
          requiresAuth: true
        }
      }
    ]
  },
  // 人工客服页面
  {
    path: '/customer-service',
    component: Layout,
    children: [
      {
        path: '',
        name: 'CustomerService',
        component: () => import('@/views/message/CustomerService.vue'),
        meta: {
          title: '人工客服',
          icon: 'service',
          hideQuickNav: true,
          requiresAuth: true
        }
      }
    ]
  },
  // 用户中心统一路由 - 使用动态参数
  {
    path: '/user/:page?',
    component: Layout,
    meta: { requiresAuth: true },
    props: (route) => ({
      page: route.params.page || 'profile'
    }),
    children: [
      {
        path: '',
        name: 'UserCenter',
        component: () => import('@/views/User/UserCenter.vue'),
        meta: {
          title: '用户中心',
          pageTitles: {
            profile: '个人中心',
            orders: '我的订单',
            cart: '购物车',
            message: '我的消息',
            footprint: '我的足迹',
            favoriteShop: '收藏店铺',
            favoriteProduct: '收藏商品',
            review: '我的评价',
          }
        }
      }
    ]
  },
  // 商品相关路由保持不变
  {
    path: '/products',
    component: Layout,
    children: [
      {
        path: '',
        name: 'ProductsSearch',
        component: () => import('@/views/products/ProductsSearch.vue'),
        meta: { title: '商品搜索' }
      }
    ]
  },
  // 搜索路由
  {
    path: '/search',
    component: Layout,
    children: [
      {
        path: '',
        name: 'Search',
        component: () => import('@/views/products/ProductsSearch.vue'),
        meta: { title: '搜索结果' }
      }
    ]
  },
  {
    path: '/product/detail',
    component: Layout,
    children: [
      {
        path: '',
        name: 'ProductDetail',
        component: () => import('@/views/products/productDetail.vue'),
        meta: { title: '商品详情' }
      }
    ]
  },
  {
    path: '/shop',
    component: Layout,
    children: [
      {
        path: '',
        name: 'ShopDetail',
        component: () => import('@/views/products/ShopDetail.vue'),
        meta: { title: '店铺详情' }

      }
    ]
  },
  {
    path: '/product/blind-box',
    component: Layout,
    children: [
      {
        path: '',
        name: 'BlindBoxDetail',
        component: () => import('@/views/products/blindBoxDetail.vue'),
        meta: { title: '盲盒商品' }
      }
    ]
  }
]
export const constantRoutes = [
  ...errorRoutes,
  ...(isAuthWorkspace ? authRoutes : [...entryRoutes, ...(isStorefront ? storefrontRoutes : merchantRoutes)])
]

// The route transition can finish before an asynchronous list has rendered.
// Wait for the destination's list height before restoring a history position.
function restoreBrowseScroll(to, position) {
  return new Promise(resolve => {
    let timeout
    const finish = value => {
      observer.disconnect()
      window.clearTimeout(timeout)
      resolve(value)
    }
    const check = () => {
      if (router.currentRoute.value !== to) return finish(false)
      const ready = Array.from(document.querySelectorAll('[data-browse-location][aria-busy="false"]'))
        .some(section => section.dataset.browseLocation === to.fullPath)
      if (ready) finish(position)
    }
    const observer = new MutationObserver(check)
    observer.observe(document.querySelector('#app'), {
      childList: true,
      subtree: true,
      attributes: true,
      attributeFilter: ['aria-busy', 'data-browse-location']
    })
    timeout = window.setTimeout(() => finish(router.currentRoute.value === to ? position : false), 5000)
    check()
  })
}

const router = createRouter({
  history: createWebHistory(),
  routes: constantRoutes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition?.top > 0 && ['Search', 'ProductsSearch', 'ShopDetail'].includes(to.name)) {
      return restoreBrowseScroll(to, savedPosition)
    }
    if (to.name === 'ShopDetail' && from.name === 'ShopDetail' && to.query.id === from.query.id && !savedPosition) {
      return false
    }
    return savedPosition || { top: 0 }
  },
})

export default router
