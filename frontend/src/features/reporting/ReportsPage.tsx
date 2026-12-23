import { useMemo, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { FileDown, FileSpreadsheet, Printer } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listClasses, listDepartments } from '@/features/admin/adminApi'
import { getHodDepartment } from '@/features/dashboard/dashboardApi'
import {
  downloadCohortReport,
  fetchCohortReport,
  reportingQueryKeys,
  type ReportViewerRole,
} from '@/features/reporting/reportingApi'
import { errorMessage } from '@/lib/api/client'
import type { ReportType } from '@/lib/api/types'
import { formatDateTime } from '@/lib/format'

const REPORT_TABS: { type: ReportType; label: string }[] = [
  { type: 'ATTENDANCE', label: 'Attendance' },
  { type: 'ACADEMIC_PERFORMANCE', label: 'Academic performance' },
  { type: 'BACKLOGS', label: 'Backlogs' },
  { type: 'MENTORING_ACTIVITY', label: 'Mentoring activity' },
  { type: 'DEVELOPMENT', label: 'Student development' },
]

interface ReportsPageProps {
  role: ReportViewerRole
}

export function ReportsPage({ role }: ReportsPageProps) {
  const [banner, setBanner] = useState<{
    tone: 'error'
    title: string
    message: string
  } | null>(null)
  const [reportType, setReportType] = useState<ReportType>('ATTENDANCE')
  const [departmentId, setDepartmentId] = useState('')
  const [classSectionId, setClassSectionId] = useState('')
  const [exporting, setExporting] = useState<'excel' | 'pdf' | null>(null)

  const departmentsQuery = useQuery({
    queryKey: adminQueryKeys.departments,
    queryFn: listDepartments,
    enabled: role === 'ADMIN',
  })

  const adminClassesQuery = useQuery({
    queryKey: adminQueryKeys.classes,
    queryFn: listClasses,
    enabled: role === 'ADMIN',
  })

  const hodDepartmentQuery = useQuery({
    queryKey: ['hod', 'department'],
    queryFn: getHodDepartment,
    enabled: role === 'HOD',
  })

  const availableClasses = useMemo(() => {
    if (role === 'ADMIN') {
      const classes = adminClassesQuery.data ?? []
      if (!departmentId) return classes
      return classes.filter((item) => item.departmentId === departmentId)
    }
    if (role === 'HOD') {
      return hodDepartmentQuery.data?.classes ?? []
    }
    return []
  }, [adminClassesQuery.data, departmentId, hodDepartmentQuery.data, role])

  const effectiveClassSectionId = useMemo(() => {
    if (!classSectionId) return ''
    return availableClasses.some((item) => item.id === classSectionId) ? classSectionId : ''
  }, [availableClasses, classSectionId])

  const reportQuery = useQuery({
    queryKey: reportingQueryKeys.cohort(
      role,
      reportType,
      role === 'ADMIN' ? departmentId || undefined : undefined,
      role === 'CLASS_MENTOR' ? undefined : effectiveClassSectionId || undefined,
    ),
    queryFn: () =>
      fetchCohortReport(
        role,
        reportType,
        role === 'ADMIN' ? departmentId || undefined : undefined,
        role === 'CLASS_MENTOR' ? undefined : effectiveClassSectionId || undefined,
      ),
  })

  async function handleExport(format: 'excel' | 'pdf') {
    setExporting(format)
    try {
      await downloadCohortReport(
        role,
        reportType,
        format,
        role === 'ADMIN' ? departmentId || undefined : undefined,
        role === 'CLASS_MENTOR' ? undefined : effectiveClassSectionId || undefined,
      )
    } catch (err) {
      setBanner({ tone: 'error', title: 'Export failed', message: errorMessage(err) })
    } finally {
      setExporting(null)
    }
  }

  const report = reportQuery.data

  return (
    <section aria-labelledby="reports-page-title" className="space-y-5">
      <PageHeader
        title="Reports & exports"
        titleId="reports-page-title"
        description="Scoped cohort reports across attendance, academic outcomes, backlogs, mentoring coverage, and student development."
        actions={
          <div className="flex flex-wrap items-center gap-2 print:hidden">
            <HelpTip title="Report scope & export privacy" label="Report scope and export privacy rules">
              <p>
                Reports only include records within your authorized role scope.
              </p>
              <p>
                Sensitive personal contacts and private internal mentoring notes are omitted from
                exports by default.
              </p>
            </HelpTip>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={exporting !== null || reportQuery.isPending || reportQuery.isError}
              onClick={() => void handleExport('excel')}
            >
              <FileSpreadsheet className="size-4" aria-hidden="true" />
              {exporting === 'excel' ? 'Exporting Excel…' : 'Export Excel'}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={exporting !== null || reportQuery.isPending || reportQuery.isError}
              onClick={() => void handleExport('pdf')}
            >
              <FileDown className="size-4" aria-hidden="true" />
              {exporting === 'pdf' ? 'Exporting PDF…' : 'Export PDF'}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={reportQuery.isPending || reportQuery.isError}
              onClick={() => window.print()}
            >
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

      <div className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-4 print:hidden">
        <div className="flex flex-wrap gap-2" role="tablist" aria-label="Report types">
          {REPORT_TABS.map((tab) => {
            const active = reportType === tab.type
            return (
              <button
                key={tab.type}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setReportType(tab.type)}
                className={
                  active
                    ? 'rounded-full bg-primary px-3.5 py-1.5 text-xs font-medium text-primary-foreground'
                    : 'rounded-full border border-border bg-background px-3.5 py-1.5 text-xs font-medium text-muted-foreground hover:text-foreground'
                }
              >
                {tab.label}
              </button>
            )
          })}
        </div>

        {(role === 'ADMIN' || role === 'HOD') ? (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {role === 'ADMIN' ? (
              <Field label="Department filter" htmlFor="report-department">
                <select
                  id="report-department"
                  className={selectClassName}
                  value={departmentId}
                  onChange={(event) => {
                    setDepartmentId(event.target.value)
                    setClassSectionId('')
                  }}
                >
                  <option value="">All departments</option>
                  {(departmentsQuery.data ?? []).map((department) => (
                    <option key={department.id} value={department.id}>
                      {department.name}
                    </option>
                  ))}
                </select>
              </Field>
            ) : null}

            <Field label="Class filter" htmlFor="report-class">
              <select
                id="report-class"
                className={selectClassName}
                value={effectiveClassSectionId}
                onChange={(event) => setClassSectionId(event.target.value)}
              >
                <option value="">
                  {role === 'HOD' ? 'All department classes' : 'All classes in scope'}
                </option>
                {availableClasses.map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.name}
                  </option>
                ))}
              </select>
            </Field>
          </div>
        ) : null}
      </div>

      {reportQuery.isPending ? (
        <LoadingState label="Generating report…" />
      ) : reportQuery.isError ? (
        <ErrorState
          message={errorMessage(reportQuery.error)}
          onRetry={() => void reportQuery.refetch()}
        />
      ) : report ? (
        <div className="space-y-4">
          <div className="rounded-2xl border border-border bg-surface shadow-surface p-4 print:border-0 print:shadow-none">
            <div className="flex flex-wrap items-baseline justify-between gap-2 border-b border-border pb-3">
              <div>
                <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">{report.title}</h2>
                <p className="text-xs text-muted-foreground">Scope: {report.scopeLabel}</p>
              </div>
              <div className="flex items-center gap-2">
                <p className="text-xs text-muted-foreground">
                  Generated {formatDateTime(report.generatedAt)}
                </p>
                {report.policyNotes.length > 0 ? (
                  <HelpTip title="Report policy notes" label="Policy notes for this report">
                    <ul className="list-disc space-y-1 pl-4">
                      {report.policyNotes.map((note) => (
                        <li key={note}>{note}</li>
                      ))}
                    </ul>
                  </HelpTip>
                ) : null}
              </div>
            </div>

            {report.metrics.length > 0 ? (
              <dl className="mt-4 grid grid-cols-2 gap-3 lg:grid-cols-4">
                {report.metrics.map((metric) => (
                  <div
                    key={metric.label}
                    className="rounded-lg border border-border bg-background px-3 py-2.5"
                  >
                    <dt className="text-xs font-medium text-muted-foreground">{metric.label}</dt>
                    <dd className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                      {metric.value}
                    </dd>
                  </div>
                ))}
              </dl>
            ) : null}

            {report.policyNotes.length > 0 ? (
              <ul className="hidden print:block mt-3 space-y-1 border-t border-border pt-3 text-xs text-muted-foreground">
                {report.policyNotes.map((note) => (
                  <li key={note}>{note}</li>
                ))}
              </ul>
            ) : null}
          </div>

          {report.rows.length === 0 ? (
            <EmptyState
              title="No matching rows in this report"
              description="Adjust your department or class filter, or record data for the selected cohort."
            />
          ) : (
            <DataTable label={report.title}>
              <TableHead>
                {report.columns.map((col) => (
                  <Th key={col}>{col}</Th>
                ))}
              </TableHead>
              <TableBody>
                {report.rows.map((row, rowIndex) => (
                  <tr key={`${row[0] ?? 'row'}-${rowIndex}`}>
                    {row.map((cell, colIndex) => (
                      <Td key={`${rowIndex}-${colIndex}`} className="tabular-nums">
                        {cell}
                      </Td>
                    ))}
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )}
        </div>
      ) : null}
    </section>
  )
}
