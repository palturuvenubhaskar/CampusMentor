import type { ReactNode } from 'react'
import { BarChart3, BookOpen, ClipboardCheck, ClipboardList } from 'lucide-react'

const HIGHLIGHTS = [
  {
    icon: ClipboardCheck,
    title: 'Attendance register',
    text: 'Daily Present, Absent, Leave and Holiday marks with full audit history.',
  },
  {
    icon: ClipboardList,
    title: 'Leave workflow',
    text: 'Review requests, approve or reject, and resolve attendance conflicts explicitly.',
  },
  {
    icon: BookOpen,
    title: 'Student records',
    text: 'Longitudinal enrollment, verified academics and mentoring in one profile.',
  },
  {
    icon: BarChart3,
    title: 'Scoped reports',
    text: 'Export Excel and PDF summaries within your role and department scope.',
  },
]

export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <main className="min-h-screen bg-background lg:grid lg:grid-cols-[minmax(0,1.05fr)_minmax(0,1fr)]">
      <section
        aria-label="About CampusMentor"
        className="relative hidden flex-col justify-between overflow-hidden bg-navy px-10 py-12 text-white lg:flex xl:px-16"
      >
        <div className="flex items-center gap-2.5">
          <span
            aria-hidden="true"
            className="flex h-10 w-10 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-xs font-semibold tracking-wide text-white"
          >
            CM
          </span>
          <div>
            <p translate="no" className="font-display text-base font-semibold leading-tight tracking-tight">
              CampusMentor
            </p>
            <p className="text-xs leading-tight text-white/60">College academic operations</p>
          </div>
        </div>

        <div className="max-w-xl space-y-8">
          <div className="space-y-4">
            <p className="inline-flex items-center rounded-full border border-white/15 bg-white/5 px-3 py-1 text-xs font-medium text-white/75">
              Built for class mentors and the college office
            </p>
            <h1 className="font-display text-4xl font-semibold leading-[1.1] tracking-[-0.03em] text-white xl:text-[2.75rem]">
              One calm workspace for the whole department.
            </h1>
            <p className="max-w-md text-base leading-relaxed text-white/70">
              Attendance, leave, academics, mentoring and student records stay in one coherent
              system, scoped to your role.
            </p>
          </div>

          <ul className="grid gap-4 sm:grid-cols-2">
            {HIGHLIGHTS.map((item) => {
              const Icon = item.icon
              return (
                <li key={item.title} className="flex items-start gap-3">
                  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/10 text-white">
                    <Icon className="h-4 w-4" aria-hidden="true" />
                  </span>
                  <div>
                    <p className="text-sm font-semibold text-white">{item.title}</p>
                    <p className="mt-0.5 text-xs leading-relaxed text-white/60">{item.text}</p>
                  </div>
                </li>
              )
            })}
          </ul>
        </div>

        <p className="max-w-md text-xs leading-relaxed text-white/50">
          Institution-issued accounts only. Student records and documents stay private to authorized
          staff and each student&apos;s own permitted view.
        </p>
      </section>

      <section className="flex min-h-screen items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md space-y-6">
          <div className="flex items-center gap-2.5 lg:hidden">
            <div
              aria-hidden="true"
              className="flex h-10 w-10 items-center justify-center rounded-xl bg-navy text-xs font-semibold text-white"
            >
              CM
            </div>
            <div>
              <p translate="no" className="font-display text-base font-semibold leading-tight tracking-tight text-foreground">
                CampusMentor
              </p>
              <p className="text-xs leading-tight text-muted-foreground">College academic operations</p>
            </div>
          </div>
          {children}
        </div>
      </section>
    </main>
  )
}
