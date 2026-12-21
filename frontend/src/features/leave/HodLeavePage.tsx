import { useQuery } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { selectClassName } from '@/components/ui/formStyles'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getHodDepartment } from '@/features/dashboard/dashboardApi'
import { LeaveDetailModal } from '@/features/leave/LeaveDetailModal'
import { LeaveStatusBadge } from '@/features/leave/LeaveStatusBadge'
import {
  downloadHodLeaveAttachment,
  leaveQueryKeys,
  listHodLeaveRequests,
} from '@/features/leave/leaveApi'
import { errorMessage } from '@/lib/api/client'
import type { LeaveRequestDto, LeaveStatus } from '@/lib/api/types'
import { formatDateOnly } from '@/lib/format'

export function HodLeavePage() {
  const [classFilter, setClassFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState<LeaveStatus | ''>('')
  const [selectedLeave, setSelectedLeave] = useState<LeaveRequestDto | null>(null)

  const deptQuery = useQuery({
    queryKey: ['hod', 'department'],
    queryFn: getHodDepartment,
    retry: false,
  })

  const leaveQuery = useQuery({
    queryKey: leaveQueryKeys.hodList(classFilter || undefined, statusFilter || undefined),
    queryFn: () => listHodLeaveRequests(classFilter || undefined, statusFilter || undefined),
    retry: false,
  })

  if (deptQuery.isPending || leaveQuery.isPending) {
    return (
      <section aria-labelledby="hod-leave-title" className="space-y-5">
        <PageHeader
          title="Department leave requests"
          titleId="hod-leave-title"
          description="Read-only department oversight of student leave requests and mentor decisions."
        />
        <LoadingState label="Loading department leave requests…" />
      </section>
    )
  }

  const failed = deptQuery.isError ? deptQuery : leaveQuery.isError ? leaveQuery : null
  if (failed) {
    return (
      <section aria-labelledby="hod-leave-title" className="space-y-5">
        <PageHeader title="Department leave requests" titleId="hod-leave-title" />
        <ErrorState
          message={errorMessage(failed.error)}
          onRetry={() => {
            void deptQuery.refetch()
            void leaveQuery.refetch()
          }}
        />
      </section>
    )
  }

  const classes = deptQuery.data?.classes ?? []
  const requests = leaveQuery.data ?? []

  async function handleDownload(leave: LeaveRequestDto) {
    if (!leave.supportingDocument) return
    await downloadHodLeaveAttachment(leave.id, leave.supportingDocument.filename)
  }

  return (
    <section aria-labelledby="hod-leave-title" className="space-y-5">
      <PageHeader
        title="Department leave requests"
        titleId="hod-leave-title"
        description={`${deptQuery.data?.departmentName ?? 'Department'} · Read-only oversight (decisions are made by the assigned Class Mentor).`}
      />

      <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
        <div className="min-w-[200px] flex-1">
          <label htmlFor="hod-leave-class" className="mb-1 block text-xs font-medium text-muted-foreground">
            Class
          </label>
          <select
            id="hod-leave-class"
            className={selectClassName}
            value={classFilter}
            onChange={(event) => setClassFilter(event.target.value)}
          >
            <option value="">All department classes</option>
            {classes.map((cls) => (
              <option key={cls.id} value={cls.id}>
                {cls.name}
              </option>
            ))}
          </select>
        </div>
        <div className="w-44">
          <label htmlFor="hod-leave-status" className="mb-1 block text-xs font-medium text-muted-foreground">
            Status
          </label>
          <select
            id="hod-leave-status"
            className={selectClassName}
            value={statusFilter}
            onChange={(event) => setStatusFilter(event.target.value as LeaveStatus | '')}
          >
            <option value="">All statuses</option>
            <option value="PENDING">Pending</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
        </div>
      </div>

      {requests.length === 0 ? (
        <EmptyState
          title="No leave requests"
          description="No leave requests match the selected class and status filters."
        />
      ) : (
        <DataTable label="Department leave requests">
          <TableHead>
            <Th>Class</Th>
            <Th>Student</Th>
            <Th>Dates</Th>
            <Th>Reason</Th>
            <Th>Document</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {requests.map((leave) => (
              <tr key={leave.id}>
                <Td>{leave.classSectionName}</Td>
                <Td>
                  <p className="font-medium">{leave.studentName}</p>
                  <p className="font-mono text-xs text-muted-foreground">Roll {leave.rollNumber}</p>
                </Td>
                <Td className="whitespace-nowrap tabular-nums">
                  {formatDateOnly(leave.startDate)} – {formatDateOnly(leave.endDate)} ({leave.dayCount}d)
                </Td>
                <Td className="max-w-xs">
                  <p className="line-clamp-2 text-sm">{leave.reason}</p>
                </Td>
                <Td>
                  {leave.supportingDocument ? (
                    <Button type="button" variant="outline" size="sm" onClick={() => void handleDownload(leave)}>
                      <Download className="h-3.5 w-3.5" aria-hidden="true" />
                      Download
                    </Button>
                  ) : (
                    <span className="text-xs text-muted-foreground">None</span>
                  )}
                </Td>
                <Td>
                  <LeaveStatusBadge status={leave.status} />
                </Td>
                <Td>
                  <Button type="button" variant="outline" size="sm" onClick={() => setSelectedLeave(leave)}>
                    History
                  </Button>
                </Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}

      {selectedLeave ? (
        <LeaveDetailModal
          leave={selectedLeave}
          onDownloadAttachment={handleDownload}
          onClose={() => setSelectedLeave(null)}
        />
      ) : null}
    </section>
  )
}
