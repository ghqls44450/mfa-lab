import { useEffect } from 'react'
import { Link, useNavigate } from 'react-router'
import { fetchMe, logout } from '../api/auth'
import { Button } from '../components/Button'
import { useAuthStore } from '../store/auth'

export default function DashboardPage() {
  const navigate = useNavigate()
  const me = useAuthStore((s) => s.me)

  useEffect(() => {
    if (!me) {
      fetchMe().then((data) => useAuthStore.getState().setMe(data)).catch(() => {})
    }
  }, [me])

  async function handleLogout() {
    try {
      await logout()
    } finally {
      useAuthStore.getState().clear()
      navigate('/login', { replace: true })
    }
  }

  return (
    <main className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-6 py-4">
          <span className="font-semibold text-slate-900">mfa-lab</span>
          <div className="flex items-center gap-4">
            <span className="text-sm text-slate-500">{me?.email}</span>
            <Button variant="secondary" className="w-auto" onClick={handleLogout}>로그아웃</Button>
          </div>
        </div>
      </header>

      <section className="mx-auto max-w-3xl px-6 py-10">
        <div className="rounded-2xl bg-white p-6 shadow-sm ring-1 ring-slate-200">
          <h2 className="text-base font-semibold text-slate-900">보안 상태</h2>
          <div className="mt-4 flex items-center justify-between">
            <div>
              <p className="text-sm font-medium text-slate-700">2단계 인증</p>
              <p className="mt-0.5 text-sm text-slate-500">
                {me?.mfaEnabled ? '인증 앱 코드로 로그인을 보호하고 있습니다' : '비밀번호만으로 로그인하고 있습니다'}
              </p>
            </div>
            <span
              className={`rounded-full px-3 py-1 text-xs font-medium ${
                me?.mfaEnabled ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-700'
              }`}
            >
              {me?.mfaEnabled ? '켜짐' : '꺼짐'}
            </span>
          </div>
          {me && !me.mfaEnabled && (
            <Link
              to="/settings/security/mfa/setup"
              className="mt-5 inline-block rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
            >
              2단계 인증 설정
            </Link>
          )}
        </div>
      </section>
    </main>
  )
}
