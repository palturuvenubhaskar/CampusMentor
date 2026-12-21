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
  createSubject,
  invalidateAdmin,
  listDepartments,
  listSubjects,
  setSubjectActive,
  updateSubject,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { DepartmentDto, SubjectDto } from '@/lib/api/types'

interface SubjectFormState {
  code: string
  name: string
  departmentId: string
  credits: number
}

export function AdminSubjectsPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const subjectsQuery = useQuery({
    queryKey: adminQueryKeys.subjects,
    queryFn: () => listSubjects(),
    retry: false,
  })
  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: () => listDepartments(),
    retry: false,
  })

  const [editing, setEditing] = useState<SubjectDto | null>(null)
  const [form, setForm] = useState<SubjectFormState>({ code: '', name: '', departmentId: '', credits: 4 })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [search, setSearch] = useState('')
  const [departmentFilter, setDepartmentFilter] = useState<string>('ALL')

  if (subjectsQuery.isPending || departmentsQuery.isPending) {
    return (
      <section aria-labelledby="admin-subjects-title" className="space-y-5">
        <PageHeader
          title="Subjects"
          titleId="admin-subjects-title"
          description="Manage the master subject catalogue."
        />
        <LoadingState label="Loading subjects…" />
      </section>
    )
  }

  if (subjectsQuery.isError || departmentsQuery.isError) {
    return (
      <section aria-labelledby="admin-subjects-title" className="space-y-5">
        <PageHeader
          title="Subjects"
          titleId="admin-subjects-title"
          description="Manage the master subject catalogue."
        />
        <ErrorState
          message={errorMessage(
            subjectsQuery.isError ? subjectsQuery.error : departmentsQuery.error,
          )}
          onRetry={() => {
            if (subjectsQuery.isError) void subjectsQuery.refetch()
            if (departmentsQuery.isError) void departmentsQuery.refetch()
          }}
        />
      </section>
    )
  }

  const subjects = subjectsQuery.data ?? []
  const departments = departmentsQuery.data ?? []
  const activeDepartments = departments.filter((department) => department.active)
  const departmentOptions = editing
    ? departments.filter((department) => department.active || department.id === editing.departmentId)
    : activeDepartments

  const searchTerm = search.trim().toLowerCase()
  const filteredSubjects = subjects.filter((subject) => {
    if (departmentFilter === 'NONE' && subject.departmentId !== null) {
      return false
    }
    if (departmentFilter !== 'ALL' && departmentFilter !== 'NONE' && subject.departmentId !== departmentFilter) {
      return false
    }
    if (!searchTerm) {
      return true
    }
    return (
      subject.code.toLowerCase().includes(searchTerm) ||
      subject.name.toLowerCase().includes(searchTerm) ||
      (subject.departmentName ?? '').toLowerCase().includes(searchTerm)
    )
  })

  function openCreate() {
    setForm({ code: '', name: '', departmentId: activeDepartments[0]?.id ?? '', credits: 4 })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(subject: SubjectDto) {
    setForm({
      code: subject.code,
      name: subject.name,
      departmentId: subject.departmentId ?? '',
      credits: subject.credits,
    })
    setEditing(subject)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (
      !form.code.trim() ||
      !form.name.trim() ||
      Number.isNaN(form.credits) ||
      form.credits < 0 ||
      form.credits > 60
    ) {
      setFormError('Code, name, and credits between 0 and 60 are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      const body = {
        code: form.code.trim().toUpperCase(),
        name: form.name.trim(),
        departmentId: form.departmentId || null,
        credits: form.credits,
      }
      if (editing) {
        await updateSubject(editing.id, body)
      } else {
        await createSubject(body)
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(subject: SubjectDto) {
    const nextActive = !subject.active
    await runAction(
      `toggle-${subject.id}`,
      () => setSubjectActive(subject.id, nextActive),
      {
        title: nextActive ? 'Subject activated' : 'Subject deactivated',
        message: `${subject.code} is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update subject status',
    )
  }

  return (
    <section aria-labelledby="admin-subjects-title" className="space-y-5">
      <PageHeader
        title="Subjects"
        titleId="admin-subjects-title"
        description="Manage the master subject catalogue. Class Mentors create semester offerings from these subjects."
        actions={<Button onClick={openCreate}>New subject</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {subjects.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="subjects-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search subjects
            </label>
            <input
              id="subjects-search"
              type="search"
              className={inputClassName}
              placeholder="Subject code or name…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <div className="w-56">
            <label htmlFor="subjects-dept-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Department
            </label>
            <select
              id="subjects-dept-filter"
              className={selectClassName}
              value={departmentFilter}
              onChange={(event) => setDepartmentFilter(event.target.value)}
            >
              <option value="ALL">All departments</option>
              <option value="NONE">Institution-wide</option>
              {departments.map((department) => (
                <option key={department.id} value={department.id}>
                  {department.code} — {department.name}
                </option>
              ))}
            </select>
          </div>
        </div>
      ) : null}

      {subjects.length === 0 ? (
        <EmptyState title="No subjects" description="Create the first subject in the master catalogue." />
      ) : filteredSubjects.length === 0 ? (
        <EmptyState title="No matching subjects" description="Adjust your search or department filter." />
      ) : (
        <DataTable label="Subjects">
          <TableHead>
            <Th>Code</Th>
            <Th>Name</Th>
            <Th>Department</Th>
            <Th numeric>Credits</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {filteredSubjects.map((subject) => {
              const rowBusy = busyKey === `toggle-${subject.id}` || busyKey === `delete-${subject.id}`
              return (
                <tr key={subject.id}>
                  <Td className="font-medium">{subject.code}</Td>
                  <Td>{subject.name}</Td>
                  <Td>{subject.departmentName ?? 'Institution-wide'}</Td>
                  <Td numeric>{subject.credits}</Td>
                  <Td>
                    <StatusBadge active={subject.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(subject)}
                      >
                        Edit
                      </Button>
                      {subject.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(subject)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(subject)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${subject.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${subject.id}`,
                            () => deleteAdminRecord('subjects', subject.id),
                            { title: 'Subject deleted', message: `${subject.code} was permanently deleted.` },
                            'Could not delete subject',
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
        <Modal title={editing ? 'Edit subject' : 'New subject'} onClose={() => setFormOpen(false)}>
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the subject">{formError}</Notice> : null}
            <Field label="Code" htmlFor="subject-code" required>
              <input
                id="subject-code"
                className={inputClassName}
                value={form.code}
                onChange={(event) => setForm({ ...form, code: event.target.value })}
                maxLength={20}
                required
                disabled={busy}
              />
            </Field>
            <Field label="Name" htmlFor="subject-name" required>
              <input
                id="subject-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={150}
                required
                disabled={busy}
              />
            </Field>
            <Field label="Department" htmlFor="subject-department" hint="Optional. Leave blank for institution-wide subjects.">
              <select
                id="subject-department"
                className={selectClassName}
                value={form.departmentId}
                onChange={(event) => setForm({ ...form, departmentId: event.target.value })}
                disabled={busy}
              >
                <option value="">None (Institution-wide)</option>
                {departmentOptions.map((department: DepartmentDto) => (
                  <option key={department.id} value={department.id}>
                    {department.code} — {department.name}
                    {department.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Credits" htmlFor="subject-credits" required hint="Between 0 and 60.">
              <input
                id="subject-credits"
                type="number"
                min={0}
                max={60}
                step="0.5"
                className={inputClassName}
                value={form.credits}
                onChange={(event) => setForm({ ...form, credits: Number(event.target.value) })}
                disabled={busy}
              />
            </Field>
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
