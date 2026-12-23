import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { FileDown, FileSpreadsheet, Printer } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  downloadStudentSummaryReport,
  fetchStudentSummaryReport,
  reportingQueryKeys,
  type ReportViewerRole,
} from '@/features/reporting/reportingApi'
import { errorMessage } from '@/lib/api/client'
import { dash, formatDateOnly, formatDateTime } from '@/lib/format'

interface StudentSummaryPageProps {
  viewerRole: ReportViewerRole | 'STUDENT'
}

export function StudentSummaryPage({ viewerRole }: StudentSummaryPageProps) {
  const { studentId } = useParams<{ studentId: string }>()
  const [banner, setBanner] = useState<{
    tone: 'error'
    title: string
    message: string
  } | null>(null)
  const [exporting, setExporting] = useState<'excel' | 'pdf' | null>(null)

  const summaryQuery = useQuery({
    queryKey: reportingQueryKeys.studentSummary(viewerRole, studentId),
    queryFn: () => fetchStudentSummaryReport(viewerRole, studentId),
    enabled: viewerRole === 'STUDENT' || Boolean(studentId),
  })

  async function handleExport(format: 'excel' | 'pdf') {
    setExporting(format)
    try {
      await downloadStudentSummaryReport(viewerRole, format, studentId)
    } catch (err) {
      setBanner({ tone: 'error', title: 'Export failed', message: errorMessage(err) })
    } finally {
      setExporting(null)
    }
  }

  if (summaryQuery.isPending) {
    return (
      <section aria-labelledby="student-summary-title" className="space-y-5">
        <PageHeader
          title="Student summary report"
          titleId="student-summary-title"
          description="Cumulative attendance, semester performance, mentoring action plans, and development summary."
        />
        <LoadingState label="Preparing student summary…" />
      </section>
    )
  }

  if (summaryQuery.isError) {
    return (
      <section aria-labelledby="student-summary-title" className="space-y-5">
        <PageHeader
          title="Student summary report"
          titleId="student-summary-title"
          description="Cumulative attendance, semester performance, mentoring action plans, and development summary."
        />
        <ErrorState
          message={errorMessage(summaryQuery.error)}
          onRetry={() => void summaryQuery.refetch()}
        />
      </section>
    )
  }

  const summary = summaryQuery.data
  if (!summary) {
    return <EmptyState title="Summary unavailable" description="No summary data was returned." />
  }

  const backTo =
    viewerRole === 'STUDENT'
      ? '/'
      : viewerRole === 'ADMIN'
        ? `/admin/students/${summary.studentId}`
        : viewerRole === 'HOD'
          ? `/hod/students/${summary.studentId}`
          : `/mentor/students/${summary.studentId}`

  return (
    <section aria-labelledby="student-summary-title" className="space-y-5">
      <PageHeader
        title={`${summary.fullName} — Summary report`}
        titleId="student-summary-title"
        description={`Admission ${summary.admissionNumber} · ${dash(summary.activeClassName)} · Generated ${formatDateTime(summary.generatedAt)}`}
        actions={
          <div className="flex flex-wrap items-center gap-2 print:hidden">
            <HelpTip title="Summary report contents & privacy" label="What is included in this summary report">
              <p>
                Includes longitudinal enrollment history, official attendance, verified semester
                results, shared mentoring action plans, and published development records.
              </p>
              <p>
                Private personal contacts and internal mentoring notes are omitted by default.
              </p>
            </HelpTip>
            <Button variant="outline" size="sm" asChild>
              <Link to={backTo}>Back</Link>
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={exporting !== null}
              onClick={() => void handleExport('excel')}
            >
              <FileSpreadsheet className="size-4" aria-hidden="true" />
              {exporting === 'excel' ? 'Exporting…' : 'Export Excel'}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={exporting !== null}
              onClick={() => void handleExport('pdf')}
            >
              <FileDown className="size-4" aria-hidden="true" />
              {exporting === 'pdf' ? 'Exporting…' : 'Export PDF'}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => window.print()}>
              <Printer className="size-4" aria-hidden="true" />
              Print
            </Button>
          </div>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <div className="rounded-2xl border border-border bg-surface shadow-surface p-3.5 sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Official attendance</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {summary.overallAttendance.officialPercentage === null
              ? 'Not marked'
              : `${summary.overallAttendance.officialPercentage}%`}
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            P {summary.overallAttendance.presentCount} · A {summary.overallAttendance.absentCount} ·
            L {summary.overallAttendance.approvedLeaveCount} · H{' '}
            {summary.overallAttendance.holidayCount}
          </p>
        </div>

        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Cumulative CGPA</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {summary.academics.cgpa === null ? 'Pending' : summary.academics.cgpa.toFixed(2)}
          </p>
          <p className="mt-1 text-xs text-muted-foreground tabular-nums">
            Credits {summary.academics.earnedCredits} / {summary.academics.totalCredits}
          </p>
        </div>

        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Open backlogs</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {summary.academics.openBacklogCount}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">Across all enrolled semesters</p>
        </div>

        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Development records</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-foreground">
            {summary.developmentRecords.length}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            {summary.mentoringSessions.length} mentoring session(s)
          </p>
        </div>
      </div>

      <div className="space-y-2">
        <h2 className="text-sm font-semibold text-foreground">Enrollment history</h2>
        {summary.enrollments.length === 0 ? (
          <EmptyState title="No enrollments" description="No enrollment records found." />
        ) : (
          <DataTable label="Enrollment history">
            <TableHead>
              <Th>Class</Th>
              <Th>Academic year</Th>
              <Th>Semester</Th>
              <Th>Roll number</Th>
              <Th>Status</Th>
            </TableHead>
            <TableBody>
              {summary.enrollments.map((row, idx) => (
                <tr key={`${row.className}-${idx}`}>
                  <Td className="font-medium text-foreground">{row.className}</Td>
                  <Td>{dash(row.academicYearName)}</Td>
                  <Td className="tabular-nums">
                    {row.semesterNumber !== null ? `Semester ${row.semesterNumber}` : '—'}
                  </Td>
                  <Td className="font-mono text-xs">{row.rollNumber}</Td>
                  <Td>{row.active ? 'Active' : 'Completed'}</Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        )}
      </div>

      <div className="space-y-2">
        <h2 className="text-sm font-semibold text-foreground">Semester academic breakdown</h2>
        {summary.academics.semesters.length === 0 ? (
          <EmptyState
            title="No academic records yet"
            description="Verified semester results will appear here once exams are entered."
          />
        ) : (
          <div className="space-y-3">
            {summary.academics.semesters.map((sem) => (
              <div
                key={sem.classSectionId}
                className="rounded-2xl border border-border bg-surface shadow-surface p-4"
              >
                <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h3 className="text-sm font-semibold text-foreground">{sem.classSectionName}</h3>
                    <p className="text-xs text-muted-foreground">
                      Credits earned {sem.earnedCredits} / {sem.totalCredits} · Backlogs{' '}
                      {sem.backlogCount}
                    </p>
                  </div>
                  <span className="text-sm font-semibold tabular-nums text-foreground">
                    SGPA: {sem.sgpa === null ? 'Pending' : sem.sgpa.toFixed(2)}
                  </span>
                </div>
                <DataTable label={`${sem.classSectionName} subject breakdown`}>
                  <TableHead>
                    <Th>Code</Th>
                    <Th>Subject</Th>
                    <Th>Credits</Th>
                    <Th>Percentage</Th>
                    <Th>Grade</Th>
                    <Th>Result</Th>
                  </TableHead>
                  <TableBody>
                    {sem.subjects.length === 0 ? (
                      <tr>
                        <Td colSpan={6} className="py-6 text-center text-muted-foreground">
                          No subjects added for this class yet.
                        </Td>
                      </tr>
                    ) : (
                      sem.subjects.map((sub) => (
                        <tr key={sub.subjectOfferingId}>
                          <Td className="font-mono text-xs">{sub.subjectCode}</Td>
                          <Td>{sub.subjectName}</Td>
                          <Td className="tabular-nums">{sub.credits}</Td>
                          <Td className="tabular-nums">
                            {sub.evaluated && sub.percentage !== null ? `${sub.percentage}%` : 'Pending'}
                          </Td>
                          <Td>{sub.evaluated ? dash(sub.letterGrade) : '—'}</Td>
                          <Td>
                            {!sub.evaluated ? 'Pending' : sub.passed ? 'Pass' : 'Fail / Backlog'}
                          </Td>
                        </tr>
                      ))
                    )}
                  </TableBody>
                </DataTable>
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="space-y-2">
          <h2 className="text-sm font-semibold text-foreground">Mentoring action plans</h2>
          {summary.mentoringSessions.length === 0 ? (
            <EmptyState
              title="No mentoring sessions"
              description="Student-facing mentoring action plans will appear here."
            />
          ) : (
            <DataTable label="Mentoring action plans">
              <TableHead>
                <Th>Date</Th>
                <Th>Type</Th>
                <Th>Status</Th>
                <Th>Action plan</Th>
              </TableHead>
              <TableBody>
                {summary.mentoringSessions.map((session, idx) => (
                  <tr key={`${session.sessionDate}-${idx}`}>
                    <Td className="tabular-nums">{formatDateOnly(session.sessionDate)}</Td>
                    <Td>{session.meetingType.replace(/_/g, ' ')}</Td>
                    <Td>{session.status.replace(/_/g, ' ')}</Td>
                    <Td>{dash(session.studentActionPlan)}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )}
        </div>

        <div className="space-y-2">
          <h2 className="text-sm font-semibold text-foreground">Development records</h2>
          {summary.developmentRecords.length === 0 ? (
            <EmptyState
              title="No development records"
              description="Published certifications, internships, courses, and projects will appear here."
            />
          ) : (
            <DataTable label="Development records">
              <TableHead>
                <Th>Category</Th>
                <Th>Title</Th>
                <Th>Organization</Th>
                <Th>Outcome</Th>
              </TableHead>
              <TableBody>
                {summary.developmentRecords.map((item, idx) => (
                  <tr key={`${item.title}-${idx}`}>
                    <Td>{item.category}</Td>
                    <Td className="font-medium text-foreground">{item.title}</Td>
                    <Td>{dash(item.organization)}</Td>
                    <Td>{dash(item.outcome)}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )}
        </div>
      </div>
    </section>
  )
}
