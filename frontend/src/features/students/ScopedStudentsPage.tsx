import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getHodDepartment } from '@/features/dashboard/dashboardApi'
import { listHodStudents, listMentorStudents, studentQueryKeys } from '@/features/students/studentsApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import { dash } from '@/lib/format'

export function ScopedStudentsPage({ scope }: { scope: 'HOD' | 'CLASS_MENTOR' }) {
  const isHod = scope === 'HOD'
  const studentsQuery = useQuery({
    queryKey: isHod ? studentQueryKeys.hodList : studentQueryKeys.mentorList,
    queryFn: isHod ? listHodStudents : listMentorStudents,
    retry: false,
  })
  const hodDeptQuery = useQuery({
    queryKey: ['hod', 'department'],
    queryFn: getHodDepartment,
    enabled: isHod,
    retry: false,
  })

  const [search, setSearch] = useState('')
  const [classFilter, setClassFilter] = useState('ALL')

  if (studentsQuery.isPending || (isHod && hodDeptQuery.isPending)) {
    return (
      <section aria-labelledby="scoped-students-title" className="space-y-5">
        <PageHeader
          title={isHod ? 'Department students' : 'Class students'}
          titleId="scoped-students-title"
        />
        <LoadingState label="Loading students…" />
      </section>
    )
  }

  if (studentsQuery.isError) {
    const unassigned = studentsQuery.error instanceof ApiError && studentsQuery.error.status === 403
    return (
      <section aria-labelledby="scoped-students-title" className="space-y-5">
        <PageHeader
          title={isHod ? 'Department students' : 'Class students'}
          titleId="scoped-students-title"
        />
        {unassigned ? (
          <EmptyState
            title={isHod ? 'No department assigned' : 'No class assigned'}
            description={
              isHod
                ? 'Your HOD account is not currently assigned to a department.'
                : 'Your Class Mentor account is not currently assigned to a class.'
            }
          />
        ) : (
          <ErrorState message={errorMessage(studentsQuery.error)} onRetry={() => void studentsQuery.refetch()} />
        )}
      </section>
    )
  }

  const students = studentsQuery.data ?? []
  const deptClasses = hodDeptQuery.data?.classes ?? []
  const profileBase = isHod ? '/hod/students' : '/mentor/students'

  const searchTerm = search.trim().toLowerCase()
  const filtered = students.filter((student) => {
    if (isHod && classFilter !== 'ALL' && student.classSectionId !== classFilter) {
      return false
    }
    if (!searchTerm) return true
    return (
      student.fullName.toLowerCase().includes(searchTerm) ||
      student.admissionNumber.toLowerCase().includes(searchTerm) ||
      (student.rollNumber ?? '').toLowerCase().includes(searchTerm) ||
      student.username.toLowerCase().includes(searchTerm)
    )
  })

  return (
    <section aria-labelledby="scoped-students-title" className="space-y-5">
      <PageHeader
        title={isHod ? 'Department students' : 'Class students'}
        titleId="scoped-students-title"
        description={
          isHod
            ? 'Students enrolled in your department. Student creation is managed by the administrator.'
            : 'Students enrolled in your assigned class. Student creation is managed by the administrator.'
        }
      />

      {students.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="scoped-students-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search students
            </label>
            <input
              id="scoped-students-search"
              type="search"
              className={inputClassName}
              placeholder="Name, roll no, or admission no…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          {isHod ? (
            <div className="w-64">
              <label htmlFor="scoped-class-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
                Class
              </label>
              <select
                id="scoped-class-filter"
                className={selectClassName}
                value={classFilter}
                onChange={(event) => setClassFilter(event.target.value)}
              >
                <option value="ALL">All classes</option>
                {deptClasses.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
        </div>
      ) : null}

      {students.length === 0 ? (
        <EmptyState
          title="No students enrolled"
          description="An administrator can add or import students into classes."
        />
      ) : filtered.length === 0 ? (
        <EmptyState title="No matching students" description="Adjust your search or class filter." />
      ) : (
        <DataTable label={isHod ? 'Department students' : 'Class students'}>
          <TableHead>
            <Th>Roll No</Th>
            <Th>Admission No</Th>
            <Th>Student</Th>
            <Th>Class</Th>
            <Th>Status</Th>
            <Th>Profile</Th>
          </TableHead>
          <TableBody>
            {filtered.map((student) => (
              <tr key={student.id}>
                <Td className="font-medium tabular-nums">{dash(student.rollNumber)}</Td>
                <Td className="tabular-nums">{student.admissionNumber}</Td>
                <Td className="font-medium">{student.fullName}</Td>
                <Td>{dash(student.classSectionName)}</Td>
                <Td>
                  <StatusBadge active={student.active} />
                </Td>
                <Td>
                  <Button type="button" variant="outline" size="sm" asChild>
                    <Link to={`${profileBase}/${student.id}`}>Open profile</Link>
                  </Button>
                </Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}
    </section>
  )
}
