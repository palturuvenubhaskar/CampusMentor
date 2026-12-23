import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Notice } from '@/components/ui/notice'
import { useAuth } from '@/features/auth/auth-context'
import { resetPasswordRequest } from '@/features/auth/authApi'
import { AuthShell } from '@/features/auth/AuthShell'
import { validateNewPassword } from '@/features/auth/passwordValidation'
import { errorMessage } from '@/lib/api/client'

interface FieldErrors {
  token?: string
  newPassword?: string
  confirmPassword?: string
}

export function ResetPasswordPage() {
  const { user } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const [initialUrlToken] = useState(() => searchParams.get('token')?.trim() ?? '')
  const [token, setToken] = useState(initialUrlToken)
  const [fromLink, setFromLink] = useState(initialUrlToken.length > 0)
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (searchParams.has('token')) {
      setSearchParams({}, { replace: true })
    }
  }, [searchParams, setSearchParams])

  if (user) {
    return <Navigate to={user.mustChangePassword ? '/change-password' : '/'} replace />
  }

  function validate(): FieldErrors {
    const errors: FieldErrors = validateNewPassword(newPassword, confirmPassword)
    if (!token.trim()) {
      errors.token = 'Enter the reset code from your email.'
    }
    return errors
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError(null)
    const errors = validate()
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      return
    }
    setBusy(true)
    try {
      await resetPasswordRequest(token.trim(), newPassword)
      setToken('')
      setNewPassword('')
      setConfirmPassword('')
      setSuccess(true)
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
          id="reset-password-title"
          className="font-display text-3xl font-semibold tracking-[-0.03em] text-foreground"
        >
          Set a new password
        </h1>
        <p className="text-sm leading-relaxed text-muted-foreground">
          Choose a new password to regain access to your CampusMentor account.
        </p>
      </div>

      <section
        aria-labelledby="reset-password-form-heading"
        className="rounded-2xl border border-border bg-surface p-6 shadow-surface"
      >
        <h2 id="reset-password-form-heading" className="sr-only">
          Set new password form
        </h2>
        <p className="mb-4 text-xs leading-relaxed text-muted-foreground">
          Password must be 10 to 100 characters with at least one letter and one digit.
        </p>

        {success ? (
          <div className="space-y-4">
            <Notice tone="success" title="Password updated">
              Your new password is active and any earlier sessions have been signed out. You can
              sign in now.
            </Notice>
            <Button asChild size="lg" className="w-full">
              <Link to="/login">Sign in</Link>
            </Button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {error ? (
              <Notice tone="error" title="Could not reset password">
                {error}
              </Notice>
            ) : null}

            {fromLink ? (
              <Notice tone="info" title="Reset link verified">
                Enter your new password below.{' '}
                <button
                  type="button"
                  onClick={() => {
                    setFromLink(false)
                    setToken('')
                  }}
                  className="font-semibold underline underline-offset-4"
                >
                  Use a different code
                </button>
              </Notice>
            ) : (
              <Field label="Reset code" htmlFor="reset-token" required error={fieldErrors.token}>
                <input
                  id="reset-token"
                  name="token"
                  type="text"
                  className={inputClassName}
                  value={token}
                  onChange={(event) => setToken(event.target.value)}
                  autoComplete="off"
                  autoCapitalize="none"
                  spellCheck={false}
                  maxLength={200}
                  required
                  disabled={busy}
                />
              </Field>
            )}

            <Field
              label="New password"
              htmlFor="reset-new-password"
              required
              error={fieldErrors.newPassword}
            >
              <input
                id="reset-new-password"
                type="password"
                className={inputClassName}
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
                autoComplete="new-password"
                maxLength={100}
                required
                disabled={busy}
              />
            </Field>

            <Field
              label="Confirm new password"
              htmlFor="reset-confirm-password"
              required
              error={fieldErrors.confirmPassword}
            >
              <input
                id="reset-confirm-password"
                type="password"
                className={inputClassName}
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
                autoComplete="new-password"
                maxLength={100}
                required
                disabled={busy}
              />
            </Field>

            <Button type="submit" size="lg" className="w-full" disabled={busy} aria-busy={busy}>
              {busy ? 'Updating password…' : 'Set new password'}
            </Button>
          </form>
        )}

        {!success ? (
          <div className="mt-5 flex flex-wrap items-center justify-between gap-2 border-t border-border pt-4 text-xs text-muted-foreground">
            <Link
              to="/forgot-password"
              className="font-semibold text-primary-dark underline-offset-4 hover:underline"
            >
              Request a new reset link
            </Link>
            <Link to="/login" className="font-semibold text-primary-dark underline-offset-4 hover:underline">
              Back to sign in
            </Link>
          </div>
        ) : null}
      </section>
    </AuthShell>
  )
}
