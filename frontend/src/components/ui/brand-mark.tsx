import { cn } from '@/lib/utils'

interface BrandMarkProps {
  size?: 'sm' | 'md'
  className?: string
}

const SIZE_CLASSES: Record<NonNullable<BrandMarkProps['size']>, string> = {
  sm: 'h-8 w-8',
  md: 'h-9 w-9',
}

/** Monogram Ribbon SVG brand mark for CampusMentor (Concept 2). */
export function BrandMark({ size = 'md', className }: BrandMarkProps) {
  return (
    <svg
      viewBox="0 0 32 32"
      aria-hidden="true"
      className={cn('shrink-0 rounded-xl', SIZE_CLASSES[size], className)}
    >
      <rect width="32" height="32" rx="8" fill="#14112a" />
      <path
        d="M14.5 9.5A6.5 6.5 0 1 0 14.5 22.5"
        fill="none"
        stroke="#ffffff"
        strokeWidth="3"
        strokeLinecap="round"
      />
      <path
        d="M15 22.5V11.5L19.5 16.5L24 11.5V22.5"
        fill="none"
        stroke="#7c65ff"
        strokeWidth="2.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}
