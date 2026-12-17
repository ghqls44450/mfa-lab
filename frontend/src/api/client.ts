import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { useAuthStore } from '../store/auth'

export type ApiError = {
  code: string
  message: string
  retryAfterSeconds?: number
}

export const api = axios.create({ withCredentials: true })

let refreshing: Promise<string> | null = null

// 여러 요청이 동시에 401을 받아도 Refresh는 한 번만 보낸다. 같은 토큰으로 두 번 보내면 서버가 재사용으로 판단해 세션을 끊는다.
export function refreshAccessToken(): Promise<string> {
  if (!refreshing) {
    refreshing = axios
      .post<{ accessToken: string }>('/api/auth/refresh', null, { withCredentials: true })
      .then((res) => {
        useAuthStore.getState().setAccessToken(res.data.accessToken)
        return res.data.accessToken
      })
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

api.interceptors.request.use((config) => {
  const token = useAuthStore.getState().accessToken
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

const NO_RETRY = ['/api/auth/login', '/api/auth/signup', '/api/auth/refresh']

api.interceptors.response.use(undefined, async (error: AxiosError) => {
  const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined
  if (
    error.response?.status !== 401 ||
    !original ||
    original._retried ||
    NO_RETRY.some((path) => original.url?.startsWith(path))
  ) {
    return Promise.reject(error)
  }

  original._retried = true
  try {
    const token = await refreshAccessToken()
    original.headers.Authorization = `Bearer ${token}`
    return api(original)
  } catch {
    useAuthStore.getState().clear()
    return Promise.reject(error)
  }
})

export function toApiError(error: unknown): ApiError | null {
  if (axios.isAxiosError(error) && error.response?.data?.code) {
    return error.response.data as ApiError
  }
  return null
}
