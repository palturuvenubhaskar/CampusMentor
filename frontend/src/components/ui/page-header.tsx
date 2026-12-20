import type { ReactNode } from 'react'

interface PageHeaderProps {
  title: string
  titleId?: string
  description?: string
  actions?: ReactNode
}

export function PageHeader({ title, titleId, description, actions }: PageHeaderProps) {
  return (
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div className="min-w-0">
        <h1 id={titleId} className="font-display text-xl font-semibold text-navy">
          {title}
        </h1>
        {description ? <p className="mt-1 text-sm text-muted-foreground">{description}</p> : null}
      </div>
      {actions ? <div className="flex flex-wrap items-center gap-2">{actions}</div> : null}
    </div>
  )
}
