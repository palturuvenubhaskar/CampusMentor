import { Navigate } from 'react-router-dom'
import { useAuth } from '@/features/auth/auth-context'
import { AdminOverviewPage } from '@/features/dashboard/AdminOverviewPage'
import { HodHomePage } from '@/features/dashboard/HodHomePage'
import { MentorHomePage } from '@/features/dashboard/MentorHomePage'
import { StudentHomePage } from '@/features/dashboard/StudentHomePage'

export function HomePage() {
  const { user } = useAuth()
  if (!user) {
    return <Navigate to="/login" replace />
  }
  switch (user.role) {
    case 'ADMIN':
      return <AdminOverviewPage />
    case 'HOD':
      return <HodHomePage />
    case 'CLASS_MENTOR':
      return <MentorHomePage />
    case 'STUDENT':
      return <StudentHomePage />
    default:
      return null
  }
}
