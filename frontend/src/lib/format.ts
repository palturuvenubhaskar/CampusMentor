import type { Role } from '@/lib/api/types'

const ROLE_LABELS: Record<Role, string> = {
  ADMIN: 'Administrator',
  HOD: 'HOD',
  CLASS_MENTOR: 'Class Mentor',
  STUDENT: 'Student',
}

export function roleLabel(role: Role | string): string {
  return ROLE_LABELS[role as Role] ?? role
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat(undefined, {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}

export function formatDateOnly(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  const parts = value.split('-').map(Number)
  if (parts.length !== 3 || parts.some((part) => Number.isNaN(part))) {
    return value
  }
  const [year, month, day] = parts
  return new Intl.DateTimeFormat(undefined, {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(new Date(Date.UTC(year, month - 1, day)))
}

export function dash(value: string | null | undefined): string {
  return value && value.trim().length > 0 ? value : '—'
}
