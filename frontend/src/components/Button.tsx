import type { ButtonHTMLAttributes } from 'react'

type Props = ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary' | 'secondary' }

export function Button({ variant = 'primary', className = '', ...rest }: Props) {
  const style =
    variant === 'primary'
      ? 'bg-slate-900 text-white hover:bg-slate-800 disabled:bg-slate-300'
      : 'bg-white text-slate-700 ring-1 ring-slate-300 hover:bg-slate-50 disabled:text-slate-300'
  return (
    <button
      className={`w-full rounded-lg px-4 py-2 text-sm font-medium transition-colors disabled:cursor-not-allowed ${style} ${className}`}
      {...rest}
    />
  )
}
