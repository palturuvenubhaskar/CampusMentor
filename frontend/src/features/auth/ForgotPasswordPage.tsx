import { useState, type FormEvent } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { UserRound } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Notice } from '@/components/ui/notice'
import { useAuth } from '@/features/auth/auth-context'
import { forgotPasswordRequest } from '@/features/auth/authApi'
import { AuthShell } from '@/features/auth/AuthShell'
import { errorMessage } from '@/lib/api/client'
import { cn } from '@/lib/utils'

export function ForgotPasswordPage() {
  const { user } = useAuth()
  const [username, setUsername] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [sentMessage, setSentMessage] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (user) {
    return <Navigate to={user.mustChangePassword ? '/change-password' : '/'} replace />
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    const trimmed = username.trim()
    if (!trimmed) {
      setError('Enter your username.')
      return
    }
    setBusy(true)
    try {
      const response = await forgotPasswordRequest(trimmed)
      setSentMessage(response.message)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthShell>
      <div className="space-y-2">
        <p className="text-xs font-semibold uppercase tracking-[0.1em] text-primary-dark">
          Account recovery
        </p>
        <h1
          id="forgot-password-title"
          className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground"
        >
          Forgot your password?
        </h1>
        <p className="text-sm leading-relaxed text-muted-foreground">
          Enter your username. We will email a one-time password reset link to the email address on
          file for your account.
        </p>
      </div>

      <section
        aria-labelledby="forgot-password-form-heading"
        className="rounded-2xl border border-border bg-surface p-6 shadow-surface"
      >
        <h2 id="forgot-password-form-heading" className="sr-only">
          Password reset request form
        </h2>

        {sentMessage ? (
          <div className="space-y-4">
            <Notice tone="success" title="Check your email">
              {sentMessage}
            </Notice>
            <p className="text-xs leading-relaxed text-muted-foreground">
              Open the link in the email to choose a new password, or paste the reset code directly
              on the reset page.
            </p>
            <div className="flex flex-wrap items-center gap-2">
              <Button asChild>
                <Link to="/reset-password">Enter reset code</Link>
              </Button>
              <Button asChild variant="outline">
                <Link to="/login">Back to sign in</Link>
              </Button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {error ? (
              <Notice tone="error" title="Could not send reset link">
                {error}
              </Notice>
            ) : null}

            <Field label="Username" htmlFor="forgot-username" required>
              <div className="relative">
                <UserRound
                  className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground/70"
                  aria-hidden="true"
                />
                <input
                  id="forgot-username"
                  name="username"
                  type="text"
                  className={cn(inputClassName, 'pl-10')}
                  value={username}
                  onChange={(event) => setUsername(event.target.value)}
                  autoComplete="username"
                  autoCapitalize="none"
                  spellCheck={false}
                  maxLength={60}
                  required
                  disabled={busy}
                />
              </div>
            </Field>

            <Button type="submit" size="lg" className="w-full" disabled={busy} aria-busy={busy}>
              {busy ? 'Sending reset link…' : 'Send reset link'}
            </Button>
          </form>
        )}

        <div className="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-4 text-xs text-muted-foreground">
          <Link to="/login" className="font-semibold text-primary-dark underline-offset-4 hover:underline">
            Back to sign in
          </Link>
          <Link
            to="/reset-password"
            className="font-semibold text-primary-dark underline-offset-4 hover:underline"
          >
            Already have a reset code?
          </Link>
        </div>
      </section>
    </AuthShell>
  )
}
