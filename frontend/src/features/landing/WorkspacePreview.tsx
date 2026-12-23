import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowRight, CalendarCheck, ClipboardList, Award, MessageSquare } from 'lucide-react'
import { cn } from '@/lib/utils'

type WorkflowKey = 'ATTENDANCE' | 'LEAVE' | 'MARKS' | 'MENTORING'
type DemoCode = 'P' | 'A' | 'L' | 'H' | '-'

const NEXT_CODE: Record<DemoCode, DemoCode> = {
  P: 'A',
  A: 'H',
  H: '-',
  '-': 'P',
  L: 'L',
}

function codeTone(code: DemoCode): string {
  switch (code) {
    case 'P':
      return 'border-emerald-400/35 bg-emerald-400/15 text-emerald-200'
    case 'A':
      return 'border-rose-400/35 bg-rose-400/15 text-rose-200'
    case 'L':
      return 'border-indigo-300/40 bg-indigo-400/20 text-indigo-100'
    case 'H':
      return 'border-amber-300/35 bg-amber-400/15 text-amber-200'
    default:
      return 'border-white/15 bg-white/5 text-white/60'
  }
}

const WORKFLOWS: Record<
  WorkflowKey,
  {
    label: string
    icon: typeof CalendarCheck
    headline: string
    line: string
    ctaLabel: string
  }
> = {
  ATTENDANCE: {
    label: 'Daily register',
    icon: CalendarCheck,
    headline: 'Mark a full class in seconds.',
    line: 'Click any cell below to see how P, A, L, H, and - calculate official percentage without penalizing leave.',
    ctaLabel: 'Open register',
  },
  LEAVE: {
    label: 'Leave conflict',
    icon: ClipboardList,
    headline: 'Approve leave without silent overwrites.',
    line: 'Existing marks are preserved and flagged so the Class Mentor resolves each date with a recorded reason.',
    ctaLabel: 'Review leave',
  },
  MARKS: {
    label: 'Marks sign-off',
    icon: Award,
    headline: 'Mentor enters. HOD verifies.',
    line: 'Scores stay in Draft until submitted, then publish to students only after read-only HOD approval.',
    ctaLabel: 'Manage academics',
  },
  MENTORING: {
    label: 'Mentoring notes',
    icon: MessageSquare,
    headline: 'Private counsel stays private.',
    line: 'Internal observations remain restricted to staff while student action plans and follow-ups are shared cleanly.',
    ctaLabel: 'View mentoring',
  },
}

/**
 * Calm, single-focus dark product showcase modeled on the reference hero stage.
 */
