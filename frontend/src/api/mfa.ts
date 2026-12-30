import { api } from './client'

export type EnrollStart = {
  qrImage: string
  manualKey: string
  expiresAt: string
}

export async function startEnroll() {
  const res = await api.post<EnrollStart>('/api/mfa/enroll/start')
  return res.data
}

export async function confirmEnroll(code: string) {
  const res = await api.post<{ recoveryCodes: string[] }>('/api/mfa/enroll/confirm', { code })
  return res.data.recoveryCodes
}
