import { useEffect, useState } from 'react'
import { Navigate, Route, Routes } from 'react-router'
import { fetchMe } from './api/auth'
import { refreshAccessToken } from './api/client'
import { GuestOnly, RequireAuth } from './components/RouteGuards'
import DashboardPage from './pages/DashboardPage'
import LoginPage from './pages/LoginPage'
import MfaSetupPage from './pages/MfaSetupPage'
import SignupPage from './pages/SignupPage'
import { useAuthStore } from './store/auth'

let restoring: Promise<void> | null = null

function restoreSession() {
  if (!restoring) {
    restoring = refreshAccessToken()
      .then(() => fetchMe())
      .then((me) => useAuthStore.getState().setMe(me))
      .catch(() => useAuthStore.getState().clear())
  }
  return restoring
}

export default function App() {
  const [ready, setReady] = useState(false)

  useEffect(() => {
    restoreSession().finally(() => setReady(true))
  }, [])

  if (!ready) {
    return <div className="min-h-screen bg-slate-50" />
  }

  return (
    <Routes>
      <Route element={<GuestOnly />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
      </Route>
      <Route element={<RequireAuth />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/settings/security/mfa/setup" element={<MfaSetupPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  )
}
