import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function DataTable({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="overflow-hidden rounded-2xl border border-border bg-surface shadow-surface">
      <div className="overflow-x-auto">
        <table
          aria-label={label}
          className="w-full min-w-[680px] border-collapse text-left text-sm [&_tbody_tr]:transition-colors [&_tbody_tr:hover]:bg-secondary/50"
        >
          {children}
        </table>
      </div>
    </div>
  )
}

export function TableHead({ children }: { children: ReactNode }) {
  return (
    <thead className="border-b border-border bg-secondary/70">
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
        'whitespace-nowrap px-4 py-3 text-xs font-semibold tracking-[0.01em] text-muted-foreground',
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
      className={cn(
        'px-4 py-3 align-middle text-sm text-foreground',
        numeric && 'text-right tabular-nums',
        className,
      )}
    >
      {children}
    </td>
  )
}
