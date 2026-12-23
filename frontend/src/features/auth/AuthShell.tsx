import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { ArrowLeft, ArrowUpRight } from 'lucide-react'

export function AuthShell({ children }: { children: ReactNode }) {
  return (
    <main className="min-h-screen bg-background lg:grid lg:grid-cols-[minmax(0,1.08fr)_minmax(0,1fr)]">
      <section
        aria-label="About CampusMentor"
        className="relative hidden flex-col justify-between overflow-hidden bg-navy px-12 py-12 text-white lg:flex xl:px-16 xl:py-14"
      >
        <div
          aria-hidden="true"
          className="bg-grid-pattern-dark pointer-events-none absolute inset-0 opacity-45"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -right-28 top-1/4 h-96 w-96 rounded-full bg-primary/20 blur-3xl"
        />

        <div className="relative flex items-center justify-between gap-4">
          <Link to="/" className="flex items-center gap-2.5 focus-visible:rounded-lg">
            <span
              aria-hidden="true"
              className="flex h-9 w-9 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-xs font-semibold tracking-wide text-white"
            >
              CM
            </span>
            <span translate="no" className="font-display text-base font-semibold tracking-tight">
              CampusMentor
            </span>
          </Link>

          <Link
            to="/"
            className="inline-flex items-center gap-1 rounded-full border border-white/15 bg-white/5 px-3.5 py-1.5 text-xs font-medium text-white/80 transition-colors hover:bg-white/10 hover:text-white"
          >
            Overview
            <ArrowUpRight className="h-3.5 w-3.5" aria-hidden="true" />
          </Link>
        </div>

        <div className="relative my-auto max-w-lg space-y-6 py-12">
          <h2 className="font-display text-4xl font-semibold leading-[1.06] tracking-[-0.035em] text-white xl:text-[3.5rem]">
            Quiet order for every class, every term.
          </h2>
          <p className="max-w-md text-base leading-relaxed text-white/65 xl:text-lg">
            Where daily attendance, counsel, and steady progress keep their word.
          </p>
        </div>

        <p className="relative text-xs text-white/45">
          Institution-issued accounts · Role-scoped privacy
        </p>
      </section>

      <section className="relative flex min-h-screen items-center justify-center px-4 py-10 sm:px-8">
        <div aria-hidden="true" className="bg-grid-pattern pointer-events-none absolute inset-0 opacity-70" />
        <div className="relative w-full max-w-md space-y-6">
          <div className="flex items-center justify-between gap-3">
            <Link to="/" className="flex items-center gap-2.5 lg:hidden">
              <div
                aria-hidden="true"
                className="flex h-9 w-9 items-center justify-center rounded-xl bg-navy text-xs font-semibold text-white"
              >
                CM
              </div>
              <span translate="no" className="font-display text-base font-semibold tracking-tight text-foreground">
                CampusMentor
              </span>
            </Link>
            <Link
              to="/"
              className="inline-flex items-center gap-1.5 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground"
            >
              <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
              Back to overview
            </Link>
          </div>
          {children}
        </div>
      </section>
    </main>
  )
}
