import { useState } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/auth-context'
import { roleLabel } from '@/lib/format'

interface NavItem {
  to: string
  label: string
  end?: boolean
}

interface NavGroup {
  heading: string
  items: NavItem[]
}

const ADMIN_NAV: NavGroup[] = [
  {
    heading: 'Overview',
    items: [{ to: '/', label: 'Admin overview', end: true }],
  },
  {
    heading: 'Institution',
    items: [
      { to: '/admin/departments', label: 'Departments' },
      { to: '/admin/academic-years', label: 'Academic years' },
      { to: '/admin/semesters', label: 'Semesters' },
      { to: '/admin/branches', label: 'Branches' },
      { to: '/admin/sections', label: 'Sections' },
      { to: '/admin/batches', label: 'Batches' },
      { to: '/admin/subjects', label: 'Subjects' },
      { to: '/admin/attendance-policy', label: 'Attendance policy' },
      { to: '/admin/grading-policy', label: 'Grading policy' },
    ],
  },
  {
    heading: 'People and classes',
    items: [
      { to: '/admin/users', label: 'Users and faculty' },
      { to: '/admin/classes', label: 'Classes and mentors' },
      { to: '/admin/students', label: 'Students' },
    ],
  },
  {
    heading: 'Oversight',
    items: [
      { to: '/admin/reports', label: 'Reports & exports' },
      { to: '/admin/audit-log', label: 'Audit log' },
    ],
  },
]

const ROLE_HOME_LABEL: Record<string, string> = {
  HOD: 'My department',
  CLASS_MENTOR: 'My class',
  STUDENT: 'My profile',
}

function buildRoleNav(role: string): NavGroup[] {
  if (role === 'ADMIN') {
    return ADMIN_NAV
  }
  const items: NavItem[] = [{ to: '/', label: ROLE_HOME_LABEL[role] ?? 'Home', end: true }]
  if (role === 'HOD') {
    items.push({ to: '/hod/students', label: 'Students' })
    items.push({ to: '/hod/academics', label: 'Academics' })
    items.push({ to: '/hod/leave', label: 'Leave requests' })
    items.push({ to: '/hod/mentoring', label: 'Mentoring' })
    items.push({ to: '/hod/reports', label: 'Reports & exports' })
  } else if (role === 'CLASS_MENTOR') {
    items.push({ to: '/mentor/attendance', label: 'Attendance register' })
    items.push({ to: '/mentor/leave', label: 'Leave requests' })
    items.push({ to: '/mentor/academics', label: 'Academics & marks' })
    items.push({ to: '/mentor/mentoring', label: 'Mentoring' })
    items.push({ to: '/mentor/students', label: 'Students' })
    items.push({ to: '/mentor/reports', label: 'Reports & exports' })
  } else if (role === 'STUDENT') {
    items.push({ to: '/student/attendance', label: 'My attendance' })
    items.push({ to: '/student/leave', label: 'Leave requests' })
    items.push({ to: '/student/academics', label: 'My academics' })
    items.push({ to: '/student/mentoring', label: 'Mentoring' })
    items.push({ to: '/student/development', label: 'Development' })
    items.push({ to: '/student/summary', label: 'Summary report' })
  }
  return [{ heading: 'Workspace', items }]
}

function navLinkClass({ isActive }: { isActive: boolean }) {
  return [
    'block rounded-md px-3 py-2 text-sm font-medium transition-colors',
    isActive ? 'bg-primary-soft text-navy' : 'text-muted-foreground hover:bg-secondary hover:text-foreground',
  ].join(' ')
}

export function AppLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [signingOut, setSigningOut] = useState(false)

  if (!user) {
    return null
  }

  const navGroups: NavGroup[] = buildRoleNav(user.role)

  const scopeText =
    user.role === 'ADMIN'
      ? 'Institution-wide access'
      : user.role === 'HOD'
        ? (user.departmentName ?? 'No department assigned')
        : user.role === 'CLASS_MENTOR'
          ? (user.classSectionName ?? 'No class assigned')
          : 'Own records only'

  async function handleSignOut() {
    setSigningOut(true)
    try {
      await logout()
      navigate('/login', { replace: true })
    } finally {
      setSigningOut(false)
    }
  }

  return (
    <div className="min-h-screen md:grid md:grid-cols-[16rem_1fr]">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded-md focus:bg-surface focus:px-3 focus:py-2 focus:text-sm focus:font-medium focus:text-navy focus:shadow-surface"
      >
        Skip to main content
      </a>

      <aside className="border-b border-border bg-surface md:border-b-0 md:border-r">
        <div className="flex items-center gap-2.5 px-5 py-4">
          <div
            aria-hidden="true"
            className="flex h-8 w-8 items-center justify-center rounded-lg bg-navy text-xs font-semibold text-white"
          >
            CM
          </div>
          <div>
            <p translate="no" className="font-display text-sm font-semibold leading-tight text-navy">
              CampusMentor
            </p>
            <p className="text-xs leading-tight text-muted-foreground">College academic operations</p>
          </div>
        </div>

        <div className="mx-3 mb-3 rounded-md border border-border bg-secondary/60 px-3 py-2">
          <p className="text-xs font-semibold text-foreground">{roleLabel(user.role)}</p>
          <p className="mt-0.5 break-words text-xs text-muted-foreground">{scopeText}</p>
        </div>

        <nav aria-label="Primary" className="px-3 pb-4">
          {navGroups.map((group) => (
            <div key={group.heading} className="mb-3 last:mb-0">
              <p className="px-3 pb-1 text-xs font-medium text-muted-foreground">{group.heading}</p>
              <ul className="space-y-0.5">
                {group.items.map((item) => (
                  <li key={item.to}>
                    <NavLink to={item.to} end={item.end} className={navLinkClass}>
                      {item.label}
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>
      </aside>

      <div className="flex min-w-0 flex-col">
        <header className="flex min-h-14 flex-wrap items-center justify-between gap-2 border-b border-border bg-surface px-4 py-2.5 sm:px-6">
          <div className="min-w-0">
            <p className="truncate text-sm font-medium text-navy">{user.fullName}</p>
            <p className="truncate text-xs text-muted-foreground">
              {user.username} · {roleLabel(user.role)}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Link
              to="/change-password"
              className="rounded-md px-2 py-1 text-sm font-medium text-primary-dark underline-offset-4 hover:underline"
            >
              Change password
            </Link>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => void handleSignOut()}
              disabled={signingOut}
              aria-busy={signingOut}
            >
              {signingOut ? 'Signing out…' : 'Sign out'}
            </Button>
          </div>
        </header>
        <main id="main-content" className="flex-1 px-4 py-5 sm:px-6 sm:py-6">
          <div className="mx-auto max-w-7xl space-y-5">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}
