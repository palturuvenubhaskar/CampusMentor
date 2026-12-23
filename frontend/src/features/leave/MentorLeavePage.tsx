import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { formGridClassName, inputClassName, selectClassName, textareaClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { LeaveHistoryTable } from '@/features/leave/LeaveDetailModal'
import { LeaveStatusBadge } from '@/features/leave/LeaveStatusBadge'
import {
  adjustApprovedLeaveDates,
  approveLeaveRequest,
  downloadMentorLeaveAttachment,
  invalidateLeave,
  leaveQueryKeys,
  listMentorLeaveRequests,
  rejectLeaveRequest,
  resolveLeaveConflict,
  reverseApprovedLeave,
} from '@/features/leave/leaveApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import type { ConflictResolution, LeaveRequestDto } from '@/lib/api/types'
import { formatDateOnly, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

type FilterTab = 'ALL' | 'PENDING' | 'CONFLICTS' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

export function MentorLeavePage() {
  const queryClient = useQueryClient()
  const query = useQuery({
    queryKey: leaveQueryKeys.mentorList(),
    queryFn: () => listMentorLeaveRequests(),
    retry: false,
  })

  const [tab, setTab] = useState<FilterTab>('PENDING')
  const [search, setSearch] = useState('')
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error'; title: string; message: string } | null>(null)

  const allRequests = query.data
  const pendingCount = useMemo(
    () => (allRequests ?? []).filter((r) => r.status === 'PENDING').length,
    [allRequests],
  )
  const conflictRequestCount = useMemo(
    () =>
      (allRequests ?? []).filter((r) =>
        r.conflicts.some((c) => c.resolution === 'PENDING'),
      ).length,
    [allRequests],
  )

  const filteredRequests = useMemo(() => {
    const q = search.trim().toLowerCase()
    return (allRequests ?? []).filter((leave) => {
      if (tab === 'PENDING' && leave.status !== 'PENDING') return false
      if (tab === 'APPROVED' && leave.status !== 'APPROVED') return false
      if (tab === 'REJECTED' && leave.status !== 'REJECTED') return false
      if (tab === 'CANCELLED' && leave.status !== 'CANCELLED') return false
      if (
        tab === 'CONFLICTS' &&
        !leave.conflicts.some((c) => c.resolution === 'PENDING')
      ) {
        return false
      }
      if (!q) return true
      return (
        leave.studentName.toLowerCase().includes(q) ||
        leave.rollNumber.toLowerCase().includes(q) ||
        leave.admissionNumber.toLowerCase().includes(q) ||
        leave.reason.toLowerCase().includes(q)
      )
    })
  }, [allRequests, search, tab])

  const selectedLeave = useMemo(
    () => (allRequests ?? []).find((r) => r.id === selectedId) ?? null,
    [allRequests, selectedId],
  )

  async function handleDownload(leave: LeaveRequestDto) {
    if (!leave.supportingDocument) return
    await downloadMentorLeaveAttachment(leave.id, leave.supportingDocument.filename)
  }

  if (query.isPending) {
    return (
      <section aria-labelledby="mentor-leave-title" className="space-y-5">
        <PageHeader title="Leave requests" titleId="mentor-leave-title" />
        <LoadingState label="Loading class leave requests…" />
      </section>
    )
  }

  if (query.isError) {
    const unassigned = query.error instanceof ApiError && query.error.status === 403
    return (
      <section aria-labelledby="mentor-leave-title" className="space-y-5">
        <PageHeader title="Leave requests" titleId="mentor-leave-title" />
        {unassigned ? (
          <EmptyState
            title="No class assigned"
            description="Your Class Mentor account is not currently assigned to an active class."
          />
        ) : (
          <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
        )}
      </section>
    )
  }

  const tabs: { key: FilterTab; label: string; count?: number }[] = [
    { key: 'PENDING', label: 'Pending', count: pendingCount },
    { key: 'CONFLICTS', label: 'Conflicts', count: conflictRequestCount },
    { key: 'APPROVED', label: 'Approved' },
    { key: 'REJECTED', label: 'Rejected' },
    { key: 'CANCELLED', label: 'Cancelled' },
    { key: 'ALL', label: 'All', count: allRequests?.length ?? 0 },
  ]

  return (
    <section aria-labelledby="mentor-leave-title" className="space-y-5">
      <PageHeader
        title="Leave requests"
        titleId="mentor-leave-title"
        description="Review leave requests for your assigned class and resolve attendance conflicts."
        actions={
          <>
            <HelpTip title="Leave & conflict rules" label="How leave approval and conflicts work">
              <p>
                Pending or rejected requests never alter attendance. Approving leave marks
                unmarked dates as <strong className="text-foreground">L (Approved Leave)</strong>,
                which is excluded from official %.
              </p>
              <p>
                If attendance already exists on approved dates, existing marks are preserved and
                flagged so you can choose per date to replace with <strong className="text-foreground">L</strong>{' '}
                or keep the existing entry with an audited reason.
              </p>
            </HelpTip>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/attendance">Open Attendance Register</Link>
            </Button>
          </>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      {conflictRequestCount > 0 ? (
        <Notice tone="warning" title="Attendance conflict resolution required (D-07)">
          {conflictRequestCount} approved leave request{conflictRequestCount === 1 ? ' has' : 's have'}{' '}
          dates where attendance was already marked. Existing marks are preserved until you explicitly
          choose whether to replace each date with Approved Leave (L) or keep the existing entry.
        </Notice>
      ) : null}

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
        <div className="flex flex-wrap items-center gap-1.5" role="tablist" aria-label="Filter leave requests">
          {tabs.map((item) => (
            <button
              key={item.key}
              type="button"
              role="tab"
              aria-selected={tab === item.key}
              onClick={() => setTab(item.key)}
              className={cn(
                'rounded-md px-3 py-1.5 text-sm font-medium transition-colors',
                tab === item.key
                  ? 'bg-primary-soft text-navy'
                  : 'text-muted-foreground hover:bg-secondary hover:text-foreground',
              )}
            >
              {item.label}
              {item.count !== undefined ? (
                <span className="ml-1.5 tabular-nums text-xs">({item.count})</span>
              ) : null}
            </button>
          ))}
        </div>

        <div className="w-full sm:w-64">
          <label htmlFor="mentor-leave-search" className="sr-only">
            Search leave requests
          </label>
          <input
            id="mentor-leave-search"
            type="search"
            className={inputClassName}
            placeholder="Search roll no, name, or reason…"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </div>
      </div>

      {filteredRequests.length === 0 ? (
        <EmptyState
          title="No matching leave requests"
          description="Requests submitted by students in your assigned class will appear here."
        />
      ) : (
        <DataTable label="Class leave requests">
          <TableHead>
            <Th>Roll No</Th>
            <Th>Student</Th>
            <Th>Dates</Th>
            <Th>Reason</Th>
            <Th>Document</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {filteredRequests.map((leave) => {
              const unresolvedCount = leave.conflicts.filter((c) => c.resolution === 'PENDING').length
              return (
                <tr key={leave.id}>
                  <Td className="font-mono text-xs tabular-nums">{leave.rollNumber}</Td>
                  <Td>
                    <Link
                      to={`/mentor/students/${leave.studentId}`}
                      className="font-medium text-primary hover:underline"
                    >
                      {leave.studentName}
                    </Link>
                    <p className="text-xs text-muted-foreground">{leave.admissionNumber}</p>
                  </Td>
                  <Td className="whitespace-nowrap tabular-nums">
                    <p className="font-medium">
                      {formatDateOnly(leave.startDate)} – {formatDateOnly(leave.endDate)}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {leave.dayCount} day{leave.dayCount === 1 ? '' : 's'}
                    </p>
                  </Td>
                  <Td className="max-w-xs">
                    <p className="line-clamp-2 text-sm">{leave.reason}</p>
                    {leave.reviewerRemarks ? (
                      <p className="mt-0.5 text-xs text-muted-foreground">
                        Remarks: {leave.reviewerRemarks}
                      </p>
                    ) : null}
                  </Td>
                  <Td>
                    {leave.supportingDocument ? (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => void handleDownload(leave)}
                      >
                        <Download className="h-3.5 w-3.5" aria-hidden="true" />
                        Download
                      </Button>
                    ) : (
                      <span className="text-xs text-muted-foreground">None</span>
                    )}
                  </Td>
                  <Td>
                    <div className="flex flex-col items-start gap-1">
                      <LeaveStatusBadge status={leave.status} />
                      {unresolvedCount > 0 ? (
                        <span className="inline-flex items-center rounded border border-warning/40 bg-warning/10 px-1.5 py-0.5 text-xs font-medium text-warning">
                          {unresolvedCount} conflict{unresolvedCount === 1 ? '' : 's'} pending
                        </span>
                      ) : null}
                    </div>
                  </Td>
                  <Td>
                    <Button
                      type="button"
                      variant={leave.status === 'PENDING' || unresolvedCount > 0 ? 'default' : 'outline'}
                      size="sm"
                      onClick={() => setSelectedId(leave.id)}
                    >
                      {leave.status === 'PENDING'
                        ? 'Review'
                        : unresolvedCount > 0
                          ? 'Resolve conflicts'
                          : 'Manage / history'}
                    </Button>
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {selectedLeave ? (
        <MentorLeaveReviewModal
          leave={selectedLeave}
          onDownload={() => handleDownload(selectedLeave)}
          onChanged={(message) => {
            invalidateLeave(queryClient)
            setBanner({ tone: 'success', title: 'Leave updated', message })
          }}
          onClose={() => setSelectedId(null)}
        />
      ) : null}
    </section>
  )
}

function MentorLeaveReviewModal({
  leave,
  onDownload,
  onChanged,
  onClose,
}: {
  leave: LeaveRequestDto
  onDownload: () => Promise<void>
  onChanged: (message: string) => void
  onClose: () => void
}) {
  const [remarks, setRemarks] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const [conflictChoices, setConflictChoices] = useState<
    Record<string, { resolution: Extract<ConflictResolution, 'REPLACE_WITH_L' | 'KEEP_EXISTING'>; reason: string }>
  >({})
  const [adjustOpen, setAdjustOpen] = useState(false)
  const [adjStart, setAdjStart] = useState(leave.startDate)
  const [adjEnd, setAdjEnd] = useState(leave.endDate)
  const [adjReason, setAdjReason] = useState('')
  const [reverseReason, setReverseReason] = useState('')

  async function handleApprove() {
    setBusy(true)
    setError(null)
    try {
      const updated = await approveLeaveRequest(leave.id, remarks.trim() || undefined)
      const conflicts = updated.conflicts.filter((c) => c.resolution === 'PENDING').length
      onChanged(
        conflicts > 0
          ? `Approved leave for ${leave.studentName}. ${conflicts} existing attendance date${conflicts === 1 ? ' needs' : 's need'} conflict resolution.`
          : `Approved leave for ${leave.studentName} and updated attendance register with L.`,
      )
      if (conflicts === 0) {
        onClose()
      }
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleReject() {
    if (!remarks.trim()) {
      setError('Enter rejection remarks explaining the decision.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await rejectLeaveRequest(leave.id, remarks.trim())
      onChanged(`Rejected leave request for ${leave.studentName}.`)
      onClose()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleResolveConflict(conflictId: string, date: string) {
    const entry = conflictChoices[conflictId] ?? { resolution: 'REPLACE_WITH_L', reason: '' }
    if (!entry.reason.trim()) {
      setError(`Enter a reason before resolving the conflict on ${formatDateOnly(date)}.`)
      return
    }
    setBusy(true)
    setError(null)
    try {
      await resolveLeaveConflict(leave.id, conflictId, entry.resolution, entry.reason.trim())
      onChanged(`Resolved attendance conflict on ${formatDateOnly(date)}.`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleAdjustDates() {
    if (!adjStart || !adjEnd || adjEnd < adjStart) {
      setError('Select a valid adjusted date range.')
      return
    }
    if (!adjReason.trim()) {
      setError('Enter a reason for changing approved leave dates.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await adjustApprovedLeaveDates(leave.id, adjStart, adjEnd, adjReason.trim())
      setAdjustOpen(false)
      setAdjReason('')
      onChanged(`Updated approved leave dates for ${leave.studentName}.`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleReverse() {
    if (!reverseReason.trim()) {
      setError('Enter a reason before reversing approved leave.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await reverseApprovedLeave(leave.id, reverseReason.trim())
      onChanged(`Reversed approved leave for ${leave.studentName} and restored unmarked attendance where L applied.`)
      onClose()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  const pendingConflicts = leave.conflicts.filter((c) => c.resolution === 'PENDING')

  return (
    <Modal
      title={`${leave.studentName} · Leave request`}
      description={`Roll ${leave.rollNumber} · ${formatDateOnly(leave.startDate)} to ${formatDateOnly(leave.endDate)} (${leave.dayCount} day${leave.dayCount === 1 ? '' : 's'})`}
      size="xl"
      onClose={onClose}
    >
      <div className="space-y-5">
        {error ? (
          <Notice tone="error" title="Action failed" onDismiss={() => setError(null)}>
            {error}
          </Notice>
        ) : null}

        <dl className="grid gap-4 rounded-lg border border-border bg-secondary/40 p-4 sm:grid-cols-2">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Status</dt>
            <dd className="mt-1">
              <LeaveStatusBadge status={leave.status} />
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Submitted</dt>
            <dd className="mt-0.5 text-sm tabular-nums text-foreground">{formatDateTime(leave.createdAt)}</dd>
          </div>
          <div className="sm:col-span-2">
            <dt className="text-xs font-medium text-muted-foreground">Student reason</dt>
            <dd className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">{leave.reason}</dd>
          </div>
          {leave.supportingDocument ? (
            <div className="sm:col-span-2">
              <dt className="text-xs font-medium text-muted-foreground">Supporting document</dt>
              <dd className="mt-1">
                <Button type="button" variant="outline" size="sm" onClick={() => void onDownload()}>
                  <Download className="h-3.5 w-3.5" aria-hidden="true" />
                  {leave.supportingDocument.filename}
                </Button>
              </dd>
            </div>
          ) : null}
        </dl>

        {leave.status === 'PENDING' ? (
          <div className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-4">
            <h3 className="text-sm font-semibold text-foreground">Mentor decision</h3>
            <Field
              label="Decision remarks"
              htmlFor="mentor-leave-remarks"
              hint="Optional when approving; required when rejecting."
            >
              <textarea
                id="mentor-leave-remarks"
                className={textareaClassName}
                value={remarks}
                onChange={(event) => setRemarks(event.target.value)}
                placeholder="Add remarks for the student record…"
                disabled={busy}
              />
            </Field>
            <div className="flex flex-wrap items-center gap-2">
              <Button type="button" disabled={busy} onClick={() => void handleApprove()}>
                Approve leave
              </Button>
              <Button
                type="button"
                variant="destructive"
                disabled={busy}
                onClick={() => void handleReject()}
              >
                Reject leave
              </Button>
            </div>
          </div>
        ) : null}

        {pendingConflicts.length > 0 ? (
          <div className="space-y-3 rounded-lg border border-warning/40 bg-warning/5 p-4">
            <div>
              <h3 className="text-sm font-semibold text-foreground">
                Resolve attendance conflicts (D-07)
              </h3>
              <p className="mt-0.5 text-xs text-muted-foreground">
                Existing attendance on these dates was preserved. Choose per date whether to replace
                with Approved Leave (L) or keep the recorded mark. A reason is required and audited.
              </p>
            </div>

            <div className="space-y-3">
              {pendingConflicts.map((conflict) => {
                const choice = conflictChoices[conflict.id] ?? {
                  resolution: 'REPLACE_WITH_L' as const,
                  reason: '',
                }
                return (
                  <div
                    key={conflict.id}
                    className="grid gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3 md:grid-cols-[140px_180px_1fr_auto] md:items-end"
                  >
                    <div>
                      <p className="text-xs font-medium text-muted-foreground">Date &amp; existing</p>
                      <p className="mt-0.5 text-sm font-semibold tabular-nums text-foreground">
                        {formatDateOnly(conflict.conflictDate)} · {conflict.existingStatus}
                      </p>
                    </div>
                    <div>
                      <label
                        htmlFor={`conflict-res-${conflict.id}`}
                        className="mb-1 block text-xs font-medium text-muted-foreground"
                      >
                        Resolution
                      </label>
                      <select
                        id={`conflict-res-${conflict.id}`}
                        className={selectClassName}
                        value={choice.resolution}
                        disabled={busy}
                        onChange={(event) =>
                          setConflictChoices((prev) => ({
                            ...prev,
                            [conflict.id]: {
                              ...choice,
                              resolution: event.target.value as Extract<
                                ConflictResolution,
                                'REPLACE_WITH_L' | 'KEEP_EXISTING'
                              >,
                            },
                          }))
                        }
                      >
                        <option value="REPLACE_WITH_L">Replace with L</option>
                        <option value="KEEP_EXISTING">Keep existing ({conflict.existingStatus})</option>
                      </select>
                    </div>
                    <div>
                      <label
                        htmlFor={`conflict-reason-${conflict.id}`}
                        className="mb-1 block text-xs font-medium text-muted-foreground"
                      >
                        Reason (required)
                      </label>
                      <input
                        id={`conflict-reason-${conflict.id}`}
                        type="text"
                        className={inputClassName}
                        placeholder="Why replace or keep?"
                        value={choice.reason}
                        disabled={busy}
                        onChange={(event) =>
                          setConflictChoices((prev) => ({
                            ...prev,
                            [conflict.id]: { ...choice, reason: event.target.value },
                          }))
                        }
                      />
                    </div>
                    <Button
                      type="button"
                      size="sm"
                      disabled={busy}
                      onClick={() => void handleResolveConflict(conflict.id, conflict.conflictDate)}
                    >
                      Apply
                    </Button>
                  </div>
                )
              })}
            </div>
          </div>
        ) : null}

        {leave.status === 'APPROVED' ? (
          <div className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h3 className="text-sm font-semibold text-foreground">Approved leave adjustments</h3>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setAdjustOpen((open) => !open)}
              >
                {adjustOpen ? 'Close date adjustment' : 'Adjust approved dates'}
              </Button>
            </div>

            {adjustOpen ? (
              <div className="space-y-3 rounded-lg border border-border bg-secondary/30 p-3">
                <div className={formGridClassName}>
                  <Field label="New start date" htmlFor="adj-start">
                    <input
                      id="adj-start"
                      type="date"
                      className={inputClassName}
                      value={adjStart}
                      onChange={(event) => setAdjStart(event.target.value)}
                    />
                  </Field>
                  <Field label="New end date" htmlFor="adj-end">
                    <input
                      id="adj-end"
                      type="date"
                      className={inputClassName}
                      value={adjEnd}
                      min={adjStart}
                      onChange={(event) => setAdjEnd(event.target.value)}
                    />
                  </Field>
                </div>
                <Field label="Reason for date change" htmlFor="adj-reason" required>
                  <input
                    id="adj-reason"
                    type="text"
                    className={inputClassName}
                    value={adjReason}
                    onChange={(event) => setAdjReason(event.target.value)}
                    placeholder="Reason for adjusting approved dates…"
                  />
                </Field>
                <Button type="button" size="sm" disabled={busy} onClick={() => void handleAdjustDates()}>
                  Save adjusted dates
                </Button>
              </div>
            ) : null}

            <div className="border-t border-border pt-3">
              <div className="grid gap-3 sm:grid-cols-[1fr_auto] sm:items-end">
                <Field
                  label="Reverse approved leave"
                  htmlFor="reverse-reason"
                  hint="Reversing removes L marks applied by this leave and records an audit entry."
                >
                  <input
                    id="reverse-reason"
                    type="text"
                    className={inputClassName}
                    value={reverseReason}
                    onChange={(event) => setReverseReason(event.target.value)}
                    placeholder="Reason for cancelling approved leave…"
                    disabled={busy}
                  />
                </Field>
                <ConfirmButton
                  label="Reverse leave"
                  confirmLabel="Confirm reversal"
                  destructive
                  busy={busy}
                  onConfirm={handleReverse}
                />
              </div>
            </div>
          </div>
        ) : null}

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">Decision &amp; conflict history</h3>
          <LeaveHistoryTable history={leave.history} />
        </div>
      </div>
    </Modal>
  )
}
