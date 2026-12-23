import { useState } from 'react'
import { Link } from 'react-router-dom'
import {
  ArrowRight,
  Award,
  BarChart3,
  BookOpen,
  CalendarCheck,
  ClipboardList,
  FileSpreadsheet,
  FolderKanban,
  GraduationCap,
  Layers,
  Lock,
  Menu,
  MessageSquare,
  ShieldCheck,
  UserCheck,
  X,
} from 'lucide-react'
import { WorkspacePreview } from '@/features/landing/WorkspacePreview'
import { cn } from '@/lib/utils'

type RoleTab = 'CLASS_MENTOR' | 'HOD' | 'ADMIN' | 'STUDENT'

const ROLE_WORKFLOWS: Record<
  RoleTab,
  {
    name: string
    scope: string
    headline: string
    summary: string
    steps: string[]
    guarantees: string[]
  }
> = {
  CLASS_MENTOR: {
    name: 'Class Mentor',
    scope: 'One assigned active class at a time',
    headline: 'A fast daily workspace built for the mentor’s routine.',
    summary:
      'Open your assigned class directly, mark daily attendance in a keyboard-friendly monthly grid, review leave requests without overwriting existing marks, enter or import exam scores, and track mentoring follow-ups.',
    steps: [
      'Take daily attendance with arrow keys and P / A / H / - shortcuts',
      'Approve or reject leave requests and resolve attendance conflicts per date',
      'Create class subject offerings, enter or import marks, and submit to HOD',
      'Record private mentor observations separately from student action plans',
    ],
    guarantees: [
      'Single-class navigation context prevents cross-class mistakes',
      'Approved Leave (L) is never silently overwritten from the grid',
      'Export class cohort reports to Excel (.xlsx) and PDF (.pdf)',
    ],
  },
  HOD: {
    name: 'HOD',
    scope: 'Assigned department oversight',
    headline: 'Department-wide visibility with clean separation of duties.',
    summary:
      'Monitor every class, student, leave decision, and mentoring log across your department, and verify or return submitted assessment marks with full audit traceability.',
    steps: [
      'Review class attendance registers and branch-level metrics',
      'Inspect submitted marks sheets in read-only mode without editing values',
      'Verify & publish marks to students or return with mandatory feedback',
      'Export department-scoped Excel and PDF reports',
    ],
    guarantees: [
      'Read-only verification preserves maker-checker integrity',
      'Every verification and return decision is timestamped and audited',
      'Scoped strictly to your assigned department on the server',
    ],
  },
  ADMIN: {
    name: 'Admin',
    scope: 'Institution setup and policy governance',
    headline: 'Configure academic structure, onboarding, and grading rules.',
    summary:
      'Set up departments, academic years, semesters, branches, sections, batches, master subjects, and faculty assignments. Onboard students individually or via validated Excel import.',
    steps: [
      'Create institution structure and assign HODs and Class Mentors',
      'Bulk-import student rosters with template validation and preview',
      'Configure attendance threshold policies and semester overrides',
      'Define grade bands, credit weighting, rounding modes, and audit logs',
    ],
    guarantees: [
      'Immutable enrollment history preserves prior semester records',
      'No partial silent imports when spreadsheet validation fails',
      'Soft deactivation retains linked academic and audit history',
    ],
  },
  STUDENT: {
    name: 'Student',
    scope: 'Own permitted records only',
    headline: 'Clear self-service for attendance, leave, and verified academics.',
    summary:
      'Check daily and monthly attendance totals, submit leave requests with supporting documents from mobile or desktop, track verified SGPA/CGPA results, and follow shared mentoring plans.',
    steps: [
      'Inspect official P / (P + A) attendance with leave totals shown separately',
      'Submit leave requests with PDF/PNG/JPG supporting documents',
      'Review HOD-verified marks, semester grades, and backlog status',
      'Access shared mentoring action plans and published development portfolio',
    ],
    guarantees: [
      'Read-only official profile prevents unauthorized tampering',
      'Draft marks and private internal mentor notes stay restricted',
      'Download personal academic and attendance summaries anytime',
    ],
  },
}

