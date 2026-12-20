export type Role = 'ADMIN' | 'HOD' | 'CLASS_MENTOR' | 'STUDENT'

export interface SessionUser {
  userId: string
  username: string
  fullName: string
  email: string | null
  role: Role
  mustChangePassword: boolean
  departmentId: string | null
  departmentName: string | null
  classSectionId: string | null
  classSectionName: string | null
}

export interface UserDto {
  id: string
  username: string
  fullName: string
  email: string | null
  role: Role
  active: boolean
  mustChangePassword: boolean
  employeeCode: string | null
  designation: string | null
  departmentId: string | null
  departmentName: string | null
  classSectionId: string | null
  classSectionName: string | null
  hodDepartmentId: string | null
  hodDepartmentName: string | null
  createdAt: string
}

export interface CreatedUserResponse {
  user: UserDto
  temporaryPassword: string
}

export interface TemporaryPasswordResponse {
  temporaryPassword: string
}

export interface DepartmentDto {
  id: string
  code: string
  name: string
  active: boolean
  hodUserId: string | null
  hodName: string | null
  hodUsername: string | null
  createdAt: string
}

export interface HodAssignmentDto {
  id: string
  departmentId: string
  departmentName: string
  hodUserId: string
  hodName: string
  hodUsername: string | null
  assignedAt: string
  endedAt: string | null
  endReason: string | null
}

export interface BranchDto {
  id: string
  departmentId: string
  departmentCode: string | null
  departmentName: string | null
  code: string
  name: string
  active: boolean
  createdAt: string
}

export interface AcademicYearDto {
  id: string
  name: string
  startDate: string
  endDate: string
  active: boolean
  createdAt: string
}

export interface SemesterDto {
  id: string
  academicYearId: string
  academicYearName: string | null
  number: number
  active: boolean
  createdAt: string
}

export interface BatchDto {
  id: string
  name: string
  startYear: number
  endYear: number
  active: boolean
  createdAt: string
}

export interface SubjectDto {
  id: string
  code: string
  name: string
  departmentId: string | null
  departmentName: string | null
  credits: number
  active: boolean
  createdAt: string
}

export interface SectionDto {
  id: string
  branchId: string
  branchCode: string
  branchName: string | null
  departmentId: string | null
  departmentCode: string | null
  departmentName: string | null
  yearOfStudy: number
  name: string
  displayName: string
  active: boolean
  createdAt: string
}

export interface ClassSectionDto {
  id: string
  name: string
  sectionId: string
  branchId: string | null
  branchCode: string | null
  branchName: string | null
  departmentId: string | null
  departmentCode: string | null
  departmentName: string | null
  academicYearId: string | null
  academicYearName: string | null
  semesterId: string
  semesterNumber: number
  batchId: string
  batchName: string | null
  yearOfStudy: number
  sectionName: string | null
  active: boolean
  mentorUserId: string | null
  mentorName: string | null
  mentorUsername: string | null
  mentorAssignedAt: string | null
  createdAt: string
}

export interface MentorAssignmentDto {
  id: string
  classSectionId: string
  classSectionName: string
  mentorUserId: string
  mentorName: string
  mentorUsername: string | null
  assignedAt: string
  endedAt: string | null
  endReason: string | null
}

export interface AuditLogDto {
  id: string
  actorUsername: string | null
  action: string
  targetType: string
  targetId: string
  beforeState: string | null
  afterState: string | null
  reason: string | null
  createdAt: string
}

export interface HodDepartmentOverview {
  departmentId: string
  departmentCode: string
  departmentName: string
  hodFullName: string
  hodUsername: string
  branches: BranchDto[]
  classes: ClassSectionDto[]
  faculty: UserDto[]
}

export interface StudentSummaryDto {
  id: string
  userId: string
  username: string
  admissionNumber: string
  fullName: string
  active: boolean
  mustChangePassword: boolean
  classSectionId: string | null
  classSectionName: string | null
  departmentId: string | null
  departmentCode: string | null
  departmentName: string | null
  branchCode: string | null
  semesterNumber: number | null
  rollNumber: string | null
  createdAt: string
}

export interface GuardianDto {
  id: string
  name: string
  relationship: string
  phone: string | null
  email: string | null
  primary: boolean
}

