import { createBrowserRouter } from 'react-router-dom'
import { AppLayout } from '@/app/layouts/AppLayout'
import { NotFoundPage } from '@/app/routes/NotFoundPage'
import { RequireAuth } from '@/app/routes/RequireAuth'
import { RequireRole } from '@/app/routes/RequireRole'
import { HomePage } from '@/app/routes/HomePage'
import { LoginPage } from '@/features/auth/LoginPage'
import { ChangePasswordPage } from '@/features/auth/ChangePasswordPage'
import { ForgotPasswordPage } from '@/features/auth/ForgotPasswordPage'
import { ResetPasswordPage } from '@/features/auth/ResetPasswordPage'
import { HodHomePage } from '@/features/dashboard/HodHomePage'
import { MentorHomePage } from '@/features/dashboard/MentorHomePage'
import { StudentHomePage } from '@/features/dashboard/StudentHomePage'
import { AdminDepartmentsPage } from '@/features/admin/pages/DepartmentsPage'
import { AdminAcademicYearsPage } from '@/features/admin/pages/AcademicYearsPage'
import { AdminSemestersPage } from '@/features/admin/pages/SemestersPage'
import { AdminBranchesPage } from '@/features/admin/pages/BranchesPage'
import { AdminSectionsPage } from '@/features/admin/pages/SectionsPage'
import { AdminBatchesPage } from '@/features/admin/pages/BatchesPage'
import { AdminSubjectsPage } from '@/features/admin/pages/SubjectsPage'
import { AdminUsersPage } from '@/features/admin/pages/UsersPage'
import { AdminClassesPage } from '@/features/admin/pages/ClassesPage'
import { AttendancePolicyPage } from '@/features/admin/pages/AttendancePolicyPage'
import { GradingPolicyPage } from '@/features/admin/pages/GradingPolicyPage'
import { AdminAuditLogsPage } from '@/features/admin/pages/AuditLogsPage'
import { AdminStudentsPage } from '@/features/students/AdminStudentsPage'
import { AdminStudentImportPage } from '@/features/students/AdminStudentImportPage'
import { ScopedStudentsPage } from '@/features/students/ScopedStudentsPage'
import { StudentProfilePage } from '@/features/students/StudentProfilePage'
import { AttendanceRegisterPage } from '@/features/attendance/AttendanceRegisterPage'
import { StudentAttendancePage } from '@/features/attendance/StudentAttendancePage'
import { HodLeavePage } from '@/features/leave/HodLeavePage'
import { MentorLeavePage } from '@/features/leave/MentorLeavePage'
import { StudentLeavePage } from '@/features/leave/StudentLeavePage'
import { MentorAcademicsPage } from '@/features/academics/MentorAcademicsPage'
import { HodAcademicsPage } from '@/features/academics/HodAcademicsPage'
import { StudentAcademicsPage } from '@/features/academics/StudentAcademicsPage'
import { MentorMentoringPage } from '@/features/mentoring/MentorMentoringPage'
import { HodMentoringPage } from '@/features/mentoring/HodMentoringPage'
import { StudentMentoringPage } from '@/features/mentoring/StudentMentoringPage'
import { StudentDevelopmentPage } from '@/features/development/StudentDevelopmentPage'
import { ReportsPage } from '@/features/reporting/ReportsPage'
import { StudentSummaryPage } from '@/features/reporting/StudentSummaryPage'

