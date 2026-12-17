import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { signup } from '../api/auth'
import { toApiError } from '../api/client'
import { AuthCard } from '../components/AuthCard'
import { Button } from '../components/Button'
import { TextField } from '../components/TextField'

const rules = [
  { label: '8자 이상 64자 이하', test: (p: string) => p.length >= 8 && p.length <= 64 },
  { label: '영문 포함', test: (p: string) => /[A-Za-z]/.test(p) },
  { label: '숫자 포함', test: (p: string) => /\d/.test(p) },
]

export default function SignupPage() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const passwordOk = rules.every((r) => r.test(password))
  const confirmOk = confirm.length > 0 && confirm === password

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await signup(email, password)
      navigate('/login', { replace: true, state: { signedUp: true } })
    } catch (err) {
      setError(toApiError(err)?.message ?? '잠시 후 다시 시도해 주세요')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthCard title="회원가입">
      <form onSubmit={handleSubmit} className="space-y-4">
        <TextField id="email" label="이메일" type="email" autoComplete="email" required
          value={email} onChange={(e) => setEmail(e.target.value)} />
        <div>
          <TextField id="password" label="비밀번호" type="password" autoComplete="new-password" required
            value={password} onChange={(e) => setPassword(e.target.value)} />
          <ul className="mt-2 space-y-1">
            {rules.map((r) => {
              const ok = r.test(password)
              return (
                <li key={r.label} className={`flex items-center gap-2 text-xs ${ok ? 'text-emerald-600' : 'text-slate-400'}`}>
                  <span className={`h-1.5 w-1.5 rounded-full ${ok ? 'bg-emerald-500' : 'bg-slate-300'}`} />
                  {r.label}
                </li>
              )
            })}
          </ul>
        </div>
        <div>
          <TextField id="confirm" label="비밀번호 확인" type="password" autoComplete="new-password" required
            value={confirm} onChange={(e) => setConfirm(e.target.value)} />
          {confirm.length > 0 && !confirmOk && (
            <p className="mt-1 text-xs text-red-600">비밀번호가 일치하지 않습니다</p>
          )}
        </div>
        {error && <p className="text-sm text-red-600">{error}</p>}
        <Button type="submit" disabled={!passwordOk || !confirmOk || submitting}>
          {submitting ? '가입 중...' : '가입하기'}
        </Button>
      </form>
      <p className="mt-6 text-center text-sm text-slate-500">
        이미 계정이 있나요? <Link to="/login" className="font-medium text-slate-900 underline">로그인</Link>
      </p>
    </AuthCard>
  )
}
