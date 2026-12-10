import request from '@/utils/request'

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
    headers: { 'X-Client-Type': clientType, isToken: false, repeatSubmit: false },
    data: data
  })
}

// 兑换登录交接凭据
export function exchangeLogin(state) {
  return request({
    url: '/auth/session',
    method: 'post',
    data: { state },
    headers: { isToken: false, repeatSubmit: false },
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
