import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { formGridClassName, inputClassName, textareaClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { LeaveDetailModal } from '@/features/leave/LeaveDetailModal'
import { LeaveStatusBadge } from '@/features/leave/LeaveStatusBadge'
import {
  cancelStudentPendingLeave,
  downloadStudentLeaveAttachment,
  invalidateLeave,
  leaveQueryKeys,
  listStudentLeaveRequests,
  submitStudentLeaveRequest,
} from '@/features/leave/leaveApi'
import { errorMessage } from '@/lib/api/client'
import type { LeaveRequestDto } from '@/lib/api/types'
import { formatDateOnly, formatDateTime } from '@/lib/format'

const MAX_FILE_BYTES = 5 * 1024 * 1024

export function StudentLeavePage() {
  const queryClient = useQueryClient()
  const fileInputRef = useRef<HTMLInputElement>(null)

  const query = useQuery({
    queryKey: leaveQueryKeys.studentList,
    queryFn: listStudentLeaveRequests,
    retry: false,
  })

  const [formOpen, setFormOpen] = useState(false)
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const [reason, setReason] = useState('')
  const [attachment, setAttachment] = useState<File | null>(null)
  const [submitBusy, setSubmitBusy] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error'; title: string; message: string } | null>(null)
  const [busyCancelId, setBusyCancelId] = useState<string | null>(null)
  const [selectedLeave, setSelectedLeave] = useState<LeaveRequestDto | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError(null)
    setBanner(null)

    if (!startDate || !endDate) {
      setFormError('Select both start date and end date.')
      return
    }
    if (endDate < startDate) {
      setFormError('End date cannot be earlier than start date.')
      return
    }
    if (!reason.trim()) {
      setFormError('Enter the reason for your leave request.')
      return
    }
    if (attachment && attachment.size > MAX_FILE_BYTES) {
      setFormError('Supporting document must be 5 MB or smaller.')
      return
    }

    setSubmitBusy(true)
    try {
      await submitStudentLeaveRequest({
        startDate,
        endDate,
        reason: reason.trim(),
        attachment,
      })
      setStartDate('')
      setEndDate('')
      setReason('')
      setAttachment(null)
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      setFormOpen(false)
      invalidateLeave(queryClient)
      setBanner({
        tone: 'success',
        title: 'Leave request submitted',
        message: 'Your request is pending review by your Class Mentor.',
      })
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setSubmitBusy(false)
    }
  }

  async function handleCancel(leave: LeaveRequestDto) {
    setBusyCancelId(leave.id)
    setBanner(null)
    try {
      await cancelStudentPendingLeave(leave.id, 'Withdrawn by student')
      invalidateLeave(queryClient)
      setBanner({
        tone: 'success',
        title: 'Request withdrawn',
        message: `Withdrew leave request for ${formatDateOnly(leave.startDate)} – ${formatDateOnly(leave.endDate)}.`,
      })
    } catch (caught) {
      setBanner({
        tone: 'error',
        title: 'Could not withdraw request',
        message: errorMessage(caught),
      })
    } finally {
      setBusyCancelId(null)
    }
  }

  async function handleDownload(leave: LeaveRequestDto) {
    if (!leave.supportingDocument) return
    await downloadStudentLeaveAttachment(leave.id, leave.supportingDocument.filename)
  }

  if (query.isPending) {
    return (
      <section aria-labelledby="student-leave-title" className="space-y-5">
        <PageHeader title="Leave requests" titleId="student-leave-title" />
        <LoadingState label="Loading your leave requests…" />
      </section>
    )
  }

  if (query.isError) {
    return (
      <section aria-labelledby="student-leave-title" className="space-y-5">
        <PageHeader title="Leave requests" titleId="student-leave-title" />
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      </section>
    )
  }

  const requests = query.data

  return (
    <section aria-labelledby="student-leave-title" className="space-y-5">
      <PageHeader
        title="Leave requests"
        titleId="student-leave-title"
        description="Submit leave requests for your active class and track your Class Mentor's decision."
        actions={
          <>
            <HelpTip title="How leave affects attendance" label="How leave requests work">
              <p>
                Pending or rejected requests do not change attendance. Approved leave appears as{' '}
                <strong className="text-foreground">L</strong> and is excluded from the official
                attendance percentage denominator.
              </p>
              <p>You can withdraw a request while its status is still Pending.</p>
            </HelpTip>
            <Button type="button" onClick={() => setFormOpen((open) => !open)}>
              {formOpen ? 'Close form' : 'New leave request'}
            </Button>
          </>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      {formOpen ? (
        <section aria-label="Submit leave request" className="rounded-2xl border border-border bg-surface shadow-surface p-5 shadow-surface">
          <div className="mb-4">
            <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Submit leave request</h2>
            <p className="mt-0.5 text-sm text-muted-foreground">
              Approved leave is shown separately as L in attendance and does not count as absence.
            </p>
          </div>

          {formError ? (
            <div className="mb-4">
              <Notice tone="error" title="Could not submit request" onDismiss={() => setFormError(null)}>
                {formError}
              </Notice>
            </div>
          ) : null}

          <form onSubmit={(event) => void handleSubmit(event)} className="space-y-4" noValidate>
            <div className={formGridClassName}>
              <Field label="Start date" htmlFor="leave-start-date" required>
                <input
                  id="leave-start-date"
                  type="date"
                  className={inputClassName}
                  value={startDate}
                  onChange={(event) => setStartDate(event.target.value)}
                  disabled={submitBusy}
                />
              </Field>
              <Field label="End date" htmlFor="leave-end-date" required>
                <input
                  id="leave-end-date"
                  type="date"
                  className={inputClassName}
                  value={endDate}
                  min={startDate || undefined}
                  onChange={(event) => setEndDate(event.target.value)}
                  disabled={submitBusy}
                />
              </Field>
            </div>

            <Field label="Reason" htmlFor="leave-reason" required hint="State dates context clearly (maximum 1000 characters).">
              <textarea
                id="leave-reason"
                className={textareaClassName}
                maxLength={1000}
                value={reason}
                onChange={(event) => setReason(event.target.value)}
                placeholder="Explain the reason for your leave…"
                disabled={submitBusy}
              />
            </Field>

            <Field
              label="Supporting document (optional)"
              htmlFor="leave-attachment"
              hint="Accepted formats: PDF, PNG, or JPG up to 5 MB. Stored privately and accessible only to you and authorized staff."
            >
              <input
                ref={fileInputRef}
                id="leave-attachment"
                type="file"
                accept=".pdf,.png,.jpg,.jpeg"
                disabled={submitBusy}
                className="block w-full text-sm text-foreground file:mr-3 file:rounded-md file:border file:border-input file:bg-secondary file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-foreground hover:file:bg-secondary/80"
                onChange={(event) => setAttachment(event.target.files?.[0] ?? null)}
              />
            </Field>

            <div className="flex flex-wrap items-center gap-2 pt-1">
              <Button type="submit" disabled={submitBusy} aria-busy={submitBusy}>
                {submitBusy ? 'Submitting…' : 'Submit request'}
              </Button>
              <Button
                type="button"
                variant="outline"
                disabled={submitBusy}
                onClick={() => {
                  setFormOpen(false)
                  setFormError(null)
                }}
              >
                Cancel
              </Button>
            </div>
          </form>
        </section>
      ) : null}

      {requests.length === 0 ? (
        <EmptyState
          title="No leave requests yet"
          description="Use New leave request when you need to submit an absence request for mentor approval."
        />
      ) : (
        <>
          <div className="space-y-3 md:hidden">
            {requests.map((leave) => (
              <div key={leave.id} className="space-y-3 rounded-2xl border border-border bg-surface shadow-surface p-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <p className="text-sm font-semibold text-foreground tabular-nums">
                      {formatDateOnly(leave.startDate)} – {formatDateOnly(leave.endDate)}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {leave.dayCount} day{leave.dayCount === 1 ? '' : 's'} · {leave.classSectionName}
                    </p>
                  </div>
                  <LeaveStatusBadge status={leave.status} />
                </div>
                <p className="text-sm text-foreground">{leave.reason}</p>
                {leave.reviewerRemarks ? (
                  <p className="text-xs text-muted-foreground">
                    Remarks ({leave.reviewedByUsername ?? 'Mentor'}): {leave.reviewerRemarks}
                  </p>
                ) : null}
                <div className="flex flex-wrap items-center gap-2">
                  <Button type="button" variant="outline" size="sm" onClick={() => setSelectedLeave(leave)}>
                    Details
                  </Button>
                  {leave.supportingDocument ? (
                    <Button type="button" variant="outline" size="sm" onClick={() => void handleDownload(leave)}>
                      <Download className="h-3.5 w-3.5" aria-hidden="true" />
                      Document
                    </Button>
                  ) : null}
                  {leave.status === 'PENDING' ? (
                    <ConfirmButton
                      label="Withdraw"
                      confirmLabel="Confirm withdraw"
                      destructive
                      busy={busyCancelId === leave.id}
                      onConfirm={() => handleCancel(leave)}
                    />
                  ) : null}
                </div>
              </div>
            ))}
          </div>

          <div className="hidden md:block">
            <DataTable label="My leave requests">
              <TableHead>
                <Th>Dates</Th>
                <Th>Class</Th>
                <Th>Reason</Th>
                <Th>Document</Th>
                <Th>Status</Th>
                <Th>Decision &amp; remarks</Th>
                <Th>Actions</Th>
              </TableHead>
              <TableBody>
                {requests.map((leave) => (
                  <tr key={leave.id}>
                    <Td className="whitespace-nowrap tabular-nums">
                      <p className="font-medium">
                        {formatDateOnly(leave.startDate)} – {formatDateOnly(leave.endDate)}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        {leave.dayCount} day{leave.dayCount === 1 ? '' : 's'} · Submitted {formatDateTime(leave.createdAt)}
                      </p>
                    </Td>
                    <Td>{leave.classSectionName}</Td>
                    <Td className="max-w-xs">
                      <p className="line-clamp-2 text-sm">{leave.reason}</p>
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
                      <LeaveStatusBadge status={leave.status} />
                    </Td>
                    <Td className="max-w-xs text-xs text-muted-foreground">
                      {leave.reviewedByUsername ? (
                        <div>
                          <p className="font-medium text-foreground">{leave.reviewedByUsername}</p>
                          <p>{leave.reviewerRemarks ?? formatDateTime(leave.reviewedAt)}</p>
                        </div>
                      ) : leave.cancellationReason ? (
                        leave.cancellationReason
                      ) : (
                        'Awaiting mentor review'
                      )}
                    </Td>
                    <Td>
                      <div className="flex flex-wrap items-center gap-2">
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={() => setSelectedLeave(leave)}
                        >
                          History
                        </Button>
                        {leave.status === 'PENDING' ? (
                          <ConfirmButton
                            label="Withdraw"
                            confirmLabel="Confirm withdraw"
                            destructive
                            busy={busyCancelId === leave.id}
                            onConfirm={() => handleCancel(leave)}
                          />
                        ) : null}
                      </div>
                    </Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          </div>
        </>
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
