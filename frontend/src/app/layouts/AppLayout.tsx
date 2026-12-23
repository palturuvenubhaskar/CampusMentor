import { useEffect, useState, type ElementType, type ReactNode } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import {
  Award,
  BarChart3,
  BookOpen,
  Building2,
  CalendarDays,
  CalendarRange,
  ChevronDown,
  ClipboardCheck,
  ClipboardList,
  FileText,
  FolderKanban,
  GitBranch,
  GraduationCap,
  KeyRound,
  LayoutDashboard,
  Layers,
  LogOut,
  Menu,
  MessageSquare,
  ScrollText,
  ShieldCheck,
  UserRound,
  Users,
  X,
} from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/auth-context'
import { nameInitials, roleLabel } from '@/lib/format'
import { cn } from '@/lib/utils'

interface NavItem {
  to: string
  label: string
  icon: ElementType
  end?: boolean
}

interface NavGroup {
  heading: string
  items: NavItem[]
}

const ADMIN_NAV: NavGroup[] = [
  {
    heading: 'Overview',
    items: [{ to: '/', label: 'Admin overview', icon: LayoutDashboard, end: true }],
  },
  {
    heading: 'Institution setup',
    items: [
      { to: '/admin/departments', label: 'Departments', icon: Building2 },
      { to: '/admin/academic-years', label: 'Academic years', icon: CalendarRange },
      { to: '/admin/semesters', label: 'Semesters', icon: CalendarDays },
      { to: '/admin/branches', label: 'Branches', icon: GitBranch },
      { to: '/admin/sections', label: 'Sections', icon: Layers },
      { to: '/admin/batches', label: 'Batches', icon: Users },
      { to: '/admin/subjects', label: 'Subjects', icon: BookOpen },
    ],
  },
  {
    heading: 'People and access',
    items: [
      { to: '/admin/users', label: 'Users and faculty', icon: Users },
      { to: '/admin/classes', label: 'Classes and mentors', icon: GraduationCap },
      { to: '/admin/students', label: 'Students', icon: UserRound },
    ],
  },
  {
    heading: 'Policies',
    items: [
      { to: '/admin/attendance-policy', label: 'Attendance policy', icon: ClipboardCheck },
      { to: '/admin/grading-policy', label: 'Grading policy', icon: Award },
    ],
  },
  {
    heading: 'Oversight',
    items: [
      { to: '/admin/reports', label: 'Reports and exports', icon: BarChart3 },
      { to: '/admin/audit-log', label: 'Audit log', icon: ScrollText },
    ],
  },
]

const HOD_NAV: NavGroup[] = [
  {
    heading: 'Overview',
    items: [{ to: '/', label: 'My department', icon: LayoutDashboard, end: true }],
  },
  {
    heading: 'Department',
    items: [
      { to: '/hod/students', label: 'Students', icon: UserRound },
      { to: '/hod/academics', label: 'Academics', icon: BookOpen },
      { to: '/hod/leave', label: 'Leave requests', icon: ClipboardList },
      { to: '/hod/mentoring', label: 'Mentoring', icon: MessageSquare },
    ],
  },
  {
    heading: 'Reports',
    items: [{ to: '/hod/reports', label: 'Reports and exports', icon: BarChart3 }],
  },
]

const MENTOR_NAV: NavGroup[] = [
  {
    heading: 'Overview',
    items: [{ to: '/', label: 'My class', icon: LayoutDashboard, end: true }],
  },
  {
    heading: 'Class workspace',
    items: [
      { to: '/mentor/attendance', label: 'Attendance register', icon: ClipboardCheck },
      { to: '/mentor/leave', label: 'Leave requests', icon: ClipboardList },
      { to: '/mentor/students', label: 'Students', icon: UserRound },
      { to: '/mentor/academics', label: 'Academics and marks', icon: BookOpen },
      { to: '/mentor/mentoring', label: 'Mentoring', icon: MessageSquare },
    ],
  },
  {
    heading: 'Reports',
    items: [{ to: '/mentor/reports', label: 'Reports and exports', icon: BarChart3 }],
  },
]