export interface EnrollmentHistoryDto {
  id: string
  classSectionId: string
  classSectionName: string
  departmentCode: string | null
  departmentName: string | null
  branchCode: string | null
  branchName: string | null
  academicYearName: string | null
  semesterNumber: number | null
  batchName: string | null
  yearOfStudy: number | null
  sectionName: string | null
  rollNumber: string
  startedAt: string
  endedAt: string | null
  endReason: string | null
}

export interface StudentDocumentDto {
  id: string
  category: string
  originalFilename: string
  contentType: string
  sizeBytes: number
  uploadedAt: string
  accessClassification: string
}

export interface StudentProfileDto {
  id: string
  userId: string
  username: string
  admissionNumber: string
  fullName: string
  active: boolean
  mustChangePassword: boolean
  dateOfBirth: string | null
  gender: string | null
  phone: string | null
  email: string | null
  address: string | null
  currentEnrollment: EnrollmentHistoryDto | null
  enrollments: EnrollmentHistoryDto[]
  guardians: GuardianDto[]
  documents: StudentDocumentDto[]
  canEdit: boolean
  createdAt: string
}

export interface StudentSelfProfileDto {
  id: string
  username: string
  admissionNumber: string
  fullName: string
  active: boolean
  dateOfBirth: string | null
  gender: string | null
  phone: string | null
  email: string | null
  address: string | null
  currentEnrollment: EnrollmentHistoryDto | null
  enrollments: EnrollmentHistoryDto[]
  guardians: GuardianDto[]
  readOnly: boolean
  createdAt: string
}

export interface CreatedStudentResponse {
  student: StudentProfileDto
  temporaryPassword: string
}

export type StudentImportRowStatus = 'VALID' | 'DUPLICATE' | 'ERROR'

export interface StudentImportRowDto {
  rowNumber: number
  admissionNumber: string
  rollNumber: string
  fullName: string
  username: string
  email: string | null
  phone: string | null
  dateOfBirth: string | null
  gender: string | null
  guardianName: string | null
  status: StudentImportRowStatus
  errors: string[]
}

export interface StudentImportPreviewDto {
  previewId: string
  classSectionId: string
  classSectionName: string
  totalRows: number
  validCount: number
  duplicateCount: number
  errorCount: number
  canCommit: boolean
  headerErrors: string[]
  rows: StudentImportRowDto[]
  expiresAt: string
}

export interface ImportedStudentCredentialDto {
  studentId: string
  admissionNumber: string
  rollNumber: string
  fullName: string
  username: string
  temporaryPassword: string
}

export interface StudentImportCommitResultDto {
  classSectionId: string
  classSectionName: string
  createdCount: number
  skippedCount: number
  failedCount: number
  createdStudents: ImportedStudentCredentialDto[]
}

export type AttendanceStatus = 'P' | 'A' | 'L' | 'H'

export interface AttendanceStats {
  presentCount: number
  absentCount: number
  approvedLeaveCount: number
  holidayCount: number
  notMarkedCount: number
  workingDaysMarked: number
  officialPercentage: number | null
  thresholdPercent: number
  belowThreshold: boolean
}

export interface SemesterPolicyOverrideDto {
  semesterId: string
  academicYearName: string | null
  semesterNumber: number
  minAttendancePercent: number
  updatedAt: string
}

export interface AttendancePolicyResponse {
  institutionMinPercent: number
  institutionUpdatedAt: string | null
  semesterOverrides: SemesterPolicyOverrideDto[]
}

export interface MonthlyRegisterRowDto {
  studentId: string
  admissionNumber: string
  rollNumber: string
  fullName: string
  active: boolean
  statuses: Record<string, AttendanceStatus>
  stats: AttendanceStats
}

export interface MonthlyRegisterResponse {
  classSection: ClassSectionDto
  year: number
  month: number
  daysInMonth: number
  thresholdPercent: number
  canEdit: boolean
  students: MonthlyRegisterRowDto[]
}

export type BulkDayActionType =
  | 'MARK_UNMARKED_PRESENT'
  | 'MARK_ALL_PRESENT'
  | 'MARK_DAY_HOLIDAY'
  | 'CLEAR_DAY'

export interface AttendanceAuditDto {
  id: string
  studentId: string
  rollNumber: string
  studentName: string
  attendanceDate: string
  actorUsername: string | null
  previousStatus: AttendanceStatus | null
  newStatus: AttendanceStatus | null
  reason: string | null
  changedAt: string
}

