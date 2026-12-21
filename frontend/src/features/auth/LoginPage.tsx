import { useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Notice } from '@/components/ui/notice'
import { useAuth } from '@/features/auth/auth-context'
import { errorMessage } from '@/lib/api/client'

function safeRedirect(value: unknown): string {
  if (typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')) {
    if (value !== '/login' && value !== '/change-password') {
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
    <main className="flex min-h-screen items-center justify-center bg-background px-4 py-10">
      <div className="w-full max-w-sm space-y-6">
        <div className="flex items-center gap-2.5">
          <div
            aria-hidden="true"
            className="flex h-9 w-9 items-center justify-center rounded-lg bg-navy text-sm font-semibold text-white"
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

        <section aria-labelledby="login-title" className="rounded-2xl border border-border bg-surface p-6 shadow-surface">
          <h1 id="login-title" className="font-display text-xl font-semibold text-navy">
            Sign in
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Use the username and password issued by your college.
          </p>

          <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4">
            {error ? <Notice tone="error" title="Could not sign in">{error}</Notice> : null}

            <Field label="Username" htmlFor="login-username" required>
              <input
                id="login-username"
                name="username"
                type="text"
                className={inputClassName}
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                maxLength={60}
                required
                disabled={busy}
              />
            </Field>

            <Field label="Password" htmlFor="login-password" required>
              <input
                id="login-password"
                name="password"
                type="password"
                className={inputClassName}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                autoComplete="current-password"
                maxLength={200}
                required
                disabled={busy}
              />
            </Field>

            <Button type="submit" className="w-full" disabled={busy} aria-busy={busy}>
              {busy ? 'Signing in…' : 'Sign in'}
            </Button>
          </form>

          <p className="mt-4 border-t border-border pt-4 text-xs leading-relaxed text-muted-foreground">
            Forgot your password? Contact your administrator. They can issue a temporary password
            that you must change when you next sign in.
          </p>
          <p className="mt-3 text-xs leading-relaxed text-muted-foreground">
            Setting up CampusMentor for the first time? The server operator must create the initial
            administrator account before anyone can sign in.
          </p>
        </section>
      </div>
    </main>
  )
}
