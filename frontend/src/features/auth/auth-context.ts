import { createContext, useContext } from 'react'
import type { SessionUser } from '@/lib/api/types'

export interface AuthContextValue {
  user: SessionUser | null
  isLoading: boolean
  error: Error | null
  refetch: () => Promise<unknown>
  login: (username: string, password: string) => Promise<SessionUser>
  logout: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider')
  }
  return context
}
