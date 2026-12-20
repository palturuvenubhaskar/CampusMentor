import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '@/features/auth/auth-context'
import type { Role } from '@/lib/api/types'

export function RequireRole({ role }: { role: Role }) {
  const { user } = useAuth()
  if (!user) {
    return null
  }
  if (user.role !== role) {
    return <Navigate to="/" replace />
  }
  return <Outlet />
}
