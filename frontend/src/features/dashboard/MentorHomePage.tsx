import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { CalendarCheck, ClipboardList, TrendingDown, Users } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { HelpTip } from '@/components/ui/help-tip'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatCard } from '@/components/ui/stat-card'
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

  const belowThreshold = dashboard.lowAttendanceStudents.length > 0

  return (
    <section aria-labelledby="mentor-class-title" className="space-y-6">
      <PageHeader
        title={classSection.name}
        titleId="mentor-class-title"
        description="Daily mentor workspace for your active assigned class."
        actions={
          <>
            <StatusBadge active={classSection.active} />
            <HelpTip
              title="Official attendance calculation"
              label="How official attendance and codes work"
            >
              <p>
                Official percentage = <strong className="text-foreground">P / (P + A)</strong>{' '}
                (threshold {dashboard.thresholdPercent}%).
              </p>
              <p>
                <strong className="text-foreground">Approved Leave (L)</strong>,{' '}
                <strong className="text-foreground">Holiday (H)</strong>, and{' '}
                <strong className="text-foreground">Not Marked (-)</strong> are excluded from the
                denominator and tracked separately.
              </p>
            </HelpTip>
            <Button size="sm" asChild>
              <Link to="/mentor/attendance">Open Attendance Register</Link>
            </Button>
          </>
        }
      />

      <div className="grid grid-cols-2 gap-3 xl:grid-cols-4">
        <StatCard
          icon={CalendarCheck}
          tone="primary"
          label={`Today (${formatDateOnly(dashboard.todayDate)})`}
          value={`${dashboard.todayMarkedCount} / ${dashboard.studentCount}`}
          hint={`Marked · P ${dashboard.todayPresentCount} · A ${dashboard.todayAbsentCount} · L ${dashboard.todayLeaveCount} · H ${dashboard.todayHolidayCount} · - ${dashboard.todayNotMarkedCount}`}
        />
        <StatCard
          icon={Users}
          tone={
            dashboard.averageAttendancePercent !== null &&
            dashboard.averageAttendancePercent < dashboard.thresholdPercent
              ? 'danger'
              : 'success'
          }
          label="Class average attendance"
          value={
            dashboard.averageAttendancePercent === null
              ? 'Not marked'
              : `${dashboard.averageAttendancePercent.toFixed(1)}%`
          }
          hint={`Policy threshold ${dashboard.thresholdPercent}% · official P / (P + A)`}
        />
        <StatCard
          icon={TrendingDown}
          tone={belowThreshold ? 'danger' : 'success'}
          label="Below threshold"
          value={dashboard.lowAttendanceStudents.length}
          hint={`Students under ${dashboard.thresholdPercent}% official attendance`}
        />
        <StatCard
          icon={ClipboardList}
          tone="primary"
          label="Leave and follow-ups"
          value={`${dashboard.pendingLeaveCount} · ${dashboard.upcomingFollowUpCount}`}
          hint={
            <>
              <Link to="/mentor/leave" className="font-semibold text-primary-dark hover:underline">
                Review leave
              </Link>{' '}
              ·{' '}
              <Link to="/mentor/mentoring" className="font-semibold text-primary-dark hover:underline">
                Mentoring follow-ups
              </Link>
            </>
          }
        />
      </div>

      <div className="grid gap-4 xl:grid-cols-[minmax(0,1.55fr)_minmax(0,1fr)]">
        <section aria-labelledby="low-attendance-heading" className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 id="low-attendance-heading" className="font-display text-lg font-semibold tracking-tight text-foreground">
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
                <Th numeric>Present</Th>
                <Th numeric>Absent</Th>
                <Th numeric>Leave (L)</Th>
                <Th numeric>Official %</Th>
                <Th>Action</Th>
              </TableHead>
              <TableBody>
                {dashboard.lowAttendanceStudents.map((student) => (
                  <tr key={student.studentId}>
                    <Td className="font-mono text-xs">{student.rollNumber}</Td>
                    <Td>
                      <Link
                        to={`/mentor/students/${student.studentId}`}
                        className="font-semibold text-foreground hover:text-primary-dark"
                      >
                        {student.fullName}
                      </Link>
                      <p className="text-xs text-muted-foreground">{student.admissionNumber}</p>
                    </Td>
                    <Td numeric>{student.presentCount}</Td>
                    <Td numeric>{student.absentCount}</Td>
                    <Td numeric>{student.approvedLeaveCount}</Td>
                    <Td numeric>
                      <span className={cn('font-semibold', student.officialPercentage < dashboard.thresholdPercent && 'text-destructive')}>
                        {student.officialPercentage.toFixed(1)}%
                      </span>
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

        <div className="space-y-4">
          <div className="rounded-2xl border border-border bg-surface p-5 shadow-surface">
            <div className="flex items-center justify-between gap-2">
              <h2 className="font-display text-base font-semibold tracking-tight text-foreground">
                Class details
              </h2>
              <span className="rounded-full bg-primary-soft px-2.5 py-1 text-xs font-medium text-primary-dark">
                Active context
              </span>
            </div>
            <dl className="mt-4 grid gap-x-6 gap-y-3.5 sm:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
              {details.map((item) => (
                <div key={item.label} className="min-w-0">
                  <dt className="text-xs font-medium text-muted-foreground">{item.label}</dt>
                  <dd className="mt-1 break-words text-sm font-medium text-foreground">{item.value}</dd>
                </div>
              ))}
            </dl>
          </div>

          <div className="rounded-2xl border border-border bg-surface p-5 shadow-surface">
            <h2 className="font-display text-base font-semibold tracking-tight text-foreground">
              Quick actions
            </h2>
            <div className="mt-3 grid gap-2 sm:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
              <Button variant="outline" size="sm" className="justify-start" asChild>
                <Link to="/mentor/students">View students</Link>
              </Button>
              <Button variant="outline" size="sm" className="justify-start" asChild>
                <Link to="/mentor/academics">Enter marks</Link>
              </Button>
              <Button variant="outline" size="sm" className="justify-start" asChild>
                <Link to="/mentor/mentoring">Mentoring</Link>
              </Button>
              <Button variant="outline" size="sm" className="justify-start" asChild>
                <Link to="/mentor/reports">Reports</Link>
              </Button>
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}
