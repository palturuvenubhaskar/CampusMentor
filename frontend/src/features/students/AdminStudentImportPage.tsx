import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type ChangeEvent, type DragEvent } from 'react'
import { Link } from 'react-router-dom'
import { Upload } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listClasses } from '@/features/admin/adminApi'
import {
  commitStudentImport,
  downloadStudentImportTemplate,
  invalidateStudents,
  previewStudentImport,
} from '@/features/students/studentsApi'
import { errorMessage } from '@/lib/api/client'
import type {
  StudentImportCommitResultDto,
  StudentImportPreviewDto,
  StudentImportRowStatus,
} from '@/lib/api/types'
import { cn } from '@/lib/utils'
import { dash } from '@/lib/format'

const STATUS_DISPLAY: Record<StudentImportRowStatus, { label: string; dotClass: string }> = {
  VALID: { label: 'Valid', dotClass: 'bg-success' },
  DUPLICATE: { label: 'Duplicate', dotClass: 'bg-warning' },
  ERROR: { label: 'Error', dotClass: 'bg-destructive' },
}

export function AdminStudentImportPage() {
  const queryClient = useQueryClient()
  const fileInputRef = useRef<HTMLInputElement>(null)
  const classesQuery = useQuery({
    queryKey: adminQueryKeys.classes,
    queryFn: listClasses,
    retry: false,
  })

  const [classSectionId, setClassSectionId] = useState('')
  const [selectedFile, setSelectedFile] = useState<File | null>(null)
  const [dragActive, setDragActive] = useState(false)
  const [downloadingTemplate, setDownloadingTemplate] = useState(false)
  const [previewBusy, setPreviewBusy] = useState(false)
  const [commitBusy, setCommitBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [preview, setPreview] = useState<StudentImportPreviewDto | null>(null)
  const [commitResult, setCommitResult] = useState<StudentImportCommitResultDto | null>(null)
  const [copiedKey, setCopiedKey] = useState<string | null>(null)

  if (classesQuery.isPending) {
    return (
      <section aria-labelledby="admin-import-title" className="space-y-5">
        <PageHeader
          title="Import students"
          titleId="admin-import-title"
          description="Upload an Excel roster, verify every row, and commit all valid students in one batch."
        />
        <LoadingState label="Loading active classes…" />
      </section>
    )
  }

  if (classesQuery.isError) {
    return (
      <section aria-labelledby="admin-import-title" className="space-y-5">
        <PageHeader
          title="Import students"
          titleId="admin-import-title"
          description="Upload an Excel roster, verify every row, and commit all valid students in one batch."
        />
        <ErrorState message={errorMessage(classesQuery.error)} onRetry={() => void classesQuery.refetch()} />
      </section>
    )
  }

  const activeClasses = (classesQuery.data ?? []).filter((c) => c.active)
  const effectiveClassId = classSectionId || activeClasses[0]?.id || ''

  async function handleDownloadTemplate() {
    setError(null)
    setDownloadingTemplate(true)
    try {
      await downloadStudentImportTemplate()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setDownloadingTemplate(false)
    }
  }

  function applyFile(file: File | null) {
    setError(null)
    setPreview(null)
    setCommitResult(null)
    if (!file) {
      setSelectedFile(null)
      return
    }
    if (!file.name.toLowerCase().endsWith('.xlsx')) {
      setError('Only .xlsx Excel workbooks are accepted.')
      setSelectedFile(null)
      return
    }
    if (file.size > 5 * 1024 * 1024) {
      setError('Selected file exceeds the 5 MB size limit.')
      setSelectedFile(null)
      return
    }
    setSelectedFile(file)
  }

  function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    applyFile(event.target.files?.[0] ?? null)
  }

  function handleDrop(event: DragEvent<HTMLDivElement>) {
    event.preventDefault()
    setDragActive(false)
    applyFile(event.dataTransfer.files?.[0] ?? null)
  }

  async function handlePreview() {
    if (!effectiveClassId || !selectedFile) {
      setError('Select a target class and an .xlsx file first.')
      return
    }
    setError(null)
    setPreviewBusy(true)
    setCommitResult(null)
    try {
      const result = await previewStudentImport(effectiveClassId, selectedFile)
      setPreview(result)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setPreviewBusy(false)
    }
  }

  async function handleCommit() {
    if (!preview || !preview.canCommit) return
    setError(null)
    setCommitBusy(true)
    try {
      const result = await commitStudentImport(preview.previewId)
      setCommitResult(result)
      setPreview(null)
      setSelectedFile(null)
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      await invalidateStudents(queryClient)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setCommitBusy(false)
    }
  }

  async function handleCopyText(key: string, text: string) {
    try {
      await navigator.clipboard.writeText(text)
      setCopiedKey(key)
    } catch {
      setCopiedKey(null)
    }
  }

  return (
    <section aria-labelledby="admin-import-title" className="space-y-6">
      <PageHeader
        title="Import students from Excel"
        titleId="admin-import-title"
        description="Preview validates headers, formats, and duplicates before any student record is written."
        actions={
          <Button variant="outline" asChild>
            <Link to="/admin/students">Back to students</Link>
          </Button>
        }
      />

      {error ? (
        <Notice tone="error" title="Import could not proceed" onDismiss={() => setError(null)}>
          {error}
        </Notice>
      ) : null}

      <section
        aria-labelledby="import-step1-title"
        className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5 shadow-surface"
      >
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <div className="flex items-center gap-2">
              <h2 id="import-step1-title" className="font-display text-lg font-semibold tracking-tight text-foreground">
                Step 1 · Download template and upload roster
              </h2>
              <HelpTip title="Excel import rules & columns" label="Required columns and Excel import rules">
                <p>
                  Required columns: <code className="font-mono">admission_number</code>,{' '}
                  <code className="font-mono">roll_number</code>,{' '}
                  <code className="font-mono">full_name</code>, and{' '}
                  <code className="font-mono">username</code>. Optional personal and guardian
                  columns are documented in the template.
                </p>
                <p>
                  Accepted: <strong className="text-foreground">.xlsx</strong> up to{' '}
                  <strong className="text-foreground">5 MB</strong> (max 1,000 rows, plain values
                  with no Excel formulas). All rows must pass validation before commit.
                </p>
              </HelpTip>
            </div>
            <p className="mt-0.5 text-sm text-muted-foreground">
              Download the template, select a target class, and upload your .xlsx roster.
            </p>
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={downloadingTemplate}
            aria-busy={downloadingTemplate}
            onClick={() => void handleDownloadTemplate()}
          >
            {downloadingTemplate ? 'Preparing template…' : 'Download .xlsx template'}
          </Button>
        </div>

        {activeClasses.length === 0 ? (
          <EmptyState
            title="No active classes available"
            description="Create and activate a class before importing students."
          />
        ) : (
          <div className="grid gap-4 lg:grid-cols-[20rem_1fr]">
            <Field label="Target class" htmlFor="import-class" required>
              <select
                id="import-class"
                className={selectClassName}
                value={effectiveClassId}
                onChange={(event) => {
                  setClassSectionId(event.target.value)
                  setPreview(null)
                }}
                disabled={previewBusy || commitBusy}
              >
                {activeClasses.map((classSection) => (
                  <option key={classSection.id} value={classSection.id}>
                    {classSection.name}
                  </option>
                ))}
              </select>
            </Field>

            <div className="space-y-1.5">
              <label htmlFor="import-file" className="block text-sm font-medium text-foreground">
                Excel workbook (.xlsx) <span className="text-destructive" aria-hidden="true">*</span>
              </label>
              <div
                onDragOver={(event) => {
                  event.preventDefault()
                  setDragActive(true)
                }}
                onDragLeave={() => setDragActive(false)}
                onDrop={handleDrop}
                className={cn(
                  'flex flex-wrap items-center justify-between gap-3 rounded-lg border border-dashed px-4 py-3 text-sm transition-colors',
                  dragActive ? 'border-primary bg-primary-soft/40' : 'border-border bg-secondary/40',
                )}
              >
                <div className="flex items-center gap-3 min-w-0">
                  <Upload className="h-4 w-4 shrink-0 text-muted-foreground" aria-hidden="true" />
                  <div className="min-w-0">
                    <p className="truncate font-medium text-foreground">
                      {selectedFile ? selectedFile.name : 'Choose a .xlsx file or drop it here'}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      Accepted format: .xlsx up to 5 MB (max 1,000 rows). Student data stays private on this server.
                    </p>
                  </div>
                </div>
                <input
                  ref={fileInputRef}
                  id="import-file"
                  type="file"
                  accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                  className="sr-only"
                  onChange={handleFileChange}
                  disabled={previewBusy || commitBusy}
                />
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={previewBusy || commitBusy}
                  onClick={() => fileInputRef.current?.click()}
                >
                  Select file
                </Button>
              </div>
            </div>
          </div>
        )}

        {activeClasses.length > 0 ? (
          <div className="flex flex-wrap items-center gap-2 pt-1">
            <Button
              type="button"
              disabled={!selectedFile || !effectiveClassId || previewBusy || commitBusy}
              aria-busy={previewBusy}
              onClick={() => void handlePreview()}
            >
              {previewBusy ? 'Validating workbook…' : 'Validate and preview'}
            </Button>
          </div>
        ) : null}
      </section>

      {preview ? (
        <section
          aria-labelledby="import-step2-title"
          className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5 shadow-surface"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 id="import-step2-title" className="font-display text-lg font-semibold tracking-tight text-foreground">
                Step 2 · Preview and validation ({preview.classSectionName})
              </h2>
              <p className="mt-0.5 text-sm text-muted-foreground">
                Total rows: <span className="font-medium tabular-nums text-foreground">{preview.totalRows}</span> ·
                Valid: <span className="font-medium tabular-nums text-success">{preview.validCount}</span> ·
                Duplicates: <span className="font-medium tabular-nums text-warning">{preview.duplicateCount}</span> ·
                Errors: <span className="font-medium tabular-nums text-destructive">{preview.errorCount}</span>
              </p>
            </div>
            {preview.canCommit ? (
              <ConfirmButton
                label={`Commit ${preview.validCount} ${preview.validCount === 1 ? 'student' : 'students'}`}
                confirmLabel="Confirm import"
                variant="default"
                busy={commitBusy}
                onConfirm={handleCommit}
              />
            ) : null}
          </div>

          {preview.headerErrors.length > 0 ? (
            <Notice tone="error" title="Header validation failed">
              <ul className="list-disc space-y-1 pl-4">
                {preview.headerErrors.map((err) => (
                  <li key={err}>{err}</li>
                ))}
              </ul>
            </Notice>
          ) : null}

          {!preview.canCommit ? (
            <Notice tone="warning" title="Commit blocked until all rows pass validation">
              No partial silent imports are allowed. Fix the errors or duplicates listed below in your
              spreadsheet and upload it again.
            </Notice>
          ) : (
            <Notice tone="success" title="Workbook validated">
              All {preview.validCount} rows passed validation. Confirm above to create the student
              records, login accounts, and class enrollments.
            </Notice>
          )}

          {preview.rows.length > 0 ? (
            <DataTable label="Import preview rows">
              <TableHead>
                <Th numeric>Row</Th>
                <Th>Status</Th>
                <Th>Admission No</Th>
                <Th>Roll No</Th>
                <Th>Full name</Th>
                <Th>Username</Th>
                <Th>Validation details</Th>
              </TableHead>
              <TableBody>
                {preview.rows.map((row) => {
                  const statusInfo = STATUS_DISPLAY[row.status]
                  return (
                    <tr key={`${row.rowNumber}-${row.admissionNumber}-${row.username}`}>
                      <Td numeric>{row.rowNumber}</Td>
                      <Td>
                        <span className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-md border border-border bg-secondary px-2 py-0.5 text-xs font-medium text-foreground">
                          <span aria-hidden="true" className={cn('h-1.5 w-1.5 rounded-full', statusInfo.dotClass)} />
                          {statusInfo.label}
                        </span>
                      </Td>
                      <Td className="tabular-nums">{dash(row.admissionNumber)}</Td>
                      <Td className="tabular-nums">{dash(row.rollNumber)}</Td>
                      <Td className="font-medium">{dash(row.fullName)}</Td>
                      <Td>{dash(row.username)}</Td>
                      <Td>
                        {row.errors.length === 0 ? (
                          <span className="text-xs text-muted-foreground">Ready</span>
                        ) : (
                          <ul className="list-disc space-y-0.5 pl-4 text-xs text-destructive">
                            {row.errors.map((err) => (
                              <li key={err}>{err}</li>
                            ))}
                          </ul>
                        )}
                      </Td>
                    </tr>
                  )
                })}
              </TableBody>
            </DataTable>
          ) : null}
        </section>
      ) : null}

      {commitResult ? (
        <section
          aria-labelledby="import-step3-title"
          className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5 shadow-surface"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <h2 id="import-step3-title" className="font-display text-lg font-semibold tracking-tight text-foreground">
                Step 3 · Import complete ({commitResult.classSectionName})
              </h2>
              <p className="mt-0.5 text-sm text-muted-foreground">
                Created: <span className="font-medium tabular-nums text-success">{commitResult.createdCount}</span> ·
                Skipped: <span className="font-medium tabular-nums">{commitResult.skippedCount}</span> ·
                Failed: <span className="font-medium tabular-nums">{commitResult.failedCount}</span>
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => {
                  const lines = [
                    'admission_number,roll_number,full_name,username,temporary_password',
                    ...commitResult.createdStudents.map(
                      (s) =>
                        `${s.admissionNumber},${s.rollNumber},"${s.fullName.replace(/"/g, '""')}",${s.username},${s.temporaryPassword}`,
                    ),
                  ].join('\n')
                  void handleCopyText('all', lines)
                }}
              >
                {copiedKey === 'all' ? 'Copied CSV' : 'Copy credentials (CSV)'}
              </Button>
              <Button size="sm" asChild>
                <Link to="/admin/students">Open student directory</Link>
              </Button>
            </div>
          </div>

          <Notice tone="warning" title="One-time temporary passwords">
            Save or distribute these initial passwords now. They are not stored in plaintext and
            students must change them on first sign-in.
          </Notice>

          <DataTable label="Imported student credentials">
            <TableHead>
              <Th>Roll No</Th>
              <Th>Admission No</Th>
              <Th>Full name</Th>
              <Th>Username</Th>
              <Th>Temporary password</Th>
              <Th>Action</Th>
            </TableHead>
            <TableBody>
              {commitResult.createdStudents.map((item) => (
                <tr key={item.studentId}>
                  <Td className="tabular-nums">{item.rollNumber}</Td>
                  <Td className="tabular-nums">{item.admissionNumber}</Td>
                  <Td className="font-medium">{item.fullName}</Td>
                  <Td>{item.username}</Td>
                  <Td>
                    <code className="rounded border border-border bg-secondary px-2 py-0.5 font-mono text-xs">
                      {item.temporaryPassword}
                    </code>
                  </Td>
                  <Td>
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => void handleCopyText(item.studentId, item.temporaryPassword)}
                    >
                      {copiedKey === item.studentId ? 'Copied' : 'Copy'}
                    </Button>
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        </section>
      ) : null}
    </section>
  )
}
