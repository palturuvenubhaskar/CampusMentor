import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { Eye, EyeOff, KeyRound, UserRound } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { useAuth } from '@/features/auth/auth-context'
import { AuthShell } from '@/features/auth/AuthShell'
import { errorMessage } from '@/lib/api/client'
import { cn } from '@/lib/utils'

function safeRedirect(value: unknown): string {
  if (typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')) {
    if (
      value !== '/login' &&
      value !== '/change-password' &&
      value !== '/forgot-password' &&
      !value.startsWith('/reset-password')
    ) {
      return value
    }
  }
  return '/'
}

export function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (user) {
    return <Navigate to={user.mustChangePassword ? '/change-password' : '/'} replace />
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    const trimmed = username.trim()
    if (!trimmed || !password) {
      setError('Enter your username and password.')
      return
    }
    setBusy(true)
    try {
      const session = await login(trimmed, password)
      if (session.mustChangePassword) {
        navigate('/change-password', { replace: true })
      } else {
        const from = (location.state as { from?: unknown } | null)?.from
        navigate(safeRedirect(from), { replace: true })
      }
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthShell>
      <div className="space-y-2">
        <div className="flex items-center justify-between gap-2">
          <p className="text-xs font-semibold uppercase tracking-[0.1em] text-primary-dark">
            Sign in
          </p>
          <HelpTip
            title="Sign-in & recovery help"
            label="Sign-in, password reset, and first-time setup help"
          >
            <p>
              Need to reset your password?{' '}
              <Link
                to="/forgot-password"
                className="font-semibold text-primary-dark underline-offset-4 hover:underline"
              >
                Request an email reset link
              </Link>{' '}
              or{' '}
              <Link
                to="/reset-password"
                className="font-semibold text-primary-dark underline-offset-4 hover:underline"
              >
                enter a reset code
              </Link>
              . If your account has no registered email, ask your administrator for a temporary
              password.
            </p>
            <p>
              Setting up CampusMentor for the first time? The server operator must create the
              initial administrator account before anyone can sign in.
            </p>
          </HelpTip>
        </div>
        <h1
          id="login-title"
          className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground"
        >
          Welcome back
        </h1>
        <p className="text-sm leading-relaxed text-muted-foreground">
          Use the username and password issued by your college to open your workspace.
        </p>
      </div>

      <section
        aria-labelledby="login-form-heading"
        className="rounded-2xl border border-border bg-surface p-6 shadow-surface"
      >
        <h2 id="login-form-heading" className="sr-only">
          Sign in form
        </h2>
        <form onSubmit={handleSubmit} noValidate className="space-y-4">
          {error ? <Notice tone="error" title="Could not sign in">{error}</Notice> : null}

          <Field label="Username" htmlFor="login-username" required>
            <div className="relative">
              <UserRound
                className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground/70"
                aria-hidden="true"
              />
              <input
                id="login-username"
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

          <Field label="Password" htmlFor="login-password" required>
            <div className="relative">
              <KeyRound
                className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground/70"
                aria-hidden="true"
              />
              <input
                id="login-password"
                name="password"
                type={showPassword ? 'text' : 'password'}
                className={cn(inputClassName, 'pl-10 pr-11')}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                autoComplete="current-password"
                maxLength={200}
                required
                disabled={busy}
              />
              <button
                type="button"
                onClick={() => setShowPassword((visible) => !visible)}
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                aria-pressed={showPassword}
                disabled={busy}
                className="absolute right-1.5 top-1/2 flex h-7 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/40 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {showPassword ? (
                  <EyeOff className="h-4 w-4" aria-hidden="true" />
                ) : (
                  <Eye className="h-4 w-4" aria-hidden="true" />
                )}
              </button>
            </div>
          </Field>

          <div className="flex items-center justify-end">
            <Link
              to="/forgot-password"
              className="text-xs font-semibold text-primary-dark underline-offset-4 hover:underline"
            >
              Forgot password?
            </Link>
          </div>

          <Button type="submit" size="lg" className="w-full" disabled={busy} aria-busy={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </Button>
        </form>
      </section>
    </AuthShell>
  )
}
