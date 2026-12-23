import { useEffect, useId, useLayoutEffect, useRef, useState, type ReactNode } from 'react'
import { HelpCircle, X } from 'lucide-react'
import { cn } from '@/lib/utils'

interface HelpTipProps {
  /** Short heading shown at the top of the help popover. */
  title: string
  /** Accessible button label (defaults to title). */
  label?: string
  /** Popover body (legend items, formulas, or concise explanation). */
  children: ReactNode
  className?: string
}

/**
 * Compact `?` button that reveals legends, formulas, or policy explanations
 * on click/keyboard activation without cluttering the screen.
 */
export function HelpTip({ title, label, children, className }: HelpTipProps) {
  const [open, setOpen] = useState(false)
  const [coords, setCoords] = useState<{ top: number; left: number; width: number }>({
    top: 0,
    left: 12,
    width: 320,
  })
  const triggerRef = useRef<HTMLButtonElement>(null)
  const panelRef = useRef<HTMLDivElement>(null)
  const panelId = useId()
  const titleId = useId()
  const accessibleLabel = label ?? title

  const updatePosition = () => {
    const trigger = triggerRef.current
    if (!trigger) return
    const rect = trigger.getBoundingClientRect()
    const viewportW = window.innerWidth
    const viewportH = window.innerHeight
    const margin = 12
    const panelWidth = Math.min(340, viewportW - margin * 2)
    const panelHeight = panelRef.current?.offsetHeight ?? 200

    let left = rect.right - panelWidth
    if (left < margin) {
      left = Math.min(rect.left, viewportW - panelWidth - margin)
    }
    left = Math.max(margin, Math.min(left, viewportW - panelWidth - margin))

    let top = rect.bottom + 8
    if (top + panelHeight > viewportH - margin && rect.top - panelHeight - 8 >= margin) {
      top = rect.top - panelHeight - 8
    }

    setCoords({ top, left, width: panelWidth })
  }

  useLayoutEffect(() => {
    if (!open) return
    updatePosition()
  }, [open])

  useEffect(() => {
    if (!open) return

    function handlePointerDown(event: PointerEvent) {
      const target = event.target as Node
      if (
        panelRef.current?.contains(target) ||
        triggerRef.current?.contains(target)
      ) {
        return
      }
      setOpen(false)
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        event.stopPropagation()
        setOpen(false)
        triggerRef.current?.focus()
      }
    }

    function handleViewportChange() {
      updatePosition()
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    window.addEventListener('resize', handleViewportChange)
    window.addEventListener('scroll', handleViewportChange, true)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
      window.removeEventListener('resize', handleViewportChange)
      window.removeEventListener('scroll', handleViewportChange, true)
    }
  }, [open])

  return (
    <span className={cn('no-print relative inline-flex items-center print:hidden', className)}>
      <button
        ref={triggerRef}
        type="button"
        aria-label={accessibleLabel}
        aria-expanded={open}
        aria-controls={open ? panelId : undefined}
        title={accessibleLabel}
        onClick={() => setOpen((prev) => !prev)}
        className={cn(
          'inline-flex h-7 w-7 items-center justify-center rounded-full border border-border bg-surface text-muted-foreground transition-colors hover:border-primary/40 hover:bg-primary-soft/60 hover:text-primary-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-background',
          open && 'border-primary/50 bg-primary-soft text-primary-dark',
        )}
      >
        <HelpCircle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
      </button>

      {open ? (
        <div
          ref={panelRef}
          id={panelId}
          role="region"
          aria-labelledby={titleId}
          style={{ top: coords.top, left: coords.left, width: coords.width }}
          className="fixed z-[60] max-h-[calc(100dvh-2rem)] overflow-y-auto rounded-2xl border border-border bg-surface p-3.5 text-left text-xs leading-relaxed text-muted-foreground shadow-raised"
        >
          <div className="flex items-start justify-between gap-2 border-b border-border pb-2">
            <p id={titleId} className="font-semibold text-foreground">
              {title}
            </p>
            <button
              type="button"
              aria-label="Close help"
              onClick={() => {
                setOpen(false)
                triggerRef.current?.focus()
              }}
              className="-mr-1 -mt-0.5 rounded-md p-1 text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
            >
              <X className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
          <div className="mt-2.5 space-y-2">{children}</div>
        </div>
      ) : null}
    </span>
  )
}
