import type { QueryClient } from '@tanstack/react-query'
import { apiDelete, apiDownload, apiGet, apiPatch, apiPost, apiPostForm } from '@/lib/api/client'
import type { TemporaryPasswordResponse } from '@/lib/api/types'
import type {
  CreatedStudentResponse,
  StudentImportCommitResultDto,
  StudentImportPreviewDto,
  StudentProfileDto,
  StudentSelfProfileDto,
  StudentSummaryDto,
} from '@/lib/api/types'

export const studentQueryKeys = {
  adminList: ['students', 'admin'] as const,
  adminDetail: (id: string) => ['students', 'admin', id] as const,
  mentorList: ['students', 'mentor'] as const,
  mentorDetail: (id: string) => ['students', 'mentor', id] as const,
  hodList: ['students', 'hod'] as const,
  hodDetail: (id: string) => ['students', 'hod', id] as const,
  selfProfile: ['student', 'me', 'profile'] as const,
}

export function invalidateStudents(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['students'] })
  void queryClient.invalidateQueries({ queryKey: ['admin'] })
  void queryClient.invalidateQueries({ queryKey: ['hod'] })
  void queryClient.invalidateQueries({ queryKey: ['mentor'] })
}

export interface CreateStudentBody {
  username: string
  admissionNumber: string
  fullName: string
  classSectionId: string
  rollNumber: string
  dateOfBirth?: string
  gender?: string
  phone?: string
  email?: string
  address?: string
  active?: boolean
  guardianName?: string
  guardianRelationship?: string
  guardianPhone?: string
  guardianEmail?: string
}

export interface UpdateStudentBody {
  fullName: string
  dateOfBirth?: string
  gender?: string
  phone?: string
  email?: string
  address?: string
  guardianName?: string
  guardianRelationship?: string
  guardianPhone?: string
  guardianEmail?: string
}

export interface TransitionEnrollmentBody {
  classSectionId: string
  rollNumber: string
  reason: string
}

// Admin student management
export const listAdminStudents = () => apiGet<StudentSummaryDto[]>('/admin/students')

export const getAdminStudent = (id: string) => apiGet<StudentProfileDto>(`/admin/students/${id}`)

export const createStudent = (body: CreateStudentBody) =>
  apiPost<CreatedStudentResponse>('/admin/students', body)

export const updateStudent = (id: string, body: UpdateStudentBody) =>
  apiPatch<StudentProfileDto>(`/admin/students/${id}`, body)

export const deleteStudent = (id: string) => apiDelete<void>(`/admin/students/${id}`)

export const transitionStudentEnrollment = (id: string, body: TransitionEnrollmentBody) =>
  apiPost<StudentProfileDto>(`/admin/students/${id}/enrollments`, body)

export const setStudentActive = (id: string, active: boolean) =>
  apiPost<StudentProfileDto>(`/admin/students/${id}/${active ? 'activate' : 'deactivate'}`)

export const resetStudentPassword = (id: string) =>
  apiPost<TemporaryPasswordResponse>(`/admin/students/${id}/reset-password`)

// Admin Excel import
export const downloadStudentImportTemplate = () =>
  apiDownload('/admin/students/import/template', 'student-import-template.xlsx')

export const previewStudentImport = (classSectionId: string, file: File) => {
  const formData = new FormData()
  formData.append('file', file)
  return apiPostForm<StudentImportPreviewDto>(
    `/admin/students/import/preview?classSectionId=${encodeURIComponent(classSectionId)}`,
    formData,
  )
}

export const commitStudentImport = (previewId: string) =>
  apiPost<StudentImportCommitResultDto>(`/admin/students/import/${previewId}/commit`)

// Mentor & HOD scoped views
export const listMentorStudents = () => apiGet<StudentSummaryDto[]>('/mentor/students')

export const getMentorStudent = (id: string) => apiGet<StudentProfileDto>(`/mentor/students/${id}`)

export const listHodStudents = () => apiGet<StudentSummaryDto[]>('/hod/students')

export const getHodStudent = (id: string) => apiGet<StudentProfileDto>(`/hod/students/${id}`)

// Student self-service
export const getStudentSelfProfile = () => apiGet<StudentSelfProfileDto>('/student/me/profile')
