import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listClasses } from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { StudentFormModal, TransitionEnrollmentModal } from '@/features/students/StudentModals'
import {
  getAdminStudent,
  getHodStudent,
  getMentorStudent,
  invalidateStudents,
  resetStudentPassword,
  setStudentActive,
  studentQueryKeys,
} from '@/features/students/studentsApi'
import { AttendanceSummaryPanel } from '@/features/attendance/AttendanceSummaryPanel'
import { StudentAcademicsPanel } from '@/features/academics/StudentAcademicsPanel'
import { StudentDevelopmentPanel } from '@/features/development/StudentDevelopmentPanel'
import { StudentMentoringPanel } from '@/features/mentoring/StudentMentoringPanel'
import { errorMessage } from '@/lib/api/client'
import type { Role } from '@/lib/api/types'
import { dash, formatDateOnly, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

type ProfileTab =
  | 'overview'
  | 'personal'
  | 'enrollments'
  | 'attendance'
  | 'academics'
  | 'development'
  | 'mentoring'

const TABS: { id: ProfileTab; label: string }[] = [
  { id: 'overview', label: 'Overview' },
  { id: 'personal', label: 'Personal' },
  { id: 'enrollments', label: 'Enrollment history' },
  { id: 'attendance', label: 'Attendance' },
  { id: 'academics', label: 'Academics' },
  { id: 'development', label: 'Development' },
  { id: 'mentoring', label: 'Mentoring' },
]

export function StudentProfilePage({ viewerRole }: { viewerRole: Extract<Role, 'ADMIN' | 'HOD' | 'CLASS_MENTOR'> }) {
  const { studentId = '' } = useParams()
  const queryClient = useQueryClient()
  const { busyKey, banner, setBanner, clearBanner, runAction } = useAdminAction()

  const queryKey =
    viewerRole === 'ADMIN'
      ? studentQueryKeys.adminDetail(studentId)
      : viewerRole === 'HOD'
        ? studentQueryKeys.hodDetail(studentId)
        : studentQueryKeys.mentorDetail(studentId)

  const profileQuery = useQuery({
    queryKey,
    queryFn: () =>
      viewerRole === 'ADMIN'
        ? getAdminStudent(studentId)
        : viewerRole === 'HOD'
          ? getHodStudent(studentId)
          : getMentorStudent(studentId),
    enabled: Boolean(studentId),
    retry: false,
  })

  const classesQuery = useQuery({
    queryKey: adminQueryKeys.classes,
    queryFn: listClasses,
    enabled: viewerRole === 'ADMIN',
    retry: false,
  })

  const [tab, setTab] = useState<ProfileTab>('overview')
  const [editOpen, setEditOpen] = useState(false)
  const [moveOpen, setMoveOpen] = useState(false)
  const [issuedPassword, setIssuedPassword] = useState<string | null>(null)
  const [copied, setCopied] = useState(false)

  const backTo =
    viewerRole === 'ADMIN'
      ? '/admin/students'
      : viewerRole === 'HOD'
        ? '/hod/students'
        : '/mentor/students'

  if (profileQuery.isPending) {
    return (
      <section aria-labelledby="student-profile-title" className="space-y-5">
        <PageHeader title="Student profile" titleId="student-profile-title" />
        <LoadingState label="Loading student profile…" />
      </section>
    )
  }

  if (profileQuery.isError) {
    return (
      <section aria-labelledby="student-profile-title" className="space-y-5">
        <PageHeader
          title="Student profile"
          titleId="student-profile-title"
          actions={
            <Button variant="outline" asChild>
              <Link to={backTo}>Back to students</Link>
            </Button>
          }
        />
        <ErrorState message={errorMessage(profileQuery.error)} onRetry={() => void profileQuery.refetch()} />
      </section>
    )
  }

  const profile = profileQuery.data
  const classes = classesQuery.data ?? []
  const current = profile.currentEnrollment

  async function handleToggleActive() {
    const nextActive = !profile.active
    await runAction(
      `toggle-${profile.id}`,
      async () => {
        await setStudentActive(profile.id, nextActive)
        await invalidateStudents(queryClient)
      },
      {
        title: nextActive ? 'Student activated' : 'Student deactivated',
        message: nextActive
          ? `${profile.fullName} can sign in again.`
          : `${profile.fullName} was deactivated and signed out of active sessions.`,
      },
      'Could not update student status',
    )
  }

  async function handleResetPassword() {
    await runAction(
      `reset-${profile.id}`,
      async () => {
        const res = await resetStudentPassword(profile.id)
        setIssuedPassword(res.temporaryPassword)
        setCopied(false)
        await invalidateStudents(queryClient)
      },
      {
        title: 'Temporary password issued',
        message: `Any active sessions for ${profile.username} have been signed out.`,
      },
      'Could not reset password',
    )
  }

  async function handleCopy() {
    if (!issuedPassword) return
    try {
      await navigator.clipboard.writeText(issuedPassword)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <section aria-labelledby="student-profile-title" className="space-y-5">
      <PageHeader
        title={profile.fullName}
        titleId="student-profile-title"
        description={`Admission ${profile.admissionNumber} · Username ${profile.username}${
          current ? ` · Roll ${current.rollNumber}` : ''
        }`}
        actions={
          <>
            <Button variant="outline" size="sm" asChild>
              <Link to={backTo}>Back to students</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="summary">Summary report</Link>
            </Button>
            {profile.canEdit ? (
              <>
                <Button type="button" variant="outline" size="sm" onClick={() => setEditOpen(true)}>
                  Edit details
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={!profile.active}
                  onClick={() => setMoveOpen(true)}
                >
                  Move class
                </Button>
                {profile.active ? (
                  <ConfirmButton
                    label="Deactivate"
                    confirmLabel="Confirm deactivate"
                    destructive
                    busy={busyKey === `toggle-${profile.id}`}
                    onConfirm={handleToggleActive}
                  />
                ) : (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    disabled={busyKey === `toggle-${profile.id}`}
                    onClick={() => void handleToggleActive()}
                  >
                    Activate
                  </Button>
                )}
                <ConfirmButton
                  label="Reset password"
                  confirmLabel="Confirm reset"
                  busy={busyKey === `reset-${profile.id}`}
                  onConfirm={handleResetPassword}
                />
              </>
            ) : null}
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
          title={`Temporary password for ${profile.username}`}
          onDismiss={() => setIssuedPassword(null)}
        >
          <p>Share this one-time password securely. The student must change it on next sign-in.</p>
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <code className="rounded border border-border bg-surface px-2.5 py-1 font-mono text-xs text-foreground">
              {issuedPassword}
            </code>
            <Button type="button" variant="outline" size="sm" onClick={() => void handleCopy()}>
              {copied ? 'Copied' : 'Copy password'}
            </Button>
          </div>
        </Notice>
      ) : null}

      <div className="rounded-2xl border border-border bg-surface shadow-surface p-5 shadow-surface">
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border pb-4">
          <div>
            <p className="text-xs font-medium text-muted-foreground">Current enrollment</p>
            <p className="mt-0.5 text-sm font-semibold text-foreground">
              {current ? current.classSectionName : 'No active enrollment'}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge active={profile.active} />
            <span className="rounded-md border border-border bg-secondary px-2 py-0.5 text-xs font-medium text-muted-foreground">
              {profile.canEdit ? 'Admin edit access' : 'Read-only record'}
            </span>
          </div>
        </div>
        <dl className="mt-4 grid gap-x-8 gap-y-3 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Department and branch</dt>
            <dd className="mt-0.5 text-sm text-foreground">
              {current ? `${dash(current.departmentCode)} · ${dash(current.branchCode)}` : '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Academic year and semester</dt>
            <dd className="mt-0.5 text-sm text-foreground">
              {current ? `${dash(current.academicYearName)} · Sem ${current.semesterNumber ?? '—'}` : '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Batch</dt>
            <dd className="mt-0.5 text-sm text-foreground">{current ? dash(current.batchName) : '—'}</dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Roll number</dt>
            <dd className="mt-0.5 text-sm tabular-nums text-foreground">
              {current ? current.rollNumber : '—'}
            </dd>
          </div>
        </dl>
      </div>

      <div role="tablist" aria-label="Student profile sections" className="flex flex-wrap gap-1 border-b border-border">
        {TABS.map((item) => {
          const active = tab === item.id
          return (
            <button
              key={item.id}
              type="button"
              role="tab"
              id={`tab-${item.id}`}
              aria-selected={active}
              aria-controls={`panel-${item.id}`}
              onClick={() => setTab(item.id)}
              className={cn(
                'border-b-2 px-3 py-2 text-sm font-medium transition-colors',
                active
                  ? 'border-primary-dark text-navy'
                  : 'border-transparent text-muted-foreground hover:text-foreground',
              )}
            >
              {item.label}
            </button>
          )
        })}
      </div>

      <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className="space-y-4">
        {tab === 'overview' ? (
          <div className="grid gap-4 lg:grid-cols-2">
            <div className="rounded-2xl border border-border bg-surface shadow-surface p-5">
              <h2 className="text-sm font-semibold text-foreground">Account and identity</h2>
              <dl className="mt-3 space-y-2.5 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Admission number</dt>
                  <dd className="font-medium tabular-nums text-foreground">{profile.admissionNumber}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Username</dt>
                  <dd className="font-medium text-foreground">{profile.username}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Password status</dt>
                  <dd className="text-foreground">
                    {profile.mustChangePassword ? 'Temporary password pending' : 'Active password set'}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Record created</dt>
                  <dd className="tabular-nums text-foreground">{formatDateTime(profile.createdAt)}</dd>
                </div>
              </dl>
            </div>

            <div className="rounded-2xl border border-border bg-surface shadow-surface p-5">
              <h2 className="text-sm font-semibold text-foreground">Primary contact</h2>
              <dl className="mt-3 space-y-2.5 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Email</dt>
                  <dd className="text-foreground">{dash(profile.email)}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Phone</dt>
                  <dd className="tabular-nums text-foreground">{dash(profile.phone)}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Primary guardian</dt>
                  <dd className="text-foreground">
                    {profile.guardians[0]
                      ? `${profile.guardians[0].name} (${profile.guardians[0].relationship})`
                      : '—'}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-muted-foreground">Total enrollment periods</dt>
                  <dd className="tabular-nums text-foreground">{profile.enrollments.length}</dd>
                </div>
              </dl>
            </div>
          </div>
        ) : null}

        {tab === 'personal' ? (
          <div className="space-y-4">
            <div className="rounded-2xl border border-border bg-surface shadow-surface p-5">
              <h2 className="text-sm font-semibold text-foreground">Personal details</h2>
              <dl className="mt-4 grid gap-x-8 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">
                <div>
                  <dt className="text-xs font-medium text-muted-foreground">Date of birth</dt>
                  <dd className="mt-1 text-sm tabular-nums text-foreground">
                    {formatDateOnly(profile.dateOfBirth)}
                  </dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-muted-foreground">Gender</dt>
                  <dd className="mt-1 text-sm text-foreground">{dash(profile.gender)}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-muted-foreground">Phone</dt>
                  <dd className="mt-1 text-sm tabular-nums text-foreground">{dash(profile.phone)}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-muted-foreground">Email</dt>
                  <dd className="mt-1 text-sm text-foreground">{dash(profile.email)}</dd>
                </div>
                <div className="sm:col-span-2">
                  <dt className="text-xs font-medium text-muted-foreground">Address</dt>
                  <dd className="mt-1 text-sm text-foreground">{dash(profile.address)}</dd>
                </div>
              </dl>
            </div>

            <div className="space-y-2">
              <h2 className="text-sm font-semibold text-foreground">Guardians</h2>
              {profile.guardians.length === 0 ? (
                <EmptyState
                  title="No guardian details recorded"
                  description="An administrator can add guardian contact information from Edit details."
                />
              ) : (
                <DataTable label="Student guardians">
                  <TableHead>
                    <Th>Name</Th>
                    <Th>Relationship</Th>
                    <Th>Phone</Th>
                    <Th>Email</Th>
                  </TableHead>
                  <TableBody>
                    {profile.guardians.map((guardian) => (
                      <tr key={guardian.id}>
                        <Td className="font-medium">{guardian.name}</Td>
                        <Td>{guardian.relationship}</Td>
                        <Td className="tabular-nums">{dash(guardian.phone)}</Td>
                        <Td>{dash(guardian.email)}</Td>
                      </tr>
                    ))}
                  </TableBody>
                </DataTable>
              )}
            </div>
          </div>
        ) : null}

        {tab === 'enrollments' ? (
          profile.enrollments.length === 0 ? (
            <EmptyState title="No enrollment history" description="No class enrollments are recorded." />
          ) : (
            <DataTable label="Enrollment history">
              <TableHead>
                <Th>Class</Th>
                <Th>Academic period</Th>
                <Th>Roll No</Th>
                <Th>Started</Th>
                <Th>Ended</Th>
                <Th>Transition reason</Th>
              </TableHead>
              <TableBody>
                {profile.enrollments.map((entry) => (
                  <tr key={entry.id}>
                    <Td className="font-medium">{entry.classSectionName}</Td>
                    <Td>
                      {dash(entry.academicYearName)} · Sem {entry.semesterNumber ?? '—'}
                    </Td>
                    <Td className="tabular-nums">{entry.rollNumber}</Td>
                    <Td className="tabular-nums">{formatDateTime(entry.startedAt)}</Td>
                    <Td className="tabular-nums">
                      {entry.endedAt ? formatDateTime(entry.endedAt) : 'Active'}
                    </Td>
                    <Td>{entry.endReason ?? '—'}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )
        ) : null}

        {tab === 'attendance' ? (
          <AttendanceSummaryPanel viewerRole={viewerRole} studentId={profile.id} />
        ) : null}

        {tab === 'academics' ? (
          <StudentAcademicsPanel viewerRole={viewerRole} studentId={profile.id} />
        ) : null}

        {tab === 'development' ? (
          <StudentDevelopmentPanel viewerRole={viewerRole} studentId={profile.id} />
        ) : null}

        {tab === 'mentoring' ? (
          <StudentMentoringPanel viewerRole={viewerRole} studentId={profile.id} />
        ) : null}
      </div>

      {editOpen ? (
        <StudentFormModal
          mode="edit"
          initialStudent={profile}
          classes={classes}
          onClose={() => setEditOpen(false)}
          onUpdated={() => {
            setBanner({
              tone: 'success',
              title: 'Student profile updated',
              message: `Saved changes for ${profile.fullName}.`,
            })
          }}
        />
      ) : null}

      {moveOpen ? (
        <TransitionEnrollmentModal
          student={{
            id: profile.id,
            fullName: profile.fullName,
            admissionNumber: profile.admissionNumber,
            currentClassSectionId: current?.classSectionId,
            currentClassName: current?.classSectionName,
            currentRollNumber: current?.rollNumber,
          }}
          classes={classes}
          onClose={() => setMoveOpen(false)}
          onTransitioned={(updated) => {
            setBanner({
              tone: 'success',
              title: 'Enrollment updated',
              message: `${updated.fullName} moved to ${updated.currentEnrollment?.classSectionName ?? 'the target class'}.`,
            })
          }}
        />
      ) : null}
    </section>
  )
}
