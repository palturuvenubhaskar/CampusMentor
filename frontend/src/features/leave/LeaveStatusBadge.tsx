import type { LeaveStatus } from '@/lib/api/types'
import { cn } from '@/lib/utils'

const STATUS_META: Record<LeaveStatus, { label: string; dotClass: string; boxClass: string }> = {
  PENDING: {
    label: 'Pending',
    dotClass: 'bg-warning',
    boxClass: 'border-warning/30 bg-warning/10 text-warning',
  },
  APPROVED: {
    label: 'Approved',
    dotClass: 'bg-success',
    boxClass: 'border-success/30 bg-success/10 text-success',
  },
  REJECTED: {
    label: 'Rejected',
    dotClass: 'bg-destructive',
    boxClass: 'border-destructive/30 bg-destructive/10 text-destructive',
  },
  CANCELLED: {
    label: 'Cancelled',
    dotClass: 'bg-muted-foreground',
    boxClass: 'border-border bg-secondary text-muted-foreground',
  },
}

export function LeaveStatusBadge({ status }: { status: LeaveStatus }) {
  const meta = STATUS_META[status]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 whitespace-nowrap rounded-md border px-2 py-0.5 text-xs font-medium',
        meta.boxClass,
      )}
    >
      <span aria-hidden="true" className={cn('h-1.5 w-1.5 rounded-full', meta.dotClass)} />
      {meta.label}
    </span>
  )
}
