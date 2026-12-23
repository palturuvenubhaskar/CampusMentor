import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ChevronLeft, ChevronRight, Download, Printer } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  attendanceQueryKeys,
  bulkMentorAttendanceDay,
  downloadAdminRegisterExcel,
  downloadHodRegisterExcel,
  downloadMentorRegisterExcel,
  getAdminClassRegister,
  getHodClassMonthlyAudit,
  getHodClassRegister,
  getMentorMonthlyAudit,
  getMentorRegister,
  invalidateAttendance,
  saveMentorAttendanceEntries,
} from '@/features/attendance/attendanceApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import type {
  AttendanceAuditDto,
  AttendanceStatus,
  BulkDayActionType,
  MonthlyRegisterRowDto,
} from '@/lib/api/types'
import { formatDateOnly, formatDateTime } from '@/lib/format'
import { cn } from '@/lib/utils'

const MONTH_NAMES = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
]

const WEEKDAY_SHORT = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

function statusText(status: AttendanceStatus | null | undefined): string {
  return status ?? '-'
}

function statusCellStyles(status: AttendanceStatus | null | undefined, dirty: boolean): string {
  const ring = dirty ? 'ring-2 ring-primary/60 ring-inset' : ''
  switch (status) {
    case 'P':
      return cn('bg-success/10 text-success font-semibold', ring)
    case 'A':
      return cn('bg-destructive/10 text-destructive font-semibold', ring)
    case 'L':
      return cn('bg-primary-soft text-navy font-semibold', ring)
    case 'H':
      return cn('bg-warning/10 text-warning font-semibold', ring)
    default:
      return cn('bg-surface text-muted-foreground', ring)
  }
}

function computeRowStats(
  row: MonthlyRegisterRowDto,
  daysInMonth: number,
  thresholdPercent: number,
  draft: Record<string, AttendanceStatus | null>,
) {
  let present = 0
  let absent = 0
  let leave = 0
  let holiday = 0
  for (let day = 1; day <= daysInMonth; day++) {
    const key = `${row.studentId}|${day}`
    const value = key in draft ? draft[key] : (row.statuses[String(day)] ?? null)
    if (value === 'P') present++
    else if (value === 'A') absent++
    else if (value === 'L') leave++
    else if (value === 'H') holiday++
  }
  const denominator = present + absent
  const percentage = denominator > 0 ? Math.round((present * 10000) / denominator) / 100 : null
  const belowThreshold = percentage !== null && percentage < thresholdPercent
  return { present, absent, leave, holiday, percentage, belowThreshold }
}

function pad2(n: number): string {
  return String(n).padStart(2, '0')
}

function isoDate(year: number, month: number, day: number): string {
  return `${year}-${pad2(month)}-${pad2(day)}`
}

