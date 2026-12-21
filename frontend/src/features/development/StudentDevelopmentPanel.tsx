import { useMemo, useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { FileDown, Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName, textareaClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import {
  createDevelopmentRecord,
  deleteDevelopmentRecord,
  developmentQueryKeys,
  downloadDevelopmentEvidence,
  listDevelopmentRecords,
  updateDevelopmentRecord,
  type DevelopmentFormPayload,
  type DevelopmentViewerRole,
} from '@/features/development/developmentApi'
import { errorMessage } from '@/lib/api/client'
import type { DevelopmentCategory, DevelopmentRecordDto } from '@/lib/api/types'
import { dash, formatDateOnly } from '@/lib/format'

const CATEGORY_OPTIONS: { value: DevelopmentCategory; label: string }[] = [
  { value: 'COURSE', label: 'Course' },
  { value: 'CERTIFICATION', label: 'Certification' },
  { value: 'ACHIEVEMENT', label: 'Achievement' },
  { value: 'INTERNSHIP', label: 'Internship' },
  { value: 'PROJECT', label: 'Project' },
]

function categoryLabel(category: DevelopmentCategory): string {
  return CATEGORY_OPTIONS.find((item) => item.value === category)?.label ?? category
}

function formatBytes(sizeBytes: number): string {
  if (sizeBytes >= 1024 * 1024) {
    return `${(sizeBytes / (1024 * 1024)).toFixed(1)} MB`
  }
  return `${Math.max(1, Math.round(sizeBytes / 1024))} KB`
}

interface FormState {
  category: DevelopmentCategory
  title: string
  organization: string
  outcome: string
  startDate: string
  endDate: string
  credentialId: string
  skills: string
  description: string
  published: boolean
  evidence: File | null
}

function initialFormState(record?: DevelopmentRecordDto | null): FormState {
  if (!record) {
    return {
      category: 'CERTIFICATION',
      title: '',
      organization: '',
      outcome: '',
      startDate: '',
      endDate: '',
      credentialId: '',
      skills: '',
      description: '',
      published: true,
      evidence: null,
    }
  }
  return {
    category: record.category,
    title: record.title,
    organization: record.organization ?? '',
    outcome: record.outcome ?? '',
    startDate: record.startDate ?? '',
    endDate: record.endDate ?? '',
    credentialId: record.credentialId ?? '',
    skills: record.skills ?? '',
    description: record.description ?? '',
    published: record.published,
    evidence: null,
  }
}

interface StudentDevelopmentPanelProps {
  viewerRole: DevelopmentViewerRole
  studentId?: string
}

export function StudentDevelopmentPanel({
  viewerRole,
  studentId,
}: StudentDevelopmentPanelProps) {
  const queryClient = useQueryClient()
  const [banner, setBanner] = useState<{
    tone: 'success' | 'error'
    title: string
    message: string
  } | null>(null)
  const [selectedCategory, setSelectedCategory] = useState<'ALL' | DevelopmentCategory>('ALL')
  const [editingRecord, setEditingRecord] = useState<DevelopmentRecordDto | null>(null)
  const [modalOpen, setModalOpen] = useState(false)
  const [form, setForm] = useState<FormState>(() => initialFormState(null))
  const [formError, setFormError] = useState<string | null>(null)
  const [downloadingId, setDownloadingId] = useState<string | null>(null)

  const canManage = viewerRole === 'CLASS_MENTOR' && Boolean(studentId)

  const recordsQuery = useQuery({
    queryKey: developmentQueryKeys.student(viewerRole, studentId),
    queryFn: () => listDevelopmentRecords(viewerRole, studentId),
    enabled: viewerRole === 'STUDENT' || Boolean(studentId),
  })

  const saveMutation = useMutation({
    mutationFn: async (payload: DevelopmentFormPayload) => {
      if (editingRecord) {
        return updateDevelopmentRecord(editingRecord.id, payload)
      }
      if (!studentId) {
        throw new Error('Student identifier is required.')
      }
      return createDevelopmentRecord(studentId, payload)
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({
        queryKey: developmentQueryKeys.student(viewerRole, studentId),
      })
      setModalOpen(false)
      setEditingRecord(null)
      setBanner({
        tone: 'success',
        title: editingRecord ? 'Record updated' : 'Record added',
        message: 'Student development record has been saved.',
      })
    },
    onError: (err) => {
      setFormError(errorMessage(err))
    },
  })

  const deleteMutation = useMutation({
    mutationFn: (recordId: string) => deleteDevelopmentRecord(recordId),
    onSuccess: async () => {
      await queryClient.invalidateQueries({
        queryKey: developmentQueryKeys.student(viewerRole, studentId),
      })
      setBanner({
        tone: 'success',
        title: 'Record removed',
        message: 'The development record was deleted.',
      })
    },
    onError: (err) => {
      setBanner({
        tone: 'error',
        title: 'Could not delete record',
        message: errorMessage(err),
      })
    },
  })

  const records = useMemo(() => recordsQuery.data ?? [], [recordsQuery.data])

  const filteredRecords = useMemo(() => {
    if (selectedCategory === 'ALL') {
      return records
    }
    return records.filter((record) => record.category === selectedCategory)
  }, [records, selectedCategory])

  function openCreateModal() {
    setEditingRecord(null)
    setForm(initialFormState(null))
    setFormError(null)
    setModalOpen(true)
  }

  function openEditModal(record: DevelopmentRecordDto) {
    setEditingRecord(record)
    setForm(initialFormState(record))
    setFormError(null)
    setModalOpen(true)
  }

  async function handleDownload(record: DevelopmentRecordDto) {
    if (!record.evidence) return
    setDownloadingId(record.id)
    try {
      await downloadDevelopmentEvidence(viewerRole, record.id, record.evidence.filename)
    } catch (err) {
      setBanner({
        tone: 'error',
        title: 'Could not download evidence',
        message: errorMessage(err),
      })
    } finally {
      setDownloadingId(null)
    }
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setFormError(null)
    if (!form.title.trim()) {
      setFormError('Title is required.')
      return
    }
    if (form.startDate && form.endDate && form.endDate < form.startDate) {
      setFormError('End date cannot be earlier than start date.')
      return
    }
    saveMutation.mutate({
      category: form.category,
      title: form.title,
      organization: form.organization,
      outcome: form.outcome,
      startDate: form.startDate,
      endDate: form.endDate,
      credentialId: form.credentialId,
      skills: form.skills,
      description: form.description,
      published: form.published,
      evidence: form.evidence,
    })
  }

  if (recordsQuery.isPending) {
    return <LoadingState label="Loading development records…" />
  }

  if (recordsQuery.isError) {
    return (
      <ErrorState
        message={errorMessage(recordsQuery.error)}
        onRetry={() => void recordsQuery.refetch()}
      />
    )
  }

  return (
    <div className="space-y-4">
      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-border bg-surface shadow-surface p-4">
        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filter by category">
          <button
            type="button"
            onClick={() => setSelectedCategory('ALL')}
            className={
              selectedCategory === 'ALL'
                ? 'rounded-full bg-primary px-3 py-1 text-xs font-medium text-primary-foreground'
                : 'rounded-full border border-border bg-background px-3 py-1 text-xs font-medium text-muted-foreground hover:text-foreground'
            }
          >
            All ({records.length})
          </button>
          {CATEGORY_OPTIONS.map((option) => {
            const count = records.filter((item) => item.category === option.value).length
            const active = selectedCategory === option.value
            return (
              <button
                key={option.value}
                type="button"
                onClick={() => setSelectedCategory(option.value)}
                className={
                  active
                    ? 'rounded-full bg-primary px-3 py-1 text-xs font-medium text-primary-foreground'
                    : 'rounded-full border border-border bg-background px-3 py-1 text-xs font-medium text-muted-foreground hover:text-foreground'
                }
              >
                {option.label} ({count})
              </button>
            )
          })}
        </div>

        {canManage ? (
          <Button type="button" size="sm" onClick={openCreateModal}>
            <Plus className="size-4" aria-hidden="true" />
            Add development record
          </Button>
        ) : null}
      </div>

      {filteredRecords.length === 0 ? (
        <EmptyState
          title="No development records yet"
          description={
            viewerRole === 'STUDENT'
              ? 'Published courses, certifications, achievements, internships, and projects will appear here.'
              : 'Add certifications, internships, courses, achievements, or project milestones for this student.'
          }
        />
      ) : (
        <div className="space-y-3">
          {filteredRecords.map((record) => (
            <article
              key={record.id}
              className="rounded-2xl border border-border bg-surface shadow-surface p-4"
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="inline-flex items-center rounded-full border border-border bg-background px-2.5 py-0.5 text-xs font-medium text-foreground">
                      {categoryLabel(record.category)}
                    </span>
                    <span
                      className={
                        record.published
                          ? 'inline-flex items-center rounded-full border border-success/30 bg-success/10 px-2.5 py-0.5 text-xs font-medium text-success'
                          : 'inline-flex items-center rounded-full border border-border bg-muted/40 px-2.5 py-0.5 text-xs font-medium text-muted-foreground'
                      }
                    >
                      {record.published ? 'Published to student' : 'Mentor draft'}
                    </span>
                    <span className="text-xs text-muted-foreground">{record.classSectionName}</span>
                  </div>
                  <h3 className="text-sm font-semibold text-foreground">{record.title}</h3>
                  <p className="text-xs text-muted-foreground">
                    {record.organization ? `${record.organization} · ` : ''}
                    {record.startDate || record.endDate
                      ? `${record.startDate ? formatDateOnly(record.startDate) : 'Start not set'} to ${record.endDate ? formatDateOnly(record.endDate) : 'Ongoing'}`
                      : 'Dates not specified'}
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {record.evidence ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={downloadingId === record.id}
                      onClick={() => void handleDownload(record)}
                    >
                      <FileDown className="size-3.5" aria-hidden="true" />
                      {downloadingId === record.id
                        ? 'Downloading…'
                        : `Evidence (${formatBytes(record.evidence.sizeBytes)})`}
                    </Button>
                  ) : null}

                  {canManage ? (
                    <>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={() => openEditModal(record)}
                      >
                        Edit
                      </Button>
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Confirm delete"
                        destructive
                        busy={deleteMutation.isPending && deleteMutation.variables === record.id}
                        onConfirm={() => deleteMutation.mutate(record.id)}
                      />
                    </>
                  ) : null}
                </div>
              </div>

              {(record.outcome || record.credentialId || record.skills || record.description) ? (
                <dl className="mt-3 grid gap-2 border-t border-border pt-3 text-xs sm:grid-cols-2 lg:grid-cols-3">
                  <div>
                    <dt className="text-muted-foreground">Outcome / result</dt>
                    <dd className="mt-0.5 text-foreground">{dash(record.outcome)}</dd>
                  </div>
                  <div>
                    <dt className="text-muted-foreground">Credential ID</dt>
                    <dd className="mt-0.5 font-mono text-foreground">{dash(record.credentialId)}</dd>
                  </div>
                  <div>
                    <dt className="text-muted-foreground">Skills</dt>
                    <dd className="mt-0.5 text-foreground">{dash(record.skills)}</dd>
                  </div>
                  {record.description ? (
                    <div className="sm:col-span-2 lg:col-span-3">
                      <dt className="text-muted-foreground">Notes</dt>
                      <dd className="mt-0.5 text-foreground">{record.description}</dd>
                    </div>
                  ) : null}
                </dl>
              ) : null}
            </article>
          ))}
        </div>
      )}

      {modalOpen ? (
        <Modal
          title={editingRecord ? 'Edit development record' : 'Add development record'}
          description="Track courses, certifications, achievements, internships, or projects for your assigned class student."
          size="lg"
          onClose={() => setModalOpen(false)}
        >
          <form onSubmit={handleSubmit} className="space-y-4">
            {formError ? (
              <Notice tone="error" title="Could not save record">
                {formError}
              </Notice>
            ) : null}

            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Category" htmlFor="dev-category" required>
                <select
                  id="dev-category"
                  className={selectClassName}
                  value={form.category}
                  onChange={(event) =>
                    setForm((prev) => ({
                      ...prev,
                      category: event.target.value as DevelopmentCategory,
                    }))
                  }
                >
                  {CATEGORY_OPTIONS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </Field>

              <Field label="Title" htmlFor="dev-title" required>
                <input
                  id="dev-title"
                  className={inputClassName}
                  value={form.title}
                  maxLength={200}
                  required
                  placeholder="e.g., AWS Cloud Practitioner, Smart India Hackathon"
                  onChange={(event) => setForm((prev) => ({ ...prev, title: event.target.value }))}
                />
              </Field>

              <Field label="Organization / platform" htmlFor="dev-org">
                <input
                  id="dev-org"
                  className={inputClassName}
                  value={form.organization}
                  maxLength={200}
                  placeholder="e.g., NPTEL, Coursera, IEEE"
                  onChange={(event) =>
                    setForm((prev) => ({ ...prev, organization: event.target.value }))
                  }
                />
              </Field>

              <Field label="Outcome / grade / rank" htmlFor="dev-outcome">
                <input
                  id="dev-outcome"
                  className={inputClassName}
                  value={form.outcome}
                  maxLength={200}
                  placeholder="e.g., Elite + Gold, Winner, Completed"
                  onChange={(event) => setForm((prev) => ({ ...prev, outcome: event.target.value }))}
                />
              </Field>

              <Field label="Start date" htmlFor="dev-start-date">
                <input
                  id="dev-start-date"
                  type="date"
                  className={inputClassName}
                  value={form.startDate}
                  onChange={(event) =>
                    setForm((prev) => ({ ...prev, startDate: event.target.value }))
                  }
                />
              </Field>

              <Field label="End date" htmlFor="dev-end-date">
                <input
                  id="dev-end-date"
                  type="date"
                  className={inputClassName}
                  value={form.endDate}
                  onChange={(event) => setForm((prev) => ({ ...prev, endDate: event.target.value }))}
                />
              </Field>

              <Field label="Credential ID" htmlFor="dev-credential-id">
                <input
                  id="dev-credential-id"
                  className={inputClassName}
                  value={form.credentialId}
                  maxLength={120}
                  onChange={(event) =>
                    setForm((prev) => ({ ...prev, credentialId: event.target.value }))
                  }
                />
              </Field>

              <Field label="Skills (comma-separated)" htmlFor="dev-skills">
                <input
                  id="dev-skills"
                  className={inputClassName}
                  value={form.skills}
                  maxLength={500}
                  placeholder="e.g., Java, SQL, REST APIs"
                  onChange={(event) => setForm((prev) => ({ ...prev, skills: event.target.value }))}
                />
              </Field>
            </div>

            <Field label="Description" htmlFor="dev-description">
              <textarea
                id="dev-description"
                rows={3}
                className={textareaClassName}
                value={form.description}
                maxLength={2000}
                onChange={(event) =>
                  setForm((prev) => ({ ...prev, description: event.target.value }))
                }
              />
            </Field>

            <Field
              label="Supporting evidence file (optional)"
              htmlFor="dev-evidence"
              hint="Accepted formats: PDF, PNG, or JPG up to 5 MB. Stored privately and authorized by role."
            >
              <input
                id="dev-evidence"
                type="file"
                accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
                className="block w-full text-xs text-muted-foreground file:mr-3 file:rounded-lg file:border file:border-border file:bg-background file:px-3 file:py-1.5 file:text-xs file:font-medium file:text-foreground hover:file:bg-muted/40"
                onChange={(event) =>
                  setForm((prev) => ({ ...prev, evidence: event.target.files?.[0] ?? null }))
                }
              />
              {editingRecord?.evidence && !form.evidence ? (
                <p className="mt-1 text-xs text-muted-foreground">
                  Current file: {editingRecord.evidence.filename} (
                  {formatBytes(editingRecord.evidence.sizeBytes)}). Leave empty to keep it.
                </p>
              ) : null}
            </Field>

            <label className="flex items-center gap-2 text-sm text-foreground">
              <input
                type="checkbox"
                checked={form.published}
                onChange={(event) =>
                  setForm((prev) => ({ ...prev, published: event.target.checked }))
                }
                className="size-4 rounded border-border text-primary"
              />
              Publish to student portfolio (uncheck to keep visible only to mentor, HOD, and admin)
            </label>

            <div className="flex justify-end gap-2 border-t border-border pt-3">
              <Button type="button" variant="outline" onClick={() => setModalOpen(false)}>
                Cancel
              </Button>
              <Button type="submit" disabled={saveMutation.isPending}>
                {saveMutation.isPending
                  ? 'Saving…'
                  : editingRecord
                    ? 'Save changes'
                    : 'Create record'}
              </Button>
            </div>
          </form>
        </Modal>
      ) : null}
    </div>
  )
}
