import { create } from 'zustand'

export type Me = {
  id: number
  email: string
  mfaEnabled: boolean
}

type AuthState = {
  accessToken: string | null
  me: Me | null
  setAccessToken: (token: string) => void
  setMe: (me: Me) => void
  clear: () => void
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  me: null,
  setAccessToken: (accessToken) => set({ accessToken }),
  setMe: (me) => set({ me }),
  clear: () => set({ accessToken: null, me: null }),
}))
