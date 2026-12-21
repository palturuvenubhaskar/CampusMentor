import type { ReactNode } from 'react'

interface PageHeaderProps {
  title: string
  titleId?: string
  description?: string
  actions?: ReactNode
}

export function PageHeader({ title, titleId, description, actions }: PageHeaderProps) {
  return (
    <div className="flex flex-wrap items-end justify-between gap-x-4 gap-y-3">
      <div className="min-w-0 space-y-1.5">
        <h1
          id={titleId}
          className="font-display text-[1.65rem] font-semibold leading-tight tracking-[-0.025em] text-foreground"
        >
          {title}
        </h1>
        {description ? (
          <p className="max-w-3xl text-sm leading-relaxed text-muted-foreground">{description}</p>
        ) : null}
      </div>
      {actions ? <div className="flex flex-wrap items-center gap-2">{actions}</div> : null}
    </div>
  )
}
