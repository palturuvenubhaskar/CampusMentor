import type { ReactNode } from 'react'
import { AlertCircle, CheckCircle2, Info, TriangleAlert } from 'lucide-react'
import { cn } from '@/lib/utils'

export type NoticeTone = 'success' | 'error' | 'info' | 'warning'

const TONE_STYLES: Record<NoticeTone, string> = {
  success: 'border-success/25 bg-success-soft',
  error: 'border-destructive/25 bg-destructive-soft',
  info: 'border-primary/20 bg-primary-soft/70',
  warning: 'border-warning/25 bg-warning-soft',
}

const TONE_ICONS: Record<NoticeTone, ReactNode> = {
  success: <CheckCircle2 className="h-4 w-4 text-success" aria-hidden="true" />,
  error: <AlertCircle className="h-4 w-4 text-destructive" aria-hidden="true" />,
  info: <Info className="h-4 w-4 text-primary-dark" aria-hidden="true" />,
  warning: <TriangleAlert className="h-4 w-4 text-warning" aria-hidden="true" />,
}

interface NoticeProps {
  tone: NoticeTone
  title: string
  children?: ReactNode
  onDismiss?: () => void
}

export function Notice({ tone, title, children, onDismiss }: NoticeProps) {
  return (
    <div
      role={tone === 'error' ? 'alert' : 'status'}
      className={cn('flex items-start justify-between gap-3 rounded-xl border px-4 py-3 text-sm', TONE_STYLES[tone])}
    >
      <div className="flex min-w-0 items-start gap-2.5">
        <span className="mt-0.5 shrink-0">{TONE_ICONS[tone]}</span>
        <div className="min-w-0">
          <p className="font-semibold text-foreground">{title}</p>
          {children ? <div className="mt-0.5 text-muted-foreground">{children}</div> : null}
        </div>
      </div>
      {onDismiss ? (
        <button
          type="button"
          onClick={onDismiss}
          className="shrink-0 text-xs font-medium text-muted-foreground underline-offset-2 hover:text-foreground hover:underline"
        >
          Dismiss
        </button>
      ) : null}
    </div>
  )
}
