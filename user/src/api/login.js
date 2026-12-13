import request from '@/utils/request'

// 同源代理会移除 API 前缀，交接时仍需要浏览器侧的精确 Cookie 路径。
const workspaceHeaders = {
  'X-Workspace-Api': import.meta.env.VITE_APP_BASE_API,
  isToken: false,
  repeatSubmit: false
}

// 登录方法
export function login(username, password, code, uuid, clientType) {
  const data = {
    username,
    password,
    code,
    uuid
  }
  return request({
    url: '/auth/login',
    method: 'post',
    headers: { ...workspaceHeaders, 'X-Client-Type': clientType },
    data: data
  })
}

// 兑换登录交接凭据
export function exchangeLogin(state) {
  return request({
    url: '/auth/session',
    method: 'post',
    data: { state },
    headers: { ...workspaceHeaders },
    silentAuthFailure: true
  })
}

export function getInfo() {
  return request({
    url: '/getInfo',
    method: 'get',
    silentAuthFailure: true
  })
}

// 退出方法
export function logout() {
  return request({
    url: '/logout',
    method: 'post'
  })
}

// 获取验证码
export function getCodeImg() {
  return request({
    url: '/captchaImage',
    method: 'get'
  })
}


export function register(data) {
  return request({
    url: '/register',
    method: 'post',
    headers: { isToken: false, repeatSubmit: false },
    data: data
  })
}
