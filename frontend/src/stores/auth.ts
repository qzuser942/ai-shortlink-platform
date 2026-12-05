import { defineStore } from 'pinia'
import { authApi } from '@/api'
import { ACCESS_TOKEN_KEY, REFRESH_TOKEN_KEY } from '@/api/http'
import type { Profile } from '@/types'

interface AuthState {
  accessToken: string
  refreshToken: string
  profile: Profile | null
  loading: boolean
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    accessToken: localStorage.getItem(ACCESS_TOKEN_KEY) || '',
    refreshToken: localStorage.getItem(REFRESH_TOKEN_KEY) || '',
    profile: null,
    loading: false
  }),

  getters: {
    isAuthenticated: (state) => Boolean(state.accessToken),
    isAdmin: (state) => Boolean(state.profile?.roles?.includes('ROLE_ADMIN')),
    displayName: (state) => state.profile?.nickname || state.profile?.username || '未登录'
  },

  actions: {
    persist(accessToken: string, refreshToken: string) {
      this.accessToken = accessToken
      this.refreshToken = refreshToken
      localStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
      localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
    },

    clear() {
      this.accessToken = ''
      this.refreshToken = ''
      this.profile = null
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(REFRESH_TOKEN_KEY)
    },

    async login(account: string, password: string) {
      const tokens = await authApi.login({ account, password })
      this.persist(tokens.accessToken, tokens.refreshToken)
      this.profile = await authApi.me()
    },

    async register(username: string, email: string, password: string) {
      await authApi.register({ username, email, password })
      await this.login(username, password)
    },

    async loadProfile() {
      if (!this.accessToken) {
        return null
      }
      this.loading = true
      try {
        this.profile = await authApi.me()
        return this.profile
      } finally {
        this.loading = false
      }
    },

    async logout() {
      try {
        if (this.refreshToken) {
          await authApi.logout(this.refreshToken)
        }
      } catch {
        // 注销失败不阻塞前端登出
      } finally {
        this.clear()
      }
    }
  }
})
