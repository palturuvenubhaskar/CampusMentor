import type { QueryClient } from '@tanstack/react-query'
import { apiDownload, apiGet, apiPut } from '@/lib/api/client'
import type {
  AttendanceAuditDto,
  AttendancePolicyResponse,
  AttendanceStatus,
  BulkDayActionType,
  MentorDashboardResponse,
  MonthlyRegisterResponse,
  StudentAttendanceResponse,
} from '@/lib/api/types'

export const attendanceQueryKeys = {
  mentorDashboard: ['mentor', 'dashboard'] as const,
  mentorRegister: (year: number, month: number) => ['attendance', 'mentor', 'register', year, month] as const,
  mentorAudit: (year: number, month: number) => ['attendance', 'mentor', 'audit', year, month] as const,
  hodRegister: (classId: string, year: number, month: number) =>
    ['attendance', 'hod', classId, year, month] as const,
  hodAudit: (classId: string, year: number, month: number) =>
    ['attendance', 'hod', 'audit', classId, year, month] as const,
  adminRegister: (classId: string, year: number, month: number) =>
    ['attendance', 'admin', classId, year, month] as const,
  policy: ['admin', 'attendance-policy'] as const,
  studentDetail: (role: string, studentId: string, classId: string | undefined, year: number, month: number) =>
    ['attendance', 'student', role, studentId, classId ?? 'active', year, month] as const,
  selfAttendance: (classId: string | undefined, year: number, month: number) =>
    ['attendance', 'self', classId ?? 'active', year, month] as const,
}

export function invalidateAttendance(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['attendance'] })
  void queryClient.invalidateQueries({ queryKey: ['mentor', 'dashboard'] })
}

export const getMentorDashboard = () => apiGet<MentorDashboardResponse>('/mentor/dashboard')

export const getMentorRegister = (year: number, month: number) =>
  apiGet<MonthlyRegisterResponse>(`/mentor/attendance/register?year=${year}&month=${month}`)

export interface AttendanceCellEntryBody {
  studentId: string
  date: string
  status: AttendanceStatus | null
  reason?: string
}

export const saveMentorAttendanceEntries = (entries: AttendanceCellEntryBody[], defaultReason?: string) =>
  apiPut<MonthlyRegisterResponse>('/mentor/attendance/entries', { entries, defaultReason })

export const bulkMentorAttendanceDay = (date: string, action: BulkDayActionType, reason?: string) =>
  apiPut<MonthlyRegisterResponse>('/mentor/attendance/bulk', { date, action, reason })

export const getMentorMonthlyAudit = (year: number, month: number) =>
  apiGet<AttendanceAuditDto[]>(`/mentor/attendance/audit?year=${year}&month=${month}`)

export const downloadMentorRegisterExcel = (year: number, month: number) =>
  apiDownload(
    `/mentor/attendance/export?year=${year}&month=${month}`,
    `attendance-${year}-${String(month).padStart(2, '0')}.xlsx`,
  )

// HOD & Admin register views
export const getHodClassRegister = (classSectionId: string, year: number, month: number) =>
  apiGet<MonthlyRegisterResponse>(
    `/hod/classes/${classSectionId}/attendance?year=${year}&month=${month}`,
  )

export const getHodClassMonthlyAudit = (classSectionId: string, year: number, month: number) =>
  apiGet<AttendanceAuditDto[]>(
    `/hod/classes/${classSectionId}/attendance/audit?year=${year}&month=${month}`,
  )

export const downloadHodRegisterExcel = (classSectionId: string, year: number, month: number) =>
  apiDownload(
    `/hod/classes/${classSectionId}/attendance/export?year=${year}&month=${month}`,
    `attendance-${year}-${String(month).padStart(2, '0')}.xlsx`,
  )

export const getAdminClassRegister = (classSectionId: string, year: number, month: number) =>
  apiGet<MonthlyRegisterResponse>(
    `/admin/classes/${classSectionId}/attendance?year=${year}&month=${month}`,
  )

export const downloadAdminRegisterExcel = (classSectionId: string, year: number, month: number) =>
  apiDownload(
    `/admin/classes/${classSectionId}/attendance/export?year=${year}&month=${month}`,
    `attendance-${year}-${String(month).padStart(2, '0')}.xlsx`,
  )

// Student attendance summaries
export const getScopedStudentAttendance = (
  role: 'ADMIN' | 'HOD' | 'CLASS_MENTOR',
  studentId: string,
  year: number,
  month: number,
  classSectionId?: string,
) => {
  const prefix = role === 'ADMIN' ? 'admin' : role === 'HOD' ? 'hod' : 'mentor'
  const params = new URLSearchParams({ year: String(year), month: String(month) })
  if (role === 'ADMIN' && classSectionId) {
    params.set('classSectionId', classSectionId)
  }
  return apiGet<StudentAttendanceResponse>(`/${prefix}/students/${studentId}/attendance?${params.toString()}`)
}

export const getStudentSelfAttendance = (year: number, month: number, classSectionId?: string) => {
  const params = new URLSearchParams({ year: String(year), month: String(month) })
  if (classSectionId) {
    params.set('classSectionId', classSectionId)
  }
  return apiGet<StudentAttendanceResponse>(`/student/me/attendance?${params.toString()}`)
}

// Admin attendance policy
export const getAttendancePolicy = () => apiGet<AttendancePolicyResponse>('/admin/attendance-policy')

export const updateInstitutionAttendancePolicy = (minAttendancePercent: number) =>
  apiPut<AttendancePolicyResponse>('/admin/attendance-policy/institution', { minAttendancePercent })

export const updateSemesterAttendancePolicy = (semesterId: string, minAttendancePercent: number | null) =>
  apiPut<AttendancePolicyResponse>('/admin/attendance-policy/semester', {
    semesterId,
    minAttendancePercent,
  })
