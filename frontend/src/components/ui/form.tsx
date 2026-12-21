import type { FormEvent, ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'

interface FieldProps {
  label: string
  htmlFor: string
  required?: boolean
  hint?: string
  error?: string
  className?: string
  children: ReactNode
}

export function Field({ label, htmlFor, required, hint, error, className, children }: FieldProps) {
  return (
    <div className={cn('space-y-1.5', className)}>
      <label htmlFor={htmlFor} className="block text-[13px] font-semibold text-foreground">
        {label}
        {required ? (
          <span className="ml-0.5 text-destructive" aria-hidden="true">
            *
          </span>
        ) : null}
        {required ? <span className="sr-only"> (required)</span> : null}
      </label>
      {children}
      {hint ? (
        <p id={`${htmlFor}-hint`} className="text-xs text-muted-foreground">
          {hint}
        </p>
      ) : null}
      {error ? (
        <p id={`${htmlFor}-error`} className="text-xs font-medium text-destructive">
          {error}
        </p>
      ) : null}
    </div>
  )
}

interface FormPanelProps {
  title: string
  description?: string
  onSubmit: () => void
  onCancel: () => void
  submitLabel: string
  busy?: boolean
  children: ReactNode
}

export function FormPanel({
  title,
  description,
  onSubmit,
  onCancel,
  submitLabel,
  busy = false,
  children,
}: FormPanelProps) {
  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onSubmit()
  }

  return (
    <section
      aria-label={title}
      className="rounded-2xl border border-border bg-surface p-5 shadow-surface"
    >
      <div className="mb-4">
        <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">{title}</h2>
        {description ? <p className="mt-0.5 text-sm text-muted-foreground">{description}</p> : null}
      </div>
      <form onSubmit={handleSubmit} noValidate>
        <div className="space-y-4">
          {children}
          <div className="flex flex-wrap items-center gap-2 pt-1">
            <Button type="submit" disabled={busy} aria-busy={busy}>
              {busy ? 'Saving.' : submitLabel}
            </Button>
            <Button type="button" variant="outline" onClick={onCancel} disabled={busy}>
              Cancel
            </Button>
          </div>
        </div>
      </form>
    </section>
  )
}
