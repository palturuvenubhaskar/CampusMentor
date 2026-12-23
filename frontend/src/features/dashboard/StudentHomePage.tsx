import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { BookOpen, ClipboardList, MessageSquare, UserRound } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { HelpTip } from '@/components/ui/help-tip'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatCard } from '@/components/ui/stat-card'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getStudentSelfProfile, studentQueryKeys } from '@/features/students/studentsApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import { dash, formatDateOnly, formatDateTime, nameInitials } from '@/lib/format'

export function StudentHomePage() {
  const query = useQuery({
    queryKey: studentQueryKeys.selfProfile,
    queryFn: getStudentSelfProfile,
    retry: false,
  })

  if (query.isPending) {
    return (
      <section aria-labelledby="student-account-title" className="space-y-5">
        <PageHeader title="My profile" titleId="student-account-title" />
        <LoadingState label="Loading your profile…" />
      </section>
    )
  }

  if (query.isError) {
    const missingProfile = query.error instanceof ApiError && query.error.status === 404
    return (
      <section aria-labelledby="student-account-title" className="space-y-5">
        <PageHeader title="My profile" titleId="student-account-title" />
        {missingProfile ? (
          <EmptyState
            title="Student profile not linked"
            description="Your account does not have a linked student record yet. Contact your administrator."
          />
        ) : (
          <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
        )}
      </section>
    )
  }

  const profile = query.data
  const current = profile.currentEnrollment

  return (
    <section aria-labelledby="student-account-title" className="space-y-6">
      <PageHeader
        title="My profile"
        titleId="student-account-title"
        description="Your official student record."
        actions={
          <>
            <StatusBadge active={profile.active} />
            <HelpTip title="Read-only record" label="About your read-only student record">
              <p>
                Student profile details are managed by the college office. Contact your
                administrator if any official record needs correction.
              </p>
              <p>
                Attendance, leave requests, verified academics, shared mentoring plans, published
                development records, and summary reports are available in your workspace.
              </p>
            </HelpTip>
          </>
        }
      />

      <div className="rounded-2xl border border-border bg-surface p-4 shadow-surface sm:p-5">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="flex min-w-0 items-center gap-3.5">
            <span
              aria-hidden="true"
              className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-primary-soft text-sm font-semibold text-primary-dark"
            >
              {nameInitials(profile.fullName)}
            </span>
            <div className="min-w-0">
              <h2 className="font-display text-xl font-semibold tracking-tight text-foreground">
                {profile.fullName}
              </h2>
              <p className="mt-0.5 text-sm text-muted-foreground">
                Admission {profile.admissionNumber} · Username {profile.username}
              </p>
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" asChild>
              <Link to="/student/attendance">View my attendance</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/summary">Summary report</Link>
            </Button>
          </div>
        </div>

        <dl className="mt-5 grid gap-x-8 gap-y-4 border-t border-border pt-5 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Current class</dt>
            <dd className="mt-1 text-sm font-semibold text-foreground">
              {current ? current.classSectionName : 'Not enrolled'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Roll number</dt>
            <dd className="mt-1 text-sm font-medium tabular-nums text-foreground">
              {current ? current.rollNumber : '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Academic year and semester</dt>
            <dd className="mt-1 text-sm font-medium text-foreground">
              {current ? `${dash(current.academicYearName)} · Sem ${current.semesterNumber ?? '—'}` : '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Batch</dt>
            <dd className="mt-1 text-sm font-medium text-foreground">{current ? dash(current.batchName) : '—'}</dd>
          </div>
        </dl>
      </div>

      <div className="grid grid-cols-2 gap-3 xl:grid-cols-4">
        <Link
          to="/student/attendance"
          className="block rounded-2xl transition-shadow hover:shadow-raised"
        >
          <StatCard label="Attendance" value="Monthly register" hint="View your daily P/A/L/H record" icon={ClipboardList} tone="primary" />
        </Link>
        <Link
          to="/student/leave"
          className="block rounded-2xl transition-shadow hover:shadow-raised"
        >
          <StatCard label="Leave requests" value="Apply and track" hint="Submit dates and follow review status" icon={UserRound} tone="primary" />
        </Link>
        <Link
          to="/student/academics"
          className="block rounded-2xl transition-shadow hover:shadow-raised"
        >
          <StatCard label="Academics" value="Marks and results" hint="View verified semester performance" icon={BookOpen} tone="primary" />
        </Link>
        <Link
          to="/student/mentoring"
          className="block rounded-2xl transition-shadow hover:shadow-raised"
        >
          <StatCard label="Mentoring" value="Sessions and plans" hint="See shared action plans and follow-ups" icon={MessageSquare} tone="primary" />
        </Link>
      </div>

      <div className="rounded-2xl border border-border bg-surface p-5 shadow-surface">
        <h2 className="font-display text-base font-semibold tracking-tight text-foreground">
          Personal details on file
        </h2>
        <dl className="mt-4 grid grid-cols-2 gap-x-6 gap-y-4 sm:gap-x-8 lg:grid-cols-4">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Date of birth</dt>
            <dd className="mt-1 text-sm tabular-nums text-foreground">{formatDateOnly(profile.dateOfBirth)}</dd>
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
            <dd className="mt-1 truncate text-sm text-foreground">{dash(profile.email)}</dd>
          </div>
          <div className="col-span-2 lg:col-span-4">
            <dt className="text-xs font-medium text-muted-foreground">Address</dt>
            <dd className="mt-1 text-sm text-foreground">{dash(profile.address)}</dd>
          </div>
        </dl>
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">
          Enrollment history
        </h2>
        {profile.enrollments.length > 0 ? (
          <DataTable label="My enrollment history">
            <TableHead>
              <Th>Class</Th>
              <Th>Academic period</Th>
              <Th>Roll No</Th>
              <Th>Started</Th>
              <Th>Ended</Th>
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
                  <Td className="tabular-nums">{entry.endedAt ? formatDateTime(entry.endedAt) : 'Active'}</Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        ) : (
          <p className="rounded-2xl border border-dashed border-border bg-surface px-4 py-6 text-center text-sm text-muted-foreground">
            No enrollment records yet.
          </p>
        )}
      </div>
    </section>
  )
}
