import { Link } from 'react-router-dom'

export function NotFoundPage() {
  return (
    <section aria-labelledby="not-found-title" className="max-w-xl space-y-3">
      <h1 id="not-found-title" className="font-display text-xl font-semibold text-navy">
        Page not found
      </h1>
      <p className="text-sm text-muted-foreground">
        The page you requested does not exist or is not available to your account.
      </p>
      <Link
        to="/"
        className="inline-flex text-sm font-medium text-primary-dark underline-offset-4 hover:underline"
      >
        Return to overview
      </Link>
    </section>
  )
}
