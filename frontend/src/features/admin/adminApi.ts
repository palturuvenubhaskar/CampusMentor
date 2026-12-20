import type { QueryClient } from '@tanstack/react-query'
import { apiDelete, apiGet, apiPatch, apiPost, apiPut } from '@/lib/api/client'
import type {
  AcademicYearDto,
  AuditLogDto,
  BatchDto,
  BranchDto,
  ClassSectionDto,
  CreatedUserResponse,
  DepartmentDto,
  HodAssignmentDto,
  MentorAssignmentDto,
  PilotMetricsDto,
  SectionDto,
  SemesterDto,
  SubjectDto,
  TemporaryPasswordResponse,
  UserDto,
} from '@/lib/api/types'

export const adminQueryKeys = {
  departments: ['admin', 'departments'] as const,
  users: ['admin', 'users'] as const,
  academicYears: ['admin', 'academic-years'] as const,
  semesters: ['admin', 'semesters'] as const,
  branches: ['admin', 'branches'] as const,
  sections: ['admin', 'sections'] as const,
  batches: ['admin', 'batches'] as const,
  subjects: ['admin', 'subjects'] as const,
  classes: ['admin', 'classes'] as const,
  auditLogs: ['admin', 'audit-logs'] as const,
  pilotMetrics: ['admin', 'pilot-metrics'] as const,
  hodHistory: (departmentId: string) => ['admin', 'departments', departmentId, 'hod-history'] as const,
  mentorHistory: (classId: string) => ['admin', 'classes', classId, 'mentor-assignments'] as const,
}

export function invalidateAdmin(queryClient: QueryClient): void {
  void queryClient.invalidateQueries({ queryKey: ['admin'] })
  void queryClient.invalidateQueries({ queryKey: ['hod'] })
  void queryClient.invalidateQueries({ queryKey: ['mentor'] })
}

export interface CodeNameBody {
  code: string
  name: string
}

// Departments
export const listDepartments = () => apiGet<DepartmentDto[]>('/admin/departments')

export const createDepartment = (body: CodeNameBody) =>
  apiPost<DepartmentDto>('/admin/departments', body)

export const updateDepartment = (id: string, body: CodeNameBody) =>
  apiPatch<DepartmentDto>(`/admin/departments/${id}`, body)

export const setDepartmentActive = (id: string, active: boolean) =>
  apiPost<DepartmentDto>(`/admin/departments/${id}/${active ? 'activate' : 'deactivate'}`)

export const assignHod = (departmentId: string, hodUserId: string) =>
  apiPut<DepartmentDto>(`/admin/departments/${departmentId}/hod`, { hodUserId })

export const unassignHod = (departmentId: string) =>
  apiDelete<DepartmentDto>(`/admin/departments/${departmentId}/hod`)

export const listHodHistory = (departmentId: string) =>
  apiGet<HodAssignmentDto[]>(`/admin/departments/${departmentId}/hod-history`)

// Users and faculty
export const listUsers = () => apiGet<UserDto[]>('/admin/users')

export interface CreateUserBody {
  username: string
  fullName: string
  email?: string
  role: 'HOD' | 'CLASS_MENTOR'
  employeeCode: string
  designation?: string
  departmentId: string
  active?: boolean
}

export interface UpdateUserBody {
  fullName: string
  email?: string
  employeeCode: string
  designation?: string
  departmentId: string
}

export const createUser = (body: CreateUserBody) =>
  apiPost<CreatedUserResponse>('/admin/users', body)

export const updateUser = (id: string, body: UpdateUserBody) =>
  apiPatch<UserDto>(`/admin/users/${id}`, body)

export const setUserActive = (id: string, active: boolean) =>
  apiPost<UserDto>(`/admin/users/${id}/${active ? 'activate' : 'deactivate'}`)

export const resetUserPassword = (id: string) =>
  apiPost<TemporaryPasswordResponse>(`/admin/users/${id}/reset-password`)

export type DeletableAdminResource =
  | 'users'
  | 'departments'
  | 'branches'
  | 'academic-years'
  | 'semesters'
  | 'batches'
  | 'subjects'
  | 'sections'
  | 'classes'
  | 'students'

export const deleteAdminRecord = (resource: DeletableAdminResource, id: string) =>
  apiDelete<void>(`/admin/${resource}/${id}`)

export const deleteUser = (id: string) => deleteAdminRecord('users', id)

// Branches
export interface BranchBody extends CodeNameBody {
  departmentId: string
}

export const listBranches = () => apiGet<BranchDto[]>('/admin/branches')

export const createBranch = (body: BranchBody) => apiPost<BranchDto>('/admin/branches', body)

export const updateBranch = (id: string, body: CodeNameBody) =>
  apiPatch<BranchDto>(`/admin/branches/${id}`, body)

