import { Download } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { LeaveStatusBadge } from '@/features/leave/LeaveStatusBadge'
import { errorMessage } from '@/lib/api/client'
import type {
  LeaveConflictDto,
  LeaveDecisionAction,
  LeaveDecisionHistoryDto,
  LeaveRequestDto,
} from '@/lib/api/types'
import { formatDateOnly, formatDateTime } from '@/lib/format'

const ACTION_LABELS: Record<LeaveDecisionAction, string> = {
  SUBMITTED: 'Submitted',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
  CONFLICT_RESOLVED: 'Conflict resolved',
  DATES_MODIFIED: 'Approved dates updated',
  CANCELLED: 'Cancelled / reversed',
}

function conflictResolutionLabel(conflict: LeaveConflictDto): string {
  switch (conflict.resolution) {
    case 'PENDING':
      return 'Pending mentor resolution'
    case 'REPLACE_WITH_L':
      return 'Replaced with Approved Leave (L)'
    case 'KEEP_EXISTING':
      return `Kept existing (${conflict.existingStatus})`
    case 'CANCELLED':
      return 'Cancelled'
  }
}

export function LeaveDetailModal({
  leave,
  onDownloadAttachment,
  onClose,
}: {
  leave: LeaveRequestDto
  onDownloadAttachment: (leave: LeaveRequestDto) => Promise<void>
  onClose: () => void
}) {
  const [downloadBusy, setDownloadBusy] = useState(false)
  const [downloadError, setDownloadError] = useState<string | null>(null)

  async function handleDownload() {
    setDownloadBusy(true)
    setDownloadError(null)
    try {
      await onDownloadAttachment(leave)
    } catch (caught) {
      setDownloadError(errorMessage(caught))
    } finally {
      setDownloadBusy(false)
    }
  }

  return (
    <Modal
      title={`${leave.studentName} · Leave request`}
      description={`${formatDateOnly(leave.startDate)} to ${formatDateOnly(leave.endDate)} (${leave.dayCount} day${leave.dayCount === 1 ? '' : 's'}) · ${leave.classSectionName}`}
      size="lg"
      onClose={onClose}
    >
      <div className="space-y-5">
        {downloadError ? (
          <Notice tone="error" title="Could not download attachment" onDismiss={() => setDownloadError(null)}>
            {downloadError}
          </Notice>
        ) : null}

        <dl className="grid gap-x-6 gap-y-3 rounded-lg border border-border bg-secondary/40 p-4 sm:grid-cols-2">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Student</dt>
            <dd className="mt-0.5 text-sm font-medium text-foreground">
              <span className="font-mono text-xs text-muted-foreground">{leave.rollNumber}</span> · {leave.studentName}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Status</dt>
            <dd className="mt-1">
              <LeaveStatusBadge status={leave.status} />
            </dd>
          </div>
          <div className="sm:col-span-2">
            <dt className="text-xs font-medium text-muted-foreground">Reason</dt>
            <dd className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">{leave.reason}</dd>
          </div>
          {leave.reviewedByUsername ? (
            <div>
              <dt className="text-xs font-medium text-muted-foreground">Reviewed by</dt>
              <dd className="mt-0.5 text-sm text-foreground">
                {leave.reviewedByUsername} · {formatDateTime(leave.reviewedAt)}
              </dd>
            </div>
          ) : null}
          {leave.reviewerRemarks ? (
            <div>
              <dt className="text-xs font-medium text-muted-foreground">Reviewer remarks</dt>
              <dd className="mt-0.5 text-sm text-foreground">{leave.reviewerRemarks}</dd>
            </div>
          ) : null}
          {leave.cancelledByUsername ? (
            <div className="sm:col-span-2">
              <dt className="text-xs font-medium text-muted-foreground">Cancellation / reversal</dt>
              <dd className="mt-0.5 text-sm text-foreground">
                {leave.cancelledByUsername} · {formatDateTime(leave.cancelledAt)}
                {leave.cancellationReason ? ` — ${leave.cancellationReason}` : ''}
              </dd>
            </div>
          ) : null}
          {leave.supportingDocument ? (
            <div className="sm:col-span-2">
              <dt className="text-xs font-medium text-muted-foreground">Supporting document</dt>
              <dd className="mt-1 flex flex-wrap items-center gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={downloadBusy}
                  onClick={() => void handleDownload()}
                >
                  <Download className="h-3.5 w-3.5" aria-hidden="true" />
                  {downloadBusy ? 'Downloading…' : leave.supportingDocument.filename}
                </Button>
                <span className="text-xs text-muted-foreground tabular-nums">
                  {Math.max(1, Math.round(leave.supportingDocument.sizeBytes / 1024))} KB
                </span>
              </dd>
            </div>
          ) : null}
        </dl>

        {leave.conflicts.length > 0 ? (
          <div className="space-y-2">
            <h3 className="text-sm font-semibold text-foreground">Attendance conflict status (D-07)</h3>
            <DataTable label="Leave attendance conflicts">
              <TableHead>
                <Th>Date</Th>
                <Th>Existing mark</Th>
                <Th>Resolution</Th>
                <Th>Reason</Th>
              </TableHead>
              <TableBody>
                {leave.conflicts.map((conflict) => (
                  <tr key={conflict.id}>
                    <Td className="tabular-nums">{formatDateOnly(conflict.conflictDate)}</Td>
                    <Td className="font-semibold">{conflict.existingStatus}</Td>
                    <Td>{conflictResolutionLabel(conflict)}</Td>
                    <Td className="text-muted-foreground">{conflict.resolutionReason ?? '—'}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          </div>
        ) : null}

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">Decision &amp; action history</h3>
          <LeaveHistoryTable history={leave.history} />
        </div>
      </div>
    </Modal>
  )
}

export function LeaveHistoryTable({ history }: { history: LeaveDecisionHistoryDto[] }) {
  return (
    <DataTable label="Leave decision history">
      <TableHead>
        <Th>Time</Th>
        <Th>Action</Th>
        <Th>Transition</Th>
        <Th>Actor</Th>
        <Th>Remarks</Th>
      </TableHead>
      <TableBody>
        {history.map((entry) => (
          <tr key={entry.id}>
            <Td className="whitespace-nowrap tabular-nums text-xs">{formatDateTime(entry.actedAt)}</Td>
            <Td className="font-medium">{ACTION_LABELS[entry.action]}</Td>
            <Td className="text-xs text-muted-foreground">
              {entry.previousStatus ? `${entry.previousStatus} → ` : ''}
              {entry.newStatus}
            </Td>
            <Td>{entry.actorUsername ?? '—'}</Td>
            <Td className="text-muted-foreground">{entry.remarks ?? '—'}</Td>
          </tr>
        ))}
      </TableBody>
    </DataTable>
  )
}
