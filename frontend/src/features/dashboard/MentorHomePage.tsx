import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { attendanceQueryKeys, getMentorDashboard } from '@/features/attendance/attendanceApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import { dash, formatDateOnly, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

export function MentorHomePage() {
  const query = useQuery({
    queryKey: attendanceQueryKeys.mentorDashboard,
    queryFn: getMentorDashboard,
    retry: false,
  })

  if (query.isPending) {
    return (
      <section className="space-y-5">
        <PageHeader title="My class" />
        <LoadingState label="Loading class workspace…" />
      </section>
    )
  }

  if (query.isError) {
    const unassigned = query.error instanceof ApiError && query.error.status === 403
    return (
      <section className="space-y-5">
        <PageHeader title="My class" />
        {unassigned ? (
          <EmptyState
            title="No class assigned"
            description="Your Class Mentor account is not currently assigned to a class. Contact an administrator to assign one."
          />
        ) : (
          <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
        )}
      </section>
    )
  }

  const dashboard = query.data
  const classSection = dashboard.classSection

  const details: { label: string; value: string }[] = [
    {
      label: 'Department and branch',
      value: `${dash(classSection.departmentName)} · ${dash(classSection.branchName)}`,
    },
    {
      label: 'Year and section',
      value: `Year ${classSection.yearOfStudy} · Section ${dash(classSection.sectionName)}`,
    },
    {
      label: 'Academic year and semester',
      value: `${dash(classSection.academicYearName)} · Semester ${classSection.semesterNumber}`,
    },
    { label: 'Batch', value: dash(classSection.batchName) },
    { label: 'Active students', value: String(dashboard.studentCount) },
    { label: 'Mentor assigned since', value: formatDateTime(classSection.mentorAssignedAt) },
  ]

  return (
    <section aria-labelledby="mentor-class-title" className="space-y-5">
      <PageHeader
        title={classSection.name}
        titleId="mentor-class-title"
        description="Daily mentor workspace for your active assigned class."
        actions={
          <>
            <StatusBadge active={classSection.active} />
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/leave">
                Leave requests{dashboard.pendingLeaveCount > 0 ? ` (${dashboard.pendingLeaveCount})` : ''}
              </Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/academics">Enter marks</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/mentoring">Mentoring</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/reports">Reports</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/students">View students</Link>
            </Button>
            <Button size="sm" asChild>
              <Link to="/mentor/attendance">Open Attendance Register</Link>
            </Button>
          </>
        }
      />

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-xl border border-border bg-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">
            Today ({formatDateOnly(dashboard.todayDate)})
          </p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {dashboard.todayMarkedCount} / {dashboard.studentCount} marked
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            P {dashboard.todayPresentCount} · A {dashboard.todayAbsentCount} · L{' '}
            {dashboard.todayLeaveCount} · H {dashboard.todayHolidayCount} · -{' '}
            {dashboard.todayNotMarkedCount}
          </p>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Class average attendance</p>
          <p
            className={cn(
              'mt-1 text-xl font-semibold tabular-nums',
              dashboard.averageAttendancePercent !== null &&
                dashboard.averageAttendancePercent < dashboard.thresholdPercent
                ? 'text-destructive'
                : 'text-navy',
            )}
          >
            {dashboard.averageAttendancePercent === null
              ? 'Not marked'
              : `${dashboard.averageAttendancePercent.toFixed(1)}%`}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            Policy threshold {dashboard.thresholdPercent}% · P / (P + A)
          </p>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Below threshold</p>
          <p
            className={cn(
              'mt-1 text-xl font-semibold tabular-nums',
              dashboard.lowAttendanceStudents.length > 0 ? 'text-destructive' : 'text-success',
            )}
          >
            {dashboard.lowAttendanceStudents.length}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            Students under {dashboard.thresholdPercent}% official attendance
          </p>
        </div>

        <div className="rounded-xl border border-border bg-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Leave &amp; follow-ups</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {dashboard.pendingLeaveCount} leave · {dashboard.upcomingFollowUpCount} follow-ups
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            <Link to="/mentor/leave" className="font-medium text-primary hover:underline">
              Review leave
            </Link>{' '}
            ·{' '}
            <Link to="/mentor/mentoring" className="font-medium text-primary hover:underline">
              Mentoring follow-ups
            </Link>
          </p>
        </div>
      </div>

      <dl className="grid gap-x-8 gap-y-4 rounded-xl border border-border bg-surface p-5 sm:grid-cols-2 lg:grid-cols-3">
        {details.map((item) => (
          <div key={item.label}>
            <dt className="text-xs font-medium text-muted-foreground">{item.label}</dt>
            <dd className="mt-1 text-sm font-medium text-foreground">{item.value}</dd>
          </div>
        ))}
      </dl>

      <section aria-labelledby="low-attendance-heading" className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 id="low-attendance-heading" className="text-base font-semibold text-foreground">
            Students below {dashboard.thresholdPercent}% attendance
          </h2>
          <Button variant="outline" size="sm" asChild>
            <Link to="/mentor/attendance">Mark or review register</Link>
          </Button>
        </div>

        {dashboard.lowAttendanceStudents.length === 0 ? (
          <EmptyState
            title="No low-attendance alerts"
            description={`No marked students in ${classSection.name} are below ${dashboard.thresholdPercent}% official attendance.`}
          />
        ) : (
          <DataTable label="Low attendance watchlist">
            <TableHead>
              <Th>Roll number</Th>
              <Th>Student</Th>
              <Th>Present</Th>
              <Th>Absent</Th>
              <Th>Leave (L)</Th>
              <Th>Official %</Th>
              <Th>Action</Th>
            </TableHead>
            <TableBody>
              {dashboard.lowAttendanceStudents.map((student) => (
                <tr key={student.studentId}>
                  <Td className="font-mono text-xs">{student.rollNumber}</Td>
                  <Td>
                    <Link
                      to={`/mentor/students/${student.studentId}`}
                      className="font-medium text-primary hover:underline"
                    >
                      {student.fullName}
                    </Link>
                    <p className="text-xs text-muted-foreground">{student.admissionNumber}</p>
                  </Td>
                  <Td className="tabular-nums">{student.presentCount}</Td>
                  <Td className="tabular-nums">{student.absentCount}</Td>
                  <Td className="tabular-nums">{student.approvedLeaveCount}</Td>
                  <Td className="tabular-nums font-semibold text-destructive">
                    {student.officialPercentage.toFixed(1)}%
                  </Td>
                  <Td>
                    <Button variant="outline" size="sm" asChild>
                      <Link to={`/mentor/students/${student.studentId}`}>Open profile</Link>
                    </Button>
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </section>

      <Notice tone="info" title="Official attendance calculation">
        Approved Leave (L), Holiday (H), and Not Marked days are excluded from the denominator
        P / (P + A), with leave counts tracked separately.
      </Notice>
    </section>
  )
}
