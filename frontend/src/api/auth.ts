import { api } from './client'
import type { Me } from '../store/auth'

export type LoginResponse = {
  status: 'AUTHENTICATED'
  accessToken: string
}

export async function signup(email: string, password: string) {
  await api.post('/api/auth/signup', { email, password })
}

export async function login(email: string, password: string) {
  const res = await api.post<LoginResponse>('/api/auth/login', { email, password })
  return res.data
}

export async function logout() {
  await api.post('/api/auth/logout')
}

export async function fetchMe() {
  const res = await api.get<Me>('/api/me')
  return res.data
}