export const setBranchActive = (id: string, active: boolean) =>
  apiPost<BranchDto>(`/admin/branches/${id}/${active ? 'activate' : 'deactivate'}`)

// Academic years and semesters
export interface AcademicYearBody {
  name: string
  startDate: string
  endDate: string
}

export const listAcademicYears = () => apiGet<AcademicYearDto[]>('/admin/academic-years')

export const createAcademicYear = (body: AcademicYearBody) =>
  apiPost<AcademicYearDto>('/admin/academic-years', body)

export const updateAcademicYear = (id: string, body: AcademicYearBody) =>
  apiPatch<AcademicYearDto>(`/admin/academic-years/${id}`, body)

export const setAcademicYearActive = (id: string, active: boolean) =>
  apiPost<AcademicYearDto>(`/admin/academic-years/${id}/${active ? 'activate' : 'deactivate'}`)

export interface SemesterBody {
  academicYearId: string
  number: number
}

export const listSemesters = () => apiGet<SemesterDto[]>('/admin/semesters')

export const createSemester = (body: SemesterBody) => apiPost<SemesterDto>('/admin/semesters', body)

export const updateSemester = (id: string, body: SemesterBody) =>
  apiPatch<SemesterDto>(`/admin/semesters/${id}`, body)

export const setSemesterActive = (id: string, active: boolean) =>
  apiPost<SemesterDto>(`/admin/semesters/${id}/${active ? 'activate' : 'deactivate'}`)

// Batches
export interface BatchBody {
  name: string
  startYear: number
  endYear: number
}

export const listBatches = () => apiGet<BatchDto[]>('/admin/batches')

export const createBatch = (body: BatchBody) => apiPost<BatchDto>('/admin/batches', body)

export const updateBatch = (id: string, body: BatchBody) =>
  apiPatch<BatchDto>(`/admin/batches/${id}`, body)

export const setBatchActive = (id: string, active: boolean) =>
  apiPost<BatchDto>(`/admin/batches/${id}/${active ? 'activate' : 'deactivate'}`)

// Subjects
export interface SubjectBody {
  code: string
  name: string
  departmentId: string | null
  credits: number
}

export const listSubjects = () => apiGet<SubjectDto[]>('/admin/subjects')

export const createSubject = (body: SubjectBody) => apiPost<SubjectDto>('/admin/subjects', body)

export const updateSubject = (id: string, body: SubjectBody) =>
  apiPatch<SubjectDto>(`/admin/subjects/${id}`, body)

export const setSubjectActive = (id: string, active: boolean) =>
  apiPost<SubjectDto>(`/admin/subjects/${id}/${active ? 'activate' : 'deactivate'}`)

// Sections
export interface SectionBody {
  branchId: string
  yearOfStudy: number
  name: string
}

export interface SectionUpdateBody {
  yearOfStudy: number
  name: string
}

export const listSections = () => apiGet<SectionDto[]>('/admin/sections')

export const createSection = (body: SectionBody) => apiPost<SectionDto>('/admin/sections', body)

export const updateSection = (id: string, body: SectionUpdateBody) =>
  apiPatch<SectionDto>(`/admin/sections/${id}`, body)

export const setSectionActive = (id: string, active: boolean) =>
  apiPost<SectionDto>(`/admin/sections/${id}/${active ? 'activate' : 'deactivate'}`)

// Classes and mentors
export interface ClassSectionBody {
  sectionId: string
  semesterId: string
  batchId: string
  name: string
}

export const listClasses = () => apiGet<ClassSectionDto[]>('/admin/classes')

export const createClass = (body: ClassSectionBody) =>
  apiPost<ClassSectionDto>('/admin/classes', body)

export const updateClass = (id: string, name: string) =>
  apiPatch<ClassSectionDto>(`/admin/classes/${id}`, { name })

export const setClassActive = (id: string, active: boolean) =>
  apiPost<ClassSectionDto>(`/admin/classes/${id}/${active ? 'activate' : 'deactivate'}`)

export const assignMentor = (classId: string, mentorUserId: string) =>
  apiPut<ClassSectionDto>(`/admin/classes/${classId}/mentor`, { mentorUserId })

export const unassignMentor = (classId: string) =>
  apiDelete<ClassSectionDto>(`/admin/classes/${classId}/mentor`)

export const listMentorHistory = (classId: string) =>
  apiGet<MentorAssignmentDto[]>(`/admin/classes/${classId}/mentor-assignments`)

// Audit & pilot metrics
export const listAuditLogs = () => apiGet<AuditLogDto[]>('/admin/audit-logs')

export const getPilotMetrics = () => apiGet<PilotMetricsDto>('/admin/pilot-metrics')