const STUDENT_NAV: NavGroup[] = [
  {
    heading: 'Overview',
    items: [{ to: '/', label: 'My profile', icon: LayoutDashboard, end: true }],
  },
  {
    heading: 'My records',
    items: [
      { to: '/student/attendance', label: 'My attendance', icon: ClipboardCheck },
      { to: '/student/leave', label: 'Leave requests', icon: ClipboardList },
      { to: '/student/academics', label: 'My academics', icon: BookOpen },
      { to: '/student/mentoring', label: 'Mentoring', icon: MessageSquare },
      { to: '/student/development', label: 'Development', icon: FolderKanban },
    ],
  },
  {
    heading: 'Reports',
    items: [{ to: '/student/summary', label: 'Summary report', icon: FileText }],
  },
]

function buildRoleNav(role: string): NavGroup[] {
  if (role === 'ADMIN') return ADMIN_NAV
  if (role === 'HOD') return HOD_NAV
  if (role === 'CLASS_MENTOR') return MENTOR_NAV
  if (role === 'STUDENT') return STUDENT_NAV
  return []
}

function isNavItemActive(item: NavItem, pathname: string): boolean {
  return item.end
    ? pathname === item.to
    : pathname === item.to || pathname.startsWith(`${item.to}/`)
}

function findActiveNav(groups: NavGroup[], pathname: string): { heading: string; label: string } | null {
  let best: { heading: string; label: string; length: number } | null = null
  for (const group of groups) {
    for (const item of group.items) {
      if (isNavItemActive(item, pathname) && (!best || item.to.length > best.length)) {
        best = { heading: group.heading, label: item.label, length: item.to.length }
      }
    }
  }
  return best ? { heading: best.heading, label: best.label } : null
}

function SidebarLink({ item, onNavigate }: { item: NavItem; onNavigate: () => void }) {
  const Icon = item.icon
  return (
    <NavLink
      to={item.to}
      end={item.end}
      onClick={onNavigate}
      className={({ isActive }) =>
        cn(
          'group flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/40 lg:py-2',
          isActive
            ? 'bg-primary-soft font-semibold text-primary-dark'
            : 'text-muted-foreground hover:bg-secondary hover:text-foreground',
        )
      }
    >
      {({ isActive }) => (
        <>
          <Icon
            className={cn(
              'h-4 w-4 shrink-0',
              isActive ? 'text-primary-dark' : 'text-muted-foreground/80 group-hover:text-foreground',
            )}
            aria-hidden="true"
          />
          <span className="truncate">{item.label}</span>
        </>
      )}
    </NavLink>
  )
}

