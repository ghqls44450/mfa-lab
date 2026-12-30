import { useState } from 'react'
import { Button } from './Button'

export function RecoveryCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  const [saved, setSaved] = useState(false)
  const [copyResult, setCopyResult] = useState<string | null>(null)

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(codes.join('\n'))
      setCopyResult('복사됨')
    } catch {
      setCopyResult('복사하지 못했습니다. 직접 선택해 주세요')
    }
  }

  return (
    <div className="space-y-4">
      <p className="text-sm text-slate-600">
        휴대폰을 잃어버렸을 때 쓰는 코드입니다. <strong>지금만 볼 수 있으니</strong> 휴대폰이 아닌 곳에 보관해 주세요. 코드
        하나는 한 번만 쓸 수 있습니다.
      </p>
      <ul className="space-y-1 rounded-lg bg-slate-50 p-3 text-center font-mono text-sm text-slate-900">
        {codes.map((code) => (
          <li key={code}>{code}</li>
        ))}
      </ul>
      <button type="button" onClick={handleCopy} className="text-xs font-medium text-slate-900 underline">
        {copyResult ?? '전체 복사'}
      </button>
      <label className="flex items-center gap-2 text-sm text-slate-700">
        <input type="checkbox" checked={saved} onChange={(e) => setSaved(e.target.checked)} />
        안전한 곳에 저장했습니다
      </label>
      <Button onClick={onDone} disabled={!saved}>완료</Button>
    </div>
  )
}
