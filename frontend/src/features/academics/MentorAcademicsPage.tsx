import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Download, Upload } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { formGridClassName, inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  academicsQueryKeys,
  commitMarksImport,
  createMentorExam,
  createMentorSubjectOffering,
  downloadMarksImportTemplate,
  getMentorAcademicsOverview,
  getMentorExamAudit,
  getMentorExamMarks,
  invalidateAcademics,
  previewMarksImport,
  reopenMentorExam,
  saveMentorExamMarks,
  submitMentorExam,
} from '@/features/academics/academicsApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import type {
  ExamDto,
  ExamType,
  ExamVerificationStatus,
  MarksImportPreviewDto,
  SubjectOfferingDto,
} from '@/lib/api/types'
import { formatDateOnly, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

const VERIFICATION_META: Record<ExamVerificationStatus, { label: string; badge: string }> = {
  DRAFT: { label: 'Draft', badge: 'border-border bg-secondary text-muted-foreground' },
  SUBMITTED: { label: 'Submitted to HOD', badge: 'border-warning/40 bg-warning/10 text-warning' },
  VERIFIED: { label: 'Verified (Published)', badge: 'border-success/30 bg-success/10 text-success' },
  RETURNED: { label: 'Returned by HOD', badge: 'border-destructive/30 bg-destructive/10 text-destructive' },
}

export function MentorAcademicsPage() {
  const queryClient = useQueryClient()
  const query = useQuery({
    queryKey: academicsQueryKeys.mentorOverview,
    queryFn: getMentorAcademicsOverview,
    retry: false,
  })

  const [offeringModalOpen, setOfferingModalOpen] = useState(false)
  const [newExamOffering, setNewExamOffering] = useState<SubjectOfferingDto | null>(null)
  const [activeExamId, setActiveExamId] = useState<string | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error'; title: string; message: string } | null>(null)

  if (query.isPending) {
    return (
      <section aria-labelledby="mentor-academics-title" className="space-y-5">
        <PageHeader title="Academics and marks" titleId="mentor-academics-title" />
        <LoadingState label="Loading class subject offerings…" />
      </section>
    )
  }

  if (query.isError) {
    const unassigned = query.error instanceof ApiError && query.error.status === 403
    return (
      <section aria-labelledby="mentor-academics-title" className="space-y-5">
        <PageHeader title="Academics and marks" titleId="mentor-academics-title" />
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

  const data = query.data
  const existingSubjectIds = new Set(data.offerings.map((o) => o.subjectId))
  const addableSubjects = data.availableSubjects.filter((s) => !existingSubjectIds.has(s.id))

  return (
    <section aria-labelledby="mentor-academics-title" className="space-y-5">
      <PageHeader
        title="Academics and marks"
        titleId="mentor-academics-title"
        description={`${data.classSectionName} · Manage class subject offerings, assessments, and exam marks.`}
        actions={
          <>
            <HelpTip title="Marks workflow & statuses" label="How academics and verification work">
              <p>
                Add semester offerings from the master catalogue, create assessments, and enter or
                import marks before submitting to the HOD.
              </p>
              <ul className="space-y-1 border-t border-border pt-2">
                <li>
                  <strong className="text-foreground">Draft</strong> — editable by Class Mentor
                </li>
                <li>
                  <strong className="text-foreground">Submitted to HOD</strong> — locked during review
                </li>
                <li>
                  <strong className="text-foreground">Verified (Published)</strong> — visible to students
                </li>
                <li>
                  <strong className="text-foreground">Returned by HOD</strong> — unlocked for correction
                </li>
              </ul>
            </HelpTip>
            <Button
              type="button"
              disabled={addableSubjects.length === 0}
              onClick={() => setOfferingModalOpen(true)}
            >
              Add subject offering
            </Button>
          </>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      {data.offerings.length === 0 ? (
        <EmptyState
          title="No subject offerings added yet"
          description={
            addableSubjects.length === 0
              ? 'Ask an administrator to create active subjects in the master catalogue first.'
              : 'Use Add subject offering to select subjects from the master catalogue for this class.'
          }
        />
      ) : (
        <div className="space-y-4">
          {data.offerings.map((offering) => (
            <section
              key={offering.id}
              className="space-y-3 rounded-2xl border border-border bg-surface shadow-surface p-4"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">
                    <span className="font-mono text-sm text-muted-foreground">{offering.subjectCode}</span>{' '}
                    · {offering.subjectName}
                  </h2>
                  <p className="text-xs text-muted-foreground tabular-nums">
                    {offering.credits} credits · {offering.exams.length} assessment
                    {offering.exams.length === 1 ? '' : 's'}
                  </p>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setNewExamOffering(offering)}
                >
                  New assessment
                </Button>
              </div>

              {offering.exams.length === 0 ? (
                <p className="text-sm text-muted-foreground">
                  No assessments configured yet. Add internal, assignment, lab, or semester exams to begin entering marks.
                </p>
              ) : (
                <DataTable label={`Assessments for ${offering.subjectName}`}>
                  <TableHead>
                    <Th>Assessment</Th>
                    <Th>Type</Th>
                    <Th>Max marks</Th>
                    <Th>Weightage</Th>
                    <Th>Marked</Th>
                    <Th>Verification status</Th>
                    <Th>Actions</Th>
                  </TableHead>
                  <TableBody>
                    {offering.exams.map((exam) => {
                      const meta = VERIFICATION_META[exam.verificationStatus]
                      return (
                        <tr key={exam.id}>
                          <Td>
                            <p className="font-medium">{exam.name}</p>
                            {exam.examDate ? (
                              <p className="text-xs text-muted-foreground tabular-nums">
                                {formatDateOnly(exam.examDate)}
                              </p>
                            ) : null}
                          </Td>
                          <Td className="text-xs">{exam.examType}</Td>
                          <Td className="tabular-nums">{exam.maxMarks}</Td>
                          <Td className="tabular-nums">{exam.weightagePercent}%</Td>
                          <Td className="tabular-nums">
                            {exam.markedCount} / {exam.studentCount}
                          </Td>
                          <Td>
                            <span
                              className={cn(
                                'inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-medium',
                                meta.badge,
                              )}
                            >
                              {meta.label}
                            </span>
                            {exam.verificationRemarks ? (
                              <p className="mt-1 text-xs text-muted-foreground">
                                {exam.verificationRemarks}
                              </p>
                            ) : null}
                          </Td>
                          <Td>
                            <Button
                              type="button"
                              variant={exam.verificationStatus === 'DRAFT' || exam.verificationStatus === 'RETURNED' ? 'default' : 'outline'}
                              size="sm"
                              onClick={() => setActiveExamId(exam.id)}
                            >
                              {exam.verificationStatus === 'DRAFT' || exam.verificationStatus === 'RETURNED'
                                ? 'Marks & import'
                                : 'View / manage'}
                            </Button>
                          </Td>
                        </tr>
                      )
                    })}
                  </TableBody>
                </DataTable>
              )}
            </section>
          ))}
        </div>
      )}

      {offeringModalOpen ? (
        <AddOfferingModal
          subjects={addableSubjects}
          onCreated={(msg) => {
            invalidateAcademics(queryClient)
            setBanner({ tone: 'success', title: 'Subject offering added', message: msg })
            setOfferingModalOpen(false)
          }}
          onClose={() => setOfferingModalOpen(false)}
        />
      ) : null}

      {newExamOffering ? (
        <AddExamModal
          offering={newExamOffering}
          onCreated={(msg) => {
            invalidateAcademics(queryClient)
            setBanner({ tone: 'success', title: 'Assessment created', message: msg })
            setNewExamOffering(null)
          }}
          onClose={() => setNewExamOffering(null)}
        />
      ) : null}

      {activeExamId ? (
        <ExamMarksEditorModal
          examId={activeExamId}
          onNotice={(msg) => {
            invalidateAcademics(queryClient)
            setBanner({ tone: 'success', title: 'Marks updated', message: msg })
          }}
          onClose={() => setActiveExamId(null)}
        />
      ) : null}
    </section>
  )
}

function AddOfferingModal({
  subjects,
  onCreated,
  onClose,
}: {
  subjects: { id: string; code: string; name: string; credits: number }[]
  onCreated: (msg: string) => void
  onClose: () => void
}) {
  const [subjectId, setSubjectId] = useState(subjects[0]?.id ?? '')
  const [credits, setCredits] = useState(subjects[0] ? String(subjects[0].credits) : '4.0')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!subjectId) return
    const parsedCredits = Number(credits)
    if (!Number.isFinite(parsedCredits) || parsedCredits < 0 || parsedCredits > 30) {
      setError('Credits must be between 0 and 30.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      const created = await createMentorSubjectOffering(subjectId, parsedCredits)
      onCreated(`Added ${created.subjectCode} (${created.subjectName}).`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Add subject offering"
      description="Select a subject from the institution master catalogue for your active class (D-08)."
      onClose={onClose}
    >
      <form onSubmit={(event) => void handleSubmit(event)} className="space-y-4">
        {error ? (
          <Notice tone="error" title="Could not add offering" onDismiss={() => setError(null)}>
            {error}
          </Notice>
        ) : null}
        <Field label="Master subject" htmlFor="offering-subject-select" required>
          <select
            id="offering-subject-select"
            className={selectClassName}
            value={subjectId}
            onChange={(event) => {
              const id = event.target.value
              setSubjectId(id)
              const found = subjects.find((s) => s.id === id)
              if (found) setCredits(String(found.credits))
            }}
          >
            {subjects.map((s) => (
              <option key={s.id} value={s.id}>
                {s.code} · {s.name} ({s.credits} cr)
              </option>
            ))}
          </select>
        </Field>
        <Field label="Credits" htmlFor="offering-credits" required>
          <input
            id="offering-credits"
            type="number"
            min={0}
            max={30}
            step="0.5"
            className={inputClassName}
            value={credits}
            onChange={(event) => setCredits(event.target.value)}
          />
        </Field>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={busy}>
            {busy ? 'Adding…' : 'Add offering'}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

function AddExamModal({
  offering,
  onCreated,
  onClose,
}: {
  offering: SubjectOfferingDto
  onCreated: (msg: string) => void
  onClose: () => void
}) {
  const [name, setName] = useState('')
  const [examType, setExamType] = useState<ExamType>('INTERNAL')
  const [maxMarks, setMaxMarks] = useState('30')
  const [weightagePercent, setWeightagePercent] = useState('30')
  const [examDate, setExamDate] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const maxNum = Number(maxMarks)
    const weightNum = Number(weightagePercent)
    if (!name.trim()) {
      setError('Enter an assessment name.')
      return
    }
    if (!Number.isFinite(maxNum) || maxNum <= 0) {
      setError('Max marks must be greater than 0.')
      return
    }
    if (!Number.isFinite(weightNum) || weightNum <= 0 || weightNum > 100) {
      setError('Weightage percentage must be between 1 and 100.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      const created: ExamDto = await createMentorExam(offering.id, {
        name: name.trim(),
        examType,
        maxMarks: maxNum,
        weightagePercent: weightNum,
        examDate: examDate || null,
      })
      onCreated(`Created assessment '${created.name}' for ${offering.subjectCode}.`)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`New assessment · ${offering.subjectCode}`}
      description={offering.subjectName}
      onClose={onClose}
    >
      <form onSubmit={(event) => void handleSubmit(event)} className="space-y-4">
        {error ? (
          <Notice tone="error" title="Could not create assessment" onDismiss={() => setError(null)}>
            {error}
          </Notice>
        ) : null}

        <Field label="Assessment name" htmlFor="exam-name" required>
          <input
            id="exam-name"
            type="text"
            className={inputClassName}
            placeholder="e.g., Midterm 1 or End Semester"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </Field>

        <div className={formGridClassName}>
          <Field label="Type" htmlFor="exam-type" required>
            <select
              id="exam-type"
              className={selectClassName}
              value={examType}
              onChange={(event) => setExamType(event.target.value as ExamType)}
            >
              <option value="INTERNAL">Internal Exam</option>
              <option value="ASSIGNMENT">Assignment</option>
              <option value="LAB">Laboratory</option>
              <option value="SEMESTER_EXAM">Semester Exam</option>
            </select>
          </Field>
          <Field label="Exam date (optional)" htmlFor="exam-date">
            <input
              id="exam-date"
              type="date"
              className={inputClassName}
              value={examDate}
              onChange={(event) => setExamDate(event.target.value)}
            />
          </Field>
          <Field label="Maximum marks" htmlFor="exam-max-marks" required>
            <input
              id="exam-max-marks"
              type="number"
              min={1}
              max={1000}
              step="0.5"
              className={inputClassName}
              value={maxMarks}
              onChange={(event) => setMaxMarks(event.target.value)}
            />
          </Field>
          <Field label="Weightage (%)" htmlFor="exam-weightage" required>
            <input
              id="exam-weightage"
              type="number"
              min={1}
              max={100}
              step="1"
              className={inputClassName}
              value={weightagePercent}
              onChange={(event) => setWeightagePercent(event.target.value)}
            />
          </Field>
        </div>

        <div className="flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={busy}>
            {busy ? 'Creating…' : 'Create assessment'}
          </Button>
        </div>
      </form>
    </Modal>
  )
}

function ExamMarksEditorModal({
  examId,
  onNotice,
  onClose,
}: {
  examId: string
  onNotice: (msg: string) => void
  onClose: () => void
}) {
  const sheetQuery = useQuery({
    queryKey: academicsQueryKeys.mentorExamMarks(examId),
    queryFn: () => getMentorExamMarks(examId),
    retry: false,
  })
  const auditQuery = useQuery({
    queryKey: academicsQueryKeys.mentorExamAudit(examId),
    queryFn: () => getMentorExamAudit(examId),
    retry: false,
  })

  const [edits, setEdits] = useState<
    Record<string, { marksText: string; absent: boolean; remarks: string }>
  >({})
  const [saveReason, setSaveReason] = useState('')
  const [reopenReason, setReopenReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [importOpen, setImportOpen] = useState(false)
  const [importFile, setImportFile] = useState<File | null>(null)
  const [importPreview, setImportPreview] = useState<MarksImportPreviewDto | null>(null)
  const fileRef = useRef<HTMLInputElement>(null)

  const sheet = sheetQuery.data
  const dirtyCount = Object.keys(edits).length

  function effectiveRow(studentId: string, savedMarks: number | null, savedAbsent: boolean, savedRemarks: string | null) {
    if (studentId in edits) {
      return edits[studentId]
    }
    return {
      marksText: savedMarks === null ? '' : String(savedMarks),
      absent: savedAbsent,
      remarks: savedRemarks ?? '',
    }
  }

  function updateRow(
    studentId: string,
    savedMarks: number | null,
    savedAbsent: boolean,
    savedRemarks: string | null,
    patch: Partial<{ marksText: string; absent: boolean; remarks: string }>,
  ) {
    setEdits((prev) => {
      const current = prev[studentId] ?? {
        marksText: savedMarks === null ? '' : String(savedMarks),
        absent: savedAbsent,
        remarks: savedRemarks ?? '',
      }
      return { ...prev, [studentId]: { ...current, ...patch } }
    })
  }

  async function handleSaveMarks() {
    if (!sheet || dirtyCount === 0) return
    const entries = Object.entries(edits).map(([studentId, val]) => {
      const num = val.absent ? null : Number(val.marksText)
      return { studentId, marksObtained: num, absent: val.absent, remarks: val.remarks.trim() || null }
    })

    for (const entry of entries) {
      if (!entry.absent) {
        if (entry.marksObtained === null || !Number.isFinite(entry.marksObtained)) {
          setError('Enter valid numeric marks or mark the student absent.')
          return
        }
        if (entry.marksObtained < 0 || entry.marksObtained > sheet.exam.maxMarks) {
          setError(`Marks must be between 0 and ${sheet.exam.maxMarks}.`)
          return
        }
      }
    }

    setBusy(true)
    setError(null)
    try {
      await saveMentorExamMarks(examId, entries, saveReason.trim() || undefined)
      setEdits({})
      setSaveReason('')
      onNotice(`Saved marks for ${entries.length} student${entries.length === 1 ? '' : 's'}.`)
      void sheetQuery.refetch()
      void auditQuery.refetch()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleSubmitToHod() {
    if (dirtyCount > 0) {
      setError('Save or discard your pending mark edits before submitting to HOD.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await submitMentorExam(examId)
      onNotice('Submitted marks to HOD for verification.')
      void sheetQuery.refetch()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleReopen() {
    if (!reopenReason.trim()) {
      setError('Enter a reason to reopen marks back to Draft.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await reopenMentorExam(examId, reopenReason.trim())
      setReopenReason('')
      onNotice('Reopened assessment marks to Draft.')
      void sheetQuery.refetch()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handlePreviewImport() {
    if (!importFile) {
      setError('Select an .xlsx file to preview.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      const preview = await previewMarksImport(examId, importFile)
      setImportPreview(preview)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleCommitImport() {
    if (!importPreview) return
    setBusy(true)
    setError(null)
    try {
      const result = await commitMarksImport(importPreview.previewId)
      setImportPreview(null)
      setImportFile(null)
      setImportOpen(false)
      if (fileRef.current) fileRef.current.value = ''
      setEdits({})
      onNotice(`Imported marks for ${result.savedCount} students in ${result.examName}.`)
      void sheetQuery.refetch()
      void auditQuery.refetch()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={
        sheet
          ? `${sheet.subjectOffering.subjectCode} · ${sheet.exam.name}`
          : 'Loading assessment marks'
      }
      description={
        sheet
          ? `${sheet.classSectionName} · Max ${sheet.exam.maxMarks} · Status: ${VERIFICATION_META[sheet.exam.verificationStatus].label}`
          : undefined
      }
      size="xl"
      onClose={onClose}
    >
      {sheetQuery.isPending ? (
        <LoadingState label="Loading marks sheet…" />
      ) : sheetQuery.isError || !sheet ? (
        <ErrorState
          message={sheetQuery.error ? errorMessage(sheetQuery.error) : 'Could not load marks.'}
          onRetry={() => void sheetQuery.refetch()}
        />
      ) : (
        <div className="space-y-5">
          {error ? (
            <Notice tone="error" title="Action failed" onDismiss={() => setError(null)}>
              {error}
            </Notice>
          ) : null}

          <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border bg-secondary/40 p-3">
            <div className="text-xs text-muted-foreground">
              {sheet.canEdit ? (
                <span>
                  {dirtyCount > 0 ? (
                    <strong className="text-foreground">{dirtyCount} unsaved edit(s)</strong>
                  ) : (
                    'Edit marks inline or import from Excel, then submit to HOD for verification.'
                  )}
                </span>
              ) : (
                <span>
                  Marks are locked while status is <strong>{sheet.exam.verificationStatus}</strong>.
                </span>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {sheet.canEdit ? (
                <>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => void downloadMarksImportTemplate(examId, `${sheet.subjectOffering.subjectCode}-marks-template.xlsx`)}
                  >
                    <Download className="h-3.5 w-3.5" aria-hidden="true" />
                    Template
                  </Button>
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    onClick={() => setImportOpen((o) => !o)}
                  >
                    <Upload className="h-3.5 w-3.5" aria-hidden="true" />
                    {importOpen ? 'Close import' : 'Import Excel'}
                  </Button>
                  <ConfirmButton
                    label="Submit to HOD"
                    confirmLabel="Confirm submit"
                    busy={busy}
                    onConfirm={handleSubmitToHod}
                  />
                </>
              ) : null}
            </div>
          </div>

          {!sheet.canEdit ? (
            <div className="grid gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3 sm:grid-cols-[1fr_auto] sm:items-end">
              <Field label="Reopen to Draft (requires reason)" htmlFor="reopen-marks-reason">
                <input
                  id="reopen-marks-reason"
                  type="text"
                  className={inputClassName}
                  value={reopenReason}
                  onChange={(event) => setReopenReason(event.target.value)}
                  placeholder="Reason for reopening verified/submitted marks…"
                />
              </Field>
              <ConfirmButton
                label="Reopen to Draft"
                confirmLabel="Confirm reopen"
                destructive
                busy={busy}
                onConfirm={handleReopen}
              />
            </div>
          ) : null}

          {importOpen && sheet.canEdit ? (
            <div className="space-y-3 rounded-2xl border border-border bg-surface shadow-surface p-4">
              <div className="flex items-center justify-between gap-2">
                <h3 className="text-sm font-semibold text-foreground">Excel marks import</h3>
                <HelpTip title="Excel marks import rules" label="Excel marks import requirements">
                  <p>
                    Download the roster template first, fill plain numeric marks (or absent flag)
                    without Excel formulas, and upload an <strong className="text-foreground">.xlsx</strong>{' '}
                    file up to <strong className="text-foreground">5 MB</strong>.
                  </p>
                  <p>All rows are validated in preview before anything is saved.</p>
                </HelpTip>
              </div>
              <div className="flex flex-wrap items-center gap-2">
                <input
                  ref={fileRef}
                  type="file"
                  accept=".xlsx"
                  aria-label="Upload marks Excel file"
                  className="text-xs text-foreground"
                  onChange={(event) => {
                    setImportFile(event.target.files?.[0] ?? null)
                    setImportPreview(null)
                  }}
                />
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  disabled={!importFile || busy}
                  onClick={() => void handlePreviewImport()}
                >
                  Preview import
                </Button>
              </div>

              {importPreview ? (
                <div className="space-y-3 border-t border-border pt-3">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                    <span>
                      Total {importPreview.totalRows} · Valid {importPreview.validCount} · Duplicates{' '}
                      {importPreview.duplicateCount} · Errors {importPreview.errorCount}
                    </span>
                    {importPreview.canCommit ? (
                      <ConfirmButton
                        label="Commit marks import"
                        confirmLabel="Confirm commit"
                        busy={busy}
                        onConfirm={handleCommitImport}
                      />
                    ) : null}
                  </div>
                  {importPreview.headerErrors.length > 0 ? (
                    <Notice tone="error" title="Header errors">
                      {importPreview.headerErrors.join(' ')}
                    </Notice>
                  ) : null}
                  <DataTable label="Marks import preview">
                    <TableHead>
                      <Th>Row</Th>
                      <Th>Roll No</Th>
                      <Th>Student</Th>
                      <Th>Marks / Absent</Th>
                      <Th>Status</Th>
                      <Th>Errors</Th>
                    </TableHead>
                    <TableBody>
                      {importPreview.rows.map((r) => (
                        <tr key={r.rowNumber}>
                          <Td className="tabular-nums text-xs">{r.rowNumber}</Td>
                          <Td className="font-mono text-xs">{r.rollNumber}</Td>
                          <Td>{r.studentName || '—'}</Td>
                          <Td className="tabular-nums">{r.absent ? 'Absent' : (r.marksObtained ?? '—')}</Td>
                          <Td className="text-xs font-semibold">{r.status}</Td>
                          <Td className="text-xs text-destructive">{r.errors.join(' ') || '—'}</Td>
                        </tr>
                      ))}
                    </TableBody>
                  </DataTable>
                </div>
              ) : null}
            </div>
          ) : null}

          <DataTable label="Student marks grid">
            <TableHead>
              <Th>Roll No</Th>
              <Th>Student</Th>
              <Th>Marks (/{sheet.exam.maxMarks})</Th>
              <Th>Absent</Th>
              <Th>Remarks</Th>
            </TableHead>
            <TableBody>
              {sheet.rows.map((row) => {
                const current = effectiveRow(
                  row.studentId,
                  row.marksObtained,
                  row.absent,
                  row.remarks,
                )
                return (
                  <tr key={row.studentId}>
                    <Td className="font-mono text-xs tabular-nums">{row.rollNumber}</Td>
                    <Td>
                      <Link
                        to={`/mentor/students/${row.studentId}`}
                        className="font-medium text-primary hover:underline"
                      >
                        {row.fullName}
                      </Link>
                    </Td>
                    <Td className="w-36">
                      <input
                        aria-label={`Marks for ${row.fullName}`}
                        type="number"
                        min={0}
                        max={sheet.exam.maxMarks}
                        step="0.5"
                        disabled={!sheet.canEdit || current.absent}
                        className={inputClassName}
                        value={current.absent ? '' : current.marksText}
                        onChange={(event) =>
                          updateRow(
                            row.studentId,
                            row.marksObtained,
                            row.absent,
                            row.remarks,
                            { marksText: event.target.value },
                          )
                        }
                      />
                    </Td>
                    <Td className="w-24">
                      <label className="inline-flex items-center gap-1.5 text-xs">
                        <input
                          type="checkbox"
                          disabled={!sheet.canEdit}
                          checked={current.absent}
                          onChange={(event) =>
                            updateRow(
                              row.studentId,
                              row.marksObtained,
                              row.absent,
                              row.remarks,
                              { absent: event.target.checked, marksText: '' },
                            )
                          }
                        />
                        Absent
                      </label>
                    </Td>
                    <Td>
                      <input
                        aria-label={`Remarks for ${row.fullName}`}
                        type="text"
                        disabled={!sheet.canEdit}
                        className={inputClassName}
                        value={current.remarks}
                        onChange={(event) =>
                          updateRow(
                            row.studentId,
                            row.marksObtained,
                            row.absent,
                            row.remarks,
                            { remarks: event.target.value },
                          )
                        }
                      />
                    </Td>
                  </tr>
                )
              })}
            </TableBody>
          </DataTable>

          {sheet.canEdit && dirtyCount > 0 ? (
            <div className="flex flex-wrap items-end justify-between gap-3 rounded-lg border border-border bg-secondary/40 p-3">
              <div className="min-w-[240px] flex-1">
                <label htmlFor="marks-save-reason" className="mb-1 block text-xs font-medium text-muted-foreground">
                  Audit note (optional)
                </label>
                <input
                  id="marks-save-reason"
                  type="text"
                  className={inputClassName}
                  placeholder="Reason for mark updates…"
                  value={saveReason}
                  onChange={(event) => setSaveReason(event.target.value)}
                />
              </div>
              <div className="flex items-center gap-2">
                <Button type="button" variant="outline" onClick={() => setEdits({})}>
                  Discard edits
                </Button>
                <Button type="button" disabled={busy} onClick={() => void handleSaveMarks()}>
                  {busy ? 'Saving…' : `Save ${dirtyCount} change${dirtyCount === 1 ? '' : 's'}`}
                </Button>
              </div>
            </div>
          ) : null}

          {auditQuery.data && auditQuery.data.length > 0 ? (
            <div className="space-y-2">
              <h3 className="text-sm font-semibold text-foreground">Marks audit history</h3>
              <DataTable label="Exam marks audit">
                <TableHead>
                  <Th>Time</Th>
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
      )}
    </Modal>
  )
}
