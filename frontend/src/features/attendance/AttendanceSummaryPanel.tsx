import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  attendanceQueryKeys,
  getScopedStudentAttendance,
  getStudentSelfAttendance,
} from '@/features/attendance/attendanceApi'
import { errorMessage } from '@/lib/api/client'
import type { Role } from '@/lib/api/types'
import { formatDateOnly } from '@/lib/format'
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

const STATUS_NAMES: Record<string, string> = {
  P: 'Present (P)',
  A: 'Absent (A)',
  L: 'Approved Leave (L)',
  H: 'Holiday (H)',
}

interface AttendanceSummaryPanelProps {
  viewerRole: Role
  studentId?: string
}

export function AttendanceSummaryPanel({ viewerRole, studentId }: AttendanceSummaryPanelProps) {
  const [year, setYear] = useState(() => new Date().getFullYear())
  const [month, setMonth] = useState(() => new Date().getMonth() + 1)
  const [selectedClassId, setSelectedClassId] = useState<string | undefined>(undefined)

  const query = useQuery({
    queryKey:
      viewerRole === 'STUDENT'
        ? attendanceQueryKeys.selfAttendance(selectedClassId, year, month)
        : attendanceQueryKeys.studentDetail(viewerRole, studentId ?? '', selectedClassId, year, month),
    queryFn: () =>
      viewerRole === 'STUDENT'
        ? getStudentSelfAttendance(year, month, selectedClassId)
        : getScopedStudentAttendance(
            viewerRole as 'ADMIN' | 'HOD' | 'CLASS_MENTOR',
            studentId ?? '',
            year,
            month,
            selectedClassId,
          ),
    enabled: viewerRole === 'STUDENT' || Boolean(studentId),
    retry: false,
  })

  if (query.isPending) {
    return <LoadingState label="Loading attendance summary…" />
  }

  if (query.isError) {
    return <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
  }

  const data = query.data
  const overall = data.overallStats
  const monthly = data.monthlyStats

  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-5">
        <div className="col-span-2 rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4 lg:col-span-1">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs font-medium text-muted-foreground">Official attendance</p>
            <HelpTip
              title="Official attendance calculation"
              label="How official attendance is calculated"
            >
              <p>
                Official percentage = <strong className="text-foreground">Present / (Present + Absent)</strong>.
              </p>
              <p>
                <strong className="text-foreground">Approved Leave (L)</strong>,{' '}
                <strong className="text-foreground">Holiday (H)</strong>, and{' '}
                <strong className="text-foreground">Not Marked (-)</strong> days are excluded from the
                denominator and tracked separately.
              </p>
              <p>Policy threshold: {data.thresholdPercent}%.</p>
            </HelpTip>
          </div>
          <p
            className={cn(
              'mt-1 text-2xl font-semibold tabular-nums lg:text-xl',
              overall.belowThreshold ? 'text-destructive' : 'text-navy',
            )}
          >
            {overall.officialPercentage === null ? 'Not marked' : `${overall.officialPercentage.toFixed(1)}%`}
          </p>
          <p className="mt-0.5 text-xs text-muted-foreground">
            Threshold {data.thresholdPercent}%
          </p>
        </div>
        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Present (P)</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-success">{overall.presentCount}</p>
        </div>
        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Absent (A)</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-destructive">{overall.absentCount}</p>
        </div>
        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Approved Leave (L)</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-navy">{overall.approvedLeaveCount}</p>
        </div>
        <div className="rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:p-4">
          <p className="text-xs font-medium text-muted-foreground">Holiday (H)</p>
          <p className="mt-1 text-xl font-semibold tabular-nums text-warning">{overall.holidayCount}</p>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-3 rounded-2xl border border-border bg-surface p-3.5 shadow-surface sm:flex sm:flex-wrap sm:items-end">
        {(viewerRole === 'STUDENT' || viewerRole === 'ADMIN') && data.availableEnrollments.length > 1 ? (
          <div className="col-span-2 min-w-0 sm:min-w-[240px] sm:flex-1">
            <label htmlFor="att-class-select" className="mb-1 block text-xs font-medium text-muted-foreground">
              Class / semester
            </label>
            <select
              id="att-class-select"
              className={selectClassName}
              value={data.classSectionId}
              onChange={(event) => setSelectedClassId(event.target.value)}
            >
              {data.availableEnrollments.map((opt) => (
                <option key={opt.classSectionId} value={opt.classSectionId}>
                  {opt.classSectionName} ({opt.active ? 'Active' : 'Historical'})
                </option>
              ))}
            </select>
          </div>
        ) : null}

        <div className="min-w-0 sm:w-40">
          <label htmlFor="att-month-select" className="mb-1 block text-xs font-medium text-muted-foreground">
            Month
          </label>
          <select
            id="att-month-select"
            className={selectClassName}
            value={month}
            onChange={(event) => setMonth(Number(event.target.value))}
          >
            {MONTH_NAMES.map((name, idx) => (
              <option key={name} value={idx + 1}>
                {name}
              </option>
            ))}
          </select>
        </div>
        <div className="min-w-0 sm:w-28">
          <label htmlFor="att-year-select" className="mb-1 block text-xs font-medium text-muted-foreground">
            Year
          </label>
          <select
            id="att-year-select"
            className={selectClassName}
            value={year}
            onChange={(event) => setYear(Number(event.target.value))}
          >
            {[year - 1, year, year + 1].map((y) => (
              <option key={y} value={y}>
                {y}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">
            {MONTH_NAMES[month - 1]} {year} daily entries
          </h3>
          <p className="text-xs text-muted-foreground">
            Month total: P {monthly.presentCount} · A {monthly.absentCount} · L {monthly.approvedLeaveCount} ·
            H {monthly.holidayCount} · Not marked {monthly.notMarkedCount} ·{' '}
            {monthly.officialPercentage === null ? 'Not marked' : `${monthly.officialPercentage.toFixed(1)}%`}
          </p>
          {data.dailyRecords.length === 0 ? (
            <EmptyState
              title="No attendance entries in this month"
              description="Dates without entries remain Not Marked and are never counted as absent."
            />
          ) : (
            <DataTable label="Monthly daily attendance entries">
              <TableHead>
                <Th>Date</Th>
                <Th>Status</Th>
              </TableHead>
              <TableBody>
                {data.dailyRecords.map((entry) => (
                  <tr key={entry.date}>
                    <Td className="tabular-nums">{formatDateOnly(entry.date)}</Td>
                    <Td className="font-medium">{STATUS_NAMES[entry.status] ?? entry.status}</Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )}
        </div>

        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">Monthly summary for {data.classSectionName}</h3>
          {data.monthlyBreakdown.length === 0 ? (
            <EmptyState
              title="No monthly records yet"
              description="Monthly totals appear as daily attendance is marked."
            />
          ) : (
            <DataTable label="Monthly attendance summary">
              <TableHead>
                <Th>Month</Th>
                <Th numeric>P</Th>
                <Th numeric>A</Th>
                <Th numeric>L</Th>
                <Th numeric>H</Th>
                <Th numeric>Official %</Th>
              </TableHead>
              <TableBody>
                {data.monthlyBreakdown.map((row) => (
                  <tr key={`${row.year}-${row.month}`}>
                    <Td className="font-medium">
                      {MONTH_NAMES[row.month - 1]} {row.year}
                    </Td>
                    <Td numeric>{row.presentCount}</Td>
                    <Td numeric>{row.absentCount}</Td>
                    <Td numeric>{row.approvedLeaveCount}</Td>
                    <Td numeric>{row.holidayCount}</Td>
                    <Td numeric className={row.belowThreshold ? 'font-medium text-destructive' : 'font-medium'}>
                      {row.officialPercentage === null ? '—' : `${row.officialPercentage.toFixed(1)}%`}
                    </Td>
                  </tr>
                ))}
              </TableBody>
            </DataTable>
          )}
        </div>
      </div>
    </div>
  )
}
