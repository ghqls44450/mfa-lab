import { Navigate, Outlet } from 'react-router'
import { useAuthStore } from '../store/auth'

export function RequireAuth() {
  const accessToken = useAuthStore((s) => s.accessToken)
  return accessToken ? <Outlet /> : <Navigate to="/login" replace />
}

export function GuestOnly() {
  const accessToken = useAuthStore((s) => s.accessToken)
  return accessToken ? <Navigate to="/dashboard" replace /> : <Outlet />
}
