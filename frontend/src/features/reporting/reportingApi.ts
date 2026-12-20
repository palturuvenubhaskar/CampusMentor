import { apiDownload, apiGet } from '@/lib/api/client'
import type { ReportType, StudentSummaryReportDto, TabularReportDto } from '@/lib/api/types'

export type ReportViewerRole = 'ADMIN' | 'HOD' | 'CLASS_MENTOR'

export const reportingQueryKeys = {
  cohort: (
    role: ReportViewerRole,
    type: ReportType,
    departmentId?: string,
    classSectionId?: string,
  ) => ['reports', 'cohort', role, type, departmentId ?? '', classSectionId ?? ''] as const,
  studentSummary: (role: ReportViewerRole | 'STUDENT', studentId?: string) =>
    ['reports', 'student-summary', role, studentId ?? 'me'] as const,
}

function buildCohortPath(
  role: ReportViewerRole,
  type: ReportType,
  suffix: '' | '/excel' | '/pdf',
  departmentId?: string,
  classSectionId?: string,
): string {
  const params = new URLSearchParams()
  if (role === 'ADMIN' && departmentId) {
    params.set('departmentId', departmentId)
  }
  if ((role === 'ADMIN' || role === 'HOD') && classSectionId) {
    params.set('classSectionId', classSectionId)
  }
  const prefix =
    role === 'ADMIN' ? '/admin/reports' : role === 'HOD' ? '/hod/reports' : '/mentor/reports'
  const query = params.toString()
  return `${prefix}/${type}${suffix}${query ? `?${query}` : ''}`
}

export function fetchCohortReport(
  role: ReportViewerRole,
  type: ReportType,
  departmentId?: string,
  classSectionId?: string,
): Promise<TabularReportDto> {
  return apiGet<TabularReportDto>(
    buildCohortPath(role, type, '', departmentId, classSectionId),
  )
}

export function downloadCohortReport(
  role: ReportViewerRole,
  type: ReportType,
  format: 'excel' | 'pdf',
  departmentId?: string,
  classSectionId?: string,
): Promise<void> {
  const slug = type.toLowerCase().replace(/_/g, '-')
  const ext = format === 'excel' ? 'xlsx' : 'pdf'
  return apiDownload(
    buildCohortPath(role, type, `/${format}`, departmentId, classSectionId),
    `${slug}-report.${ext}`,
  )
}

function studentSummaryPath(
  role: ReportViewerRole | 'STUDENT',
  studentId?: string,
  suffix: '' | '/excel' | '/pdf' = '',
): string {
  if (role === 'STUDENT') {
    return `/student/me/reports/summary${suffix}`
  }
  const prefix =
    role === 'ADMIN' ? '/admin' : role === 'HOD' ? '/hod' : '/mentor'
  return `${prefix}/reports/students/${studentId}/summary${suffix}`
}

export function fetchStudentSummaryReport(
  role: ReportViewerRole | 'STUDENT',
  studentId?: string,
): Promise<StudentSummaryReportDto> {
  return apiGet<StudentSummaryReportDto>(studentSummaryPath(role, studentId, ''))
}

export function downloadStudentSummaryReport(
  role: ReportViewerRole | 'STUDENT',
  format: 'excel' | 'pdf',
  studentId?: string,
): Promise<void> {
  const ext = format === 'excel' ? 'xlsx' : 'pdf'
  return apiDownload(
    studentSummaryPath(role, studentId, `/${format}`),
    `student-summary.${ext}`,
  )
}
