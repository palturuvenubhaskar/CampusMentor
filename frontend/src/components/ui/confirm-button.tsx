import { useState } from 'react'
import { Button, type ButtonProps } from '@/components/ui/button'

interface ConfirmButtonProps {
  label: string
  confirmLabel: string
  onConfirm: () => Promise<unknown> | void
  busy?: boolean
  disabled?: boolean
  variant?: ButtonProps['variant']
  size?: ButtonProps['size']
  destructive?: boolean
}

/**
 * Inline two-step confirmation for high-impact actions. The first click reveals
 * an explicit confirm/cancel pair next to the row it affects.
 */
export function ConfirmButton({
  label,
  confirmLabel,
  onConfirm,
  busy = false,
  disabled = false,
  variant = 'outline',
  size = 'sm',
  destructive = false,
}: ConfirmButtonProps) {
  const [confirming, setConfirming] = useState(false)

  if (!confirming) {
    return (
      <Button type="button" variant={variant} size={size} disabled={disabled} onClick={() => setConfirming(true)}>
        {label}
      </Button>
    )
  }

  async function handleConfirm() {
    try {
      await onConfirm()
    } finally {
      setConfirming(false)
    }
  }

  return (
    <span className="inline-flex flex-wrap items-center gap-1.5">
      <Button
        type="button"
        variant={destructive ? 'destructive' : 'default'}
        size={size}
        disabled={busy}
        aria-busy={busy}
        onClick={() => void handleConfirm()}
      >
        {busy ? 'Working…' : confirmLabel}
      </Button>
      <Button type="button" variant="ghost" size={size} disabled={busy} onClick={() => setConfirming(false)}>
        Cancel
      </Button>
    </span>
  )
}
