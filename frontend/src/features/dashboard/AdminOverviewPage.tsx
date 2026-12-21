import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Building2, GraduationCap, ShieldCheck, UserRound } from 'lucide-react'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { ErrorState, LoadingState } from '@/components/ui/state'
import { StatCard } from '@/components/ui/stat-card'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  getPilotMetrics,
  listAcademicYears,
  listBatches,
  listBranches,
  listClasses,
  listDepartments,
  listSections,
  listSemesters,
  listSubjects,
  listUsers,
} from '@/features/admin/adminApi'
import { listAdminStudents, studentQueryKeys } from '@/features/students/studentsApi'
import { errorMessage } from '@/lib/api/client'
import { formatDateTime } from '@/lib/format'

function summarizeNames(names: string[]): string {
  if (names.length <= 3) {
    return names.join(', ')
  }
  return `${names.slice(0, 3).join(', ')} and ${names.length - 3} more`
}

function plural(count: number, singular: string, pluralLabel = `${singular}s`): string {
  return `${count} ${count === 1 ? singular : pluralLabel}`
}

export function AdminOverviewPage() {
  const departmentsQuery = useQuery({ queryKey: adminQueryKeys.departments, queryFn: listDepartments })
  const usersQuery = useQuery({ queryKey: adminQueryKeys.users, queryFn: listUsers })
  const yearsQuery = useQuery({ queryKey: adminQueryKeys.academicYears, queryFn: listAcademicYears })
  const semestersQuery = useQuery({ queryKey: adminQueryKeys.semesters, queryFn: listSemesters })
  const branchesQuery = useQuery({ queryKey: adminQueryKeys.branches, queryFn: listBranches })
  const sectionsQuery = useQuery({ queryKey: adminQueryKeys.sections, queryFn: listSections })
  const batchesQuery = useQuery({ queryKey: adminQueryKeys.batches, queryFn: listBatches })
  const subjectsQuery = useQuery({ queryKey: adminQueryKeys.subjects, queryFn: listSubjects })
  const classesQuery = useQuery({ queryKey: adminQueryKeys.classes, queryFn: listClasses })
  const studentsQuery = useQuery({ queryKey: studentQueryKeys.adminList, queryFn: listAdminStudents })
  const pilotMetricsQuery = useQuery({ queryKey: adminQueryKeys.pilotMetrics, queryFn: getPilotMetrics })

  const queries = [
    departmentsQuery,
    usersQuery,
    yearsQuery,
    semestersQuery,
    branchesQuery,
    sectionsQuery,
    batchesQuery,
    subjectsQuery,
    classesQuery,
    studentsQuery,
    pilotMetricsQuery,
  ]

  if (queries.some((query) => query.isPending)) {
    return (
      <section aria-labelledby="admin-overview-title" className="space-y-5">
        <PageHeader title="Admin overview" titleId="admin-overview-title" description="Set up the institution and keep role assignments current." />
        <LoadingState label="Loading institution setup status…" />
      </section>
    )
  }

  const failed = queries.find((query) => query.isError)
  if (failed) {
    return (
      <section aria-labelledby="admin-overview-title" className="space-y-5">
        <PageHeader title="Admin overview" titleId="admin-overview-title" description="Set up the institution and keep role assignments current." />
        <ErrorState message={errorMessage(failed.error)} onRetry={() => void failed.refetch()} />
      </section>
    )
  }

  const departments = departmentsQuery.data ?? []
  const users = usersQuery.data ?? []
  const years = yearsQuery.data ?? []
  const semesters = semestersQuery.data ?? []
  const branches = branchesQuery.data ?? []
  const sections = sectionsQuery.data ?? []
  const batches = batchesQuery.data ?? []
  const subjects = subjectsQuery.data ?? []
  const classes = classesQuery.data ?? []
  const students = studentsQuery.data ?? []

  const activeDepartments = departments.filter((department) => department.active)
  const activeYears = years.filter((year) => year.active)
  const activeSemesters = semesters.filter((semester) => semester.active)
  const activeBranches = branches.filter((branch) => branch.active)
  const activeSections = sections.filter((section) => section.active)
  const activeBatches = batches.filter((batch) => batch.active)
  const activeSubjects = subjects.filter((subject) => subject.active)
  const activeClasses = classes.filter((classSection) => classSection.active)
  const activeStudents = students.filter((student) => student.active)
  const activeFaculty = users.filter(
    (user) => user.active && (user.role === 'HOD' || user.role === 'CLASS_MENTOR'),
  )
  const pendingTemporaryPasswords = users.filter((user) => user.active && user.mustChangePassword)
  const departmentsWithHod = activeDepartments.filter((department) => department.hodUserId)
  const departmentsWithoutHod = activeDepartments.filter((department) => !department.hodUserId)
  const classesWithMentor = activeClasses.filter((classSection) => classSection.mentorUserId)
  const classesWithoutMentor = activeClasses.filter((classSection) => !classSection.mentorUserId)

  const attention: { text: string; to: string; linkLabel: string }[] = []
  if (activeDepartments.length === 0) {
    attention.push({
      text: 'Create the first active department to begin setup.',
      to: '/admin/departments',
      linkLabel: 'Go to departments',
    })
  } else if (departmentsWithoutHod.length > 0) {
    attention.push({
      text: `${plural(departmentsWithoutHod.length, 'active department')} without a HOD: ${summarizeNames(
        departmentsWithoutHod.map((department) => department.name),
      )}.`,
      to: '/admin/departments',
      linkLabel: 'Assign HODs',
    })
  }
  if (activeFaculty.length === 0) {
    attention.push({
      text: 'No active HOD or faculty accounts exist yet.',
      to: '/admin/users',
      linkLabel: 'Add users',
    })
  }
  if (pendingTemporaryPasswords.length > 0) {
    attention.push({
      text: `${plural(pendingTemporaryPasswords.length, 'active account')} still using a temporary password: ${summarizeNames(
        pendingTemporaryPasswords.map((user) => user.fullName),
      )}.`,
      to: '/admin/users',
      linkLabel: 'Review users',
    })
  }
  if (classesWithoutMentor.length > 0) {
    attention.push({
      text: `${plural(classesWithoutMentor.length, 'active class', 'active classes')} without a Class Mentor: ${summarizeNames(
        classesWithoutMentor.map((classSection) => classSection.name),
      )}.`,
      to: '/admin/classes',
      linkLabel: 'Assign mentors',
    })
  }

  const setupRows: {
    area: string
    to: string
    linkLabel: string
    records: string
    ready: boolean
  }[] = [
    {
      area: 'Departments',
      to: '/admin/departments',
      linkLabel: 'Manage',
      records: `${activeDepartments.length} active of ${departments.length} total`,
      ready: activeDepartments.length > 0,
    },
    {
      area: 'HOD assignments',
      to: '/admin/departments',
      linkLabel: 'Assign',
      records:
        activeDepartments.length === 0
          ? 'No active departments yet'
          : `${departmentsWithHod.length} of ${activeDepartments.length} active departments have a HOD`,
      ready: activeDepartments.length > 0 && departmentsWithoutHod.length === 0,
    },
    {
      area: 'Faculty and HOD accounts',
      to: '/admin/users',
      linkLabel: 'Manage',
      records: `${activeFaculty.length} active`,
      ready: activeFaculty.length > 0,
    },
    {
      area: 'Academic years',
      to: '/admin/academic-years',
      linkLabel: 'Manage',
      records: `${activeYears.length} active of ${years.length} total`,
      ready: activeYears.length > 0,
    },
    {
      area: 'Semesters',
      to: '/admin/semesters',
      linkLabel: 'Manage',
      records: `${activeSemesters.length} active of ${semesters.length} total`,
      ready: activeSemesters.length > 0,
    },
    {
      area: 'Branches',
      to: '/admin/branches',
      linkLabel: 'Manage',
      records: `${activeBranches.length} active of ${branches.length} total`,
      ready: activeBranches.length > 0,
    },
    {
      area: 'Sections',
      to: '/admin/sections',
      linkLabel: 'Manage',
      records: `${activeSections.length} active of ${sections.length} total`,
      ready: activeSections.length > 0,
    },
    {
      area: 'Batches',
      to: '/admin/batches',
      linkLabel: 'Manage',
      records: `${activeBatches.length} active of ${batches.length} total`,
      ready: activeBatches.length > 0,
    },
    {
      area: 'Classes',
      to: '/admin/classes',
      linkLabel: 'Manage',
      records: `${activeClasses.length} active of ${classes.length} total`,
      ready: activeClasses.length > 0,
    },
    {
      area: 'Class mentor assignments',
      to: '/admin/classes',
      linkLabel: 'Assign',
      records:
        activeClasses.length === 0
          ? 'No active classes yet'
          : `${classesWithMentor.length} of ${activeClasses.length} active classes have a Class Mentor`,
      ready: activeClasses.length > 0 && classesWithoutMentor.length === 0,
    },
    {
      area: 'Subjects',
      to: '/admin/subjects',
      linkLabel: 'Manage',
      records: `${activeSubjects.length} active of ${subjects.length} total`,
      ready: activeSubjects.length > 0,
    },
    {
      area: 'Students',
      to: '/admin/students',
      linkLabel: 'Manage',
      records: `${activeStudents.length} active of ${students.length} total`,
      ready: activeStudents.length > 0,
    },
  ]

  return (
    <section aria-labelledby="admin-overview-title" className="space-y-5">
      <PageHeader
        title="Admin overview"
        titleId="admin-overview-title"
        description="Set up the institution and keep role assignments current. Counts come from live records."
      />

      <div className="grid grid-cols-2 gap-3 xl:grid-cols-4">
        <StatCard
          icon={Building2}
          tone="primary"
          label="Active departments"
          value={activeDepartments.length}
          hint={`${departmentsWithHod.length} of ${activeDepartments.length} have an assigned HOD`}
        />
        <StatCard
          icon={GraduationCap}
          tone="primary"
          label="Active classes"
          value={activeClasses.length}
          hint={`${classesWithMentor.length} of ${activeClasses.length} have a Class Mentor`}
        />
        <StatCard
          icon={UserRound}
          tone="primary"
          label="Active students"
          value={activeStudents.length}
          hint={`${activeStudents.length} of ${students.length} student records active`}
        />
        <StatCard
          icon={ShieldCheck}
          tone={attention.length === 0 ? 'success' : 'warning'}
          label="Setup items needing attention"
          value={attention.length}
          hint={
            attention.length === 0
              ? 'All active assignments and accounts are ready.'
              : 'Review the setup checklist below.'
          }
        />
      </div>

      {attention.length === 0 ? (
        <Notice tone="success" title="No setup gaps detected">
          Every active department has a HOD, every active class has a Class Mentor, and no active
          account is waiting to replace a temporary password.
        </Notice>
      ) : (
        <Notice tone="warning" title="Setup items need attention">
          <ul className="list-disc space-y-1 pl-4">
            {attention.map((item) => (
              <li key={item.text}>
                {item.text}{' '}
                <Link
                  to={item.to}
                  className="font-medium text-primary-dark underline-offset-4 hover:underline"
                >
                  {item.linkLabel}
                </Link>
              </li>
            ))}
          </ul>
        </Notice>
      )}

      <div className="space-y-3">
        <div>
          <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Setup status</h2>
          <p className="text-sm text-muted-foreground">
            Institution records in build order, with live completion counts.
          </p>
        </div>
        <DataTable label="Institution setup status">
          <TableHead>
            <Th>Setup area</Th>
            <Th>Current records</Th>
            <Th>Status</Th>
            <Th>Action</Th>
          </TableHead>
          <TableBody>
            {setupRows.map((row) => (
              <tr key={row.area}>
                <Td className="font-medium">{row.area}</Td>
                <Td className="text-muted-foreground">{row.records}</Td>
                <Td>
                  <StatusBadge active={row.ready} activeLabel="Ready" inactiveLabel="Not started" />
                </Td>
                <Td>
                  <Link
                    to={row.to}
                    className="font-medium text-primary-dark underline-offset-4 hover:underline"
                  >
                    {row.linkLabel}
                  </Link>
                </Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      </div>

      {pilotMetricsQuery.data ? (
        <div className="space-y-3">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <div>
              <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">
                Operational and pilot readiness measures
              </h2>
              <p className="text-sm text-muted-foreground">
                Measured from live records at {formatDateTime(pilotMetricsQuery.data.measuredAt)}
              </p>
            </div>
          </div>
          <DataTable label="Operational and pilot readiness measures">
            <TableHead>
              <Th>Measure</Th>
              <Th>Current value</Th>
              <Th>Scope & notes</Th>
            </TableHead>
            <TableBody>
              <tr>
                <Td className="font-medium">Student core profile completeness</Td>
                <Td className="tabular-nums">
                  {pilotMetricsQuery.data.profileCompletenessPercent === null
                    ? 'No active students'
                    : `${pilotMetricsQuery.data.profileCompletenessPercent}% (${pilotMetricsQuery.data.profilesWithCoreData} / ${pilotMetricsQuery.data.activeStudents})`}
                </Td>
                <Td className="text-muted-foreground">
                  Active students with DOB, phone, email, and guardian contact recorded
                </Td>
              </tr>
              <tr>
                <Td className="font-medium">Attendance marks without post-entry edit</Td>
                <Td className="tabular-nums">
                  {pilotMetricsQuery.data.firstPassAttendancePercent === null
                    ? 'No marks recorded'
                    : `${pilotMetricsQuery.data.firstPassAttendancePercent}% (${pilotMetricsQuery.data.attendanceCorrections} correction(s) across ${pilotMetricsQuery.data.totalAttendanceEntries} marks)`}
                </Td>
                <Td className="text-muted-foreground">
                  Tracked via AttendanceAudit log entries
                </Td>
              </tr>
              <tr>
                <Td className="font-medium">Leave decision turnaround</Td>
                <Td className="tabular-nums">
                  {pilotMetricsQuery.data.averageLeaveTurnaroundHours === null
                    ? `${pilotMetricsQuery.data.pendingLeaveRequests} pending, 0 decided`
                    : `${pilotMetricsQuery.data.averageLeaveTurnaroundHours} h avg (${pilotMetricsQuery.data.decidedLeaveRequests} decided, ${pilotMetricsQuery.data.pendingLeaveRequests} pending)`}
                </Td>
                <Td className="text-muted-foreground">
                  Submission to mentor/HOD decision timestamp
                </Td>
              </tr>
              <tr>
                <Td className="font-medium">Mentoring follow-through</Td>
                <Td className="tabular-nums">
                  {pilotMetricsQuery.data.completedMentoringSessions} completed of{' '}
                  {pilotMetricsQuery.data.totalMentoringSessions} session(s)
                </Td>
                <Td className="text-muted-foreground">
                  Across all active class mentoring logs
                </Td>
              </tr>
              <tr>
                <Td className="font-medium">Access-control rejections & audit trail</Td>
                <Td className="tabular-nums">
                  {pilotMetricsQuery.data.forbiddenAccessCount} rejected (403) ·{' '}
                  {pilotMetricsQuery.data.rateLimitedLoginCount} rate-limited ·{' '}
                  {pilotMetricsQuery.data.auditLogCount} audit events
                </Td>
                <Td className="text-muted-foreground">
                  Server-enforced RBAC rejections in this process plus persistent audit log
                </Td>
              </tr>
            </TableBody>
          </DataTable>
        </div>
      ) : null}
    </section>
  )
}
