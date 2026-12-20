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
  createBranch,
  deleteAdminRecord,
  invalidateAdmin,
  listBranches,
  listDepartments,
  setBranchActive,
  updateBranch,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { BranchDto } from '@/lib/api/types'

interface BranchFormState {
  departmentId: string
  code: string
  name: string
}

export function AdminBranchesPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const branchesQuery = useQuery({
    queryKey: adminQueryKeys.branches,
    queryFn: () => listBranches(),
    retry: false,
  })
  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: () => listDepartments(),
    retry: false,
  })

  const [editing, setEditing] = useState<BranchDto | null>(null)
  const [form, setForm] = useState<BranchFormState>({ departmentId: '', code: '', name: '' })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (branchesQuery.isPending || departmentsQuery.isPending) {
    return (
      <section aria-labelledby="admin-branches-title" className="space-y-5">
        <PageHeader
          title="Branches"
          titleId="admin-branches-title"
          description="Create branches within departments."
        />
        <LoadingState label="Loading branches…" />
      </section>
    )
  }

  if (branchesQuery.isError || departmentsQuery.isError) {
    return (
      <section aria-labelledby="admin-branches-title" className="space-y-5">
        <PageHeader
          title="Branches"
          titleId="admin-branches-title"
          description="Create branches within departments."
        />
        <ErrorState
          message={errorMessage(
            branchesQuery.isError ? branchesQuery.error : departmentsQuery.error,
          )}
          onRetry={() => {
            if (branchesQuery.isError) void branchesQuery.refetch()
            if (departmentsQuery.isError) void departmentsQuery.refetch()
          }}
        />
      </section>
    )
  }

  const branches = branchesQuery.data ?? []
  const departments = departmentsQuery.data ?? []
  const activeDepartments = departments.filter((department) => department.active)
  const departmentOptions = editing
    ? departments.filter((department) => department.active || department.id === editing.departmentId)
    : activeDepartments

  function openCreate() {
    setForm({ departmentId: activeDepartments[0]?.id ?? '', code: '', name: '' })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(branch: BranchDto) {
    setForm({ departmentId: branch.departmentId, code: branch.code, name: branch.name })
    setEditing(branch)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.departmentId || !form.code.trim() || !form.name.trim()) {
      setFormError('Department, code, and name are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      const code = form.code.trim().toUpperCase()
      const name = form.name.trim()
      if (editing) {
        await updateBranch(editing.id, { code, name })
      } else {
        await createBranch({
          departmentId: form.departmentId,
          code,
          name,
        })
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(branch: BranchDto) {
    const nextActive = !branch.active
    await runAction(
      `toggle-${branch.id}`,
      () => setBranchActive(branch.id, nextActive),
      {
        title: nextActive ? 'Branch activated' : 'Branch deactivated',
        message: `${branch.code} is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update branch status',
    )
  }

  return (
    <section aria-labelledby="admin-branches-title" className="space-y-5">
      <PageHeader
        title="Branches"
        titleId="admin-branches-title"
        description="Create branches within departments."
        actions={<Button onClick={openCreate}>New branch</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {branches.length === 0 ? (
        <EmptyState title="No branches" description="Create a branch within an active department." />
      ) : (
        <DataTable label="Branches">
          <TableHead>
            <Th>Code</Th>
            <Th>Name</Th>
            <Th>Department</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {branches.map((branch) => {
              const rowBusy = busyKey === `toggle-${branch.id}` || busyKey === `delete-${branch.id}`
              return (
                <tr key={branch.id}>
                  <Td className="font-medium">{branch.code}</Td>
                  <Td>{branch.name}</Td>
                  <Td>{branch.departmentName ?? '—'}</Td>
                  <Td>
                    <StatusBadge active={branch.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(branch)}
                      >
                        Edit
                      </Button>
                      {branch.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(branch)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(branch)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${branch.id}`}
                        disabled={rowBusy}
                        onConfirm={() =>
                          runAction(
                            `delete-${branch.id}`,
                            () => deleteAdminRecord('branches', branch.id),
                            { title: 'Branch deleted', message: `${branch.code} was permanently deleted.` },
                            'Could not delete branch',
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
          title={editing ? 'Edit branch' : 'New branch'}
          description={editing ? 'Department cannot be changed after creation.' : undefined}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the branch">{formError}</Notice> : null}
            {!editing && activeDepartments.length === 0 ? (
              <Notice tone="warning" title="No active departments">
                Create and activate a department before creating a branch.
              </Notice>
            ) : null}
            <Field label="Department" htmlFor="branch-department" required>
              <select
                id="branch-department"
                className={selectClassName}
                value={form.departmentId}
                onChange={(event) => setForm({ ...form, departmentId: event.target.value })}
                disabled={busy || Boolean(editing)}
              >
                <option value="">Select a department</option>
                {departmentOptions.map((department) => (
                  <option key={department.id} value={department.id}>
                    {department.code} — {department.name}
                    {department.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Code" htmlFor="branch-code" required>
              <input
                id="branch-code"
                className={inputClassName}
                value={form.code}
                onChange={(event) => setForm({ ...form, code: event.target.value })}
                maxLength={20}
                required
                disabled={busy}
              />
            </Field>
            <Field label="Name" htmlFor="branch-name" required>
              <input
                id="branch-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={150}
                required
                disabled={busy}
              />
            </Field>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy || (!editing && activeDepartments.length === 0)} aria-busy={busy}>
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
