import { useEffect, useRef, type KeyboardEvent } from 'react'

const LENGTH = 6

type Props = {
  value: string
  onChange: (value: string) => void
  onComplete: (value: string) => void
  disabled?: boolean
}

export function OtpInput({ value, onChange, onComplete, disabled }: Props) {
  const cells = useRef<(HTMLInputElement | null)[]>([])

  // 틀린 코드로 칸이 비워지면 첫 칸부터 다시 입력하게 한다
  useEffect(() => {
    if (value === '') cells.current[0]?.focus()
  }, [value])

  function update(next: string, focusIndex: number) {
    onChange(next)
    cells.current[Math.max(0, Math.min(focusIndex, LENGTH - 1))]?.focus()
    if (next.length === LENGTH && next !== value) {
      onComplete(next)
    }
  }

  function handleInput(index: number, raw: string) {
    let digits = raw.replace(/\D/g, '')
    if (value[index] && digits.length === 2) {
      digits = digits.replace(value[index], '')
    }
    if (!digits) {
      if (raw === '') update(value.slice(0, index) + value.slice(index + 1), index)
      return
    }
    // 한 번에 6자리가 들어오면(붙여넣기, 자동 완성) 어느 칸이든 처음부터 채운다
    const start = digits.length >= LENGTH ? 0 : Math.min(index, value.length)
    const next = (value.slice(0, start) + digits + value.slice(start + digits.length)).slice(0, LENGTH)
    update(next, start + digits.length)
  }

  function handleKeyDown(index: number, e: KeyboardEvent) {
    if (e.key === 'Backspace' && !value[index] && index > 0) {
      e.preventDefault()
      update(value.slice(0, index - 1) + value.slice(index), index - 1)
    } else if (e.key === 'ArrowLeft') {
      e.preventDefault()
      cells.current[index - 1]?.focus()
    } else if (e.key === 'ArrowRight') {
      e.preventDefault()
      cells.current[index + 1]?.focus()
    }
  }

  return (
    <div className="flex justify-between gap-2" role="group" aria-label="인증 코드 6자리">
      {Array.from({ length: LENGTH }, (_, i) => (
        <input
          key={i}
          ref={(el) => {
            cells.current[i] = el
          }}
          value={value[i] ?? ''}
          onChange={(e) => handleInput(i, e.target.value)}
          onKeyDown={(e) => handleKeyDown(i, e)}
          onFocus={(e) => e.target.select()}
          inputMode="numeric"
          autoComplete={i === 0 ? 'one-time-code' : 'off'}
          aria-label={`${i + 1}번째 자리`}
          readOnly={disabled}
          className="h-12 w-full min-w-0 rounded-lg border border-slate-300 text-center text-lg font-medium outline-none focus:border-slate-900 focus:ring-1 focus:ring-slate-900 read-only:bg-slate-50"
        />
      ))}
    </div>
  )
}