const CAPABILITIES = [
  {
    icon: CalendarCheck,
    title: 'Monthly attendance register',
    detail:
      'Frozen roll and name columns, exact 28–31 day month grids, arrow-key navigation, quick P / A / H / - entry, and clear save states.',
    tag: 'P · A · L · H · -',
  },
  {
    icon: ClipboardList,
    title: 'Leave & conflict resolution',
    detail:
      'Pending, Approved, and Rejected states. Approving leave over existing attendance preserves original entries and flags each conflict date for explicit mentor resolution.',
    tag: 'No silent overwrite',
  },
  {
    icon: Layers,
    title: 'Longitudinal enrollment history',
    detail:
      'Moving a student between semesters or classes closes the active enrollment and opens a new period without losing prior attendance, marks, or mentoring records.',
    tag: 'Immutable history',
  },
  {
    icon: Award,
    title: 'Configurable grading & HOD sign-off',
    detail:
      'Master subject catalogue, mentor marks entry or Excel import, configurable grade bands and credit weighting, and read-only HOD verification before publishing.',
    tag: 'SGPA · CGPA · Backlogs',
  },
  {
    icon: MessageSquare,
    title: 'Private mentoring & development',
    detail:
      'Internal mentor observations are stored separately from student-visible action plans. Track courses, certifications, internships, and projects with private evidence files.',
    tag: 'Privacy separated',
  },
  {
    icon: FileSpreadsheet,
    title: 'Scoped Excel & PDF reports',
    detail:
      'Generate cohort reports and individual student summaries in .xlsx and .pdf formats, strictly filtered to your role scope with sensitive contacts omitted by default.',
    tag: '.xlsx & .pdf exports',
  },
]

