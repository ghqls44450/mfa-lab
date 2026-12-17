import { useEffect, useState } from 'react'
import { api } from './api/client'

type Health = {
  status: string
  components?: Record<string, { status: string }>
}

export default function App() {
  const [health, setHealth] = useState<Health | null>(null)
  const [error, setError] = useState(false)

  useEffect(() => {
    api
      .get<Health>('/actuator/health')
      .then((res) => setHealth(res.data))
      .catch((err) => {
        if (err.response?.data?.status) {
          setHealth(err.response.data)
        } else {
          setError(true)
        }
      })
  }, [])

  return (
    <main className="min-h-screen bg-slate-50 flex items-center justify-center p-6">
      <div className="w-full max-w-sm rounded-2xl bg-white shadow-sm ring-1 ring-slate-200 p-8">
        <h1 className="text-xl font-semibold text-slate-900">mfa-lab</h1>
        <p className="mt-1 text-sm text-slate-500">백엔드 상태</p>

        {error && <p className="mt-6 text-sm text-red-600">백엔드에 연결할 수 없음</p>}
        {!error && !health && <p className="mt-6 text-sm text-slate-400">확인 중...</p>}
        {health && (
          <ul className="mt-6 space-y-2">
            <StatusRow name="server" status={health.status} />
            {Object.entries(health.components ?? {}).map(([name, c]) => (
              <StatusRow key={name} name={name} status={c.status} />
            ))}
          </ul>
        )}
      </div>
    </main>
  )
}

function StatusRow({ name, status }: { name: string; status: string }) {
  const up = status === 'UP'
  return (
    <li className="flex items-center justify-between text-sm">
      <span className="text-slate-700">{name}</span>
      <span className={up ? 'text-emerald-600 font-medium' : 'text-red-600 font-medium'}>{status}</span>
    </li>
  )
}
