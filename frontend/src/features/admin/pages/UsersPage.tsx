import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  createUser,
  deleteUser,
  invalidateAdmin,
  listDepartments,
  listUsers,
  resetUserPassword,
  setUserActive,
  updateUser,
  type UpdateUserBody,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { useAuth } from '@/features/auth/auth-context'
import { errorMessage } from '@/lib/api/client'
import type { DepartmentDto, Role, UserDto } from '@/lib/api/types'
import { dash, roleLabel } from '@/lib/format'

interface UserFormState {
  username: string
  fullName: string
  email: string
  role: 'HOD' | 'CLASS_MENTOR'
  employeeCode: string
  designation: string
  departmentId: string
  active: boolean
}

const emptyUserForm: UserFormState = {
  username: '',
  fullName: '',
  email: '',
  role: 'CLASS_MENTOR',
  employeeCode: '',
  designation: '',
  departmentId: '',
  active: true,
}

export function AdminUsersPage() {
  const { user: currentUser } = useAuth()
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const usersQuery = useQuery({
    queryKey: adminQueryKeys.users,
    queryFn: () => listUsers(),
    retry: false,
  })
  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: () => listDepartments(),
    retry: false,
  })

  const [editing, setEditing] = useState<UserDto | null>(null)
  const [form, setForm] = useState<UserFormState>(emptyUserForm)
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [issuedPassword, setIssuedPassword] = useState<{ username: string; password: string } | null>(null)
  const [copied, setCopied] = useState(false)
  const [search, setSearch] = useState('')
  const [roleFilter, setRoleFilter] = useState<'ALL' | Role>('ALL')
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL')

  if (usersQuery.isPending || departmentsQuery.isPending) {
    return (
      <section aria-labelledby="admin-users-title" className="space-y-5">
        <PageHeader
          title="Users and faculty"
          titleId="admin-users-title"
          description="Create and manage HOD and faculty accounts."
        />
        <LoadingState label="Loading users…" />
      </section>
    )
  }

  if (usersQuery.isError || departmentsQuery.isError) {
    return (
      <section aria-labelledby="admin-users-title" className="space-y-5">
        <PageHeader
          title="Users and faculty"
          titleId="admin-users-title"
          description="Create and manage HOD and faculty accounts."
        />
        <ErrorState
          message={errorMessage(
            usersQuery.isError ? usersQuery.error : departmentsQuery.error,
          )}
          onRetry={() => {
            if (usersQuery.isError) void usersQuery.refetch()
            if (departmentsQuery.isError) void departmentsQuery.refetch()
          }}
        />
      </section>
    )
  }

  const users = usersQuery.data ?? []
  const departments = departmentsQuery.data ?? []
  const activeDepartments = departments.filter((department) => department.active)

  const query = search.trim().toLowerCase()
  const filteredUsers = users.filter((user) => {
    if (roleFilter !== 'ALL' && user.role !== roleFilter) {
      return false
    }
    if (statusFilter === 'ACTIVE' && !user.active) {
      return false
    }
    if (statusFilter === 'INACTIVE' && user.active) {
      return false
    }
    if (!query) {
      return true
    }
    return (
      user.fullName.toLowerCase().includes(query) ||
      user.username.toLowerCase().includes(query) ||
      (user.employeeCode ?? '').toLowerCase().includes(query) ||
      (user.departmentName ?? '').toLowerCase().includes(query)
    )
  })

  function openCreate() {
    setForm({
      ...emptyUserForm,
      departmentId: activeDepartments[0]?.id ?? '',
    })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(user: UserDto) {
    setForm({
      username: user.username,
      fullName: user.fullName,
      email: user.email ?? '',
      role: user.role === 'HOD' ? 'HOD' : 'CLASS_MENTOR',
      employeeCode: user.employeeCode ?? '',
      designation: user.designation ?? '',
      departmentId: user.departmentId ?? '',
      active: user.active,
    })
    setEditing(user)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.username.trim() || !form.fullName.trim() || !form.employeeCode.trim() || !form.departmentId) {
      setFormError('Username, full name, employee code, and department are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      if (editing) {
        const body: UpdateUserBody = {
          fullName: form.fullName.trim(),
          email: form.email.trim() ? form.email.trim() : undefined,
          employeeCode: form.employeeCode.trim(),
          designation: form.designation.trim() ? form.designation.trim() : undefined,
          departmentId: form.departmentId,
        }
        await updateUser(editing.id, body)
      } else {
        const response = await createUser({
          username: form.username.trim(),
          fullName: form.fullName.trim(),
          email: form.email.trim() ? form.email.trim() : undefined,
          role: form.role,
          employeeCode: form.employeeCode.trim(),
          designation: form.designation.trim() ? form.designation.trim() : undefined,
          departmentId: form.departmentId,
          active: form.active,
        })
        setIssuedPassword({
          username: response.user.username,
          password: response.temporaryPassword,
        })
        setCopied(false)
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleResetPassword(user: UserDto) {
    await runAction(
      `reset-${user.id}`,
      async () => {
        const response = await resetUserPassword(user.id)
        setIssuedPassword({
          username: user.username,
          password: response.temporaryPassword,
        })
        setCopied(false)
      },
      {
        title: 'Temporary password issued',
        message: `Any active sessions for ${user.username} have been signed out.`,
      },
      'Could not reset password',
    )
  }

  async function handleToggleActive(user: UserDto) {
    const nextActive = !user.active
    await runAction(
      `toggle-${user.id}`,
      () => setUserActive(user.id, nextActive),
      {
        title: nextActive ? 'Account activated' : 'Account deactivated',
        message: nextActive
          ? `${user.username} can sign in again.`
          : `${user.username} was deactivated and signed out of active sessions.`,
      },
      'Could not update account status',
    )
  }

  async function handleDeleteUser(user: UserDto) {
    await runAction(
      `delete-${user.id}`,
      () => deleteUser(user.id),
      {
        title: 'User permanently deleted',
        message: `${user.username} and the faculty profile were deleted. Audit history was retained.`,
      },
      'Could not delete user',
    )
  }

  async function handleCopyPassword() {
    if (!issuedPassword) {
      return
    }
    try {
      await navigator.clipboard.writeText(issuedPassword.password)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  const departmentOptions: DepartmentDto[] = editing
    ? departments.filter((dept) => dept.active || dept.id === editing.departmentId)
    : activeDepartments

  return (
    <section aria-labelledby="admin-users-title" className="space-y-5">
      <PageHeader
        title="Users and faculty"
        titleId="admin-users-title"
        description="Create and manage HOD and faculty accounts."
        actions={
          <>
            <HelpTip title="Account deletion & retention" label="User deletion and deactivation rules">
              <p>
                Accounts with no linked assignments or audit history can be permanently deleted.
              </p>
              <p>
                Accounts referenced by historical records cannot be deleted — deactivate them
                instead to revoke access while retaining audit history.
              </p>
            </HelpTip>
            <Button onClick={openCreate}>New user</Button>
          </>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {issuedPassword ? (
        <Notice
          tone="warning"
          title={`Temporary password for ${issuedPassword.username}`}
          onDismiss={() => setIssuedPassword(null)}
        >
          <p>Share this one-time password securely. The user must change it when they sign in.</p>
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <code className="rounded border border-border bg-surface px-2.5 py-1 font-mono text-xs text-foreground">
              {issuedPassword.password}
            </code>
            <Button type="button" variant="outline" size="sm" onClick={() => void handleCopyPassword()}>
              {copied ? 'Copied' : 'Copy password'}
            </Button>
          </div>
        </Notice>
      ) : null}

      {users.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="users-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search users
            </label>
            <input
              id="users-search"
              type="search"
              className={inputClassName}
              placeholder="Name, username, employee code, or department…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <div className="w-44">
            <label htmlFor="users-role-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Role
            </label>
            <select
              id="users-role-filter"
              className={selectClassName}
              value={roleFilter}
              onChange={(event) => setRoleFilter(event.target.value as 'ALL' | Role)}
            >
              <option value="ALL">All roles</option>
              <option value="HOD">HOD</option>
              <option value="CLASS_MENTOR">Class Mentor</option>
              <option value="ADMIN">Administrator</option>
            </select>
          </div>
          <div className="w-36">
            <label htmlFor="users-status-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Status
            </label>
            <select
              id="users-status-filter"
              className={selectClassName}
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE')}
            >
              <option value="ALL">All statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </div>
        </div>
      ) : null}

      {users.length === 0 ? (
        <EmptyState title="No users" description="Create an HOD or faculty account to begin." />
      ) : filteredUsers.length === 0 ? (
        <EmptyState title="No matching users" description="Adjust your search or filter criteria." />
      ) : (
        <DataTable label="Users and faculty">
          <TableHead>
            <Th>Name</Th>
            <Th>Username</Th>
            <Th>Role</Th>
            <Th>Department and code</Th>
            <Th>Assignment</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {filteredUsers.map((user) => {
              const isSelf = currentUser?.userId === user.id
              const isFaculty = user.role === 'HOD' || user.role === 'CLASS_MENTOR'
              const rowBusy = busyKey === `toggle-${user.id}`
                || busyKey === `reset-${user.id}`
                || busyKey === `delete-${user.id}`
              const assignmentLabel =
                user.role === 'ADMIN'
                  ? 'Institution-wide'
                  : user.role === 'HOD'
                    ? (user.hodDepartmentName ?? 'Not assigned')
                    : (user.classSectionName ?? 'Not assigned')

              return (
                <tr key={user.id}>
                  <Td>
                    <p className="font-medium">{user.fullName}</p>
                    {user.mustChangePassword ? (
                      <p className="text-xs text-warning">Temporary password pending</p>
                    ) : null}
                  </Td>
                  <Td>{user.username}</Td>
                  <Td>{roleLabel(user.role)}</Td>
                  <Td>
                    <p>{user.departmentName ?? '—'}</p>
                    {user.employeeCode ? (
                      <p className="text-xs tabular-nums text-muted-foreground">
                        {user.employeeCode}
                        {user.designation ? ` · ${user.designation}` : ''}
                      </p>
                    ) : (
                      <p className="text-xs text-muted-foreground">{dash(user.designation)}</p>
                    )}
                  </Td>
                  <Td>{assignmentLabel}</Td>
                  <Td>
                    <StatusBadge active={user.active} />
                  </Td>
                  <Td>
                    {user.role === 'ADMIN' ? (
                      <span className="text-xs text-muted-foreground">
                        {isSelf ? 'Current session' : 'Administrator account'}
                      </span>
                    ) : (
                      <div className="flex flex-wrap items-center gap-2">
                        {isFaculty ? (
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            disabled={rowBusy}
                            onClick={() => openEdit(user)}
                          >
                            Edit
                          </Button>
                        ) : null}
                        {user.active ? (
                          <ConfirmButton
                            label="Deactivate"
                            confirmLabel="Confirm deactivate"
                            destructive
                            busy={busyKey === `toggle-${user.id}`}
                            disabled={rowBusy || isSelf}
                            onConfirm={() => handleToggleActive(user)}
                          />
                        ) : (
                          <Button
                            type="button"
                            variant="outline"
                            size="sm"
                            disabled={rowBusy}
                            onClick={() => void handleToggleActive(user)}
                          >
                            Activate
                          </Button>
                        )}
                        <ConfirmButton
                          label="Reset password"
                          confirmLabel="Confirm reset"
                          busy={busyKey === `reset-${user.id}`}
                          disabled={rowBusy || isSelf}
                          onConfirm={() => handleResetPassword(user)}
                        />
                        {isFaculty ? (
                          <ConfirmButton
                            label="Delete"
                            confirmLabel="Delete permanently"
                            destructive
                            busy={busyKey === `delete-${user.id}`}
                            disabled={rowBusy || isSelf}
                            onConfirm={() => handleDeleteUser(user)}
                          />
                        ) : null}
                      </div>
                    )}
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {formOpen ? (
        <Modal
          title={editing ? `Edit ${editing.username}` : 'New user'}
          description={editing ? 'Username and role cannot be changed after creation.' : undefined}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the user">{formError}</Notice> : null}
            {!editing && activeDepartments.length === 0 ? (
              <Notice tone="warning" title="No active departments">
                Create and activate a department before creating HOD or faculty accounts.
              </Notice>
            ) : null}
            <Field label="Username" htmlFor="user-username" required hint="Letters, digits, dot, underscore, or hyphen.">
              <input
                id="user-username"
                className={inputClassName}
                value={form.username}
                onChange={(event) => setForm({ ...form, username: event.target.value })}
                maxLength={60}
                required
                disabled={busy || Boolean(editing)}
              />
            </Field>
            <Field label="Full name" htmlFor="user-fullname" required>
              <input
                id="user-fullname"
                className={inputClassName}
                value={form.fullName}
                onChange={(event) => setForm({ ...form, fullName: event.target.value })}
                maxLength={150}
                required
                disabled={busy}
              />
            </Field>
            <Field label="Email" htmlFor="user-email" hint="Optional.">
              <input
                id="user-email"
                type="email"
                className={inputClassName}
                value={form.email}
                onChange={(event) => setForm({ ...form, email: event.target.value })}
                maxLength={200}
                disabled={busy}
              />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Role" htmlFor="user-role" required>
                <select
                  id="user-role"
                  className={selectClassName}
                  value={form.role}
                  onChange={(event) => setForm({ ...form, role: event.target.value as 'HOD' | 'CLASS_MENTOR' })}
                  disabled={busy || Boolean(editing)}
                >
                  <option value="CLASS_MENTOR">Class Mentor</option>
                  <option value="HOD">HOD</option>
                </select>
              </Field>
              <Field label="Employee code" htmlFor="user-employeecode" required>
                <input
                  id="user-employeecode"
                  className={inputClassName}
                  value={form.employeeCode}
                  onChange={(event) => setForm({ ...form, employeeCode: event.target.value })}
                  maxLength={30}
                  required
                  disabled={busy}
                />
              </Field>
            </div>
            <Field label="Designation" htmlFor="user-designation" hint="Optional.">
              <input
                id="user-designation"
                className={inputClassName}
                value={form.designation}
                onChange={(event) => setForm({ ...form, designation: event.target.value })}
                maxLength={100}
                disabled={busy}
              />
            </Field>
            <Field label="Department" htmlFor="user-department" required>
              <select
                id="user-department"
                className={selectClassName}
                value={form.departmentId}
                onChange={(event) => setForm({ ...form, departmentId: event.target.value })}
                disabled={busy}
              >
                <option value="">Select a department</option>
                {departmentOptions.map((department: DepartmentDto) => (
                  <option key={department.id} value={department.id}>
                    {department.code} — {department.name}
                    {department.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            {!editing ? (
              <Field label="Account status" htmlFor="user-active">
                <select
                  id="user-active"
                  className={selectClassName}
                  value={form.active ? 'true' : 'false'}
                  onChange={(event) => setForm({ ...form, active: event.target.value === 'true' })}
                  disabled={busy}
                >
                  <option value="true">Active</option>
                  <option value="false">Inactive</option>
                </select>
              </Field>
            ) : null}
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
