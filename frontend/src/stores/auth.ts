import { defineStore } from 'pinia'
import { ref } from 'vue'
import { ApiError, get, post } from '../api/http'

interface CurrentUser {
  id: number
  username: string
  role: 'STUDENT' | 'ADMIN'
  status: 'NORMAL'
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref<CurrentUser | null>(null)
  const notice = ref('')

  async function restore() {
    notice.value = ''
    try {
      user.value = await get<CurrentUser>('/auth/me')
    } catch (error) {
      if (!(error instanceof ApiError)) throw error
      const hadSession = user.value !== null
      user.value = null
      if (error.code === 'UNAUTHENTICATED') {
        if (hadSession) notice.value = '登录已失效，请重新登录。'
        return
      }
      notice.value = error.message
    }
  }

  async function login(email: string, password: string) {
    notice.value = ''
    user.value = await post<CurrentUser>('/auth/login', { email: email.trim(), password })
  }

  async function logout() {
    notice.value = ''
    try {
      await post<null>('/auth/logout')
    } catch (error) {
      if (!(error instanceof ApiError)) throw error
      notice.value = error.message
      if (error.code !== 'UNAUTHENTICATED' && error.code !== 'ACCOUNT_BANNED') return
    }
    user.value = null
  }

  return { user, notice, restore, login, logout }
})
