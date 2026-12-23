import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { Building2, GraduationCap, TriangleAlert, Users } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { HelpTip } from '@/components/ui/help-tip'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatCard } from '@/components/ui/stat-card'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getHodDepartment } from '@/features/dashboard/dashboardApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import { dash, roleLabel } from '@/lib/format'

export function HodHomePage() {
  const query = useQuery({
    queryKey: ['hod', 'department'],
    queryFn: getHodDepartment,
    retry: false,
  })

  if (query.isPending) {
    return (
      <section className="space-y-5">
        <PageHeader title="My department" />
        <LoadingState label="Loading department details…" />
      </section>
    )
  }

  if (query.isError) {
    const unassigned = query.error instanceof ApiError && query.error.status === 403
    return (
      <section className="space-y-5">
        <PageHeader title="My department" />
        {unassigned ? (
          <EmptyState
            title="No department assigned"
            description="Your HOD account is not currently assigned to a department. Contact an administrator to assign one."
          />
        ) : (
          <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
        )}
      </section>
    )
  }

  const overview = query.data
  const classesWithoutMentor = overview.classes.filter((classSection) => !classSection.mentorName).length

  return (
    <section aria-labelledby="hod-department-title" className="space-y-6">
      <PageHeader
        title={overview.departmentName}
        titleId="hod-department-title"
        description={`Department ${overview.departmentCode} · HOD: ${overview.hodFullName} (${overview.hodUsername})`}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <HelpTip title="Department oversight scope" label="About department oversight data">
              <p>
                Account details and class counts reflect live records. Contact the administrator to
                change department or class mentor assignments.
              </p>
            </HelpTip>
            <Button size="sm" asChild>
              <Link to="/hod/students">View department students</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/hod/reports">Reports</Link>
            </Button>
          </div>
        }
      />

      <div className="grid grid-cols-2 gap-3 xl:grid-cols-4">
        <StatCard icon={Building2} tone="primary" label="Branches" value={overview.branches.length} hint="Branches offered by this department" />
        <StatCard icon={GraduationCap} tone="primary" label="Classes" value={overview.classes.length} hint="Active and inactive class records" />
        <StatCard icon={TriangleAlert} tone={classesWithoutMentor > 0 ? 'warning' : 'success'} label="Classes without a mentor" value={classesWithoutMentor} hint="Assigned by the administrator" />
        <StatCard icon={Users} tone="primary" label="Faculty accounts" value={overview.faculty.length} hint="HOD and Class Mentor accounts in scope" />
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Branches</h2>
        {overview.branches.length === 0 ? (
          <EmptyState
            title="No branches in this department"
            description="Branches are created by the administrator."
          />
        ) : (
          <DataTable label={`Branches in ${overview.departmentName}`}>
            <TableHead>
              <Th>Code</Th>
              <Th>Branch name</Th>
              <Th>Status</Th>
            </TableHead>
            <TableBody>
              {overview.branches.map((branch) => (
                <tr key={branch.id}>
                  <Td className="font-medium">{branch.code}</Td>
                  <Td>{branch.name}</Td>
                  <Td>
                    <StatusBadge active={branch.active} />
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Classes</h2>
        {overview.classes.length === 0 ? (
          <EmptyState
            title="No classes in this department"
            description="Classes are created by the administrator once sections, semesters, and batches exist."
          />
        ) : (
          <DataTable label={`Classes in ${overview.departmentName}`}>
            <TableHead>
              <Th>Class</Th>
              <Th>Branch</Th>
              <Th>Year and section</Th>
              <Th>Academic year and semester</Th>
              <Th>Batch</Th>
              <Th>Class Mentor</Th>
              <Th>Status</Th>
              <Th>Actions</Th>
            </TableHead>
            <TableBody>
              {overview.classes.map((classSection) => (
                <tr key={classSection.id}>
                  <Td className="font-medium">{classSection.name}</Td>
                  <Td>{dash(classSection.branchCode)}</Td>
                  <Td>
                    Year {classSection.yearOfStudy} · Section {dash(classSection.sectionName)}
                  </Td>
                  <Td>
                    {dash(classSection.academicYearName)} · Semester {classSection.semesterNumber}
                  </Td>
                  <Td>{dash(classSection.batchName)}</Td>
                  <Td>{classSection.mentorName ?? 'Not assigned'}</Td>
                  <Td>
                    <StatusBadge active={classSection.active} />
                  </Td>
                  <Td>
                    <Button variant="outline" size="sm" asChild>
                      <Link to={`/hod/classes/${classSection.id}/attendance`}>Attendance</Link>
                    </Button>
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Faculty</h2>
        {overview.faculty.length === 0 ? (
          <EmptyState
            title="No faculty accounts in this department"
            description="Faculty accounts are created by the administrator."
          />
        ) : (
          <DataTable label={`Faculty in ${overview.departmentName}`}>
            <TableHead>
              <Th>Name</Th>
              <Th>Username</Th>
              <Th>Role</Th>
              <Th>Employee code</Th>
              <Th>Designation</Th>
              <Th>Class Mentor assignment</Th>
              <Th>Account status</Th>
            </TableHead>
            <TableBody>
              {overview.faculty.map((user) => (
                <tr key={user.id}>
                  <Td className="font-medium">{user.fullName}</Td>
                  <Td>{user.username}</Td>
                  <Td>{roleLabel(user.role)}</Td>
                  <Td className="tabular-nums">{dash(user.employeeCode)}</Td>
                  <Td>{dash(user.designation)}</Td>
                  <Td>{user.classSectionName ?? 'Not assigned'}</Td>
                  <Td>
                    <StatusBadge active={user.active} />
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </div>
    </section>
  )
}