export function AttendanceRegisterPage({ mode }: { mode: 'mentor' | 'hod' | 'admin' }) {
  const { classId = '' } = useParams()
  const queryClient = useQueryClient()
  const [year, setYear] = useState(() => new Date().getFullYear())
  const [month, setMonth] = useState(() => new Date().getMonth() + 1)
  const [todayStr] = useState(() => {
    const d = new Date()
    return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
  })
  const [search, setSearch] = useState('')
  const [draft, setDraft] = useState<Record<string, AttendanceStatus | null>>({})
  const [saveState, setSaveState] = useState<'idle' | 'saving' | 'saved' | 'error'>('idle')
  const [lastSavedAt, setLastSavedAt] = useState<Date | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error' | 'warning' | 'info'; title: string; message: string } | null>(null)
  const [focusedCell, setFocusedCell] = useState<{ rowIndex: number; studentId: string; day: number } | null>(null)
  const [mobileView, setMobileView] = useState<'day' | 'grid'>('day')
  const [mobileDay, setMobileDay] = useState(() => new Date().getDate())
  const [bulkDay, setBulkDay] = useState(() => new Date().getDate())
  const [bulkAction, setBulkAction] = useState<BulkDayActionType>('MARK_UNMARKED_PRESENT')
  const [bulkReason, setBulkReason] = useState('')
  const [bulkBusy, setBulkBusy] = useState(false)
  const [exportBusy, setExportBusy] = useState(false)
  const [auditOpen, setAuditOpen] = useState(false)
  const gridContainerRef = useRef<HTMLDivElement>(null)

  const queryKey =
    mode === 'mentor'
      ? attendanceQueryKeys.mentorRegister(year, month)
      : mode === 'hod'
        ? attendanceQueryKeys.hodRegister(classId, year, month)
        : attendanceQueryKeys.adminRegister(classId, year, month)

  const registerQuery = useQuery({
    queryKey,
    queryFn: () =>
      mode === 'mentor'
        ? getMentorRegister(year, month)
        : mode === 'hod'
          ? getHodClassRegister(classId, year, month)
          : getAdminClassRegister(classId, year, month),
    enabled: mode === 'mentor' || Boolean(classId),
    retry: false,
  })

  const dirtyCount = Object.keys(draft).length
  const canEdit = mode === 'mentor' && (registerQuery.data?.canEdit ?? false)

  useEffect(() => {
    function handleBeforeUnload(event: BeforeUnloadEvent) {
      if (dirtyCount > 0) {
        event.preventDefault()
      }
    }
    window.addEventListener('beforeunload', handleBeforeUnload)
    return () => window.removeEventListener('beforeunload', handleBeforeUnload)
  }, [dirtyCount])

  const registerStudents = registerQuery.data?.students
  const students = registerStudents ?? []
  const searchTerm = search.trim().toLowerCase()
  const filteredStudents = useMemo(
    () =>
      (registerStudents ?? []).filter((student) => {
        if (!searchTerm) return true
        return (
          student.fullName.toLowerCase().includes(searchTerm) ||
          student.rollNumber.toLowerCase().includes(searchTerm) ||
          student.admissionNumber.toLowerCase().includes(searchTerm)
        )
      }),
    [registerStudents, searchTerm],
  )

  const daysInMonth = registerQuery.data?.daysInMonth ?? new Date(year, month, 0).getDate()
  const clampedMobileDay = Math.min(mobileDay, daysInMonth)
  const clampedBulkDay = Math.min(bulkDay, daysInMonth)

  function effectiveStatus(student: MonthlyRegisterRowDto, day: number): AttendanceStatus | null {
    const key = `${student.studentId}|${day}`
    if (key in draft) {
      return draft[key]
    }
    return student.statuses[String(day)] ?? null
  }

  function setCellValue(student: MonthlyRegisterRowDto, day: number, next: AttendanceStatus | null) {
    if (!canEdit) return
    const saved = student.statuses[String(day)] ?? null
    if (saved === 'L') {
      setBanner({
        tone: 'warning',
        title: 'Approved Leave is protected',
        message: `${student.fullName} has Approved Leave (L) on ${isoDate(year, month, day)}. It cannot be silently overwritten from the grid.`,
      })
      return
    }
    const key = `${student.studentId}|${day}`
    setDraft((prev) => {
      const copy = { ...prev }
      if (next === saved) {
        delete copy[key]
      } else {
        copy[key] = next
      }
      return copy
    })
    setSaveState('idle')
  }

  function cycleCell(student: MonthlyRegisterRowDto, day: number) {
    const current = effectiveStatus(student, day)
    const next: AttendanceStatus | null = current === null ? 'P' : current === 'P' ? 'A' : null
    setCellValue(student, day, next)
  }

  const handleSave = useCallback(async () => {
    if (!canEdit || dirtyCount === 0) return
    setSaveState('saving')
    setBanner(null)
    const entries = Object.entries(draft).map(([key, status]) => {
      const [studentId, dayStr] = key.split('|')
      return {
        studentId,
        date: isoDate(year, month, Number(dayStr)),
        status,
      }
    })
    try {
      await saveMentorAttendanceEntries(entries)
      setDraft({})
      setSaveState('saved')
      setLastSavedAt(new Date())
      invalidateAttendance(queryClient)
    } catch (caught) {
      setSaveState('error')
      setBanner({
        tone: 'error',
        title: 'Could not save attendance changes',
        message: errorMessage(caught),
      })
    }
  }, [canEdit, dirtyCount, draft, month, queryClient, year])

  useEffect(() => {
    function handleKeySave(event: globalThis.KeyboardEvent) {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's' && canEdit && dirtyCount > 0) {
        event.preventDefault()
        void handleSave()
      }
    }
    window.addEventListener('keydown', handleKeySave)
    return () => window.removeEventListener('keydown', handleKeySave)
  }, [canEdit, dirtyCount, handleSave])

  function shiftMonth(delta: number) {
    if (dirtyCount > 0) {
      setBanner({
        tone: 'warning',
        title: 'Save or discard pending edits first',
        message: 'You have unsaved attendance edits in this month. Save or discard them before changing months.',
      })
      return
    }
    const target = new Date(year, month - 1 + delta, 1)
    setYear(target.getFullYear())
    setMonth(target.getMonth() + 1)
    setFocusedCell(null)
    setBanner(null)
    setSaveState('idle')
  }

  async function handleBulkApply() {
    if (!canEdit) return
    if (dirtyCount > 0) {
      setBanner({
        tone: 'warning',
        title: 'Save or discard pending cell edits first',
        message: 'Save or discard your pending manual edits before running a bulk day action.',
      })
      return
    }
    if (bulkAction === 'CLEAR_DAY' && !bulkReason.trim()) {
      setBanner({
        tone: 'error',
        title: 'Reason required',
        message: 'Enter a reason before clearing marked attendance for a day.',
      })
      return
    }
    setBulkBusy(true)
    setBanner(null)
    try {
      await bulkMentorAttendanceDay(
        isoDate(year, month, clampedBulkDay),
        bulkAction,
        bulkReason.trim() || undefined,
      )
      setBulkReason('')
      setSaveState('saved')
      setLastSavedAt(new Date())
      invalidateAttendance(queryClient)
      setBanner({
        tone: 'success',
        title: 'Bulk day update applied',
        message: `Updated attendance for ${isoDate(year, month, clampedBulkDay)} (existing Approved Leave entries preserved).`,
      })
    } catch (caught) {
      setBanner({
        tone: 'error',
        title: 'Bulk update failed',
        message: errorMessage(caught),
      })
    } finally {
      setBulkBusy(false)
    }
  }

  async function handleExportExcel() {
    setExportBusy(true)
    setBanner(null)
    try {
      if (mode === 'mentor') {
        await downloadMentorRegisterExcel(year, month)
      } else if (mode === 'hod') {
        await downloadHodRegisterExcel(classId, year, month)
      } else {
        await downloadAdminRegisterExcel(classId, year, month)
      }
    } catch (caught) {
      setBanner({
        tone: 'error',
        title: 'Export failed',
        message: errorMessage(caught),
      })
    } finally {
      setExportBusy(false)
    }
  }

  function moveFocus(rowIndex: number, day: number) {
    if (rowIndex < 0 || rowIndex >= filteredStudents.length || day < 1 || day > daysInMonth) {
      return
    }
    const target = gridContainerRef.current?.querySelector<HTMLButtonElement>(
      `[data-grid-cell="${rowIndex}-${day}"]`,
    )
    target?.focus()
  }

  function handleCellKeyDown(
    event: KeyboardEvent<HTMLButtonElement>,
    rowIndex: number,
    student: MonthlyRegisterRowDto,
    day: number,
  ) {
    const key = event.key
    if (key === 'ArrowRight') {
      event.preventDefault()
      moveFocus(rowIndex, day + 1)
    } else if (key === 'ArrowLeft') {
      event.preventDefault()
      moveFocus(rowIndex, day - 1)
    } else if (key === 'ArrowDown') {
      event.preventDefault()
      moveFocus(rowIndex + 1, day)
    } else if (key === 'ArrowUp') {
      event.preventDefault()
      moveFocus(rowIndex - 1, day)
    } else if (canEdit) {
      const upper = key.toUpperCase()
      if (upper === 'P') {
        event.preventDefault()
        setCellValue(student, day, 'P')
      } else if (upper === 'A') {
        event.preventDefault()
        setCellValue(student, day, 'A')
      } else if (upper === 'H') {
        event.preventDefault()
        setCellValue(student, day, 'H')
      } else if (key === '-' || key === 'Backspace' || key === 'Delete') {
        event.preventDefault()
        setCellValue(student, day, null)
      }
    }
  }

  if (registerQuery.isPending) {
    return (
      <section aria-labelledby="attendance-register-title" className="space-y-5">
        <PageHeader title="Attendance Register" titleId="attendance-register-title" />
        <LoadingState label="Loading monthly attendance register…" />
      </section>
    )
  }

  if (registerQuery.isError) {
    const unassigned = registerQuery.error instanceof ApiError && registerQuery.error.status === 403
    return (
      <section aria-labelledby="attendance-register-title" className="space-y-5">
        <PageHeader title="Attendance Register" titleId="attendance-register-title" />
        {unassigned ? (
          <EmptyState
            title={mode === 'mentor' ? 'No class assigned' : 'Access denied'}
            description={
              mode === 'mentor'
                ? 'Your Class Mentor account is not currently assigned to an active class.'
                : 'You do not have permission to view this class register.'
            }
          />
        ) : (
          <ErrorState
            message={errorMessage(registerQuery.error)}
            onRetry={() => void registerQuery.refetch()}
          />
        )}
      </section>
    )
  }

  const register = registerQuery.data
  const focusedStudent = focusedCell
    ? filteredStudents.find((s) => s.studentId === focusedCell.studentId) ?? null
    : null

  return (
    <section aria-labelledby="attendance-register-title" className="space-y-4">
      <PageHeader
        title="Attendance Register"
        titleId="attendance-register-title"
        description={`${register.classSection.name} · ${register.classSection.academicYearName ?? ''} · Semester ${register.classSection.semesterNumber} · Threshold ${register.thresholdPercent}%`}
        actions={
          <div className="no-print flex flex-wrap items-center gap-2">
            {mode !== 'mentor' ? (
              <Button variant="outline" size="sm" asChild>
                <Link to={mode === 'hod' ? '/' : '/admin/classes'}>Back</Link>
              </Button>
            ) : null}
            {mode !== 'admin' ? (
              <Button type="button" variant="outline" size="sm" onClick={() => setAuditOpen(true)}>
                Audit history
              </Button>
            ) : null}
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={exportBusy}
              onClick={() => void handleExportExcel()}
            >
              <Download className="h-3.5 w-3.5" aria-hidden="true" />
              {exportBusy ? 'Exporting…' : 'Export Excel'}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={() => window.print()}>
              <Printer className="h-3.5 w-3.5" aria-hidden="true" />
              Print
            </Button>
          </div>
        }
      />

      {banner ? (
        <div className="no-print">
          <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
            {banner.message}
          </Notice>
        </div>
      ) : null}

      <div className="no-print flex flex-wrap items-end justify-between gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5 shadow-surface">
        <div className="flex flex-wrap items-end gap-2">
          <div>
            <label htmlFor="reg-month" className="mb-1 block text-xs font-medium text-muted-foreground">
              Month
            </label>
            <div className="flex items-center gap-1">
              <Button
                type="button"
                variant="outline"
                size="icon"
                aria-label="Previous month"
                onClick={() => shiftMonth(-1)}
              >
                <ChevronLeft className="h-4 w-4" aria-hidden="true" />
              </Button>
              <select
                id="reg-month"
                className="h-9 rounded-md border border-input bg-surface px-2.5 text-sm text-foreground"
                value={month}
                onChange={(event) => {
                  if (dirtyCount > 0) {
                    setBanner({
                      tone: 'warning',
                      title: 'Save or discard pending edits first',
                      message: 'Save or discard pending edits before switching months.',
                    })
                    return
                  }
                  setMonth(Number(event.target.value))
                  setFocusedCell(null)
                }}
              >
                {MONTH_NAMES.map((name, idx) => (
                  <option key={name} value={idx + 1}>
                    {name}
                  </option>
                ))}
              </select>
              <select
                aria-label="Year"
                className="h-9 rounded-md border border-input bg-surface px-2.5 text-sm tabular-nums text-foreground"
                value={year}
                onChange={(event) => {
                  if (dirtyCount > 0) {
                    setBanner({
                      tone: 'warning',
                      title: 'Save or discard pending edits first',
                      message: 'Save or discard pending edits before switching years.',
                    })
                    return
                  }
                  setYear(Number(event.target.value))
                  setFocusedCell(null)
                }}
              >
                {[year - 1, year, year + 1].map((y) => (
                  <option key={y} value={y}>
                    {y}
                  </option>
                ))}
              </select>
              <Button
                type="button"
                variant="outline"
                size="icon"
                aria-label="Next month"
                onClick={() => shiftMonth(1)}
              >
                <ChevronRight className="h-4 w-4" aria-hidden="true" />
              </Button>
            </div>
          </div>

          <div className="w-full min-w-0 sm:w-auto sm:min-w-[190px]">
            <label htmlFor="reg-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search student
            </label>
            <input
              id="reg-search"
              type="search"
              className={inputClassName}
              placeholder="Roll no or name…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
        </div>

        <div className="flex w-full flex-wrap items-center gap-2 sm:w-auto">
          <HelpTip
            title="Attendance legend & shortcuts"
            label="Attendance legend, formula, and keyboard shortcuts"
          >
            <ul className="grid grid-cols-2 gap-x-3 gap-y-1.5">
              <li>
                <strong className="text-success">P</strong> — Present
              </li>
              <li>
                <strong className="text-destructive">A</strong> — Absent
              </li>
              <li>
                <strong className="text-navy">L</strong> — Approved Leave
              </li>
              <li>
                <strong className="text-warning">H</strong> — Holiday
              </li>
              <li className="col-span-2">
                <strong className="text-foreground">-</strong> — Not Marked
              </li>
            </ul>
            <p className="border-t border-border pt-2">
              Official % = <strong className="text-foreground">P / (P + A)</strong> (threshold{' '}
              {register.thresholdPercent}%). <strong className="text-foreground">L</strong>,{' '}
              <strong className="text-foreground">H</strong>, and{' '}
              <strong className="text-foreground">-</strong> are excluded from the denominator.
            </p>
            {canEdit ? (
              <p className="border-t border-border pt-2">
                Keys: <strong className="text-foreground">Arrows</strong> move ·{' '}
                <strong className="text-foreground">P / A / H / -</strong> mark ·{' '}
                <strong className="text-foreground">Ctrl+S</strong> save
              </p>
            ) : null}
          </HelpTip>
          <span
            role="status"
            aria-live="polite"
            className={cn(
              'rounded-md border px-2.5 py-1 text-xs font-medium',
              saveState === 'error'
                ? 'border-destructive/30 bg-destructive/5 text-destructive'
                : dirtyCount > 0
                  ? 'border-warning/30 bg-warning/5 text-warning'
                  : saveState === 'saved'
                    ? 'border-success/30 bg-success/5 text-success'
                    : 'border-border bg-secondary text-muted-foreground',
            )}
          >
            {saveState === 'saving'
              ? 'Saving changes…'
              : saveState === 'error'
                ? 'Save failed'
                : dirtyCount > 0
                  ? `Unsaved changes (${dirtyCount})`
                  : saveState === 'saved' && lastSavedAt
                    ? `Saved at ${lastSavedAt.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`
                    : canEdit
                      ? 'All changes saved'
                      : 'Read-only view'}
          </span>

          {canEdit ? (
            <>
              <Button
                type="button"
                size="sm"
                className="flex-1 sm:flex-none"
                disabled={dirtyCount === 0 || saveState === 'saving'}
                aria-busy={saveState === 'saving'}
                onClick={() => void handleSave()}
              >
                {saveState === 'saving' ? 'Saving…' : 'Save changes'}
              </Button>
              {dirtyCount > 0 ? (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={saveState === 'saving'}
                  onClick={() => {
                    setDraft({})
                    setSaveState('idle')
                  }}
                >
                  Discard
                </Button>
              ) : null}
            </>
          ) : null}
        </div>
      </div>

      <div className="hidden print:flex flex-wrap items-center gap-3 rounded-lg border border-border px-3 py-1.5 text-xs text-muted-foreground">
        <span className="font-semibold text-foreground">Legend:</span>
        <span>
          <strong className="text-success">P</strong> Present
        </span>
        <span>
          <strong className="text-destructive">A</strong> Absent
        </span>
        <span>
          <strong className="text-navy">L</strong> Approved Leave (excluded)
        </span>
        <span>
          <strong className="text-warning">H</strong> Holiday (excluded)
        </span>
        <span>
          <strong className="text-foreground">-</strong> Not Marked (excluded)
        </span>
      </div>

      {canEdit && students.length > 0 ? (
        <div className="no-print grid gap-3 rounded-2xl border border-border bg-surface shadow-surface px-3.5 py-3 shadow-surface sm:flex sm:flex-wrap sm:items-end sm:justify-between">
          <div className="grid gap-3 sm:flex sm:flex-wrap sm:items-end sm:gap-2">
            <div className="min-w-0">
              <label htmlFor="bulk-day" className="mb-1 block text-xs font-medium text-muted-foreground">
                Bulk day
              </label>
              <select
                id="bulk-day"
                className="h-10 w-full rounded-xl border border-input bg-surface px-2.5 text-sm tabular-nums sm:h-8 sm:w-auto sm:rounded-md sm:px-2 sm:text-xs"
                value={clampedBulkDay}
                onChange={(event) => setBulkDay(Number(event.target.value))}
                disabled={bulkBusy}
              >
                {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((d) => (
                  <option key={d} value={d}>
                    {isoDate(year, month, d)}
                  </option>
                ))}
              </select>
            </div>
            <div className="min-w-0">
              <label htmlFor="bulk-action" className="mb-1 block text-xs font-medium text-muted-foreground">
                Bulk action
              </label>
              <select
                id="bulk-action"
                className="h-10 w-full rounded-xl border border-input bg-surface px-2.5 text-sm sm:h-8 sm:w-auto sm:rounded-md sm:px-2 sm:text-xs"
                value={bulkAction}
                onChange={(event) => setBulkAction(event.target.value as BulkDayActionType)}
                disabled={bulkBusy}
              >
                <option value="MARK_UNMARKED_PRESENT">Mark unmarked as Present</option>
                <option value="MARK_ALL_PRESENT">Mark all Present (preserve L)</option>
                <option value="MARK_DAY_HOLIDAY">Mark day as Holiday (preserve L)</option>
                <option value="CLEAR_DAY">Clear day to Not Marked</option>
              </select>
            </div>
            <div className="min-w-0 sm:min-w-[180px]">
              <label htmlFor="bulk-reason" className="mb-1 block text-xs font-medium text-muted-foreground">
                Reason {bulkAction === 'CLEAR_DAY' ? '(required)' : '(optional)'}
              </label>
              <input
                id="bulk-reason"
                className="h-10 w-full rounded-xl border border-input bg-surface px-2.5 text-sm placeholder:text-muted-foreground/60 sm:h-8 sm:rounded-md sm:px-2.5 sm:text-xs"
                placeholder="Reason for audit log…"
                value={bulkReason}
                onChange={(event) => setBulkReason(event.target.value)}
                disabled={bulkBusy}
              />
            </div>
            <ConfirmButton
              label="Apply to day"
              confirmLabel="Confirm bulk update"
              destructive={bulkAction === 'CLEAR_DAY'}
              busy={bulkBusy}
              onConfirm={handleBulkApply}
            />
          </div>

          {focusedStudent && focusedCell ? (
            <div className="flex flex-wrap items-center gap-1.5 text-xs">
              <span className="text-muted-foreground">
                Cell: <strong className="text-foreground">{focusedStudent.rollNumber}</strong> ·{' '}
                {isoDate(year, month, focusedCell.day)}
              </span>
              {(['P', 'A', 'H'] as const).map((code) => (
                <Button
                  key={code}
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setCellValue(focusedStudent, focusedCell.day, code)}
                >
                  {code}
                </Button>
              ))}
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setCellValue(focusedStudent, focusedCell.day, null)}
              >
                Clear (-)
              </Button>
            </div>
          ) : null}
        </div>
      ) : null}

      {students.length === 0 ? (
        <EmptyState
          title="No students enrolled in this class"
          description="Ask an administrator to enroll or import students into this class."
        />
      ) : filteredStudents.length === 0 ? (
        <EmptyState title="No matching students" description="Clear or refine your search filter." />
      ) : (
        <>
          <div className="no-print flex items-center justify-between gap-2 md:hidden">
            <p className="text-xs font-medium text-muted-foreground">Mobile layout</p>
            <div className="flex gap-1">
              <Button
                type="button"
                variant={mobileView === 'day' ? 'default' : 'outline'}
                size="sm"
                onClick={() => setMobileView('day')}
              >
                Day list
              </Button>
              <Button
                type="button"
                variant={mobileView === 'grid' ? 'default' : 'outline'}
                size="sm"
                onClick={() => setMobileView('grid')}
              >
                Month grid
              </Button>
            </div>
          </div>

          {mobileView === 'day' ? (
            <div className="space-y-3 md:hidden">
              <div>
                <label htmlFor="mobile-day-select" className="mb-1 block text-xs font-medium text-muted-foreground">
                  Select date
                </label>
                <select
                  id="mobile-day-select"
                  className={selectClassName}
                  value={clampedMobileDay}
                  onChange={(event) => setMobileDay(Number(event.target.value))}
                >
                  {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((d) => {
                    const wd = WEEKDAY_SHORT[new Date(year, month - 1, d).getDay()]
                    return (
                      <option key={d} value={d}>
                        {isoDate(year, month, d)} ({wd})
                      </option>
                    )
                  })}
                </select>
              </div>
              <div className="divide-y divide-border rounded-2xl border border-border bg-surface shadow-surface">
                {filteredStudents.map((student) => {
                  const status = effectiveStatus(student, clampedMobileDay)
                  const stats = computeRowStats(student, daysInMonth, register.thresholdPercent, draft)
                  return (
                    <div key={student.studentId} className="flex flex-wrap items-center justify-between gap-2 p-3">
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-foreground">
                          <span className="tabular-nums text-muted-foreground">{student.rollNumber}</span> ·{' '}
                          {student.fullName}
                        </p>
                        <p className="text-xs tabular-nums text-muted-foreground">
                          P {stats.present} · A {stats.absent} · L {stats.leave} ·{' '}
                          {stats.percentage === null ? 'Not marked' : `${stats.percentage.toFixed(1)}%`}
                        </p>
                      </div>
                      {canEdit ? (
                        <div className="flex items-center gap-1">
                          {(['P', 'A', 'H'] as const).map((code) => (
                            <button
                              key={code}
                              type="button"
                              aria-pressed={status === code}
                              onClick={() => setCellValue(student, clampedMobileDay, code)}
                              className={cn(
                                'h-9 w-9 rounded-lg border text-xs font-semibold sm:h-8 sm:w-8 sm:rounded',
                                status === code
                                  ? 'border-primary-dark bg-primary-soft text-navy'
                                  : 'border-border bg-surface text-foreground',
                              )}
                            >
                              {code}
                            </button>
                          ))}
                          <button
                            type="button"
                            aria-pressed={status === null}
                            onClick={() => setCellValue(student, clampedMobileDay, null)}
                            className={cn(
                              'h-9 px-2.5 rounded-lg border text-xs font-medium sm:h-8 sm:rounded',
                              status === null
                                ? 'border-primary-dark bg-secondary text-foreground'
                                : 'border-border bg-surface text-muted-foreground',
                            )}
                          >
                            -
                          </button>
                        </div>
                      ) : (
                        <span className={cn('rounded px-2.5 py-1 text-xs', statusCellStyles(status, false))}>
                          {statusText(status)}
                        </span>
                      )}
                    </div>
                  )
                })}
              </div>
            </div>
          ) : null}

          <div
            ref={gridContainerRef}
            className={cn(
              'overflow-auto rounded-2xl border border-border bg-surface shadow-surface max-h-[72vh]',
              mobileView === 'day' ? 'hidden md:block' : 'block',
            )}
          >
            <table
              aria-label={`Attendance register for ${MONTH_NAMES[month - 1]} ${year}`}
              className="w-max min-w-full border-collapse text-left text-xs"
            >
              <thead className="sticky top-0 z-30 border-b border-border bg-secondary">
                <tr>
                  <th
                    scope="col"
                    className="sticky left-0 z-40 w-20 min-w-[5rem] border-r border-border bg-secondary px-2.5 py-2 font-semibold text-muted-foreground"
                  >
                    Roll
                  </th>
                  <th
                    scope="col"
                    className="sticky left-20 z-40 w-44 min-w-[11rem] border-r border-border bg-secondary px-2.5 py-2 font-semibold text-muted-foreground"
                  >
                    Student
                  </th>
                  {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((day) => {
                    const dateObj = new Date(year, month - 1, day)
                    const weekday = WEEKDAY_SHORT[dateObj.getDay()]
                    const isSunday = dateObj.getDay() === 0
                    const isToday = isoDate(year, month, day) === todayStr
                    return (
                      <th
                        key={day}
                        scope="col"
                        className={cn(
                          'w-9 min-w-[2.25rem] border-r border-border/60 px-1 py-1.5 text-center font-medium tabular-nums',
                          isToday
                            ? 'bg-primary-soft text-navy font-semibold'
                            : isSunday
                              ? 'bg-secondary/80 text-muted-foreground/80'
                              : 'text-muted-foreground',
                        )}
                      >
                        <div>{pad2(day)}</div>
                        <div className="text-[10px] font-normal">{weekday}</div>
                      </th>
                    )
                  })}
                  <th scope="col" className="px-2 py-2 text-right font-semibold text-muted-foreground">
                    P
                  </th>
                  <th scope="col" className="px-2 py-2 text-right font-semibold text-muted-foreground">
                    A
                  </th>
                  <th scope="col" className="px-2 py-2 text-right font-semibold text-muted-foreground">
                    L
                  </th>
                  <th scope="col" className="px-2 py-2 text-right font-semibold text-muted-foreground">
                    H
                  </th>
                  <th scope="col" className="px-3 py-2 text-right font-semibold text-muted-foreground">
                    Official %
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {filteredStudents.map((student, rowIndex) => {
                  const stats = computeRowStats(student, daysInMonth, register.thresholdPercent, draft)
                  return (
                    <tr key={student.studentId} className="group hover:bg-secondary/30">
                      <td className="sticky left-0 z-20 w-20 min-w-[5rem] border-r border-border bg-surface px-2.5 py-1.5 font-medium tabular-nums text-foreground group-hover:bg-secondary/30">
                        {student.rollNumber}
                      </td>
                      <td className="sticky left-20 z-20 w-44 min-w-[11rem] border-r border-border bg-surface px-2.5 py-1.5 font-medium text-foreground group-hover:bg-secondary/30">
                        <span className="block truncate" title={student.fullName}>
                          {student.fullName}
                        </span>
                      </td>
                      {Array.from({ length: daysInMonth }, (_, i) => i + 1).map((day) => {
                        const status = effectiveStatus(student, day)
                        const dirty = `${student.studentId}|${day}` in draft
                        return (
                          <td key={day} className="border-r border-border/50 p-0.5 text-center">
                            <button
                              type="button"
                              data-grid-cell={`${rowIndex}-${day}`}
                              aria-label={`Roll ${student.rollNumber}, ${student.fullName}, ${isoDate(year, month, day)}, status ${statusText(status)}`}
                              onFocus={() => setFocusedCell({ rowIndex, studentId: student.studentId, day })}
                              onClick={() => cycleCell(student, day)}
                              onKeyDown={(event) => handleCellKeyDown(event, rowIndex, student, day)}
                              className={cn(
                                'h-7 w-8 rounded text-xs transition-colors focus-visible:outline-2 focus-visible:outline-ring',
                                statusCellStyles(status, dirty),
                                canEdit ? 'cursor-pointer hover:bg-secondary' : 'cursor-default',
                              )}
                            >
                              {statusText(status)}
                            </button>
                          </td>
                        )
                      })}
                      <td className="px-2 py-1.5 text-right tabular-nums text-foreground">{stats.present}</td>
                      <td className="px-2 py-1.5 text-right tabular-nums text-foreground">{stats.absent}</td>
                      <td className="px-2 py-1.5 text-right tabular-nums text-navy">{stats.leave}</td>
                      <td className="px-2 py-1.5 text-right tabular-nums text-muted-foreground">{stats.holiday}</td>
                      <td className="whitespace-nowrap px-3 py-1.5 text-right tabular-nums font-medium">
                        {stats.percentage === null ? (
                          <span className="text-muted-foreground">—</span>
                        ) : (
                          <span className={stats.belowThreshold ? 'text-destructive' : 'text-foreground'}>
                            {stats.percentage.toFixed(1)}%
                            {stats.belowThreshold ? ' (Low)' : ''}
                          </span>
                        )}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </>
      )}

      {auditOpen ? (
        <RegisterAuditModal
          mode={mode === 'hod' ? 'hod' : 'mentor'}
          classSectionId={register.classSection.id}
          year={year}
          month={month}
          onClose={() => setAuditOpen(false)}
        />
      ) : null}
    </section>
  )
}

function RegisterAuditModal({
  mode,
  classSectionId,
  year,
  month,
  onClose,
}: {
  mode: 'mentor' | 'hod'
  classSectionId: string
  year: number
  month: number
  onClose: () => void
}) {
  const query = useQuery({
    queryKey:
      mode === 'mentor'
        ? attendanceQueryKeys.mentorAudit(year, month)
        : attendanceQueryKeys.hodAudit(classSectionId, year, month),
    queryFn: () =>
      mode === 'mentor'
        ? getMentorMonthlyAudit(year, month)
        : getHodClassMonthlyAudit(classSectionId, year, month),
    retry: false,
  })

  return (
    <Modal
      title={`Attendance audit · ${MONTH_NAMES[month - 1]} ${year}`}
      description="Every status change in the selected month is recorded with actor, timestamp, and reason."
      size="xl"
      onClose={onClose}
    >
      {query.isPending ? (
        <LoadingState label="Loading attendance audit history…" />
      ) : query.isError ? (
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : (query.data ?? []).length === 0 ? (
        <EmptyState
          title="No audit entries for this month"
          description="Attendance changes recorded during this month will appear here."
        />
      ) : (
        <DataTable label="Attendance audit log">
          <TableHead>
            <Th>Changed at</Th>
            <Th>Date</Th>
            <Th>Student</Th>
            <Th>Previous</Th>
            <Th>New</Th>
            <Th>Actor</Th>
            <Th>Reason</Th>
          </TableHead>
          <TableBody>
            {(query.data ?? []).map((entry: AttendanceAuditDto) => (
              <tr key={entry.id}>
                <Td className="whitespace-nowrap tabular-nums">{formatDateTime(entry.changedAt)}</Td>
                <Td className="whitespace-nowrap tabular-nums">{formatDateOnly(entry.attendanceDate)}</Td>
                <Td>
                  <span className="tabular-nums text-muted-foreground">{entry.rollNumber}</span> ·{' '}
                  <span className="font-medium">{entry.studentName}</span>
                </Td>
                <Td className="font-medium">{entry.previousStatus ?? '-'}</Td>
                <Td className="font-medium">{entry.newStatus ?? '-'}</Td>
                <Td>{entry.actorUsername ?? '—'}</Td>
                <Td>{entry.reason ?? '—'}</Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}
    </Modal>
  )
}