export interface DailyAttendanceEntryDto {
  date: string
  status: AttendanceStatus
}

export interface MonthlyAttendanceBreakdownDto {
  year: number
  month: number
  presentCount: number
  absentCount: number
  approvedLeaveCount: number
  holidayCount: number
  officialPercentage: number | null
  belowThreshold: boolean
}

export interface StudentEnrollmentOptionDto {
  classSectionId: string
  classSectionName: string
  academicYearName: string | null
  semesterNumber: number | null
  rollNumber: string
  active: boolean
}

export interface StudentAttendanceResponse {
  studentId: string
  studentName: string
  admissionNumber: string
  classSectionId: string
  classSectionName: string
  academicYearName: string | null
  semesterNumber: number | null
  rollNumber: string
  thresholdPercent: number
  year: number
  month: number
  daysInMonth: number
  overallStats: AttendanceStats
  monthlyStats: AttendanceStats
  dailyRecords: DailyAttendanceEntryDto[]
  monthlyBreakdown: MonthlyAttendanceBreakdownDto[]
  availableEnrollments: StudentEnrollmentOptionDto[]
}

export interface LowAttendanceStudentDto {
  studentId: string
  admissionNumber: string
  rollNumber: string
  fullName: string
  presentCount: number
  absentCount: number
  approvedLeaveCount: number
  officialPercentage: number
}

export interface MentorDashboardResponse {
  classSection: ClassSectionDto
  studentCount: number
  todayDate: string
  todayMarkedCount: number
  todayPresentCount: number
  todayAbsentCount: number
  todayLeaveCount: number
  todayHolidayCount: number
  todayNotMarkedCount: number
  averageAttendancePercent: number | null
  thresholdPercent: number
  pendingLeaveCount: number
  upcomingFollowUpCount: number
  lowAttendanceStudents: LowAttendanceStudentDto[]
}

export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

export type ConflictResolution = 'PENDING' | 'REPLACE_WITH_L' | 'KEEP_EXISTING' | 'CANCELLED'

export type LeaveDecisionAction =
  | 'SUBMITTED'
  | 'APPROVED'
  | 'REJECTED'
  | 'CONFLICT_RESOLVED'
  | 'DATES_MODIFIED'
  | 'CANCELLED'

export interface LeaveDocumentDto {
  id: string
  filename: string
  contentType: string
  sizeBytes: number
  uploadedAt: string
}

export interface LeaveDecisionHistoryDto {
  id: string
  action: LeaveDecisionAction
  previousStatus: LeaveStatus | null
  newStatus: LeaveStatus
  actorUsername: string | null
  remarks: string | null
  actedAt: string
}

export interface LeaveConflictDto {
  id: string
  conflictDate: string
  existingStatus: AttendanceStatus
  resolution: ConflictResolution
  resolvedByUsername: string | null
  resolutionReason: string | null
  resolvedAt: string | null
}

export interface LeaveRequestDto {
  id: string
  studentId: string
  studentName: string
  admissionNumber: string
  rollNumber: string
  classSectionId: string
  classSectionName: string
  startDate: string
  endDate: string
  dayCount: number
  reason: string
  status: LeaveStatus
  supportingDocument: LeaveDocumentDto | null
  reviewedByUsername: string | null
  reviewedAt: string | null
  reviewerRemarks: string | null
  cancelledByUsername: string | null
  cancelledAt: string | null
  cancellationReason: string | null
  createdAt: string
  updatedAt: string
  conflicts: LeaveConflictDto[]
  history: LeaveDecisionHistoryDto[]
}

export type ExamType = 'INTERNAL' | 'ASSIGNMENT' | 'LAB' | 'SEMESTER_EXAM'
export type ExamVerificationStatus = 'DRAFT' | 'SUBMITTED' | 'VERIFIED' | 'RETURNED'
export type BacklogStatus = 'OPEN' | 'CLEARED'
export type PolicyRoundingMode = 'HALF_UP' | 'HALF_EVEN' | 'DOWN' | 'UP'

export interface GradeBandDto {
  id: string
  letterGrade: string
  gradePoint: number
  minPercentage: number
  maxPercentage: number
  passing: boolean
  sortOrder: number
}

export interface GradingPolicyDto {
  id: string
  passMinimumPercentage: number
  creditWeighted: boolean
  roundingScale: number
  roundingMode: PolicyRoundingMode
  updatedAt: string
  bands: GradeBandDto[]
}

