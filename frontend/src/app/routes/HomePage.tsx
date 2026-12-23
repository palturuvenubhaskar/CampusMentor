import { Navigate } from 'react-router-dom'
import { AppLayout } from '@/app/layouts/AppLayout'
import { useAuth } from '@/features/auth/auth-context'
import { AdminOverviewPage } from '@/features/dashboard/AdminOverviewPage'
import { HodHomePage } from '@/features/dashboard/HodHomePage'
import { MentorHomePage } from '@/features/dashboard/MentorHomePage'
import { StudentHomePage } from '@/features/dashboard/StudentHomePage'
import { LandingPage } from '@/features/landing/LandingPage'

export function HomePage() {
  const { user, isLoading } = useAuth()

  if (isLoading) {
    return (
      <main className="flex min-h-screen items-center justify-center bg-background px-4">
        <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
          Loading CampusMentor…
        </p>
      </main>
    )
  }

  if (!user) {
    return <LandingPage />
  }

  if (user.mustChangePassword) {
    return <Navigate to="/change-password" replace />
  }

  let dashboard = null
  switch (user.role) {
    case 'ADMIN':
      dashboard = <AdminOverviewPage />
      break
    case 'HOD':
      dashboard = <HodHomePage />
      break
    case 'CLASS_MENTOR':
      dashboard = <MentorHomePage />
      break
    case 'STUDENT':
      dashboard = <StudentHomePage />
      break
    default:
      dashboard = null
  }

  return <AppLayout>{dashboard}</AppLayout>
}
