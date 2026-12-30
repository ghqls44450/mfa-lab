import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { login, recoverMfa, verifyMfa } from '../api/auth'
import { toApiError } from '../api/client'
import { AuthCard } from '../components/AuthCard'
import { Button } from '../components/Button'
import { OtpInput } from '../components/OtpInput'
import { TextField } from '../components/TextField'
import { useAuthStore } from '../store/auth'

export default function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const signedUp = (location.state as { signedUp?: boolean } | null)?.signedUp
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [mfaToken, setMfaToken] = useState<string | null>(null)
  const [code, setCode] = useState('')
  const [useRecovery, setUseRecovery] = useState(false)
  const [recoveryCode, setRecoveryCode] = useState('')

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const res = await login(email, password)
      if (res.status === 'MFA_REQUIRED') {
        setCode('')
        setMfaToken(res.mfaToken)
        return
      }
      useAuthStore.getState().setAccessToken(res.accessToken)
      navigate('/dashboard', { replace: true })
    } catch (err) {
      setError(toApiError(err)?.message ?? '잠시 후 다시 시도해 주세요')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleVerify(value: string) {
    if (submitting || !mfaToken) return
    setError(null)
    setSubmitting(true)
    try {
      const res = useRecovery ? await recoverMfa(mfaToken, value) : await verifyMfa(mfaToken, value)
      useAuthStore.getState().setAccessToken(res.accessToken)
      navigate('/dashboard', { replace: true })
    } catch (err) {
      const apiError = toApiError(err)
      setCode('')
      // 임시 번호표가 만료되면 비밀번호부터 다시 입력해야 한다
      if (apiError?.code === 'MFA_TOKEN_INVALID') backToPassword()
      setError(
        apiError?.retryAfterSeconds
          ? `코드를 여러 번 시도했습니다. ${formatWait(apiError.retryAfterSeconds)} 뒤에 다시 시도해 주세요`
          : (apiError?.message ?? '잠시 후 다시 시도해 주세요'),
      )
    } finally {
      setSubmitting(false)
    }
  }

  function toggleRecovery() {
    setUseRecovery(!useRecovery)
    setCode('')
    setRecoveryCode('')
    setError(null)
  }

  function backToPassword() {
    setMfaToken(null)
    setUseRecovery(false)
    setRecoveryCode('')
    setPassword('')
    setError(null)
  }

  if (mfaToken) {
    return (
      <AuthCard title="2단계 인증" subtitle={useRecovery ? '보관해 둔 복구 코드를 입력해 주세요' : '인증 앱에 표시된 6자리 코드를 입력해 주세요'}>
        <div className="space-y-4">
          {useRecovery ? (
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault()
                void handleVerify(recoveryCode)
              }}
            >
              <TextField id="recoveryCode" label="복구 코드" autoComplete="off" required placeholder="XXXX-XXXX-XXXX-XXXX"
                value={recoveryCode} onChange={(e) => setRecoveryCode(e.target.value)} />
              <Button type="submit" disabled={submitting}>확인</Button>
            </form>
          ) : (
            <OtpInput value={code} onChange={setCode} onComplete={handleVerify} disabled={submitting} />
          )}
          {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
          <button type="button" onClick={toggleRecovery} className="text-sm text-slate-500 underline">
            {useRecovery ? '인증 앱 코드로 로그인' : '휴대폰이 없나요? 복구 코드 사용'}
          </button>
          <Button variant="secondary" onClick={backToPassword}>로그인으로 돌아가기</Button>
        </div>
      </AuthCard>
    )
  }

  return (
    <AuthCard title="로그인" subtitle="mfa-lab">
      {signedUp && (
        <p className="mb-4 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">가입이 완료됐습니다. 로그인해 주세요.</p>
      )}
      <form onSubmit={handleSubmit} className="space-y-4">
        <TextField id="email" label="이메일" type="email" autoComplete="username" required
          value={email} onChange={(e) => setEmail(e.target.value)} />
        <TextField id="password" label="비밀번호" type="password" autoComplete="current-password" required
          value={password} onChange={(e) => setPassword(e.target.value)} />
        {error && <p className="text-sm text-red-600">{error}</p>}
        <Button type="submit" disabled={submitting}>{submitting ? '로그인 중...' : '로그인'}</Button>
      </form>
      <p className="mt-6 text-center text-sm text-slate-500">
        계정이 없나요? <Link to="/signup" className="font-medium text-slate-900 underline">회원가입</Link>
      </p>
    </AuthCard>
  )
}

function formatWait(seconds: number) {
  return seconds < 60 ? `${seconds}초` : `${Math.ceil(seconds / 60)}분`
}
