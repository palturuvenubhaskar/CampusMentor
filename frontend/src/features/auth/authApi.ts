import { ApiError, apiGet, apiPost } from '@/lib/api/client'
import type { SessionUser } from '@/lib/api/types'

export async function fetchSession(): Promise<SessionUser | null> {
  try {
    return await apiGet<SessionUser>('/auth/me')
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}

export function loginRequest(username: string, password: string): Promise<SessionUser> {
  return apiPost<SessionUser>('/auth/login', { username, password })
}

export function logoutRequest(): Promise<void> {
  return apiPost<void>('/auth/logout')
}

export function changePasswordRequest(currentPassword: string, newPassword: string): Promise<void> {
  return apiPost<void>('/auth/change-password', { currentPassword, newPassword })
}
