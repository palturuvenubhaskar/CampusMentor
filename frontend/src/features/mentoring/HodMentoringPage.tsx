import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { selectClassName } from '@/components/ui/formStyles'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { getHodDepartment } from '@/features/dashboard/dashboardApi'
import { listHodDepartmentMentoring, mentoringQueryKeys } from '@/features/mentoring/mentoringApi'
import { errorMessage } from '@/lib/api/client'
import { formatDateOnly } from '@/lib/format'

export function HodMentoringPage() {
  const [classFilter, setClassFilter] = useState('')
  const deptQuery = useQuery({
    queryKey: ['hod', 'department'],
    queryFn: getHodDepartment,
    retry: false,
  })
  const sessionsQuery = useQuery({
    queryKey: mentoringQueryKeys.hodDepartment(classFilter || undefined),
    queryFn: () => listHodDepartmentMentoring(classFilter || undefined),
    retry: false,
  })

  if (deptQuery.isPending || sessionsQuery.isPending) {
    return (
      <section aria-labelledby="hod-mentoring-title" className="space-y-5">
        <PageHeader title="Department mentoring activity" titleId="hod-mentoring-title" />
        <LoadingState label="Loading mentoring activity…" />
      </section>
    )
  }

  const failed = deptQuery.isError ? deptQuery : sessionsQuery.isError ? sessionsQuery : null
  if (failed) {
    return (
      <section aria-labelledby="hod-mentoring-title" className="space-y-5">
        <PageHeader title="Department mentoring activity" titleId="hod-mentoring-title" />
        <ErrorState
          message={errorMessage(failed.error)}
          onRetry={() => {
            void deptQuery.refetch()
            void sessionsQuery.refetch()
          }}
        />
      </section>
    )
  }

  const classes = deptQuery.data?.classes ?? []
  const sessions = sessionsQuery.data ?? []

  return (
    <section aria-labelledby="hod-mentoring-title" className="space-y-5">
      <PageHeader
        title="Department mentoring activity"
        titleId="hod-mentoring-title"
        description={`${deptQuery.data?.departmentName ?? 'Department'} · Read-only supervision of mentoring sessions and follow-ups.`}
      />

      <div className="rounded-2xl border border-border bg-surface shadow-surface p-3.5">
        <div className="max-w-xs">
          <label htmlFor="hod-mentoring-class" className="mb-1 block text-xs font-medium text-muted-foreground">
            Class
          </label>
          <select
            id="hod-mentoring-class"
            className={selectClassName}
            value={classFilter}
            onChange={(event) => setClassFilter(event.target.value)}
          >
            <option value="">All department classes</option>
            {classes.map((cls) => (
              <option key={cls.id} value={cls.id}>
                {cls.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {sessions.length === 0 ? (
        <EmptyState
          title="No mentoring sessions recorded"
          description="Mentoring sessions recorded by class mentors in your department will appear here."
        />
      ) : (
        <DataTable label="Department mentoring sessions">
          <TableHead>
            <Th>Date</Th>
            <Th>Class</Th>
            <Th>Student</Th>
            <Th>Mentor</Th>
            <Th>Summary</Th>
            <Th>Follow-up</Th>
            <Th>Status</Th>
            <Th>Profile</Th>
          </TableHead>
          <TableBody>
            {sessions.map((s) => (
              <tr key={s.id}>
                <Td className="whitespace-nowrap tabular-nums">{formatDateOnly(s.sessionDate)}</Td>
                <Td>{s.classSectionName}</Td>
                <Td>
                  <p className="font-medium">{s.studentName}</p>
                  <p className="font-mono text-xs text-muted-foreground">Roll {s.rollNumber}</p>
                </Td>
                <Td>{s.mentorUsername}</Td>
                <Td className="max-w-sm">
                  <p className="line-clamp-2 text-sm">{s.discussionSummary}</p>
                </Td>
                <Td className="whitespace-nowrap tabular-nums text-xs">
                  {s.followUpDate ? formatDateOnly(s.followUpDate) : '—'}
                </Td>
                <Td className="text-xs font-medium">{s.status}</Td>
                <Td>
                  <Button variant="outline" size="sm" asChild>
                    <Link to={`/hod/students/${s.studentId}`}>Open profile</Link>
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
