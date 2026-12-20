import { apiGet } from '@/lib/api/client'
import type { ClassSectionDto, HodDepartmentOverview, SessionUser } from '@/lib/api/types'

export const getHodDepartment = () => apiGet<HodDepartmentOverview>('/hod/department')

export const getMentorClass = () => apiGet<ClassSectionDto>('/mentor/class')

export const getStudentSelf = () => apiGet<SessionUser>('/student/me')
