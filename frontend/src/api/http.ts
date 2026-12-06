import axios, { type AxiosRequestConfig } from 'axios'
import type { Envelope } from '@/types'

export const ACCESS_TOKEN_KEY = 'aislp.accessToken'
export const REFRESH_TOKEN_KEY = 'aislp.refreshToken'

export class ApiError extends Error {
  code: string
  status?: number

  constructor(code: string, message: string, status?: number) {
    super(message)
    this.code = code
    this.status = status
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api/v1',
  timeout: 20000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(ACCESS_TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  config.headers['X-Trace-Id'] = crypto.randomUUID().replace(/-/g, '')
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    if (status === 401 && !location.pathname.startsWith('/login')) {
      localStorage.removeItem(ACCESS_TOKEN_KEY)
      localStorage.removeItem(REFRESH_TOKEN_KEY)
      location.assign('/login')
    }
    // 网络错误或 5xx：广播降级事件，由 ServiceBanner 统一提示（不吞错，仍向上抛出）
    if (!status || status >= 500) {
      const code = error.response?.data?.code || 'NETWORK_ERROR'
      const message = error.response?.data?.message || error.message || '网关或服务不可用'
      window.dispatchEvent(new CustomEvent('aislp:degraded', { detail: { code, message } }))
    }
    return Promise.reject(error)
  }
)

/** 统一解包：success=false 或 HTTP 非 2xx 都抛 ApiError，页面只处理一种异常。 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  try {
    const response = await http.request<Envelope<T>>(config)
    const body = response.data
    if (body && typeof body === 'object' && 'success' in body) {
      if (!body.success) {
        throw new ApiError(body.code, body.message || '请求失败', response.status)
      }
      return body.data
    }
    return body as unknown as T
  } catch (error) {
    if (error instanceof ApiError) {
      throw error
    }
    const err = error as { response?: { status?: number; data?: Envelope<unknown> }; message?: string }
    const payload = err.response?.data
    throw new ApiError(
      payload?.code || 'NETWORK_ERROR',
      payload?.message || err.message || '网络异常，请稍后重试',
      err.response?.status
    )
  }
}

export default http
