import { api } from './client'
import type { Me } from '../store/auth'

export type LoginResponse =
  | { status: 'AUTHENTICATED'; accessToken: string }
  | { status: 'MFA_REQUIRED'; mfaToken: string }

export async function signup(email: string, password: string) {
  await api.post('/api/auth/signup', { email, password })
}

export async function login(email: string, password: string) {
  const res = await api.post<LoginResponse>('/api/auth/login', { email, password })
  return res.data
}

export async function verifyMfa(mfaToken: string, code: string) {
  const res = await api.post<{ accessToken: string }>('/api/auth/mfa/verify', { mfaToken, code })
  return res.data
}

export async function recoverMfa(mfaToken: string, recoveryCode: string) {
  const res = await api.post<{ accessToken: string }>('/api/auth/mfa/recovery', { mfaToken, recoveryCode })
  return res.data
}

export async function logout() {
  await api.post('/api/auth/logout')
}

export async function fetchMe() {
  const res = await api.get<Me>('/api/me')
  return res.data
}