export const router = createBrowserRouter([
  {
    path: '/login',
    element: <LoginPage />,
  },
  {
    path: '/forgot-password',
    element: <ForgotPasswordPage />,
  },
  {
    path: '/reset-password',
    element: <ResetPasswordPage />,
  },
  {
    path: '/change-password',
    element: <RequireAuth />,
    children: [
      { index: true, element: <ChangePasswordPage /> },
    ],
  },
  {
    path: '/',
    element: <RequireAuth />,
    children: [
      {
        element: <AppLayout />,
        children: [
          { index: true, element: <HomePage /> },
          {
            path: 'admin',
            element: <RequireRole role="ADMIN" />,
            children: [
              { path: 'departments', element: <AdminDepartmentsPage /> },
              { path: 'academic-years', element: <AdminAcademicYearsPage /> },
              { path: 'semesters', element: <AdminSemestersPage /> },
              { path: 'branches', element: <AdminBranchesPage /> },
              { path: 'sections', element: <AdminSectionsPage /> },
              { path: 'batches', element: <AdminBatchesPage /> },
              { path: 'subjects', element: <AdminSubjectsPage /> },
              { path: 'users', element: <AdminUsersPage /> },
              { path: 'classes', element: <AdminClassesPage /> },
              { path: 'attendance-policy', element: <AttendancePolicyPage /> },
              { path: 'grading-policy', element: <GradingPolicyPage /> },
              { path: 'classes/:classId/attendance', element: <AttendanceRegisterPage mode="admin" /> },
              { path: 'students', element: <AdminStudentsPage /> },
              { path: 'students/import', element: <AdminStudentImportPage /> },
              { path: 'students/:studentId', element: <StudentProfilePage viewerRole="ADMIN" /> },
              { path: 'students/:studentId/summary', element: <StudentSummaryPage viewerRole="ADMIN" /> },
              { path: 'reports', element: <ReportsPage role="ADMIN" /> },
              { path: 'audit-log', element: <AdminAuditLogsPage /> },
            ],
          },
          {
            path: 'hod',
            element: <RequireRole role="HOD" />,
            children: [
              { index: true, element: <HodHomePage /> },
              { path: 'classes/:classId/attendance', element: <AttendanceRegisterPage mode="hod" /> },
              { path: 'academics', element: <HodAcademicsPage /> },
              { path: 'leave', element: <HodLeavePage /> },
              { path: 'mentoring', element: <HodMentoringPage /> },
              { path: 'reports', element: <ReportsPage role="HOD" /> },
              { path: 'students', element: <ScopedStudentsPage scope="HOD" /> },
              { path: 'students/:studentId', element: <StudentProfilePage viewerRole="HOD" /> },
              { path: 'students/:studentId/summary', element: <StudentSummaryPage viewerRole="HOD" /> },
            ],
          },
          {
            path: 'mentor',
            element: <RequireRole role="CLASS_MENTOR" />,
            children: [
              { index: true, element: <MentorHomePage /> },
              { path: 'attendance', element: <AttendanceRegisterPage mode="mentor" /> },
              { path: 'academics', element: <MentorAcademicsPage /> },
              { path: 'leave', element: <MentorLeavePage /> },
              { path: 'mentoring', element: <MentorMentoringPage /> },
              { path: 'reports', element: <ReportsPage role="CLASS_MENTOR" /> },
              { path: 'students', element: <ScopedStudentsPage scope="CLASS_MENTOR" /> },
              { path: 'students/:studentId', element: <StudentProfilePage viewerRole="CLASS_MENTOR" /> },
              { path: 'students/:studentId/summary', element: <StudentSummaryPage viewerRole="CLASS_MENTOR" /> },
            ],
          },
          {
            path: 'student',
            element: <RequireRole role="STUDENT" />,
            children: [
              { index: true, element: <StudentHomePage /> },
              { path: 'attendance', element: <StudentAttendancePage /> },
              { path: 'leave', element: <StudentLeavePage /> },
              { path: 'academics', element: <StudentAcademicsPage /> },
              { path: 'mentoring', element: <StudentMentoringPage /> },
              { path: 'development', element: <StudentDevelopmentPage /> },
              { path: 'summary', element: <StudentSummaryPage viewerRole="STUDENT" /> },
            ],
          },
          { path: '*', element: <NotFoundPage /> },
        ],
      },
    ],
  },
])
