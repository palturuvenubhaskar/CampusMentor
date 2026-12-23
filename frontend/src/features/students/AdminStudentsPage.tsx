import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listClasses, listDepartments } from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { StudentFormModal, TransitionEnrollmentModal } from '@/features/students/StudentModals'
import {
  getAdminStudent,
  deleteStudent,
  invalidateStudents,
  listAdminStudents,
  resetStudentPassword,
  setStudentActive,
  studentQueryKeys,
} from '@/features/students/studentsApi'
import { errorMessage } from '@/lib/api/client'
import type { StudentProfileDto, StudentSummaryDto } from '@/lib/api/types'
import { dash } from '@/lib/format'

export function AdminStudentsPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, setBanner, clearBanner, runAction } = useAdminAction()
  const studentsQuery = useQuery({
    queryKey: studentQueryKeys.adminList,
    queryFn: listAdminStudents,
    retry: false,
  })
  const classesQuery = useQuery({
    queryKey: adminQueryKeys.classes,
    queryFn: listClasses,
    retry: false,
  })
  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: listDepartments,
    retry: false,
  })

  const [search, setSearch] = useState('')
  const [departmentFilter, setDepartmentFilter] = useState('ALL')
  const [classFilter, setClassFilter] = useState('ALL')
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL')
  const [createOpen, setCreateOpen] = useState(false)
  const [editingProfile, setEditingProfile] = useState<StudentProfileDto | null>(null)
  const [movingStudent, setMovingStudent] = useState<StudentSummaryDto | null>(null)
  const [issuedPassword, setIssuedPassword] = useState<{ username: string; password: string } | null>(null)
  const [copied, setCopied] = useState(false)

  const queries = [studentsQuery, classesQuery, departmentsQuery]

  if (queries.some((query) => query.isPending)) {
    return (
      <section aria-labelledby="admin-students-title" className="space-y-5">
        <PageHeader
          title="Students"
          titleId="admin-students-title"
          description="Create, import, and manage student accounts and class enrollments."
        />
        <LoadingState label="Loading students…" />
      </section>
    )
  }

  const failed = queries.find((query) => query.isError)
  if (failed) {
    return (
      <section aria-labelledby="admin-students-title" className="space-y-5">
        <PageHeader
          title="Students"
          titleId="admin-students-title"
          description="Create, import, and manage student accounts and class enrollments."
        />
        <ErrorState
          message={errorMessage(failed.error)}
          onRetry={() => {
            for (const query of queries) {
              if (query.isError) void query.refetch()
            }
          }}
        />
      </section>
    )
  }

  const students = studentsQuery.data ?? []
  const classes = classesQuery.data ?? []
  const departments = departmentsQuery.data ?? []

  const searchTerm = search.trim().toLowerCase()
  const filteredStudents = students.filter((student) => {
    if (statusFilter === 'ACTIVE' && !student.active) return false
    if (statusFilter === 'INACTIVE' && student.active) return false
    if (departmentFilter !== 'ALL' && student.departmentId !== departmentFilter) return false
    if (classFilter !== 'ALL' && student.classSectionId !== classFilter) return false
    if (!searchTerm) return true
    return (
      student.fullName.toLowerCase().includes(searchTerm) ||
      student.admissionNumber.toLowerCase().includes(searchTerm) ||
      student.username.toLowerCase().includes(searchTerm) ||
      (student.rollNumber ?? '').toLowerCase().includes(searchTerm)
    )
  })

  async function handleOpenEdit(student: StudentSummaryDto) {
    try {
      const profile = await getAdminStudent(student.id)
      setEditingProfile(profile)
    } catch (caught) {
      setBanner({ tone: 'error', title: 'Could not load student details', message: errorMessage(caught) })
    }
  }

  async function handleToggleActive(student: StudentSummaryDto) {
    const nextActive = !student.active
    await runAction(
      `toggle-${student.id}`,
      async () => {
        await setStudentActive(student.id, nextActive)
        await invalidateStudents(queryClient)
      },
      {
        title: nextActive ? 'Student activated' : 'Student deactivated',
        message: nextActive
          ? `${student.fullName} can sign in again.`
          : `${student.fullName} was deactivated and signed out of active sessions.`,
      },
      'Could not update student status',
    )
  }

  async function handleDeleteStudent(student: StudentSummaryDto) {
    await runAction(
      `delete-${student.id}`,
      async () => {
        await deleteStudent(student.id)
        await invalidateStudents(queryClient)
      },
      { title: 'Student deleted', message: `${student.fullName} was permanently deleted.` },
      'Could not delete student',
    )
  }

  async function handleResetPassword(student: StudentSummaryDto) {
    await runAction(
      `reset-${student.id}`,
      async () => {
        const response = await resetStudentPassword(student.id)
        setIssuedPassword({ username: student.username, password: response.temporaryPassword })
        setCopied(false)
        await invalidateStudents(queryClient)
      },
      {
        title: 'Temporary password issued',
        message: `Any active sessions for ${student.username} have been signed out.`,
      },
      'Could not reset password',
    )
  }

  async function handleCopyPassword() {
    if (!issuedPassword) return
    try {
      await navigator.clipboard.writeText(issuedPassword.password)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <section aria-labelledby="admin-students-title" className="space-y-5">
      <PageHeader
        title="Students"
        titleId="admin-students-title"
        description="Manage student records, accounts, and class enrollments."
        actions={
          <>
            <HelpTip title="Student lifecycle & deletion policy" label="Student deletion and deactivation rules">
              <p>
                Permanent deletion is allowed only when no enrollment, attendance, academic, leave,
                mentoring, development, or audit history references the student.
              </p>
              <p>
                Students with linked records can be deactivated to block sign-in while preserving
                longitudinal history.
              </p>
            </HelpTip>
            <Button variant="outline" asChild>
              <Link to="/admin/students/import">Import from Excel</Link>
            </Button>
            <Button onClick={() => setCreateOpen(true)}>New student</Button>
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
          <p>Share this one-time password securely. The student must change it when signing in.</p>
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

      {students.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="students-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search students
            </label>
            <input
              id="students-search"
              type="search"
              className={inputClassName}
              placeholder="Name, admission no, roll no, or username…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <div className="w-48">
            <label htmlFor="students-dept-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Department
            </label>
            <select
              id="students-dept-filter"
              className={selectClassName}
              value={departmentFilter}
              onChange={(event) => {
                setDepartmentFilter(event.target.value)
                setClassFilter('ALL')
              }}
            >
              <option value="ALL">All departments</option>
              {departments.map((department) => (
                <option key={department.id} value={department.id}>
                  {department.code} — {department.name}
                </option>
              ))}
            </select>
          </div>
          <div className="w-56">
            <label htmlFor="students-class-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Class
            </label>
            <select
              id="students-class-filter"
              className={selectClassName}
              value={classFilter}
              onChange={(event) => setClassFilter(event.target.value)}
            >
              <option value="ALL">All classes</option>
              {classes
                .filter((c) => departmentFilter === 'ALL' || c.departmentId === departmentFilter)
                .map((classSection) => (
                  <option key={classSection.id} value={classSection.id}>
                    {classSection.name}
                  </option>
                ))}
            </select>
          </div>
          <div className="w-36">
            <label htmlFor="students-status-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Status
            </label>
            <select
              id="students-status-filter"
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

      {students.length === 0 ? (
        <EmptyState
          title="No students yet"
          description="Create an individual student or import a class roster from Excel."
        />
      ) : filteredStudents.length === 0 ? (
        <EmptyState title="No matching students" description="Adjust your search or filter criteria." />
      ) : (
        <DataTable label="Students">
          <TableHead>
            <Th>Roll No</Th>
            <Th>Admission No</Th>
            <Th>Student</Th>
            <Th>Username</Th>
            <Th>Current class</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {filteredStudents.map((student) => {
              const rowBusy =
                busyKey === `toggle-${student.id}` ||
                busyKey === `reset-${student.id}` ||
                busyKey === `delete-${student.id}`
              return (
                <tr key={student.id}>
                  <Td className="font-medium tabular-nums">{dash(student.rollNumber)}</Td>
                  <Td className="tabular-nums">{student.admissionNumber}</Td>
                  <Td>
                    <Link
                      to={`/admin/students/${student.id}`}
                      className="font-medium text-primary-dark underline-offset-4 hover:underline"
                    >
                      {student.fullName}
                    </Link>
                    {student.mustChangePassword ? (
                      <p className="text-xs text-warning">Temporary password pending</p>
                    ) : null}
                  </Td>
                  <Td>{student.username}</Td>
                  <Td>
                    <p>{student.classSectionName ?? 'Not enrolled'}</p>
                    {student.departmentCode ? (
                      <p className="text-xs text-muted-foreground">
                        {student.departmentCode} · Semester {student.semesterNumber}
                      </p>
                    ) : null}
                  </Td>
                  <Td>
                    <StatusBadge active={student.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap items-center gap-2">
                      <Button type="button" variant="outline" size="sm" asChild>
                        <Link to={`/admin/students/${student.id}`}>Profile</Link>
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => void handleOpenEdit(student)}
                      >
                        Edit
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy || !student.active}
                        onClick={() => setMovingStudent(student)}
                      >
                        Move class
                      </Button>
                      {student.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={busyKey === `toggle-${student.id}`}
                          disabled={rowBusy}
                          onConfirm={() => handleToggleActive(student)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(student)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Reset password"
                        confirmLabel="Confirm reset"
                        busy={busyKey === `reset-${student.id}`}
                        disabled={rowBusy}
                        onConfirm={() => handleResetPassword(student)}
                      />
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${student.id}`}
                        disabled={rowBusy}
                        onConfirm={() => handleDeleteStudent(student)}
                      />
                    </div>
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {createOpen ? (
        <StudentFormModal
          mode="create"
          classes={classes}
          onClose={() => setCreateOpen(false)}
          onCreated={(username, password) => {
            setIssuedPassword({ username, password })
            setCopied(false)
            setBanner({
              tone: 'success',
              title: 'Student created',
              message: `Created student record and account for ${username}.`,
            })
          }}
        />
      ) : null}

      {editingProfile ? (
        <StudentFormModal
          mode="edit"
          initialStudent={editingProfile}
          classes={classes}
          onClose={() => setEditingProfile(null)}
          onUpdated={(updated) => {
            setBanner({
              tone: 'success',
              title: 'Student updated',
              message: `Saved profile changes for ${updated.fullName}.`,
            })
          }}
        />
      ) : null}

      {movingStudent ? (
        <TransitionEnrollmentModal
          student={{
            id: movingStudent.id,
            fullName: movingStudent.fullName,
            admissionNumber: movingStudent.admissionNumber,
            currentClassSectionId: movingStudent.classSectionId,
            currentClassName: movingStudent.classSectionName,
            currentRollNumber: movingStudent.rollNumber,
          }}
          classes={classes}
          onClose={() => setMovingStudent(null)}
          onTransitioned={(updated) => {
            setBanner({
              tone: 'success',
              title: 'Enrollment updated',
              message: `${updated.fullName} is now enrolled in ${updated.currentEnrollment?.classSectionName ?? 'the target class'}.`,
            })
          }}
        />
      ) : null}
    </section>
  )
}