export interface ExamDto {
  id: string
  subjectOfferingId: string
  name: string
  examType: ExamType
  maxMarks: number
  weightagePercent: number
  examDate: string | null
  verificationStatus: ExamVerificationStatus
  submittedAt: string | null
  verifiedByUsername: string | null
  verifiedAt: string | null
  verificationRemarks: string | null
  markedCount: number
  studentCount: number
}

export interface SubjectOfferingDto {
  id: string
  classSectionId: string
  subjectId: string
  subjectCode: string
  subjectName: string
  credits: number
  exams: ExamDto[]
}

export interface ExamMarkRowDto {
  studentId: string
  admissionNumber: string
  rollNumber: string
  fullName: string
  marksObtained: number | null
  absent: boolean
  remarks: string | null
  updatedAt: string | null
}

export interface ExamMarksSheetResponse {
  exam: ExamDto
  subjectOffering: SubjectOfferingDto
  classSectionName: string
  canEdit: boolean
  rows: ExamMarkRowDto[]
}

export interface MarkAuditDto {
  id: string
  studentId: string
  rollNumber: string
  studentName: string
  previousMarks: number | null
  previousAbsent: boolean | null
  newMarks: number | null
  newAbsent: boolean
  actorUsername: string | null
  reason: string | null
  changedAt: string
}

export interface StudentExamScoreDto {
  examId: string
  examName: string
  examType: ExamType
  maxMarks: number
  weightagePercent: number
  verificationStatus: ExamVerificationStatus
  marksObtained: number | null
  absent: boolean
  remarks: string | null
}

export interface StudentSubjectSummaryDto {
  subjectOfferingId: string
  subjectCode: string
  subjectName: string
  credits: number
  percentage: number | null
  letterGrade: string | null
  gradePoint: number | null
  passed: boolean
  evaluated: boolean
  exams: StudentExamScoreDto[]
}

export interface StudentSemesterAcademicsDto {
  classSectionId: string
  classSectionName: string
  academicYearName: string | null
  semesterNumber: number | null
  activeEnrollment: boolean
  sgpa: number | null
  totalCredits: number
  earnedCredits: number
  backlogCount: number
  subjects: StudentSubjectSummaryDto[]
}

export interface BacklogDto {
  id: string
  classSectionId: string
  classSectionName: string
  subjectOfferingId: string
  subjectCode: string
  subjectName: string
  status: BacklogStatus
  remarks: string | null
  recordedAt: string
  clearedAt: string | null
}

export interface StudentAcademicsResponse {
  studentId: string
  studentName: string
  admissionNumber: string
  cgpa: number | null
  totalCredits: number
  earnedCredits: number
  openBacklogCount: number
  creditWeightedPolicy: boolean
  semesters: StudentSemesterAcademicsDto[]
  backlogs: BacklogDto[]
}

export interface MentorAcademicsOverviewResponse {
  classSectionId: string
  classSectionName: string
  availableSubjects: SubjectDto[]
  offerings: SubjectOfferingDto[]
}

export interface HodClassAcademicsSummaryDto {
  classSectionId: string
  classSectionName: string
  semesterNumber: number
  mentorName: string | null
  offeringCount: number
  draftExamCount: number
  submittedExamCount: number
  verifiedExamCount: number
  returnedExamCount: number
  openBacklogCount: number
}

export interface HodExamQueueItemDto {
  examId: string
  classSectionId: string
  classSectionName: string
  subjectCode: string
  subjectName: string
  examName: string
  examType: ExamType
  maxMarks: number
  verificationStatus: ExamVerificationStatus
  submittedAt: string | null
  verifiedByUsername: string | null
  verifiedAt: string | null
  verificationRemarks: string | null
}

export interface HodAcademicsOverviewResponse {
  departmentName: string
  classes: HodClassAcademicsSummaryDto[]
  exams: HodExamQueueItemDto[]
}

export interface MarksImportRowDto {
  rowNumber: number
  rollNumber: string
  admissionNumber: string
  studentName: string
  marksObtained: number | null
  absent: boolean
  remarks: string
  status: 'VALID' | 'DUPLICATE' | 'ERROR'
  errors: string[]
}