export function WorkspacePreview() {
  const [active, setActive] = useState<WorkflowKey>('ATTENDANCE')
  const [sampleDays, setSampleDays] = useState<DemoCode[]>(['P', 'P', 'L', 'A', 'P', 'H', 'P'])

  const present = sampleDays.filter((d) => d === 'P').length
  const absent = sampleDays.filter((d) => d === 'A').length
  const leave = sampleDays.filter((d) => d === 'L').length
  const pct = present + absent > 0 ? `${((present / (present + absent)) * 100).toFixed(1)}%` : '—'

  function cycleDay(index: number) {
    setSampleDays((prev) =>
      prev.map((code, i) => (i === index && code !== 'L' ? NEXT_CODE[code] : code)),
    )
  }

  const current = WORKFLOWS[active]

  return (
    <div className="relative mx-auto w-full max-w-4xl overflow-hidden rounded-3xl border border-white/10 bg-navy p-6 text-left text-white shadow-raised sm:p-9">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute left-1/2 top-0 h-64 w-[560px] -translate-x-1/2 rounded-full bg-primary/25 blur-3xl"
      />
      <div
        aria-hidden="true"
        className="bg-grid-pattern-dark pointer-events-none absolute inset-0 opacity-45"
      />

      <div className="relative space-y-6">
        <div className="flex flex-wrap items-baseline justify-between gap-3">
          <div className="space-y-1.5">
            <h2 className="font-display text-2xl font-semibold tracking-tight text-white sm:text-[1.75rem]">
              {current.headline}
            </h2>
            <p className="max-w-2xl text-sm leading-relaxed text-white/65">{current.line}</p>
          </div>
          <span className="text-[11px] font-medium text-white/45">Interactive preview</span>
        </div>

        {/* Single uncluttered stage box */}
        <div className="rounded-2xl border border-white/12 bg-white/[0.04] p-4 sm:p-5">
          {active === 'ATTENDANCE' ? (
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex flex-wrap items-center gap-2">
                <span className="mr-1 font-mono text-xs text-white/60">Sample row</span>
                {sampleDays.map((code, idx) => (
                  <button
                    key={idx}
                    type="button"
                    onClick={() => cycleDay(idx)}
                    aria-label={`Sample day ${idx + 1}: ${code}`}
                    title={code === 'L' ? 'Approved Leave (L) is protected' : 'Click to cycle status'}
                    className={cn(
                      'h-9 w-9 rounded-xl border text-xs font-semibold transition-colors',
                      codeTone(code),
                      code === 'L' ? 'cursor-not-allowed' : 'cursor-pointer hover:border-white/50',
                    )}
                  >
                    {code}
                  </button>
                ))}
              </div>

              <div className="flex items-baseline gap-4 text-xs tabular-nums">
                <span className="text-white/65">
                  P {present} · A {absent} · L {leave}
                </span>
                <span className="font-display text-lg font-semibold text-white">{pct}</span>
              </div>
            </div>
          ) : null}

          {active === 'LEAVE' ? (
            <div className="flex flex-wrap items-center justify-between gap-3 text-xs sm:text-sm">
              <div className="space-y-1">
                <p className="font-medium text-white">Approved leave overlaps existing mark (A)</p>
                <p className="text-white/60">
                  Original attendance preserved until mentor picks Replace with L or Keep A.
                </p>
              </div>
              <div className="flex items-center gap-2">
                <span className="rounded-lg border border-indigo-300/35 bg-indigo-400/20 px-2.5 py-1 text-xs font-medium text-indigo-100">
                  Replace with L
                </span>
                <span className="rounded-lg border border-white/15 bg-white/5 px-2.5 py-1 text-xs font-medium text-white/75">
                  Keep A
                </span>
              </div>
            </div>
          ) : null}

          {active === 'MARKS' ? (
            <div className="flex flex-wrap items-center justify-between gap-3 text-xs sm:text-sm">
              <div className="flex flex-wrap items-center gap-2">
                {['Draft (Mentor)', 'Submitted', 'Verified (HOD)'].map((step, i) => (
                  <span key={step} className="inline-flex items-center gap-2">
                    <span
                      className={cn(
                        'rounded-lg border px-2.5 py-1 text-xs font-medium',
                        i === 2
                          ? 'border-emerald-400/35 bg-emerald-400/15 text-emerald-200'
                          : 'border-white/15 bg-white/5 text-white/80',
                      )}
                    >
                      {step}
                    </span>
                    {i < 2 ? <span className="text-white/35">→</span> : null}
                  </span>
                ))}
              </div>
              <span className="text-xs text-white/60">Published to students after verification</span>
            </div>
          ) : null}

          {active === 'MENTORING' ? (
            <div className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-amber-300/25 bg-amber-400/10 px-3.5 py-2.5 text-xs">
                <p className="font-semibold text-amber-200">Private internal note</p>
                <p className="mt-0.5 text-white/70">Visible only to Class Mentor, HOD, and Admin.</p>
              </div>
              <div className="rounded-xl border border-emerald-400/25 bg-emerald-400/10 px-3.5 py-2.5 text-xs">
                <p className="font-semibold text-emerald-200">Shared action plan</p>
                <p className="mt-0.5 text-white/70">Visible in student self-service with follow-up date.</p>
              </div>
            </div>
          ) : null}
        </div>

        {/* Bottom quick-switch pills + primary CTA */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5" role="tablist" aria-label="Workflow previews">
            {(['ATTENDANCE', 'LEAVE', 'MARKS', 'MENTORING'] as const).map((key) => {
              const item = WORKFLOWS[key]
              const Icon = item.icon
              const isSelected = active === key
              return (
                <button
                  key={key}
                  type="button"
                  role="tab"
                  aria-selected={isSelected}
                  onClick={() => setActive(key)}
                  className={cn(
                    'inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-xs font-medium transition-colors',
                    isSelected
                      ? 'border-white/30 bg-white/15 text-white'
                      : 'border-white/12 bg-white/[0.03] text-white/65 hover:border-white/25 hover:text-white',
                  )}
                >
                  <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                  {item.label}
                </button>
              )
            })}
          </div>

          <Link
            to="/login"
            className="inline-flex items-center gap-2 rounded-full bg-white px-5 py-2.5 text-xs font-semibold text-navy transition-colors hover:bg-primary-soft sm:text-sm"
          >
            {current.ctaLabel}
            <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
          </Link>
        </div>
      </div>
    </div>
  )
}
