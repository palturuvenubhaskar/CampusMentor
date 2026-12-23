import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { textareaClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  academicsQueryKeys,
  getHodAcademicsOverview,
  getHodExamAudit,
  getHodExamMarks,
  invalidateAcademics,
  returnHodExam,
  verifyHodExam,
} from '@/features/academics/academicsApi'
import { errorMessage } from '@/lib/api/client'
import type { ExamVerificationStatus, HodExamQueueItemDto } from '@/lib/api/types'
import { formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

const VERIFICATION_LABELS: Record<ExamVerificationStatus, { label: string; style: string }> = {
  DRAFT: { label: 'Draft', style: 'border-border bg-secondary text-muted-foreground' },
  SUBMITTED: { label: 'Submitted for verification', style: 'border-warning/40 bg-warning/10 text-warning' },
  VERIFIED: { label: 'Verified', style: 'border-success/30 bg-success/10 text-success' },
  RETURNED: { label: 'Returned for correction', style: 'border-destructive/30 bg-destructive/10 text-destructive' },
}

export function HodAcademicsPage() {
  const queryClient = useQueryClient()
  const query = useQuery({
    queryKey: academicsQueryKeys.hodOverview,
    queryFn: getHodAcademicsOverview,
    retry: false,
  })

  const [selectedExam, setSelectedExam] = useState<HodExamQueueItemDto | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error'; title: string; message: string } | null>(null)

  if (query.isPending) {
    return (
      <section aria-labelledby="hod-academics-title" className="space-y-5">
        <PageHeader title="Department academics" titleId="hod-academics-title" />
        <LoadingState label="Loading department academic summary…" />
      </section>
    )
  }

  if (query.isError) {
    return (
      <section aria-labelledby="hod-academics-title" className="space-y-5">
        <PageHeader title="Department academics" titleId="hod-academics-title" />
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      </section>
    )
  }

  const data = query.data
  const pendingCount = data.exams.filter((e) => e.verificationStatus === 'SUBMITTED').length

  return (
    <section aria-labelledby="hod-academics-title" className="space-y-6">
      <PageHeader
        title="Department academics"
        titleId="hod-academics-title"
        description={`${data.departmentName} · Review class offerings and verify or return submitted marks.`}
        actions={
          <HelpTip title="HOD verification rules" label="How HOD mark verification works">
            <p>
              HOD review is read-only — values cannot be edited directly during verification.
            </p>
            <p>
              <strong className="text-foreground">Verify &amp; publish</strong> makes marks official
              and visible to students. <strong className="text-foreground">Return for correction</strong>{' '}
              unlocks the sheet for the Class Mentor with your remarks. Both actions are audited.
            </p>
          </HelpTip>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      {pendingCount > 0 ? (
        <Notice tone="info" title="Marks awaiting verification">
          {pendingCount} assessment{pendingCount === 1 ? ' is' : 's are'} submitted by class mentors
          and waiting for HOD verification.
        </Notice>
      ) : null}

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Class academic summary</h2>
        {data.classes.length === 0 ? (
          <EmptyState
            title="No classes in department"
            description="Classes assigned to your department will appear here."
          />
        ) : (
          <DataTable label="Department class academics summary">
            <TableHead>
              <Th>Class</Th>
              <Th>Sem</Th>
              <Th>Class Mentor</Th>
              <Th>Offerings</Th>
              <Th>Draft</Th>
              <Th>Submitted</Th>
              <Th>Verified</Th>
              <Th>Returned</Th>
              <Th>Open backlogs</Th>
            </TableHead>
            <TableBody>
              {data.classes.map((cls) => (
                <tr key={cls.classSectionId}>
                  <Td className="font-medium">{cls.classSectionName}</Td>
                  <Td className="tabular-nums">{cls.semesterNumber}</Td>
                  <Td>{cls.mentorName ?? 'Not assigned'}</Td>
                  <Td className="tabular-nums">{cls.offeringCount}</Td>
                  <Td className="tabular-nums">{cls.draftExamCount}</Td>
                  <Td className="tabular-nums font-semibold text-warning">{cls.submittedExamCount}</Td>
                  <Td className="tabular-nums text-success">{cls.verifiedExamCount}</Td>
                  <Td className="tabular-nums text-destructive">{cls.returnedExamCount}</Td>
                  <Td className="tabular-nums">{cls.openBacklogCount}</Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Assessments &amp; verification queue</h2>
        {data.exams.length === 0 ? (
          <EmptyState
            title="No assessments recorded yet"
            description="Assessments created by class mentors for their subject offerings will appear here."
          />
        ) : (
          <DataTable label="Department exam verification queue">
            <TableHead>
              <Th>Class</Th>
              <Th>Subject</Th>
              <Th>Assessment</Th>
              <Th>Max</Th>
              <Th>Status</Th>
              <Th>Verification notes</Th>
              <Th>Action</Th>
            </TableHead>
            <TableBody>
              {data.exams.map((exam) => {
                const badge = VERIFICATION_LABELS[exam.verificationStatus]
                return (
                  <tr key={exam.examId}>
                    <Td>{exam.classSectionName}</Td>
                    <Td>
                      <span className="font-mono text-xs text-muted-foreground">{exam.subjectCode}</span> ·{' '}
                      <span className="font-medium">{exam.subjectName}</span>
                    </Td>
                    <Td>
                      <p className="font-medium">{exam.examName}</p>
                      <p className="text-xs text-muted-foreground">{exam.examType}</p>
                    </Td>
                    <Td className="tabular-nums">{exam.maxMarks}</Td>
                    <Td>
                      <span
                        className={cn(
                          'inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-medium',
                          badge.style,
                        )}
                      >
                        {badge.label}
                      </span>
                    </Td>
                    <Td className="max-w-xs text-xs text-muted-foreground">
                      {exam.verificationRemarks ??
                        (exam.submittedAt ? `Submitted ${formatDateTime(exam.submittedAt)}` : '—')}
                    </Td>
                    <Td>
                      <Button
                        type="button"
                        variant={exam.verificationStatus === 'SUBMITTED' ? 'default' : 'outline'}
                        size="sm"
                        onClick={() => setSelectedExam(exam)}
                      >
                        {exam.verificationStatus === 'SUBMITTED' ? 'Inspect & verify' : 'Inspect marks'}
                      </Button>
                    </Td>
                  </tr>
                )
              })}
            </TableBody>
          </DataTable>
        )}
      </div>

      {selectedExam ? (
        <HodExamVerificationModal
          exam={selectedExam}
          onCompleted={(msg) => {
            invalidateAcademics(queryClient)
            setBanner({ tone: 'success', title: 'Verification updated', message: msg })
            setSelectedExam(null)
          }}
          onClose={() => setSelectedExam(null)}
        />
      ) : null}
    </section>
  )
}

function HodExamVerificationModal({
  exam,
  onCompleted,
  onClose,
}: {
  exam: HodExamQueueItemDto
  onCompleted: (msg: string) => void
  onClose: () => void
}) {
  const sheetQuery = useQuery({
    queryKey: academicsQueryKeys.hodExamMarks(exam.examId),
    queryFn: () => getHodExamMarks(exam.examId),
    retry: false,
  })
  const auditQuery = useQuery({
    queryKey: academicsQueryKeys.hodExamAudit(exam.examId),
    queryFn: () => getHodExamAudit(exam.examId),
    retry: false,
  })

  const [remarks, setRemarks] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleVerify() {
    setBusy(true)
    setError(null)
    try {
      await verifyHodExam(exam.examId, remarks.trim() || undefined)
      onCompleted(`Verified ${exam.examName} (${exam.subjectCode}) for ${exam.classSectionName}.`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleReturn() {
    if (!remarks.trim()) {
      setError('Enter remarks explaining what the Class Mentor needs to correct.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await returnHodExam(exam.examId, remarks.trim())
      onCompleted(`Returned ${exam.examName} (${exam.subjectCode}) to the Class Mentor for correction.`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`${exam.subjectCode} · ${exam.examName}`}
      description={`${exam.classSectionName} · Max ${exam.maxMarks} marks · Read-only HOD review (D-04)`}
      size="xl"
      onClose={onClose}
    >
      <div className="space-y-5">
        {error ? (
          <Notice tone="error" title="Action failed" onDismiss={() => setError(null)}>
            {error}
          </Notice>
        ) : null}

        {sheetQuery.isPending ? (
          <LoadingState label="Loading submitted marks…" />
        ) : sheetQuery.isError ? (
          <ErrorState message={errorMessage(sheetQuery.error)} onRetry={() => void sheetQuery.refetch()} />
        ) : (
          <DataTable label="Submitted marks sheet">
            <TableHead>
              <Th>Roll No</Th>
              <Th>Student</Th>
              <Th>Marks obtained</Th>
              <Th>Absent</Th>
              <Th>Remarks</Th>
            </TableHead>
            <TableBody>
              {sheetQuery.data.rows.map((row) => (
                <tr key={row.studentId}>
                  <Td className="font-mono text-xs">{row.rollNumber}</Td>
                  <Td className="font-medium">{row.fullName}</Td>
                  <Td className="tabular-nums">
                    {row.absent ? '—' : row.marksObtained !== null ? `${row.marksObtained} / ${exam.maxMarks}` : 'Not entered'}
                  </Td>
                  <Td>{row.absent ? 'Absent' : 'No'}</Td>
                  <Td className="text-muted-foreground">{row.remarks ?? '—'}</Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}

        {exam.verificationStatus === 'SUBMITTED' ? (
          <div className="space-y-3 rounded-lg border border-border bg-secondary/30 p-4">
            <Field
              label="Verification remarks"
              htmlFor="hod-verify-remarks"
              hint="Optional when approving; required when returning marks to the mentor for correction."
            >
              <textarea
                id="hod-verify-remarks"
                className={textareaClassName}
                value={remarks}
                onChange={(event) => setRemarks(event.target.value)}
                placeholder="Enter verification note or correction feedback…"
                disabled={busy}
              />
            </Field>
            <div className="flex flex-wrap items-center gap-2">
              <Button type="button" disabled={busy} onClick={() => void handleVerify()}>
                Verify &amp; publish marks
              </Button>
              <Button type="button" variant="destructive" disabled={busy} onClick={() => void handleReturn()}>
                Return for correction
              </Button>
            </div>
          </div>
        ) : null}

        {auditQuery.data && auditQuery.data.length > 0 ? (
          <div className="space-y-2">
            <h3 className="text-sm font-semibold text-foreground">Marks edit audit trail</h3>
            <DataTable label="Marks audit log">
              <TableHead>
                <Th>Changed at</Th>
                <Th>Student</Th>
                <Th>Previous</Th>
                <Th>New</Th>
                <Th>Actor</Th>
                <Th>Reason</Th>
              </TableHead>
              <TableBody>
                {auditQuery.data.map((a) => (
                  <tr key={a.id}>
                    <Td className="whitespace-nowrap tabular-nums text-xs">{formatDateTime(a.changedAt)}</Td>
                    <Td>
                      {a.rollNumber} · {a.studentName}
                    </Td>
                    <Td className="tabular-nums">
                      {a.previousAbsent ? 'Absent' : (a.previousMarks ?? '—')}
                    </Td>
                    <Td className="tabular-nums">{a.newAbsent ? 'Absent' : (a.newMarks ?? '—')}</Td>
                    <Td>{a.actorUsername ?? '—'}</Td>
                    <Td className="text-muted-foreground">{a.reason ?? '—'}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          </div>
        ) : null}
      </div>
    </Modal>
  )
}
