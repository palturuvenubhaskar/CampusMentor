import type { ElementType, ReactNode } from 'react'
import { cn } from '@/lib/utils'

type Tone = 'default' | 'primary' | 'success' | 'warning' | 'danger'

const VALUE_TONES: Record<Tone, string> = {
  default: 'text-foreground',
  primary: 'text-primary-dark',
  success: 'text-success',
  warning: 'text-warning',
  danger: 'text-destructive',
}

const ICON_TONES: Record<Tone, string> = {
  default: 'bg-secondary text-muted-foreground',
  primary: 'bg-primary-soft text-primary-dark',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-destructive-soft text-destructive',
}

interface StatCardProps {
  label: string
  value: ReactNode
  hint?: ReactNode
  tone?: Tone
  icon?: ElementType
}

/** Compact metric tile used on role dashboards; values must come from live records. */
export function StatCard({ label, value, hint, tone = 'default', icon: Icon }: StatCardProps) {
  return (
    <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
      <div className="flex items-start justify-between gap-2">
        <p className="text-xs font-medium text-muted-foreground">{label}</p>
        {Icon ? (
          <span
            className={cn('flex h-8 w-8 shrink-0 items-center justify-center rounded-lg', ICON_TONES[tone])}
          >
            <Icon className="h-4 w-4" aria-hidden="true" />
          </span>
        ) : null}
      </div>
      <p className={cn('mt-2 text-xl font-semibold leading-none tracking-tight tabular-nums sm:text-2xl', VALUE_TONES[tone])}>
        {value}
      </p>
      {hint ? <p className="mt-2 text-xs leading-relaxed text-muted-foreground">{hint}</p> : null}
    </div>
  )
}
