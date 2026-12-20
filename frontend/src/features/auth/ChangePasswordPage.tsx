import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Notice } from '@/components/ui/notice'
import { useAuth } from '@/features/auth/auth-context'
import { changePasswordRequest } from '@/features/auth/authApi'
import { errorMessage } from '@/lib/api/client'
import { roleLabel } from '@/lib/format'

interface FieldErrors {
  currentPassword?: string
  newPassword?: string
  confirmPassword?: string
}

export function ChangePasswordPage() {
  const { user, refetch, logout } = useAuth()
  const navigate = useNavigate()
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState(false)
  const [busy, setBusy] = useState(false)
  const [signingOut, setSigningOut] = useState(false)

  if (!user) {
    return null
  }

  const forced = user.mustChangePassword

  function validate(): FieldErrors {
    const errors: FieldErrors = {}
    if (!currentPassword) {
      errors.currentPassword = 'Enter your current or temporary password.'
    }
    if (newPassword.length < 10 || newPassword.length > 100) {
      errors.newPassword = 'Use 10 to 100 characters.'
    } else if (!/[A-Za-z]/.test(newPassword) || !/[0-9]/.test(newPassword)) {
      errors.newPassword = 'Include at least one letter and one digit.'
    } else if (newPassword === currentPassword) {
      errors.newPassword = 'New password must differ from your current password.'
    }
    if (confirmPassword !== newPassword) {
      errors.confirmPassword = 'Passwords do not match.'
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
      await changePasswordRequest(currentPassword, newPassword)
      setCurrentPassword('')
      setNewPassword('')
      setConfirmPassword('')
      setSuccess(true)
      await refetch()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  function goToDashboard() {
    navigate('/', { replace: true })
  }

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
    <main className="flex min-h-screen items-center justify-center bg-background px-4 py-10">
      <div className="w-full max-w-md space-y-5">
        <div className="flex items-center gap-2.5">
          <div
            aria-hidden="true"
            className="flex h-9 w-9 items-center justify-center rounded-lg bg-navy text-sm font-semibold text-white"
          >
            CM
          </div>
          <div>
            <p className="font-display text-sm font-semibold leading-tight text-navy">
              Class Mentor Management System
            </p>
            <p className="text-xs leading-tight text-muted-foreground">
              {user.fullName} · {roleLabel(user.role)}
            </p>
          </div>
        </div>

        <section
          aria-labelledby="change-password-title"
          className="rounded-2xl border border-border bg-surface p-6 shadow-surface"
        >
          <h1 id="change-password-title" className="font-display text-xl font-semibold text-navy">
            {forced ? 'Change your temporary password' : 'Change password'}
          </h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {forced
              ? 'Your account was issued a temporary password. Choose a new password before continuing.'
              : 'Enter your current password, then choose a new one.'}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">
            Signed in as <span className="font-medium text-foreground">{user.username}</span>. New
            password must be 10 to 100 characters with at least one letter and one digit.
          </p>

          {success ? (
            <div className="mt-5 space-y-4">
              <Notice tone="success" title="Password changed">
                Use your new password the next time you sign in. Other active sessions for this
                account have been signed out.
              </Notice>
              <Button type="button" onClick={goToDashboard}>
                Continue to dashboard
              </Button>
            </div>
          ) : (
            <form onSubmit={handleSubmit} noValidate className="mt-5 space-y-4">
              {error ? <Notice tone="error" title="Could not change password">{error}</Notice> : null}

              <Field label="Current or temporary password" htmlFor="current-password" required error={fieldErrors.currentPassword}>
                <input
                  id="current-password"
                  type="password"
                  className={inputClassName}
                  value={currentPassword}
                  onChange={(event) => setCurrentPassword(event.target.value)}
                  autoComplete="current-password"
                  maxLength={200}
                  required
                  disabled={busy}
                />
              </Field>

              <Field label="New password" htmlFor="new-password" required error={fieldErrors.newPassword}>
                <input
                  id="new-password"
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

              <Field label="Confirm new password" htmlFor="confirm-password" required error={fieldErrors.confirmPassword}>
                <input
                  id="confirm-password"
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

              <div className="flex flex-wrap items-center gap-2 pt-1">
                <Button type="submit" disabled={busy || signingOut} aria-busy={busy}>
                  {busy ? 'Changing password…' : 'Change password'}
                </Button>
                {!forced ? (
                  <Button type="button" variant="outline" onClick={goToDashboard} disabled={busy || signingOut}>
                    Cancel
                  </Button>
                ) : (
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => void handleSignOut()}
                    disabled={busy || signingOut}
                    aria-busy={signingOut}
                  >
                    {signingOut ? 'Signing out…' : 'Sign out'}
                  </Button>
                )}
              </div>
            </form>
          )}

          {!forced && !success ? (
            <p className="mt-4 border-t border-border pt-4 text-xs text-muted-foreground">
              <Link to="/" className="font-medium text-primary-dark underline-offset-4 hover:underline">
                Return to dashboard
              </Link>
            </p>
          ) : null}
        </section>
      </div>
    </main>
  )
}
