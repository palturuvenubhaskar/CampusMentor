import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  deleteAdminRecord,
  createSemester,
  invalidateAdmin,
  listAcademicYears,
  listSemesters,
  setSemesterActive,
  updateSemester,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { SemesterDto } from '@/lib/api/types'

interface SemesterFormState {
  academicYearId: string
  number: number
}

export function AdminSemestersPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const semestersQuery = useQuery({
    queryKey: adminQueryKeys.semesters,
    queryFn: () => listSemesters(),
    retry: false,
  })
  const yearsQuery = useQuery({
    queryKey: adminQueryKeys.academicYears,
    queryFn: () => listAcademicYears(),
    retry: false,
  })

  const [editing, setEditing] = useState<SemesterDto | null>(null)
  const [form, setForm] = useState<SemesterFormState>({ academicYearId: '', number: 1 })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (semestersQuery.isPending || yearsQuery.isPending) {
    return (
      <section aria-labelledby="admin-semesters-title" className="space-y-5">
        <PageHeader
          title="Semesters"
          titleId="admin-semesters-title"
          description="Create semesters within academic years."
        />
        <LoadingState label="Loading semesters…" />
      </section>
    )
  }

  if (semestersQuery.isError || yearsQuery.isError) {
    return (
      <section aria-labelledby="admin-semesters-title" className="space-y-5">
        <PageHeader
          title="Semesters"
          titleId="admin-semesters-title"
          description="Create semesters within academic years."
        />
        <ErrorState
          message={errorMessage(
            semestersQuery.isError ? semestersQuery.error : yearsQuery.error,
          )}
          onRetry={() => {
            if (semestersQuery.isError) void semestersQuery.refetch()
            if (yearsQuery.isError) void yearsQuery.refetch()
          }}
        />
      </section>
    )
  }

  const semesters = semestersQuery.data ?? []
  const years = yearsQuery.data ?? []
  const activeYears = years.filter((year) => year.active)
  const yearOptions = editing
    ? years.filter((year) => year.active || year.id === editing.academicYearId)
    : activeYears

  function openCreate() {
    setForm({ academicYearId: activeYears[0]?.id ?? '', number: 1 })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(semester: SemesterDto) {
    setForm({ academicYearId: semester.academicYearId, number: semester.number })
    setEditing(semester)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.academicYearId || !Number.isInteger(form.number) || form.number < 1 || form.number > 12) {
      setFormError('Select an active academic year and a semester number between 1 and 12.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      if (editing) {
        await updateSemester(editing.id, { academicYearId: form.academicYearId, number: form.number })
      } else {
        await createSemester({ academicYearId: form.academicYearId, number: form.number })
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(semester: SemesterDto) {
    const nextActive = !semester.active
    await runAction(
      `toggle-${semester.id}`,
      () => setSemesterActive(semester.id, nextActive),
      {
        title: nextActive ? 'Semester activated' : 'Semester deactivated',
        message: `Semester ${semester.number} (${semester.academicYearName ?? 'Academic year'}) is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update semester status',
    )
  }

  return (
    <section aria-labelledby="admin-semesters-title" className="space-y-5">
      <PageHeader
        title="Semesters"
        titleId="admin-semesters-title"
        description="Create semesters within academic years."
        actions={<Button onClick={openCreate}>New semester</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {semesters.length === 0 ? (
        <EmptyState title="No semesters" description="Create a semester within an active academic year." />
      ) : (
        <DataTable label="Semesters">
          <TableHead>
            <Th>Semester</Th>
            <Th>Academic year</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {semesters.map((semester) => {
              const rowBusy = busyKey === `toggle-${semester.id}` || busyKey === `delete-${semester.id}`
              return (
                <tr key={semester.id}>
                  <Td className="font-medium tabular-nums">Semester {semester.number}</Td>
                  <Td>{semester.academicYearName ?? '—'}</Td>
                  <Td>
                    <StatusBadge active={semester.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(semester)}
                      >
                        Edit
                      </Button>
                      {semester.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(semester)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(semester)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${semester.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${semester.id}`,
                            () => deleteAdminRecord('semesters', semester.id),
                            { title: 'Semester deleted', message: `Semester ${semester.number} was permanently deleted.` },
                            'Could not delete semester',
                          )
                        }
                      />
                    </div>
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {formOpen ? (
        <Modal
          title={editing ? 'Edit semester' : 'New semester'}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the semester">{formError}</Notice> : null}
            {!editing && activeYears.length === 0 ? (
              <Notice tone="warning" title="No active academic years">
                Create and activate an academic year before creating a semester.
              </Notice>
            ) : null}
            <Field label="Academic year" htmlFor="semester-year" required>
              <select
                id="semester-year"
                className={selectClassName}
                value={form.academicYearId}
                onChange={(event) => setForm({ ...form, academicYearId: event.target.value })}
                disabled={busy}
              >
                <option value="">Select an academic year</option>
                {yearOptions.map((year) => (
                  <option key={year.id} value={year.id}>
                    {year.name}
                    {year.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Semester number" htmlFor="semester-number" required hint="Between 1 and 12.">
              <input
                id="semester-number"
                type="number"
                min={1}
                max={12}
                className={inputClassName}
                value={form.number}
                onChange={(event) => setForm({ ...form, number: Number(event.target.value) })}
                disabled={busy}
              />
            </Field>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy || (!editing && activeYears.length === 0)} aria-busy={busy}>
                {busy ? 'Saving…' : 'Save'}
              </Button>
              <Button type="button" variant="outline" onClick={() => setFormOpen(false)} disabled={busy}>
                Cancel
              </Button>
            </div>
          </form>
        </Modal>
      ) : null}
    </section>
  )
}
