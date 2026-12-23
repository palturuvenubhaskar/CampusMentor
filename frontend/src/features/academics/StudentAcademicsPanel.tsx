import { useQuery } from '@tanstack/react-query'
import { HelpTip } from '@/components/ui/help-tip'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  academicsQueryKeys,
  getScopedStudentAcademics,
  getStudentSelfAcademics,
} from '@/features/academics/academicsApi'
import { errorMessage } from '@/lib/api/client'
import type { Role } from '@/lib/api/types'
import { dash, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

export function StudentAcademicsPanel({
  viewerRole,
  studentId,
}: {
  viewerRole: Role
  studentId?: string
}) {
  const query = useQuery({
    queryKey:
      viewerRole === 'STUDENT'
        ? academicsQueryKeys.selfAcademics
        : academicsQueryKeys.studentDetail(viewerRole, studentId ?? ''),
    queryFn: () =>
      viewerRole === 'STUDENT'
        ? getStudentSelfAcademics()
        : getScopedStudentAcademics(viewerRole as 'ADMIN' | 'HOD' | 'CLASS_MENTOR', studentId ?? ''),
    enabled: viewerRole === 'STUDENT' || Boolean(studentId),
    retry: false,
  })

  if (query.isPending) {
    return <LoadingState label="Loading academic records…" />
  }

  if (query.isError) {
    return <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
  }

  const data = query.data

  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <div className="rounded-2xl border border-border bg-surface shadow-surface p-4">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs font-medium text-muted-foreground">Cumulative GPA (CGPA)</p>
            <HelpTip
              title={viewerRole === 'STUDENT' ? 'Verified marks & GPA policy' : 'GPA & grading calculation'}
              label="How GPA and verified marks work"
            >
              <p>
                Calculated using the configured{' '}
                <strong className="text-foreground">
                  {data.creditWeightedPolicy ? 'credit-weighted' : 'equal-weight'}
                </strong>{' '}
                policy across evaluated subject offerings.
              </p>
              {viewerRole === 'STUDENT' ? (
                <p>
                  Only HOD-verified examination marks and official semester calculations are
                  displayed here. Draft or unverified marks stay hidden until verification
                  completes.
                </p>
              ) : null}
            </HelpTip>
          </div>
          <p className="mt-1 text-xl font-semibold tabular-nums text-navy">
            {data.cgpa === null ? 'Pending' : data.cgpa.toFixed(2)}
          </p>
          <p className="mt-0.5 text-xs text-muted-foreground">
            {data.creditWeightedPolicy ? 'Credit-weighted' : 'Equal-weight'}
          </p>
        </div>

        <div className="rounded-2xl border border-border bg-surface shadow-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Credits earned</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {data.earnedCredits} / {data.totalCredits}
          </p>
          <p className="mt-0.5 text-xs text-muted-foreground">Across evaluated subjects</p>
        </div>

        <div className="rounded-2xl border border-border bg-surface shadow-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Open backlogs</p>
          <p
            className={cn(
              'mt-1 text-xl font-semibold tabular-nums',
              data.openBacklogCount > 0 ? 'text-destructive' : 'text-success',
            )}
          >
            {data.openBacklogCount}
          </p>
          <p className="mt-0.5 text-xs text-muted-foreground">Verified failed offerings</p>
        </div>

        <div className="rounded-2xl border border-border bg-surface shadow-surface p-4">
          <p className="text-xs font-medium text-muted-foreground">Semesters on record</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">{data.semesters.length}</p>
          <p className="mt-0.5 text-xs text-muted-foreground">Preserved enrollment history</p>
        </div>
      </div>

      {data.semesters.length === 0 ? (
        <EmptyState
          title="No semester academic records"
          description="Subject offerings and assessment marks will appear once configured for a class enrollment."
        />
      ) : (
        <div className="space-y-5">
          {data.semesters.map((semester) => (
            <section
              key={semester.classSectionId}
              className="space-y-3 rounded-2xl border border-border bg-surface shadow-surface p-4"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="text-sm font-semibold text-foreground">
                    {semester.classSectionName}
                    {semester.activeEnrollment ? ' (Active)' : ' (Historical)'}
                  </h3>
                  <p className="text-xs text-muted-foreground">
                    {dash(semester.academicYearName)} · Semester {semester.semesterNumber ?? '—'}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-4 text-xs tabular-nums">
                  <span>
                    SGPA:{' '}
                    <strong className="text-navy">
                      {semester.sgpa === null ? 'Pending' : semester.sgpa.toFixed(2)}
                    </strong>
                  </span>
                  <span>
                    Credits: <strong>{semester.earnedCredits}</strong> / {semester.totalCredits}
                  </span>
                  <span>
                    Backlogs:{' '}
                    <strong className={semester.backlogCount > 0 ? 'text-destructive' : 'text-foreground'}>
                      {semester.backlogCount}
                    </strong>
                  </span>
                </div>
              </div>

              {semester.subjects.length === 0 ? (
                <p className="text-sm text-muted-foreground">No subject offerings recorded for this period.</p>
              ) : (
                <DataTable label={`Subjects for ${semester.classSectionName}`}>
                  <TableHead>
                    <Th>Code</Th>
                    <Th>Subject</Th>
                    <Th>Credits</Th>
                    <Th>Assessments</Th>
                    <Th>Overall %</Th>
                    <Th>Grade</Th>
                    <Th>Outcome</Th>
                  </TableHead>
                  <TableBody>
                    {semester.subjects.map((subject) => (
                      <tr key={subject.subjectOfferingId}>
                        <Td className="font-mono text-xs">{subject.subjectCode}</Td>
                        <Td className="font-medium">{subject.subjectName}</Td>
                        <Td className="tabular-nums">{subject.credits}</Td>
                        <Td className="text-xs text-muted-foreground">
                          {subject.exams.length === 0 ? (
                            'No verified exams yet'
                          ) : (
                            <ul className="space-y-0.5">
                              {subject.exams.map((exam) => (
                                <li key={exam.examId} className="tabular-nums">
                                  {exam.examName}:{' '}
                                  {exam.absent
                                    ? 'Absent'
                                    : exam.marksObtained !== null
                                      ? `${exam.marksObtained}/${exam.maxMarks}`
                                      : 'Not marked'}{' '}
                                  <span className="text-muted-foreground/80">
                                    ({exam.verificationStatus})
                                  </span>
                                </li>
                              ))}
                            </ul>
                          )}
                        </Td>
                        <Td className="tabular-nums">
                          {subject.evaluated && subject.percentage !== null
                            ? `${subject.percentage.toFixed(2)}%`
                            : '—'}
                        </Td>
                        <Td className="font-semibold">
                          {subject.evaluated && subject.letterGrade
                            ? `${subject.letterGrade} (${subject.gradePoint})`
                            : '—'}
                        </Td>
                        <Td>
                          {!subject.evaluated ? (
                            <span className="text-xs text-muted-foreground">Pending</span>
                          ) : subject.passed ? (
                            <span className="text-xs font-medium text-success">Pass</span>
                          ) : (
                            <span className="text-xs font-medium text-destructive">Backlog</span>
                          )}
                        </Td>
                      </tr>
                    ))}
                  </TableBody>
                </DataTable>
              )}
            </section>
          ))}
        </div>
      )}

      {data.backlogs.length > 0 ? (
        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">Backlog history</h3>
          <DataTable label="Student backlog records">
            <TableHead>
              <Th>Class</Th>
              <Th>Subject</Th>
              <Th>Status</Th>
              <Th>Remarks</Th>
              <Th>Recorded</Th>
            </TableHead>
            <TableBody>
              {data.backlogs.map((b) => (
                <tr key={b.id}>
                  <Td>{b.classSectionName}</Td>
                  <Td className="font-medium">
                    {b.subjectCode} · {b.subjectName}
                  </Td>
                  <Td>
                    <span
                      className={cn(
                        'text-xs font-semibold',
                        b.status === 'OPEN' ? 'text-destructive' : 'text-success',
                      )}
                    >
                      {b.status === 'OPEN' ? 'Open backlog' : 'Cleared'}
                    </span>
                  </Td>
                  <Td className="text-muted-foreground">{b.remarks ?? '—'}</Td>
                  <Td className="tabular-nums text-xs">{formatDateTime(b.recordedAt)}</Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        </div>
      ) : null}
    </div>
  )
}
