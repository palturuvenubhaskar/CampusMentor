import type { QueryClient } from '@tanstack/react-query'
import { apiDownload, apiGet, apiPost, apiPostForm, apiPut } from '@/lib/api/client'
import type { ConflictResolution, LeaveRequestDto, LeaveStatus } from '@/lib/api/types'

export const leaveQueryKeys = {
  studentList: ['leave', 'student'] as const,
  mentorList: (status?: LeaveStatus, unresolvedConflictsOnly?: boolean) =>
    ['leave', 'mentor', status ?? 'ALL', Boolean(unresolvedConflictsOnly)] as const,
  hodList: (classSectionId?: string, status?: LeaveStatus) =>
    ['leave', 'hod', classSectionId ?? 'ALL', status ?? 'ALL'] as const,
}

export function invalidateLeave(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['leave'] })
  void queryClient.invalidateQueries({ queryKey: ['attendance'] })
  void queryClient.invalidateQueries({ queryKey: ['mentor', 'dashboard'] })
}

export const listStudentLeaveRequests = () =>
  apiGet<LeaveRequestDto[]>('/student/me/leave-requests')

export function submitStudentLeaveRequest(input: {
  startDate: string
  endDate: string
  reason: string
  attachment?: File | null
}) {
  const formData = new FormData()
  formData.append('startDate', input.startDate)
  formData.append('endDate', input.endDate)
  formData.append('reason', input.reason)
  if (input.attachment) {
    formData.append('attachment', input.attachment)
  }
  return apiPostForm<LeaveRequestDto>('/student/me/leave-requests', formData)
}

export const cancelStudentPendingLeave = (leaveRequestId: string, reason?: string) =>
  apiPost<LeaveRequestDto>(`/student/me/leave-requests/${leaveRequestId}/cancel`, reason ? { reason } : {})

export const downloadStudentLeaveAttachment = (leaveRequestId: string, filename: string) =>
  apiDownload(`/student/me/leave-requests/${leaveRequestId}/attachment`, filename)

export const listMentorLeaveRequests = (status?: LeaveStatus, unresolvedConflictsOnly = false) => {
  const params = new URLSearchParams()
  if (status) params.set('status', status)
  if (unresolvedConflictsOnly) params.set('unresolvedConflictsOnly', 'true')
  const qs = params.toString()
  return apiGet<LeaveRequestDto[]>(`/mentor/leave-requests${qs ? `?${qs}` : ''}`)
}

export const approveLeaveRequest = (leaveRequestId: string, remarks?: string) =>
  apiPost<LeaveRequestDto>(`/mentor/leave-requests/${leaveRequestId}/approve`, remarks ? { remarks } : {})

export const rejectLeaveRequest = (leaveRequestId: string, remarks: string) =>
  apiPost<LeaveRequestDto>(`/mentor/leave-requests/${leaveRequestId}/reject`, { remarks })

export const resolveLeaveConflict = (
  leaveRequestId: string,
  conflictId: string,
  resolution: Extract<ConflictResolution, 'REPLACE_WITH_L' | 'KEEP_EXISTING'>,
  reason: string,
) =>
  apiPost<LeaveRequestDto>(`/mentor/leave-requests/${leaveRequestId}/conflicts/${conflictId}/resolve`, {
    resolution,
    reason,
  })

export const adjustApprovedLeaveDates = (
  leaveRequestId: string,
  startDate: string,
  endDate: string,
  reason: string,
) =>
  apiPut<LeaveRequestDto>(`/mentor/leave-requests/${leaveRequestId}/dates`, {
    startDate,
    endDate,
    reason,
  })

export const reverseApprovedLeave = (leaveRequestId: string, reason: string) =>
  apiPost<LeaveRequestDto>(`/mentor/leave-requests/${leaveRequestId}/reverse`, { reason })

export const downloadMentorLeaveAttachment = (leaveRequestId: string, filename: string) =>
  apiDownload(`/mentor/leave-requests/${leaveRequestId}/attachment`, filename)

export const listHodLeaveRequests = (classSectionId?: string, status?: LeaveStatus) => {
  const params = new URLSearchParams()
  if (classSectionId) params.set('classSectionId', classSectionId)
  if (status) params.set('status', status)
  const qs = params.toString()
  return apiGet<LeaveRequestDto[]>(`/hod/leave-requests${qs ? `?${qs}` : ''}`)
}

export const downloadHodLeaveAttachment = (leaveRequestId: string, filename: string) =>
  apiDownload(`/hod/leave-requests/${leaveRequestId}/attachment`, filename)