function SidebarNav({
  groups,
  activeHeading,
  onNavigate,
}: {
  groups: NavGroup[]
  activeHeading: string | null
  onNavigate: () => void
}) {
  const initialOpen = groups.find(
    (group) => group.heading === activeHeading && group.items.length > 1,
  )
  const [openHeading, setOpenHeading] = useState<string | null>(initialOpen?.heading ?? null)

  return (
    <nav aria-label="Primary" className="flex-1 overflow-y-auto overscroll-contain px-3 py-3 lg:py-4">
      <div className="space-y-2 lg:space-y-3">
        {groups.map((group) => {
          if (group.items.length === 1) {
            return (
              <SidebarLink key={group.items[0].to} item={group.items[0]} onNavigate={onNavigate} />
            )
          }

          const expanded = openHeading === group.heading
          const hasActiveItem = activeHeading === group.heading
          const groupId = `nav-group-${group.heading.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`

          return (
            <div key={group.heading}>
              <button
                type="button"
                onClick={() => setOpenHeading(expanded ? null : group.heading)}
                aria-expanded={expanded}
                aria-controls={groupId}
                className={cn(
                  'flex w-full items-center justify-between gap-2 rounded-lg px-3 py-2 text-left text-[11px] font-semibold uppercase tracking-[0.08em] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/40 lg:py-1.5',
                  hasActiveItem
                    ? 'text-foreground'
                    : 'text-muted-foreground/80 hover:bg-secondary hover:text-foreground',
                )}
              >
                <span className="flex min-w-0 items-center gap-1.5">
                  <span className="truncate">{group.heading}</span>
                  {hasActiveItem && !expanded ? (
                    <>
                      <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-primary" aria-hidden="true" />
                      <span className="sr-only">(contains current page)</span>
                    </>
                  ) : null}
                </span>
                <span className="flex shrink-0 items-center gap-1 text-[10px] font-medium tabular-nums text-muted-foreground/60">
                  <span aria-hidden="true">{group.items.length}</span>
                  <span className="sr-only">{group.items.length} items</span>
                  <ChevronDown
                    className={cn(
                      'h-3.5 w-3.5 transition-transform motion-reduce:transition-none',
                      expanded && 'rotate-180',
                    )}
                    aria-hidden="true"
                  />
                </span>
              </button>
              {expanded ? (
                <ul id={groupId} className="mt-1 space-y-0.5">
                  {group.items.map((item) => (
                    <li key={item.to}>
                      <SidebarLink item={item} onNavigate={onNavigate} />
                    </li>
                  ))}
                </ul>
              ) : null}
            </div>
          )
        })}
      </div>
    </nav>
  )
}

const ROLE_ICONS: Record<string, ElementType> = {
  ADMIN: ShieldCheck,
  HOD: Building2,
  CLASS_MENTOR: GraduationCap,
  STUDENT: UserRound,
}

