import { useQuery } from '@tanstack/react-query'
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
  assignHod,
  createDepartment,
  invalidateAdmin,
  listDepartments,
  listHodHistory,
  listUsers,
  setDepartmentActive,
  unassignHod,
  updateDepartment,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { DepartmentDto, HodAssignmentDto } from '@/lib/api/types'
import { formatDateTime } from '@/lib/format'
import { useQueryClient } from '@tanstack/react-query'

type DeptFormState = { code: string; name: string }

export function AdminDepartmentsPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: listDepartments,
    retry: false,
  })
  const usersQuery = useQuery({
    queryKey: adminQueryKeys.users,
    queryFn: listUsers,
    retry: false,
  })

  const [editing, setEditing] = useState<DepartmentDto | null>(null)
  const [form, setForm] = useState<DeptFormState>({ code: '', name: '' })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [historyDepartment, setHistoryDepartment] = useState<DepartmentDto | null>(null)

  if (departmentsQuery.isPending || usersQuery.isPending) {
    return (
      <section aria-labelledby="admin-departments-title" className="space-y-5">
        <PageHeader
          title="Departments"
          titleId="admin-departments-title"
          description="Create departments and assign HODs."
        />
        <LoadingState label="Loading departments…" />
      </section>
    )
  }

  if (departmentsQuery.isError || usersQuery.isError) {
    return (
      <section aria-labelledby="admin-departments-title" className="space-y-5">
        <PageHeader
          title="Departments"
          titleId="admin-departments-title"
          description="Create departments and assign HODs."
        />
        <ErrorState
          message={errorMessage(
            departmentsQuery.isError ? departmentsQuery.error : usersQuery.error,
          )}
          onRetry={() => {
            if (departmentsQuery.isError) void departmentsQuery.refetch()
            if (usersQuery.isError) void usersQuery.refetch()
          }}
        />
      </section>
    )
  }

  const departments = departmentsQuery.data ?? []
  const users = usersQuery.data ?? []
  const hodCandidates = users.filter((user) => user.role === 'HOD' && user.active)

  function openCreate() {
    setForm({ code: '', name: '' })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(department: DepartmentDto) {
    setForm({ code: department.code, name: department.name })
    setEditing(department)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.code.trim() || !form.name.trim()) {
      setFormError('Code and name are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      const code = form.code.trim().toUpperCase()
      const name = form.name.trim()
      if (editing) {
        await updateDepartment(editing.id, { code, name })
      } else {
        await createDepartment({ code, name })
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleAssignHod(department: DepartmentDto, hodUserId: string) {
    const selected = hodCandidates.find((candidate) => candidate.id === hodUserId)
    await runAction(
      `hod-${department.id}`,
      () => assignHod(department.id, hodUserId),
      {
        title: 'HOD assigned',
        message: `${selected?.fullName ?? 'Selected HOD'} is now assigned to ${department.code}.`,
      },
      'Could not assign HOD',
    )
  }

  async function handleUnassignHod(department: DepartmentDto) {
    await runAction(
      `unassign-${department.id}`,
      () => unassignHod(department.id),
      {
        title: 'HOD unassigned',
        message: `Removed HOD assignment from ${department.code}.`,
      },
      'Could not unassign HOD',
    )
  }

  async function handleToggleActive(department: DepartmentDto) {
    const nextActive = !department.active
    await runAction(
      `toggle-${department.id}`,
      () => setDepartmentActive(department.id, nextActive),
      {
        title: nextActive ? 'Department activated' : 'Department deactivated',
        message: nextActive
          ? `${department.code} is now active.`
          : `${department.code} was deactivated and any active HOD assignment was closed.`,
      },
      'Could not update department status',
    )
  }

  return (
    <section aria-labelledby="admin-departments-title" className="space-y-5">
      <PageHeader
        title="Departments"
        titleId="admin-departments-title"
        description="Create departments and manage HOD assignments."
        actions={<Button onClick={openCreate}>New department</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {departments.length === 0 ? (
        <EmptyState title="No departments" description="Create the first department to begin setup." />
      ) : (
        <DataTable label="Departments">
          <TableHead>
            <Th>Code</Th>
            <Th>Name</Th>
            <Th>HOD</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {departments.map((department) => {
              const rowBusy =
                busyKey === `hod-${department.id}` ||
                busyKey === `unassign-${department.id}` ||
                busyKey === `toggle-${department.id}` ||
                busyKey === `delete-${department.id}`
              return (
                <tr key={department.id}>
                  <Td className="font-medium">{department.code}</Td>
                  <Td>{department.name}</Td>
                  <Td>{department.hodName ?? 'Not assigned'}</Td>
                  <Td>
                    <StatusBadge active={department.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap items-center gap-2">
                      <select
                        aria-label={`HOD for ${department.code}`}
                        className="h-8 rounded-md border border-input bg-surface px-2 text-sm disabled:cursor-not-allowed disabled:bg-secondary disabled:text-muted-foreground"
                        value={department.hodUserId ?? ''}
                        disabled={!department.active || rowBusy || hodCandidates.length === 0}
                        onChange={(event) => {
                          if (event.target.value) {
                            void handleAssignHod(department, event.target.value)
                          }
                        }}
                      >
                        <option value="">
                          {hodCandidates.length === 0 ? 'No active HOD accounts' : 'Select an HOD'}
                        </option>
                        {hodCandidates.map((user) => (
                          <option key={user.id} value={user.id}>
                            {user.fullName}
                          </option>
                        ))}
                      </select>
                      {department.hodUserId ? (
                        <ConfirmButton
                          label="Unassign"
                          confirmLabel="Confirm unassign"
                          busy={busyKey === `unassign-${department.id}`}
                          disabled={rowBusy}
                          onConfirm={() => handleUnassignHod(department)}
                        />
                      ) : null}
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(department)}
                      >
                        Edit
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => setHistoryDepartment(department)}
                      >
                        History
                      </Button>
                      {department.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={busyKey === `toggle-${department.id}`}
                          disabled={rowBusy}
                          onConfirm={() => handleToggleActive(department)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(department)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${department.id}`}
                        disabled={rowBusy}
                        onConfirm={() =>
                          runAction(
                            `delete-${department.id}`,
                            () => deleteAdminRecord('departments', department.id),
                            { title: 'Department deleted', message: `${department.code} was permanently deleted.` },
                            'Could not delete department',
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
          title={editing ? 'Edit department' : 'New department'}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the department">{formError}</Notice> : null}
            <Field label="Code" htmlFor="dept-code" required hint="Short unique code, up to 20 characters.">
              <input
                id="dept-code"
                className={inputClassName}
                value={form.code}
                onChange={(event) => setForm({ ...form, code: event.target.value })}
                maxLength={20}
                required
                disabled={busy}
              />
            </Field>
            <Field label="Name" htmlFor="dept-name" required>
              <input
                id="dept-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={150}
                required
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

      {historyDepartment ? (
        <HodHistoryModal department={historyDepartment} onClose={() => setHistoryDepartment(null)} />
      ) : null}
    </section>
  )
}

function HodHistoryModal({ department, onClose }: { department: DepartmentDto; onClose: () => void }) {
  const query = useQuery({
    queryKey: adminQueryKeys.hodHistory(department.id),
    queryFn: () => listHodHistory(department.id),
    retry: false,
  })

  return (
    <Modal
      title={`HOD history · ${department.code}`}
      description={department.name}
      size="lg"
      onClose={onClose}
    >
      {query.isPending ? (
        <LoadingState label="Loading HOD assignment history…" />
      ) : query.isError ? (
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : (query.data ?? []).length === 0 ? (
        <EmptyState title="No HOD assignments recorded" description="Assign an HOD to start tracking history." />
      ) : (
        <DataTable label="HOD assignment history">
          <TableHead>
            <Th>HOD</Th>
            <Th>Assigned</Th>
            <Th>Ended</Th>
            <Th>Reason</Th>
          </TableHead>
          <TableBody>
            {(query.data ?? []).map((entry: HodAssignmentDto) => (
              <tr key={entry.id}>
                <Td>
                  <p className="font-medium">{entry.hodName}</p>
                  {entry.hodUsername ? (
                    <p className="text-xs text-muted-foreground">{entry.hodUsername}</p>
                  ) : null}
                </Td>
                <Td className="tabular-nums">{formatDateTime(entry.assignedAt)}</Td>
                <Td className="tabular-nums">
                  {entry.endedAt ? formatDateTime(entry.endedAt) : 'Active'}
                </Td>
                <Td>{entry.endReason ?? '—'}</Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}
    </Modal>
  )
}
