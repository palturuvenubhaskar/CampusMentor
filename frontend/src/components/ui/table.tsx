import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function DataTable({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-border bg-surface">
      <table aria-label={label} className="w-full min-w-[680px] border-collapse text-left text-sm">
        {children}
      </table>
    </div>
  )
}

export function TableHead({ children }: { children: ReactNode }) {
  return (
    <thead className="border-b border-border bg-secondary/60">
      <tr>{children}</tr>
    </thead>
  )
}

export function Th({
  children,
  numeric,
  className,
}: {
  children: ReactNode
  numeric?: boolean
  className?: string
}) {
  return (
    <th
      scope="col"
      className={cn(
        'whitespace-nowrap px-4 py-2.5 text-xs font-semibold text-muted-foreground',
        numeric && 'text-right',
        className,
      )}
    >
      {children}
    </th>
  )
}

export function TableBody({ children }: { children: ReactNode }) {
  return <tbody className="divide-y divide-border">{children}</tbody>
}

export function Td({
  children,
  numeric,
  colSpan,
  className,
}: {
  children: ReactNode
  numeric?: boolean
  colSpan?: number
  className?: string
}) {
  return (
    <td
      colSpan={colSpan}
      className={cn('px-4 py-2.5 align-middle text-foreground', numeric && 'text-right tabular-nums', className)}
    >
      {children}
    </td>
  )
}