export function AppLayout({ children }: { children?: ReactNode }) {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [signingOut, setSigningOut] = useState(false)
  const [mobileNavPath, setMobileNavPath] = useState<string | null>(null)
  const mobileNavOpen = mobileNavPath === location.pathname
  const setMobileNavOpen = (open: boolean) => setMobileNavPath(open ? location.pathname : null)

  useEffect(() => {
    if (!mobileNavOpen) return
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setMobileNavPath(null)
      }
    }
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('keydown', handleKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [mobileNavOpen])

  if (!user) {
    return null
  }

  const navGroups = buildRoleNav(user.role)
  const activeNav = findActiveNav(navGroups, location.pathname)
  const RoleIcon = ROLE_ICONS[user.role] ?? UserRound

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
    <div className="min-h-screen bg-background lg:grid lg:grid-cols-[17.5rem_minmax(0,1fr)]">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-[60] focus:rounded-xl focus:bg-surface focus:px-3 focus:py-2 focus:text-sm focus:font-semibold focus:text-primary-dark focus:shadow-raised"
      >
        Skip to main content
      </a>

      {mobileNavOpen ? (
        <button
          type="button"
          aria-label="Close navigation"
          className="fixed inset-0 z-40 bg-navy/45 lg:hidden"
          onClick={() => setMobileNavOpen(false)}
        />
      ) : null}

      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-50 flex w-72 max-w-[88vw] -translate-x-full flex-col border-r border-border bg-surface transition-transform duration-200 ease-out lg:sticky lg:top-0 lg:z-auto lg:h-screen lg:w-auto lg:max-w-none lg:translate-x-0',
          mobileNavOpen && 'translate-x-0 shadow-raised',
        )}
      >
        <div className="flex h-16 items-center justify-between gap-2 border-b border-border px-4">
          <div className="flex min-w-0 items-center gap-2.5">
            <div
              aria-hidden="true"
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-navy text-xs font-semibold tracking-wide text-white"
            >
              CM
            </div>
            <div className="min-w-0">
              <p translate="no" className="font-display text-[15px] font-semibold leading-tight tracking-tight text-foreground">
                CampusMentor
              </p>
              <p className="truncate text-[11px] leading-tight text-muted-foreground">
                College academic operations
              </p>
            </div>
          </div>
          <button
            type="button"
            aria-label="Close navigation"
            onClick={() => setMobileNavOpen(false)}
            className="rounded-lg p-1.5 text-muted-foreground hover:bg-secondary hover:text-foreground lg:hidden"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <div className="border-b border-border px-4 py-3.5">
          <div className="flex items-center gap-2.5">
            <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-primary-soft text-xs font-semibold text-primary-dark">
              {nameInitials(user.fullName)}
            </span>
            <div className="min-w-0">
              <p className="truncate text-sm font-semibold leading-tight text-foreground">
                {user.fullName}
              </p>
              <p className="mt-0.5 truncate text-xs text-muted-foreground">
                {roleLabel(user.role)}
              </p>
            </div>
          </div>
          <p className="mt-2.5 flex items-start gap-1.5 text-[11px] leading-snug text-muted-foreground">
            <RoleIcon className="mt-0.5 h-3.5 w-3.5 shrink-0 text-primary-dark" aria-hidden="true" />
            <span className="break-words">{scopeText}</span>
          </p>
        </div>

        <SidebarNav
          key={`${user.role}:${location.pathname}`}
          groups={navGroups}
          activeHeading={activeNav?.heading ?? null}
          onNavigate={() => setMobileNavOpen(false)}
        />

        <div className="border-t border-border px-3 py-2.5">
          <p className="truncate px-1 text-xs text-muted-foreground">
            Signed in as <span className="font-medium text-foreground">{user.username}</span>
          </p>
          <div className="mt-2 space-y-1 sm:hidden">
            <Link
              to="/change-password"
              className="flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-sm font-medium text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
            >
              <KeyRound className="h-4 w-4 shrink-0" aria-hidden="true" />
              Change password
            </Link>
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                setMobileNavOpen(false)
                void handleSignOut()
              }}
              disabled={signingOut}
              aria-busy={signingOut}
              className="w-full justify-start"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              {signingOut ? 'Signing out…' : 'Sign out'}
            </Button>
          </div>
        </div>
      </aside>

      <div className="flex min-w-0 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-2 border-b border-border bg-surface px-3 sm:h-auto sm:min-h-16 sm:px-6 sm:py-2.5 lg:px-8">
          <div className="flex min-w-0 items-center gap-2.5">
            <button
              type="button"
              aria-label="Open navigation"
              aria-expanded={mobileNavOpen}
              onClick={() => setMobileNavOpen(true)}
              className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-border bg-surface text-foreground shadow-surface transition-colors hover:bg-secondary sm:h-9 sm:w-9 sm:rounded-2xl lg:hidden"
            >
              <Menu className="h-[18px] w-[18px]" aria-hidden="true" />
            </button>
            <div className="min-w-0">
              <p className="truncate text-[11px] font-medium uppercase tracking-[0.08em] text-muted-foreground/75">
                {activeNav?.heading ?? roleLabel(user.role)}
              </p>
              <p className="truncate text-sm font-semibold leading-tight text-foreground">
                {activeNav?.label ?? 'CampusMentor'}
              </p>
            </div>
          </div>
          <div className="hidden shrink-0 items-center gap-1.5 sm:flex sm:gap-2">
            <Link
              to="/change-password"
              className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-sm font-medium text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
            >
              <KeyRound className="h-3.5 w-3.5" aria-hidden="true" />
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
              <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
              {signingOut ? 'Signing out…' : 'Sign out'}
            </Button>
          </div>
        </header>
        <main id="main-content" className="flex-1 px-4 py-5 pb-10 sm:px-6 sm:py-6 lg:px-8 lg:py-8">
          <div className="mx-auto w-full max-w-[86rem] space-y-5 sm:space-y-6">
            {children ?? <Outlet />}
          </div>
        </main>
      </div>
    </div>
  )
}
