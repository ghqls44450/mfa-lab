import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { fetchMe } from '../api/auth'
import { toApiError } from '../api/client'
import { confirmEnroll, startEnroll, type EnrollStart } from '../api/mfa'
import { AuthCard } from '../components/AuthCard'
import { Button } from '../components/Button'
import { OtpInput } from '../components/OtpInput'
import { RecoveryCodes } from '../components/RecoveryCodes'
import { useAuthStore } from '../store/auth'

const steps = ['QR 스캔', '코드 확인']

export default function MfaSetupPage() {
  const navigate = useNavigate()
  const [step, setStep] = useState(0)
  const [enroll, setEnroll] = useState<EnrollStart | null>(null)
  const [remaining, setRemaining] = useState(0)
  const [code, setCode] = useState('')
  const [copied, setCopied] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [recoveryCodes, setRecoveryCodes] = useState<string[] | null>(null)
  const started = useRef(false)

  const start = useCallback(async () => {
    setError(null)
    setCode('')
    setCopied(false)
    setEnroll(null)
    setStep(0)
    try {
      const data = await startEnroll()
      setRemaining(secondsUntil(data.expiresAt))
      setEnroll(data)
    } catch (err) {
      const apiError = toApiError(err)
      if (apiError?.code === 'MFA_ALREADY_ENABLED') {
        navigate('/dashboard', { replace: true })
        return
      }
      setError(apiError?.message ?? '잠시 후 다시 시도해 주세요')
    }
  }, [navigate])

  // 두 번 요청하면 시크릿이 바뀌어 화면의 QR과 어긋날 수 있다
  useEffect(() => {
    if (!started.current) {
      started.current = true
      void start()
    }
  }, [start])

  useEffect(() => {
    if (!enroll) return
    const timer = setInterval(() => setRemaining(secondsUntil(enroll.expiresAt)), 1000)
    return () => clearInterval(timer)
  }, [enroll])

  async function handleConfirm(value: string) {
    if (submitting) return
    setError(null)
    setSubmitting(true)
    try {
      // 복구 코드는 다시 볼 수 없으므로 화면을 떠나지 않고 먼저 보여준다
      setRecoveryCodes(await confirmEnroll(value))
    } catch (err) {
      setCode('')
      setError(toApiError(err)?.message ?? '잠시 후 다시 시도해 주세요')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleCopy(key: string) {
    try {
      await navigator.clipboard.writeText(key.replaceAll(' ', ''))
      setCopied(true)
    } catch {
      setError('복사하지 못했습니다. 키를 직접 선택해 주세요')
    }
  }

  async function handleDone() {
    try {
      useAuthStore.getState().setMe(await fetchMe())
    } catch {
      // 비워 두면 대시보드가 다시 불러온다
      useAuthStore.setState({ me: null })
    }
    navigate('/dashboard', { replace: true })
  }

  if (recoveryCodes) {
    return (
      <AuthCard title="복구 코드">
        <RecoveryCodes codes={recoveryCodes} onDone={handleDone} />
      </AuthCard>
    )
  }

  const expired = enroll !== null && remaining <= 0

  return (
    <AuthCard title="2단계 인증 설정">
      <ol className="mb-6 flex gap-2">
        {steps.map((label, i) => (
          <li
            key={label}
            aria-current={i === step ? 'step' : undefined}
            className={`flex-1 border-t-2 pt-2 text-xs font-medium ${
              i <= step ? 'border-slate-900 text-slate-900' : 'border-slate-200 text-slate-400'
            }`}
          >
            {i + 1}. {label}
          </li>
        ))}
      </ol>

      {!enroll && !error && <p className="text-sm text-slate-400">준비 중...</p>}

      {expired && (
        <div className="space-y-4">
          <p className="text-sm text-slate-600">등록 시간이 지났습니다. 새 QR 코드로 다시 진행해 주세요.</p>
          <Button onClick={start}>다시 시작</Button>
        </div>
      )}

      {enroll && !expired && step === 0 && (
        <div className="space-y-4">
          <p className="text-sm text-slate-600">
            Google Authenticator, Microsoft Authenticator 같은 인증 앱으로 QR 코드를 스캔해 주세요.
          </p>
          <img src={enroll.qrImage} alt="2단계 인증 등록 QR 코드" className="mx-auto h-72 w-72" />
          <div className="rounded-lg bg-slate-50 p-3">
            <p className="text-xs text-slate-500">스캔할 수 없다면 이 키를 직접 입력하세요</p>
            <p className="mt-1 break-words font-mono text-sm text-slate-900">{enroll.manualKey}</p>
            <button
              type="button"
              onClick={() => handleCopy(enroll.manualKey)}
              className="mt-2 text-xs font-medium text-slate-900 underline"
            >
              {copied ? '복사됨' : '키 복사'}
            </button>
          </div>
          <Remaining seconds={remaining} />
          <Button
            onClick={() => {
              setError(null)
              setStep(1)
            }}
          >
            다음
          </Button>
        </div>
      )}

      {enroll && !expired && step === 1 && (
        <div className="space-y-4">
          <p className="text-sm text-slate-600">인증 앱에 표시된 6자리 코드를 입력해 주세요.</p>
          <OtpInput value={code} onChange={setCode} onComplete={handleConfirm} disabled={submitting} />
          <Remaining seconds={remaining} />
          <Button
            variant="secondary"
            onClick={() => {
              setError(null)
              setCode('')
              setStep(0)
            }}
          >
            QR 코드 다시 보기
          </Button>
        </div>
      )}

      {error && (
        <p role="alert" className="mt-4 text-sm text-red-600">
          {error}
        </p>
      )}
      {error && !enroll && (
        <Button className="mt-4" onClick={start}>
          다시 시도
        </Button>
      )}

      <p className="mt-6 text-center text-sm">
        <Link to="/dashboard" className="text-slate-500 underline">
          나중에 하기
        </Link>
      </p>
    </AuthCard>
  )
}

function Remaining({ seconds }: { seconds: number }) {
  const text = `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
  return <p className="text-center text-xs text-slate-500">남은 시간 {text}</p>
}

function secondsUntil(iso: string) {
  return Math.max(0, Math.ceil((new Date(iso).getTime() - Date.now()) / 1000))
}
