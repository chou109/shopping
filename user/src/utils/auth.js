import Cookies from 'js-cookie'
import { isAuthWorkspace, workspace } from './workspaceNavigation'

const tokenKey = 'eshop-session'
const legacyTokenKey = `User-Token-${window.location.port || '80'}`
Cookies.remove(legacyTokenKey)
Cookies.remove(`${legacyTokenKey}-Client`)

export function getToken() {
  return isAuthWorkspace ? null : sessionStorage.getItem(tokenKey)
}

export function getSessionClientType() {
  return workspace === 'merchant' ? 'merchant' : 'user'
}

export function setToken(token) {
  sessionStorage.setItem(tokenKey, token)
}

export function removeToken() {
  sessionStorage.removeItem(tokenKey)
}