export function LandingPage() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const [activeRole, setActiveRole] = useState<RoleTab>('CLASS_MENTOR')
  const roleInfo = ROLE_WORKFLOWS[activeRole]

  return (
    <div className="min-h-screen bg-background text-foreground">
      {/* Sticky floating pill navbar */}
      <header className="pointer-events-none sticky top-0 z-50 lg:px-5 lg:pt-3">
        <div className="pointer-events-auto mx-auto flex h-14 max-w-[1160px] items-center justify-between border-b border-border/80 bg-surface/90 px-4 backdrop-blur-md lg:h-[60px] lg:rounded-full lg:border lg:pl-5 lg:pr-2 lg:shadow-[0_4px_18px_-10px_rgba(20,17,42,0.18)]">
          <Link to="/" className="flex items-center gap-2.5 focus-visible:rounded-lg">
            <span
              aria-hidden="true"
              className="flex h-8 w-8 items-center justify-center rounded-xl bg-navy text-xs font-semibold tracking-wide text-white"
            >
              CM
            </span>
            <span translate="no" className="font-display text-base font-semibold tracking-tight text-foreground">
              CampusMentor
            </span>
          </Link>

          <nav aria-label="Primary" className="hidden items-center gap-1 lg:flex">
            {[
              { href: '#workflows', label: 'Workflows' },
              { href: '#roles', label: 'Roles' },
              { href: '#modules', label: 'Modules' },
              { href: '#security', label: 'Security' },
            ].map((item) => (
              <a
                key={item.href}
                href={item.href}
                className="rounded-full px-3.5 py-1.5 text-[13px] font-medium text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="hidden items-center gap-2 lg:flex">
            <Link
              to="/forgot-password"
              className="rounded-full px-3.5 py-1.5 text-[13px] font-medium text-muted-foreground transition-colors hover:text-foreground"
            >
              Reset access
            </Link>
            <Link
              to="/login"
              className="inline-flex items-center gap-1.5 rounded-full bg-primary px-4 py-2 text-[13px] font-semibold text-white shadow-[0_1px_2px_rgba(20,17,42,0.14)] transition-colors hover:bg-primary-dark"
            >
              Sign in
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </Link>
          </div>

          <button
            type="button"
            aria-label={mobileMenuOpen ? 'Close menu' : 'Open menu'}
            aria-expanded={mobileMenuOpen}
            onClick={() => setMobileMenuOpen((v) => !v)}
            className="flex h-9 w-9 items-center justify-center rounded-xl border border-border bg-surface text-foreground lg:hidden"
          >
            {mobileMenuOpen ? <X className="h-4 w-4" aria-hidden="true" /> : <Menu className="h-4 w-4" aria-hidden="true" />}
          </button>
        </div>

        {mobileMenuOpen ? (
          <div className="pointer-events-auto border-b border-border bg-surface px-4 py-4 shadow-raised lg:hidden">
            <nav aria-label="Mobile navigation" className="flex flex-col gap-1">
              {[
                { href: '#workflows', label: 'Workflows' },
                { href: '#roles', label: 'Roles' },
                { href: '#modules', label: 'Modules' },
                { href: '#security', label: 'Security' },
              ].map((item) => (
                <a
                  key={item.href}
                  href={item.href}
                  onClick={() => setMobileMenuOpen(false)}
                  className="rounded-xl px-3 py-2 text-sm font-medium text-foreground hover:bg-secondary"
                >
                  {item.label}
                </a>
              ))}
              <div className="mt-2 flex flex-col gap-2 border-t border-border pt-3">
                <Link
                  to="/forgot-password"
                  className="rounded-xl border border-border px-4 py-2 text-center text-sm font-medium text-foreground"
                >
                  Forgot password
                </Link>
                <Link
                  to="/login"
                  className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-primary px-4 py-2.5 text-sm font-semibold text-white"
                >
                  Sign in
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </div>
            </nav>
          </div>
        ) : null}
      </header>

      <main>
        {/* Hero */}
        <section id="workflows" className="relative overflow-hidden pb-14 pt-10 sm:pb-20 sm:pt-14">
          <div aria-hidden="true" className="bg-grid-pattern pointer-events-none absolute inset-0" />
          <div
            aria-hidden="true"
            className="pointer-events-none absolute left-1/2 top-[38%] h-[460px] w-[960px] -translate-x-1/2 rounded-full bg-primary/15 blur-3xl"
          />

          <div className="relative mx-auto max-w-[1160px] px-4 sm:px-6">
            <div className="mx-auto flex max-w-3xl flex-col items-center text-center">
              <div className="inline-flex flex-wrap items-center justify-center gap-2 rounded-full border border-border bg-surface/95 px-3.5 py-1.5 text-xs font-medium text-muted-foreground shadow-surface">
                <span className="inline-flex h-5 w-5 items-center justify-center rounded-full bg-primary text-white">
                  <GraduationCap className="h-3 w-3" aria-hidden="true" />
                </span>
                <span className="font-semibold text-foreground">CampusMentor</span>
                <span className="border-l border-border pl-2">
                  Class mentor daily operations
                </span>
                <span className="hidden border-l border-border pl-2 text-primary-dark sm:inline">
                  4 role scopes
                </span>
              </div>

              <h1 className="mt-6 font-display text-4xl font-semibold leading-[1.06] tracking-[-0.035em] text-foreground sm:text-5xl lg:text-[3.5rem]">
                Academic mentoring software.
              </h1>
              <p className="mt-3 text-lg font-medium leading-snug text-muted-foreground sm:text-xl lg:text-[1.45rem]">
                One calm workspace for <span className="text-primary">class mentors</span> and college departments.
              </p>

              <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
                <Link
                  to="/login"
                  className="inline-flex items-center gap-2 rounded-full bg-primary px-5 py-2.5 text-sm font-semibold text-white shadow-[0_1px_2px_rgba(20,17,42,0.16)] transition-colors hover:bg-primary-dark"
                >
                  Sign in to workspace
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
                <a
                  href="#roles"
                  className="inline-flex items-center gap-2 rounded-full border border-border bg-surface px-5 py-2.5 text-sm font-semibold text-foreground shadow-surface transition-colors hover:border-primary/40 hover:bg-primary-soft/50"
                >
                  Explore role workflows
                </a>
              </div>
            </div>

            {/* 3-up horizontal connected feature bar */}
            <ul className="mx-auto mt-8 grid max-w-4xl divide-y divide-border overflow-hidden rounded-2xl border border-border bg-surface shadow-surface sm:grid-cols-3 sm:divide-x sm:divide-y-0">
              {[
                {
                  icon: CalendarCheck,
                  title: 'Daily register',
                  text: 'Monthly P, A, L, and H grid with keyboard shortcuts',
                },
                {
                  icon: ClipboardList,
                  title: 'Leave & conflicts',
                  text: 'Approve requests with explicit per-date conflict review',
                },
                {
                  icon: BookOpen,
                  title: 'Verified academics',
                  text: 'Mentor marks entry with read-only HOD verification',
                },
              ].map((item) => {
                const Icon = item.icon
                return (
                  <li key={item.title} className="flex items-start gap-3 p-4 sm:p-5">
                    <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-primary-soft text-primary-dark">
                      <Icon className="h-4 w-4" aria-hidden="true" />
                    </span>
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-foreground">{item.title}</p>
                      <p className="mt-0.5 text-xs leading-relaxed text-muted-foreground">{item.text}</p>
                    </div>
                  </li>
                )
              })}
            </ul>

            <div className="mt-8">
              <WorkspacePreview />
            </div>
          </div>
        </section>

        {/* Role workflows switcher */}
        <section id="roles" className="border-y border-border bg-surface py-14 sm:py-20">
          <div className="mx-auto max-w-[1160px] px-4 sm:px-6">
            <div className="flex flex-wrap items-end justify-between gap-4">
              <div className="max-w-2xl space-y-2">
                <h2 className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground sm:text-4xl">
                  Scoped to every campus role.
                </h2>
                <p className="text-sm leading-relaxed text-muted-foreground sm:text-base">
                  Every route and dataset is enforced on the server against the signed-in user&apos;s
                  active department, class assignment, or student record.
                </p>
              </div>

              <div
                role="tablist"
                aria-label="CampusMentor roles"
                className="inline-flex flex-wrap gap-1.5 rounded-full border border-border bg-background p-1"
              >
                {(['CLASS_MENTOR', 'HOD', 'ADMIN', 'STUDENT'] as const).map((tabKey) => {
                  const active = activeRole === tabKey
                  return (
                    <button
                      key={tabKey}
                      type="button"
                      role="tab"
                      aria-selected={active}
                      onClick={() => setActiveRole(tabKey)}
                      className={cn(
                        'rounded-full px-3.5 py-1.5 text-xs font-semibold transition-colors sm:text-sm',
                        active
                          ? 'bg-primary text-white'
                          : 'text-muted-foreground hover:text-foreground',
                      )}
                    >
                      {ROLE_WORKFLOWS[tabKey].name}
                    </button>
                  )
                })}
              </div>
            </div>

            <div className="mt-8 grid gap-6 rounded-3xl border border-border bg-background p-5 sm:p-8 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
              <div className="space-y-4">
                <span className="inline-flex items-center gap-1.5 rounded-full border border-border bg-surface px-3 py-1 text-xs font-medium text-primary-dark">
                  <UserCheck className="h-3.5 w-3.5" aria-hidden="true" />
                  {roleInfo.scope}
                </span>
                <h3 className="font-display text-2xl font-semibold tracking-tight text-foreground">
                  {roleInfo.headline}
                </h3>
                <p className="text-sm leading-relaxed text-muted-foreground">{roleInfo.summary}</p>
                <div className="pt-2">
                  <Link
                    to="/login"
                    className="inline-flex items-center gap-2 rounded-full bg-navy px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-navy/90 sm:text-sm"
                  >
                    Sign in as {roleInfo.name}
                    <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
                  </Link>
                </div>
              </div>

              <div className="space-y-4 rounded-2xl border border-border bg-surface p-5 shadow-surface">
                <div>
                  <p className="text-xs font-semibold text-foreground">Core responsibilities</p>
                  <ul className="mt-3 space-y-2.5 text-sm text-muted-foreground">
                    {roleInfo.steps.map((step, idx) => (
                      <li key={step} className="flex items-start gap-2.5">
                        <span className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-primary-soft text-[11px] font-semibold tabular-nums text-primary-dark">
                          {idx + 1}
                        </span>
                        <span className="text-foreground">{step}</span>
                      </li>
                    ))}
                  </ul>
                </div>

                <div className="border-t border-border pt-4">
                  <p className="text-xs font-semibold text-foreground">Built-in safeguards</p>
                  <ul className="mt-2 space-y-1.5 text-xs text-muted-foreground">
                    {roleInfo.guarantees.map((item) => (
                      <li key={item} className="flex items-start gap-2">
                        <ShieldCheck className="mt-0.5 h-3.5 w-3.5 shrink-0 text-success" aria-hidden="true" />
                        <span>{item}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* Core modules grid */}
        <section id="modules" className="py-14 sm:py-20">
          <div className="mx-auto max-w-[1160px] px-4 sm:px-6">
            <div className="max-w-2xl space-y-2">
              <h2 className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground sm:text-4xl">
                Built for daily mentoring, without ERP clutter.
              </h2>
              <p className="text-sm leading-relaxed text-muted-foreground sm:text-base">
                Consolidated workflows replace scattered spreadsheets, paper registers, and ad-hoc
                leave tracking with one auditable record per student.
              </p>
            </div>

            <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {CAPABILITIES.map((cap) => {
                const Icon = cap.icon
                return (
                  <article
                    key={cap.title}
                    className="flex flex-col justify-between rounded-2xl border border-border bg-surface p-5 shadow-surface"
                  >
                    <div>
                      <div className="flex items-center justify-between gap-2">
                        <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary-soft text-primary-dark">
                          <Icon className="h-4 w-4" aria-hidden="true" />
                        </span>
                        <span className="rounded-full border border-border bg-background px-2.5 py-0.5 text-[11px] font-medium text-muted-foreground">
                          {cap.tag}
                        </span>
                      </div>
                      <h3 className="mt-4 font-display text-lg font-semibold tracking-tight text-foreground">
                        {cap.title}
                      </h3>
                      <p className="mt-1.5 text-sm leading-relaxed text-muted-foreground">
                        {cap.detail}
                      </p>
                    </div>
                  </article>
                )
              })}
            </div>
          </div>
        </section>

        {/* Security & architecture split */}
        <section id="security" className="border-y border-border bg-surface py-14 sm:py-20">
          <div className="mx-auto grid max-w-[1160px] gap-8 px-4 sm:px-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.05fr)] lg:items-center">
            <div className="space-y-4">
              <div className="inline-flex items-center gap-2 rounded-full border border-border bg-background px-3 py-1 text-xs font-medium text-primary-dark">
                <Lock className="h-3.5 w-3.5" aria-hidden="true" />
                On-premise ready
              </div>
              <h2 className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground sm:text-4xl">
                Server-enforced boundaries and full audit trails.
              </h2>
              <p className="text-sm leading-relaxed text-muted-foreground sm:text-base">
                Designed for campus LAN and reverse-proxy deployment with PostgreSQL persistence,
                versioned Flyway migrations, and private document storage outside the public web root.
              </p>
              <ul className="space-y-2.5 pt-1 text-sm text-foreground">
                {[
                  'Server-side HTTP sessions (HttpOnly, SameSite=Lax) and CSRF token verification',
                  'Authoritative service-layer authorization checks on every protected route',
                  'Audit logs for attendance edits, leave decisions, marks changes, and assignments',
                  'Magic-byte upload validation (PDF, PNG, JPG) with role-authorized downloads',
                ].map((line) => (
                  <li key={line} className="flex items-start gap-2.5">
                    <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-primary-dark" aria-hidden="true" />
                    <span>{line}</span>
                  </li>
                ))}
              </ul>
            </div>

            <div className="rounded-2xl border border-white/10 bg-navy p-5 text-xs text-white shadow-raised sm:p-6">
              <div className="flex items-center justify-between border-b border-white/10 pb-3 text-white/70">
                <span className="font-semibold text-white">Architecture &amp; Stack</span>
                <span className="font-mono text-[11px]">Modular Monolith</span>
              </div>
              <div className="mt-4 grid gap-3 sm:grid-cols-2">
                {[
                  { label: 'Backend runtime', value: 'Java 21 · Spring Boot 3.5' },
                  { label: 'Database & migrations', value: 'PostgreSQL 16 · Flyway' },
                  { label: 'Frontend client', value: 'React 19 · TypeScript · Tailwind' },
                  { label: 'Documents & exports', value: 'Apache POI (.xlsx) · PDFBox (.pdf)' },
                  { label: 'Authentication', value: 'Username + session cookie + SMTP reset' },
                  { label: 'Storage boundary', value: 'Private FileStorageService (S3 / local)' },
                ].map((item) => (
                  <div
                    key={item.label}
                    className="rounded-xl border border-white/10 bg-white/[0.04] p-3"
                  >
                    <p className="text-[11px] text-white/60">{item.label}</p>
                    <p className="mt-1 font-mono text-xs font-medium text-white">{item.value}</p>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* Closing CTA */}
        <section className="py-14 sm:py-20">
          <div className="mx-auto max-w-[1160px] px-4 sm:px-6">
            <div className="flex flex-col items-center justify-between gap-6 rounded-3xl border border-border bg-surface p-7 text-center shadow-surface sm:flex-row sm:p-10 sm:text-left">
              <div className="max-w-xl space-y-2">
                <h2 className="font-display text-2xl font-semibold tracking-tight text-foreground sm:text-3xl">
                  Ready to open your campus workspace?
                </h2>
                <p className="text-sm text-muted-foreground">
                  Sign in with your institution-issued username and password, or request a password
                  reset link.
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-3">
                <Link
                  to="/forgot-password"
                  className="rounded-full border border-border bg-surface px-5 py-2.5 text-sm font-semibold text-foreground transition-colors hover:bg-secondary"
                >
                  Forgot password
                </Link>
                <Link
                  to="/login"
                  className="inline-flex items-center gap-2 rounded-full bg-primary px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-primary-dark"
                >
                  Sign in
                  <ArrowRight className="h-4 w-4" aria-hidden="true" />
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t border-border bg-surface py-10 sm:py-12">
        <div className="mx-auto grid max-w-[1160px] gap-8 px-4 sm:grid-cols-2 sm:px-6 lg:grid-cols-[1.4fr_repeat(3,1fr)]">
          <div className="max-w-xs space-y-3">
            <div className="flex items-center gap-2.5">
              <span
                aria-hidden="true"
                className="flex h-8 w-8 items-center justify-center rounded-xl bg-navy text-xs font-semibold text-white"
              >
                CM
              </span>
              <span translate="no" className="font-display text-base font-semibold text-foreground">
                CampusMentor
              </span>
            </div>
            <p className="text-xs leading-relaxed text-muted-foreground">
              College-wide class mentor management platform for attendance, leave, academics,
              mentoring, student development, and scoped reporting.
            </p>
          </div>

          <div>
            <p className="text-xs font-semibold text-foreground">Overview</p>
            <ul className="mt-3 space-y-2 text-xs text-muted-foreground">
              <li>
                <a href="#workflows" className="hover:text-foreground">
                  Workspace preview
                </a>
              </li>
              <li>
                <a href="#roles" className="hover:text-foreground">
                  Role workflows
                </a>
              </li>
              <li>
                <a href="#modules" className="hover:text-foreground">
                  Core modules
                </a>
              </li>
              <li>
                <a href="#security" className="hover:text-foreground">
                  Security &amp; architecture
                </a>
              </li>
            </ul>
          </div>

          <div>
            <p className="text-xs font-semibold text-foreground">Core modules</p>
            <ul className="mt-3 space-y-2 text-xs text-muted-foreground">
              <li className="inline-flex items-center gap-1.5">
                <CalendarCheck className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                Attendance register
              </li>
              <li className="flex items-center gap-1.5">
                <ClipboardList className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                Leave &amp; conflicts
              </li>
              <li className="flex items-center gap-1.5">
                <FolderKanban className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                Student development
              </li>
              <li className="flex items-center gap-1.5">
                <BarChart3 className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                Excel &amp; PDF reports
              </li>
            </ul>
          </div>

          <div>
            <p className="text-xs font-semibold text-foreground">Account access</p>
            <ul className="mt-3 space-y-2 text-xs text-muted-foreground">
              <li>
                <Link to="/login" className="hover:text-foreground">
                  Sign in
                </Link>
              </li>
              <li>
                <Link to="/forgot-password" className="hover:text-foreground">
                  Forgot password
                </Link>
              </li>
              <li>
                <Link to="/reset-password" className="hover:text-foreground">
                  Enter reset code
                </Link>
              </li>
            </ul>
          </div>
        </div>
      </footer>
    </div>
  )
}
