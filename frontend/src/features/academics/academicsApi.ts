import type { QueryClient } from '@tanstack/react-query'
import { apiDownload, apiGet, apiPost, apiPostForm, apiPut } from '@/lib/api/client'
import type {
  ExamDto,
  ExamMarksSheetResponse,
  ExamType,
  GradingPolicyDto,
  HodAcademicsOverviewResponse,
  MarkAuditDto,
  MarksImportCommitResultDto,
  MarksImportPreviewDto,
  MentorAcademicsOverviewResponse,
  PolicyRoundingMode,
  StudentAcademicsResponse,
  SubjectOfferingDto,
} from '@/lib/api/types'

export const academicsQueryKeys = {
  gradingPolicy: ['academics', 'grading-policy'] as const,
  mentorOverview: ['academics', 'mentor', 'overview'] as const,
  mentorExamMarks: (examId: string) => ['academics', 'mentor', 'exam', examId] as const,
  mentorExamAudit: (examId: string) => ['academics', 'mentor', 'audit', examId] as const,
  hodOverview: ['academics', 'hod', 'overview'] as const,
  hodExamMarks: (examId: string) => ['academics', 'hod', 'exam', examId] as const,
  hodExamAudit: (examId: string) => ['academics', 'hod', 'audit', examId] as const,
  studentDetail: (role: string, studentId: string) =>
    ['academics', 'student', role, studentId] as const,
  selfAcademics: ['academics', 'self'] as const,
}

export function invalidateAcademics(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['academics'] })
}

export const getAdminGradingPolicy = () => apiGet<GradingPolicyDto>('/admin/grading-policy')

export const updateAdminGradingPolicy = (body: {
  passMinimumPercentage: number
  creditWeighted: boolean
  roundingScale: number
  roundingMode: PolicyRoundingMode
  bands: {
    letterGrade: string
    gradePoint: number
    minPercentage: number
    maxPercentage: number
    passing: boolean
  }[]
}) => apiPut<GradingPolicyDto>('/admin/grading-policy', body)

export const getMentorAcademicsOverview = () =>
  apiGet<MentorAcademicsOverviewResponse>('/mentor/academics')

export const getMentorGradingPolicy = () =>
  apiGet<GradingPolicyDto>('/mentor/academics/grading-policy')

export const createMentorSubjectOffering = (subjectId: string, credits?: number) =>
  apiPost<SubjectOfferingDto>('/mentor/academics/offerings', {
    subjectId,
    credits: credits ?? null,
  })

export const createMentorExam = (
  offeringId: string,
  body: {
    name: string
    examType: ExamType
    maxMarks: number
    weightagePercent: number
    examDate?: string | null
  },
) => apiPost<ExamDto>(`/mentor/academics/offerings/${offeringId}/exams`, body)

export const getMentorExamMarks = (examId: string) =>
  apiGet<ExamMarksSheetResponse>(`/mentor/academics/exams/${examId}/marks`)

export const saveMentorExamMarks = (
  examId: string,
  entries: { studentId: string; marksObtained: number | null; absent: boolean; remarks?: string | null }[],
  reason?: string,
) =>
  apiPut<ExamMarksSheetResponse>(`/mentor/academics/exams/${examId}/marks`, {
    entries,
    reason: reason || null,
  })

export const getMentorExamAudit = (examId: string) =>
  apiGet<MarkAuditDto[]>(`/mentor/academics/exams/${examId}/audit`)

export const submitMentorExam = (examId: string) =>
  apiPost<ExamDto>(`/mentor/academics/exams/${examId}/submit`, {})

export const reopenMentorExam = (examId: string, remarks: string) =>
  apiPost<ExamDto>(`/mentor/academics/exams/${examId}/reopen`, { remarks })

export const downloadMarksImportTemplate = (examId: string, filename: string) =>
  apiDownload(`/mentor/academics/exams/${examId}/import/template`, filename)

export function previewMarksImport(examId: string, file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return apiPostForm<MarksImportPreviewDto>(`/mentor/academics/exams/${examId}/import/preview`, formData)
}

export const commitMarksImport = (previewId: string) =>
  apiPost<MarksImportCommitResultDto>(`/mentor/academics/imports/${previewId}/commit`, {})

export const getHodAcademicsOverview = () =>
  apiGet<HodAcademicsOverviewResponse>('/hod/academics')

export const getHodExamMarks = (examId: string) =>
  apiGet<ExamMarksSheetResponse>(`/hod/academics/exams/${examId}/marks`)

export const getHodExamAudit = (examId: string) =>
  apiGet<MarkAuditDto[]>(`/hod/academics/exams/${examId}/audit`)

export const verifyHodExam = (examId: string, remarks?: string) =>
  apiPost<ExamDto>(`/hod/academics/exams/${examId}/verify`, remarks ? { remarks } : {})

export const returnHodExam = (examId: string, remarks: string) =>
  apiPost<ExamDto>(`/hod/academics/exams/${examId}/return`, { remarks })

export const getScopedStudentAcademics = (
  role: 'ADMIN' | 'HOD' | 'CLASS_MENTOR',
  studentId: string,
) => {
  const prefix = role === 'ADMIN' ? 'admin' : role === 'HOD' ? 'hod' : 'mentor'
  return apiGet<StudentAcademicsResponse>(`/${prefix}/students/${studentId}/academics`)
}

export const getStudentSelfAcademics = () =>
  apiGet<StudentAcademicsResponse>('/student/me/academics')
