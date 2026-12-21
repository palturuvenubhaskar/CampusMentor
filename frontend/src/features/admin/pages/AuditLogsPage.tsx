import { useQuery } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import { Button } from '@/components/ui/button'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listAuditLogs } from '@/features/admin/adminApi'
import { errorMessage } from '@/lib/api/client'
import type { AuditLogDto } from '@/lib/api/types'
import { formatDateTime } from '@/lib/format'

function prettyJson(raw: string | null): string {
  if (!raw) {
    return '—'
  }
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

export function AdminAuditLogsPage() {
  const query = useQuery({
    queryKey: adminQueryKeys.auditLogs,
    queryFn: () => listAuditLogs(),
    retry: false,
  })
  const [search, setSearch] = useState('')
  const [actionFilter, setActionFilter] = useState('ALL')
  const [selected, setSelected] = useState<AuditLogDto | null>(null)

  const logs = query.data ?? []
  const actions = useMemo(
    () => Array.from(new Set((query.data ?? []).map((log) => log.action))).sort(),
    [query.data],
  )

  if (query.isPending) {
    return (
      <section aria-labelledby="admin-audit-title" className="space-y-5">
        <PageHeader
          title="Audit log"
          titleId="admin-audit-title"
          description="Recent institutional setup, assignment, and account actions (latest 200 entries)."
        />
        <LoadingState label="Loading audit log…" />
      </section>
    )
  }

  if (query.isError) {
    return (
      <section aria-labelledby="admin-audit-title" className="space-y-5">
        <PageHeader
          title="Audit log"
          titleId="admin-audit-title"
          description="Recent institutional setup, assignment, and account actions (latest 200 entries)."
        />
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      </section>
    )
  }

  const searchTerm = search.trim().toLowerCase()
  const filteredLogs = logs.filter((log) => {
    if (actionFilter !== 'ALL' && log.action !== actionFilter) {
      return false
    }
    if (!searchTerm) {
      return true
    }
    return (
      (log.actorUsername ?? '').toLowerCase().includes(searchTerm) ||
      log.action.toLowerCase().includes(searchTerm) ||
      log.targetType.toLowerCase().includes(searchTerm) ||
      log.targetId.toLowerCase().includes(searchTerm) ||
      (log.reason ?? '').toLowerCase().includes(searchTerm)
    )
  })

  return (
    <section aria-labelledby="admin-audit-title" className="space-y-5">
      <PageHeader
        title="Audit log"
        titleId="admin-audit-title"
        description="Recent institutional setup, assignment, and account actions (latest 200 entries)."
      />

      {logs.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="audit-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search audit entries
            </label>
            <input
              id="audit-search"
              type="search"
              className={inputClassName}
              placeholder="Actor, action, target ID, or reason…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <div className="w-56">
            <label htmlFor="audit-action-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Action
            </label>
            <select
              id="audit-action-filter"
              className={selectClassName}
              value={actionFilter}
              onChange={(event) => setActionFilter(event.target.value)}
            >
              <option value="ALL">All actions</option>
              {actions.map((action) => (
                <option key={action} value={action}>
                  {action}
                </option>
              ))}
            </select>
          </div>
        </div>
      ) : null}

      {logs.length === 0 ? (
        <EmptyState title="No audit records" description="Actions will appear here as they happen." />
      ) : filteredLogs.length === 0 ? (
        <EmptyState title="No matching audit records" description="Adjust your search or action filter." />
      ) : (
        <DataTable label="Audit log">
          <TableHead>
            <Th>Time</Th>
            <Th>Actor</Th>
            <Th>Action</Th>
            <Th>Target</Th>
            <Th>Reason</Th>
            <Th>Changes</Th>
          </TableHead>
          <TableBody>
            {filteredLogs.map((log: AuditLogDto) => {
              const hasStates = Boolean(log.beforeState || log.afterState)
              return (
                <tr key={log.id}>
                  <Td className="whitespace-nowrap tabular-nums">{formatDateTime(log.createdAt)}</Td>
                  <Td>{log.actorUsername ?? 'System'}</Td>
                  <Td className="font-medium">{log.action}</Td>
                  <Td>
                    <span className="font-medium">{log.targetType}</span>{' '}
                    <span className="font-mono text-xs text-muted-foreground">{log.targetId}</span>
                  </Td>
                  <Td>{log.reason ?? '—'}</Td>
                  <Td>
                    {hasStates ? (
                      <Button type="button" variant="outline" size="sm" onClick={() => setSelected(log)}>
                        View diff
                      </Button>
                    ) : (
                      '—'
                    )}
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {selected ? (
        <Modal
          title={selected.action}
          description={`${selected.targetType} · ${formatDateTime(selected.createdAt)} · Actor: ${selected.actorUsername ?? 'System'}`}
          size="lg"
          onClose={() => setSelected(null)}
        >
          <div className="space-y-4">
            {selected.reason ? (
              <p className="text-sm text-muted-foreground">
                <span className="font-medium text-foreground">Reason:</span> {selected.reason}
              </p>
            ) : null}
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <p className="text-xs font-semibold text-muted-foreground">Before</p>
                <pre className="max-h-64 overflow-auto rounded-md border border-border bg-secondary/60 p-3 font-mono text-xs text-foreground">
                  {prettyJson(selected.beforeState)}
                </pre>
              </div>
              <div className="space-y-1.5">
                <p className="text-xs font-semibold text-muted-foreground">After</p>
                <pre className="max-h-64 overflow-auto rounded-md border border-border bg-secondary/60 p-3 font-mono text-xs text-foreground">
                  {prettyJson(selected.afterState)}
                </pre>
              </div>
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  )
}
