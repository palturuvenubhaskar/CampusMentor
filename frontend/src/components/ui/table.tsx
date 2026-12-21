import { useLayoutEffect, useRef, type ReactNode } from 'react'
import { cn } from '@/lib/utils'

interface DataTableProps {
  label: string
  children: ReactNode
  /**
   * Stack rows into key/value cards on small screens (default). Set to false
   * for spreadsheet-like grids that must stay horizontally scrollable.
   */
  stackOnMobile?: boolean
}

export function DataTable({ label, children, stackOnMobile = true }: DataTableProps) {
  const containerRef = useRef<HTMLDivElement>(null)

  useLayoutEffect(() => {
    const table = containerRef.current?.querySelector('table')
    if (!table) return
    const headers = Array.from(table.querySelectorAll('thead th')).map((th) =>
      (th.textContent ?? '').replace(/\s+/g, ' ').trim(),
    )
    table.querySelectorAll('tbody tr').forEach((row) => {
      const cells = Array.from(row.children).filter(
        (child): child is HTMLTableCellElement => child.tagName === 'TD',
      )
      if (cells.length === 1 && cells[0].colSpan > 1) {
        row.setAttribute('data-stack-empty', '')
        return
      }
      row.removeAttribute('data-stack-empty')
      cells.forEach((cell, index) => {
        const header = headers[index] ?? ''
        cell.setAttribute('data-label', header)
        cell.removeAttribute('data-primary')
        cell.removeAttribute('data-action')
        if (
          index === 0 &&
          !/^(row|#|s\.?\s*no\.?)$/i.test(header) &&
          !cell.querySelector('input, select, textarea, button')
        ) {
          cell.setAttribute('data-primary', '')
        }
        if (/^(actions?|remove|profile)$/i.test(header) && cell.querySelector('button, a')) {
          cell.setAttribute('data-action', '')
        }
      })
    })
  })

  return (
    <div className="overflow-hidden rounded-2xl border border-border bg-surface shadow-surface">
      <div
        ref={containerRef}
        className="overflow-x-auto"
        tabIndex={stackOnMobile ? undefined : 0}
        role={stackOnMobile ? undefined : 'region'}
        aria-label={stackOnMobile ? undefined : label}
      >
        <table
          aria-label={label}
          className={cn(
            'w-full min-w-[680px] border-collapse text-left text-sm [&_tbody_tr]:transition-colors [&_tbody_tr:hover]:bg-secondary/50',
            stackOnMobile && 'responsive-table',
          )}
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
