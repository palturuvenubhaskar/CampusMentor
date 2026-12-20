import { apiDelete, apiDownload, apiGet, apiPostForm, apiPutForm } from '@/lib/api/client'
import type { DevelopmentCategory, DevelopmentRecordDto } from '@/lib/api/types'

export type DevelopmentViewerRole = 'ADMIN' | 'HOD' | 'CLASS_MENTOR' | 'STUDENT'

export interface DevelopmentFormPayload {
  category: DevelopmentCategory
  title: string
  organization?: string
  outcome?: string
  startDate?: string
  endDate?: string
  credentialId?: string
  skills?: string
  description?: string
  published: boolean
  evidence?: File | null
}

export const developmentQueryKeys = {
  student: (viewerRole: DevelopmentViewerRole, studentId?: string) =>
    ['development', viewerRole, studentId ?? 'me'] as const,
}

function buildFormData(payload: DevelopmentFormPayload): FormData {
  const form = new FormData()
  form.set('category', payload.category)
  form.set('title', payload.title.trim())
  form.set('published', String(payload.published))
  if (payload.organization?.trim()) form.set('organization', payload.organization.trim())
  if (payload.outcome?.trim()) form.set('outcome', payload.outcome.trim())
  if (payload.startDate?.trim()) form.set('startDate', payload.startDate.trim())
  if (payload.endDate?.trim()) form.set('endDate', payload.endDate.trim())
  if (payload.credentialId?.trim()) form.set('credentialId', payload.credentialId.trim())
  if (payload.skills?.trim()) form.set('skills', payload.skills.trim())
  if (payload.description?.trim()) form.set('description', payload.description.trim())
  if (payload.evidence) form.set('evidence', payload.evidence)
  return form
}

function rolePrefix(role: DevelopmentViewerRole): string {
  switch (role) {
    case 'ADMIN':
      return '/admin'
    case 'HOD':
      return '/hod'
    case 'CLASS_MENTOR':
      return '/mentor'
    case 'STUDENT':
      return '/student/me'
  }
}

export function listDevelopmentRecords(
  viewerRole: DevelopmentViewerRole,
  studentId?: string,
): Promise<DevelopmentRecordDto[]> {
  if (viewerRole === 'STUDENT') {
    return apiGet<DevelopmentRecordDto[]>('/student/me/development')
  }
  return apiGet<DevelopmentRecordDto[]>(`${rolePrefix(viewerRole)}/students/${studentId}/development`)
}

export function createDevelopmentRecord(
  studentId: string,
  payload: DevelopmentFormPayload,
): Promise<DevelopmentRecordDto> {
  return apiPostForm<DevelopmentRecordDto>(
    `/mentor/students/${studentId}/development`,
    buildFormData(payload),
  )
}

export function updateDevelopmentRecord(
  recordId: string,
  payload: DevelopmentFormPayload,
): Promise<DevelopmentRecordDto> {
  return apiPutForm<DevelopmentRecordDto>(
    `/mentor/development/${recordId}`,
    buildFormData(payload),
  )
}

export function deleteDevelopmentRecord(recordId: string): Promise<void> {
  return apiDelete(`/mentor/development/${recordId}`)
}

export function downloadDevelopmentEvidence(
  viewerRole: DevelopmentViewerRole,
  recordId: string,
  fallbackFilename: string,
): Promise<void> {
  return apiDownload(
    `${rolePrefix(viewerRole)}/development/${recordId}/evidence`,
    fallbackFilename,
  )
}
