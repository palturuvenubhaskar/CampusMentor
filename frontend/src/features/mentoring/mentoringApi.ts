import type { QueryClient } from '@tanstack/react-query'
import { apiGet, apiPatch, apiPost, apiPut } from '@/lib/api/client'
import type {
  MeetingType,
  MentoringActionItemDto,
  MentoringSessionDto,
  MentoringStatus,
  StudentMentoringSessionDto,
} from '@/lib/api/types'

export const mentoringQueryKeys = {
  mentorClass: ['mentoring', 'mentor', 'class'] as const,
  hodDepartment: (classSectionId?: string) =>
    ['mentoring', 'hod', 'department', classSectionId ?? 'ALL'] as const,
  studentDetail: (role: string, studentId: string) =>
    ['mentoring', 'student', role, studentId] as const,
  selfMentoring: ['mentoring', 'self'] as const,
}

export function invalidateMentoring(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['mentoring'] })
  void queryClient.invalidateQueries({ queryKey: ['mentor', 'dashboard'] })
}

export const listMentorClassMentoring = () =>
  apiGet<MentoringSessionDto[]>('/mentor/mentoring')

export const listScopedStudentMentoring = (
  role: 'ADMIN' | 'HOD' | 'CLASS_MENTOR',
  studentId: string,
) => {
  const prefix = role === 'ADMIN' ? 'admin' : role === 'HOD' ? 'hod' : 'mentor'
  return apiGet<MentoringSessionDto[]>(`/${prefix}/students/${studentId}/mentoring`)
}

export const createMentoringSession = (
  studentId: string,
  body: {
    sessionDate: string
    meetingType: MeetingType
    discussionSummary: string
    internalNotes?: string | null
    studentActionPlan?: string | null
    shareWithStudent: boolean
    followUpDate?: string | null
    status: MentoringStatus
    actionItems: { title: string; dueDate?: string | null }[]
  },
) => apiPost<MentoringSessionDto>(`/mentor/students/${studentId}/mentoring`, body)

export const updateMentoringSession = (
  sessionId: string,
  body: {
    sessionDate: string
    meetingType: MeetingType
    discussionSummary: string
    internalNotes?: string | null
    studentActionPlan?: string | null
    shareWithStudent: boolean
    followUpDate?: string | null
    status: MentoringStatus
  },
) => apiPut<MentoringSessionDto>(`/mentor/mentoring/${sessionId}`, body)

export const updateMentoringActionItemStatus = (itemId: string, status: MentoringStatus) =>
  apiPatch<MentoringActionItemDto>(`/mentor/mentoring/action-items/${itemId}`, { status })

export const listHodDepartmentMentoring = (classSectionId?: string) =>
  apiGet<MentoringSessionDto[]>(
    `/hod/mentoring${classSectionId ? `?classSectionId=${classSectionId}` : ''}`,
  )

export const getStudentSelfMentoring = () =>
  apiGet<StudentMentoringSessionDto[]>('/student/me/mentoring')
