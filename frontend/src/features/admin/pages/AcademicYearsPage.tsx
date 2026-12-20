import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  deleteAdminRecord,
  createAcademicYear,
  invalidateAdmin,
  listAcademicYears,
  setAcademicYearActive,
  updateAcademicYear,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { AcademicYearDto } from '@/lib/api/types'
import { formatDateOnly } from '@/lib/format'

interface AcademicYearFormState {
  name: string
  startDate: string
  endDate: string
}

export function AdminAcademicYearsPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const yearsQuery = useQuery({
    queryKey: adminQueryKeys.academicYears,
    queryFn: () => listAcademicYears(),
    retry: false,
  })

  const [editing, setEditing] = useState<AcademicYearDto | null>(null)
  const [form, setForm] = useState<AcademicYearFormState>({ name: '', startDate: '', endDate: '' })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (yearsQuery.isPending) {
    return (
      <section aria-labelledby="admin-years-title" className="space-y-5">
        <PageHeader
          title="Academic years"
          titleId="admin-years-title"
          description="Create academic years and manage their semesters."
        />
        <LoadingState label="Loading academic years…" />
      </section>
    )
  }

  if (yearsQuery.isError) {
    return (
      <section aria-labelledby="admin-years-title" className="space-y-5">
        <PageHeader
          title="Academic years"
          titleId="admin-years-title"
          description="Create academic years and manage their semesters."
        />
        <ErrorState
          message={errorMessage(yearsQuery.error)}
          onRetry={() => void yearsQuery.refetch()}
        />
      </section>
    )
  }

  const years = yearsQuery.data ?? []

  function openCreate() {
    setForm({ name: '', startDate: '', endDate: '' })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(year: AcademicYearDto) {
    setForm({ name: year.name, startDate: year.startDate, endDate: year.endDate })
    setEditing(year)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.name.trim() || !form.startDate || !form.endDate) {
      setFormError('Name and both dates are required.')
      return
    }
    if (form.endDate <= form.startDate) {
      setFormError('End date must be after the start date.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      const body = {
        name: form.name.trim(),
        startDate: form.startDate,
        endDate: form.endDate,
      }
      if (editing) {
        await updateAcademicYear(editing.id, body)
      } else {
        await createAcademicYear(body)
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(year: AcademicYearDto) {
    const nextActive = !year.active
    await runAction(
      `toggle-${year.id}`,
      () => setAcademicYearActive(year.id, nextActive),
      {
        title: nextActive ? 'Academic year activated' : 'Academic year deactivated',
        message: `${year.name} is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update academic year status',
    )
  }

  return (
    <section aria-labelledby="admin-years-title" className="space-y-5">
      <PageHeader
        title="Academic years"
        titleId="admin-years-title"
        description="Create academic years and manage their status."
        actions={<Button onClick={openCreate}>New academic year</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {years.length === 0 ? (
        <EmptyState title="No academic years" description="Create the first academic year." />
      ) : (
        <DataTable label="Academic years">
          <TableHead>
            <Th>Name</Th>
            <Th>Start date</Th>
            <Th>End date</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {years.map((year) => {
              const rowBusy = busyKey === `toggle-${year.id}` || busyKey === `delete-${year.id}`
              return (
                <tr key={year.id}>
                  <Td className="font-medium">{year.name}</Td>
                  <Td className="tabular-nums">{formatDateOnly(year.startDate)}</Td>
                  <Td className="tabular-nums">{formatDateOnly(year.endDate)}</Td>
                  <Td>
                    <StatusBadge active={year.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(year)}
                      >
                        Edit
                      </Button>
                      {year.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(year)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(year)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${year.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${year.id}`,
                            () => deleteAdminRecord('academic-years', year.id),
                            { title: 'Academic year deleted', message: `${year.name} was permanently deleted.` },
                            'Could not delete academic year',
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
          title={editing ? 'Edit academic year' : 'New academic year'}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the academic year">{formError}</Notice> : null}
            <Field label="Name" htmlFor="year-name" required hint="For example, 2026-2027.">
              <input
                id="year-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={40}
                required
                disabled={busy}
              />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Start date" htmlFor="year-start" required>
                <input
                  id="year-start"
                  type="date"
                  className={inputClassName}
                  value={form.startDate}
                  onChange={(event) => setForm({ ...form, startDate: event.target.value })}
                  required
                  disabled={busy}
                />
              </Field>
              <Field label="End date" htmlFor="year-end" required>
                <input
                  id="year-end"
                  type="date"
                  className={inputClassName}
                  value={form.endDate}
                  onChange={(event) => setForm({ ...form, endDate: event.target.value })}
                  required
                  disabled={busy}
                />
              </Field>
            </div>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy} aria-busy={busy}>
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
