import { exchangeLogin, logout, getInfo } from '@/api/login'
import { getSessionClientType, getToken, setToken, removeToken } from '@/utils/auth'
import { DEFAULT_AVATAR_IMAGE, getProductImageUrl } from '@/utils/image'

function clearUserState(commit) {
  commit('SET_TOKEN', '')
  commit('SET_NAME', '')
  commit('SET_AVATAR', '')
  commit('SET_USERID', '')
  commit('SET_REALNAME', '')
  commit('SET_ROLES', [])
  commit('SET_PERMISSIONS', [])
  removeToken()
}

const user = {
  state: {
    token: getToken(),
    name: '',
    userId: '',
    avatar: '',
    roles: [],
    realName:'',
    permissions: []
  },

  mutations: {
    SET_TOKEN: (state, token) => {
      state.token = token
    },
    SET_NAME: (state, name) => {
      state.name = name
    },
    SET_AVATAR: (state, avatar) => {
      state.avatar = avatar
    },
    SET_ROLES: (state, roles) => {
      state.roles = roles
    },
    SET_PERMISSIONS: (state, permissions) => {
      state.permissions = permissions
    },
    SET_USERID: (state, userId) => {
      state.userId = userId
    },
    SET_REALNAME: (state, realName) => {
      state.realName = realName
    }
  },

  actions: {
    async AcceptLogin({ commit, dispatch }, state) {
      const { token } = await exchangeLogin(state)
      if (!token) throw new Error('登录凭据已失效')
      setToken(token)
      commit('SET_TOKEN', token)
      try {
        await dispatch('GetInfo')
      } catch (error) {
        clearUserState(commit)
        throw error
      }
    },

    // 获取用户信息
    GetInfo({ commit }) {
      return new Promise((resolve, reject) => {
        getInfo().then(res => {
          if (res.clientType !== getSessionClientType()) throw new Error('账号与当前入口不匹配')
          const user = res.user
          if (res.roles && res.roles.length > 0) { // 验证返回的roles是否是一个非空数组
            commit('SET_ROLES', res.roles)
            commit('SET_PERMISSIONS', res.permissions)
          } else {
            commit('SET_ROLES', ['ROLE_DEFAULT'])
          }
          commit('SET_NAME', user.userName)

          commit('SET_AVATAR', getProductImageUrl(user.avatar, DEFAULT_AVATAR_IMAGE))
          commit('SET_USERID', user.userId)
          commit('SET_REALNAME', user.nickName)
          resolve(res)
        }).catch(error => {
          reject(error)
        })
      })
    },

    // 退出系统
    LogOut({ commit, state }) {
      return new Promise((resolve, reject) => {
        logout(state.token).then(() => {
          clearUserState(commit)
          resolve()
        }).catch(error => {
          reject(error)
        })
      })
    },

    // 前端 登出
    FedLogOut({ commit }) {
      return new Promise(resolve => {
        clearUserState(commit)
        resolve()
      })
    }
  }
}

export default user
