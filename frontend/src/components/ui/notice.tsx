import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export type NoticeTone = 'success' | 'error' | 'info' | 'warning'

const TONE_STYLES: Record<NoticeTone, string> = {
  success: 'border-success/30 bg-success/5',
  error: 'border-destructive/30 bg-destructive/5',
  info: 'border-primary/30 bg-primary-soft/50',
  warning: 'border-warning/30 bg-warning/5',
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
      className={cn('flex items-start justify-between gap-3 rounded-md border px-3.5 py-2.5 text-sm', TONE_STYLES[tone])}
    >
      <div className="min-w-0">
        <p className="font-semibold text-foreground">{title}</p>
        {children ? <div className="mt-0.5 text-muted-foreground">{children}</div> : null}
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
