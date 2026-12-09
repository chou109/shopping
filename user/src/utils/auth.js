import Cookies from 'js-cookie'

// const TokenKey = 'Admin-Token'
// 添加端口区分
const port = window.location.port || '80';
const TokenKey = `User-Token-${port}`;  // 改为：User-Token-18183

export function getToken() {
  return Cookies.get(TokenKey)
}

export function getSessionClientType() {
  return Cookies.get(`${TokenKey}-Client`) === 'merchant' ? 'merchant' : 'user'
}

export function setToken(token, clientType) {
  Cookies.set(`${TokenKey}-Client`, clientType === 'merchant' ? 'merchant' : 'user')
  Cookies.set(TokenKey, token)
}

export function removeToken() {
  Cookies.remove(`${TokenKey}-Client`)
  Cookies.remove(TokenKey)
}
