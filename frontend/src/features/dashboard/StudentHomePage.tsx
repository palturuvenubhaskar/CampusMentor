import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getStudentSelfProfile, studentQueryKeys } from '@/features/students/studentsApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import { dash, formatDateOnly, formatDateTime } from '@/lib/format'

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
    <section aria-labelledby="student-account-title" className="space-y-5">
      <PageHeader
        title={profile.fullName}
        titleId="student-account-title"
        description={`Admission ${profile.admissionNumber} · Username ${profile.username} · Read-only profile`}
        actions={
          <>
            <StatusBadge active={profile.active} />
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/attendance">View my attendance</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/leave">Leave requests</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/academics">My academics</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/mentoring">Mentoring</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/development">Development</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/summary">Summary report</Link>
            </Button>
          </>
        }
      />

      <div className="rounded-xl border border-border bg-surface p-5 shadow-surface">
        <h2 className="text-sm font-semibold text-foreground">Current class placement</h2>
        <dl className="mt-3 grid gap-x-8 gap-y-3 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Class</dt>
            <dd className="mt-0.5 text-sm font-medium text-foreground">
              {current ? current.classSectionName : 'Not enrolled'}
            </dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Roll number</dt>
            <dd className="mt-0.5 text-sm tabular-nums text-foreground">
              {current ? current.rollNumber : '—'}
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
        </dl>
      </div>

      <div className="rounded-xl border border-border bg-surface p-5">
        <h2 className="text-sm font-semibold text-foreground">Personal details on file</h2>
        <dl className="mt-3 grid gap-x-8 gap-y-3 sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Date of birth</dt>
            <dd className="mt-0.5 text-sm tabular-nums text-foreground">{formatDateOnly(profile.dateOfBirth)}</dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Gender</dt>
            <dd className="mt-0.5 text-sm text-foreground">{dash(profile.gender)}</dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Phone</dt>
            <dd className="mt-0.5 text-sm tabular-nums text-foreground">{dash(profile.phone)}</dd>
          </div>
          <div>
            <dt className="text-xs font-medium text-muted-foreground">Email</dt>
            <dd className="mt-0.5 text-sm text-foreground">{dash(profile.email)}</dd>
          </div>
          <div className="sm:col-span-2">
            <dt className="text-xs font-medium text-muted-foreground">Address</dt>
            <dd className="mt-0.5 text-sm text-foreground">{dash(profile.address)}</dd>
          </div>
        </dl>
      </div>

      {profile.enrollments.length > 0 ? (
        <div className="space-y-2">
          <h2 className="text-sm font-semibold text-foreground">Enrollment history</h2>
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
        </div>
      ) : null}

      <Notice tone="info" title="Read-only record">
        Student profile details are managed by the college office. Contact your administrator if any
        official record needs correction. Attendance, leave requests, verified academics, shared
        mentoring plans, published development records, and printable/exportable academic summaries
        are available in your workspace.
      </Notice>
    </section>
  )
}