export interface MarksImportPreviewDto {
  previewId: string
  examId: string
  examName: string
  maxMarks: number
  totalRows: number
  validCount: number
  duplicateCount: number
  errorCount: number
  canCommit: boolean
  headerErrors: string[]
  rows: MarksImportRowDto[]
  expiresAt: string
}

export interface MarksImportCommitResultDto {
  examId: string
  examName: string
  savedCount: number
}

export type MeetingType = 'IN_PERSON' | 'PHONE' | 'VIDEO' | 'GROUP'
export type MentoringStatus = 'OPEN' | 'IN_PROGRESS' | 'COMPLETED'

export interface MentoringActionItemDto {
  id: string
  title: string
  dueDate: string | null
  status: MentoringStatus
  completedAt: string | null
}

export interface MentoringSessionDto {
  id: string
  studentId: string
  studentName: string
  rollNumber: string
  classSectionId: string
  classSectionName: string
  mentorUsername: string
  sessionDate: string
  meetingType: MeetingType
  discussionSummary: string
  internalNotes: string | null
  studentActionPlan: string | null
  shareWithStudent: boolean
  followUpDate: string | null
  status: MentoringStatus
  createdAt: string
  updatedAt: string
  actionItems: MentoringActionItemDto[]
}

export interface StudentMentoringSessionDto {
  id: string
  classSectionName: string
  mentorUsername: string
  sessionDate: string
  meetingType: MeetingType
  studentActionPlan: string | null
  followUpDate: string | null
  status: MentoringStatus
  actionItems: MentoringActionItemDto[]
}

export type DevelopmentCategory =
  | 'COURSE'
  | 'CERTIFICATION'
  | 'ACHIEVEMENT'
  | 'INTERNSHIP'
  | 'PROJECT'

export interface EvidenceFileDto {
  id: string
  filename: string
  contentType: string
  sizeBytes: number
  uploadedAt: string
}

export interface DevelopmentRecordDto {
  id: string
  studentId: string
  studentName: string
  classSectionId: string
  classSectionName: string
  category: DevelopmentCategory
  title: string
  organization: string | null
  outcome: string | null
  startDate: string | null
  endDate: string | null
  credentialId: string | null
  skills: string | null
  description: string | null
  published: boolean
  evidence: EvidenceFileDto | null
  createdByUsername: string | null
  createdAt: string
  updatedAt: string
}

export type ReportType =
  | 'ATTENDANCE'
  | 'ACADEMIC_PERFORMANCE'
  | 'BACKLOGS'
  | 'MENTORING_ACTIVITY'
  | 'DEVELOPMENT'

export interface SummaryMetric {
  label: string
  value: string
}

export interface TabularReportDto {
  reportType: ReportType
  title: string
  scopeLabel: string
  generatedAt: string
  policyNotes: string[]
  metrics: SummaryMetric[]
  columns: string[]
  rows: string[][]
}

export interface EnrollmentSummaryRow {
  className: string
  academicYearName: string | null
  semesterNumber: number | null
  rollNumber: string
  active: boolean
}

export interface MentoringSummaryRow {
  sessionDate: string
  meetingType: MeetingType
  status: MentoringStatus
  followUpDate: string | null
  studentActionPlan: string | null
}

export interface DevelopmentSummaryRow {
  category: DevelopmentCategory
  title: string
  organization: string | null
  outcome: string | null
  startDate: string | null
  endDate: string | null
  published: boolean
}

export interface StudentSummaryReportDto {
  studentId: string
  fullName: string
  admissionNumber: string
  activeClassName: string | null
  rollNumber: string | null
  generatedAt: string
  enrollments: EnrollmentSummaryRow[]
  overallAttendance: AttendanceStats
  academics: StudentAcademicsResponse
  mentoringSessions: MentoringSummaryRow[]
  developmentRecords: DevelopmentSummaryRow[]
}

export interface PilotMetricsDto {
  activeStudents: number
  profilesWithCoreData: number
  profileCompletenessPercent: number | null
  totalAttendanceEntries: number
  attendanceCorrections: number
  firstPassAttendancePercent: number | null
  pendingLeaveRequests: number
  decidedLeaveRequests: number
  averageLeaveTurnaroundHours: number | null
  totalMentoringSessions: number
  completedMentoringSessions: number
  auditLogCount: number
  forbiddenAccessCount: number
  rateLimitedLoginCount: number
  measuredAt: string
}
