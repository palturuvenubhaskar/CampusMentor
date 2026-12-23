import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  invalidateMentoring,
  listMentorClassMentoring,
  mentoringQueryKeys,
  updateMentoringSession,
} from '@/features/mentoring/mentoringApi'
import { ApiError, errorMessage } from '@/lib/api/client'
import type { MentoringSessionDto, MentoringStatus } from '@/lib/api/types'
import { formatDateOnly } from '@/lib/format'

export function MentorMentoringPage() {
  const queryClient = useQueryClient()
  const query = useQuery({
    queryKey: mentoringQueryKeys.mentorClass,
    queryFn: listMentorClassMentoring,
    retry: false,
  })

  const [statusFilter, setStatusFilter] = useState<'ALL' | 'FOLLOW_UPS' | MentoringStatus>('ALL')
  const [search, setSearch] = useState('')

  const rawSessions = query.data
  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return (rawSessions ?? []).filter((s) => {
      if (statusFilter === 'FOLLOW_UPS' && (!s.followUpDate || s.status === 'COMPLETED')) return false
      if (
        statusFilter !== 'ALL' &&
        statusFilter !== 'FOLLOW_UPS' &&
        s.status !== statusFilter
      ) {
        return false
      }
      if (!q) return true
      return (
        s.studentName.toLowerCase().includes(q) ||
        s.rollNumber.toLowerCase().includes(q) ||
        s.discussionSummary.toLowerCase().includes(q)
      )
    })
  }, [rawSessions, search, statusFilter])

  async function handleStatusChange(session: MentoringSessionDto, nextStatus: MentoringStatus) {
    await updateMentoringSession(session.id, {
      sessionDate: session.sessionDate,
      meetingType: session.meetingType,
      discussionSummary: session.discussionSummary,
      internalNotes: session.internalNotes,
      studentActionPlan: session.studentActionPlan,
      shareWithStudent: session.shareWithStudent,
      followUpDate: session.followUpDate,
      status: nextStatus,
    })
    invalidateMentoring(queryClient)
  }

  if (query.isPending) {
    return (
      <section aria-labelledby="mentor-mentoring-title" className="space-y-5">
        <PageHeader title="Mentoring &amp; follow-ups" titleId="mentor-mentoring-title" />
        <LoadingState label="Loading class mentoring sessions…" />
      </section>
    )
  }

  if (query.isError) {
    const unassigned = query.error instanceof ApiError && query.error.status === 403
    return (
      <section aria-labelledby="mentor-mentoring-title" className="space-y-5">
        <PageHeader title="Mentoring &amp; follow-ups" titleId="mentor-mentoring-title" />
        {unassigned ? (
          <EmptyState
            title="No class assigned"
            description="Your Class Mentor account is not currently assigned to an active class."
          />
        ) : (
          <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
        )}
      </section>
    )
  }

  return (
    <section aria-labelledby="mentor-mentoring-title" className="space-y-5">
      <PageHeader
        title="Mentoring &amp; follow-ups"
        titleId="mentor-mentoring-title"
        description="Track mentoring sessions, action plans, and scheduled follow-ups."
        actions={
          <>
            <HelpTip
              title="Mentoring records & visibility"
              label="How mentoring sessions and private notes work"
            >
              <p>
                Open any student profile to record a new mentoring session.
              </p>
              <p>
                <strong className="text-foreground">Private internal notes</strong> stay restricted
                to staff and are excluded from student views. Only shared action plans and follow-up
                dates are visible to the student.
              </p>
            </HelpTip>
            <Button variant="outline" size="sm" asChild>
              <Link to="/mentor/students">Open student directory</Link>
            </Button>
          </>
        }
      />

      <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
        <div className="min-w-[200px] flex-1">
          <label htmlFor="mentor-mentoring-search" className="mb-1 block text-xs font-medium text-muted-foreground">
            Search sessions
          </label>
          <input
            id="mentor-mentoring-search"
            type="search"
            className={inputClassName}
            placeholder="Search roll no, student name, or notes…"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </div>
        <div className="w-48">
          <label htmlFor="mentor-mentoring-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
            Filter
          </label>
          <select
            id="mentor-mentoring-filter"
            className={selectClassName}
            value={statusFilter}
            onChange={(event) =>
              setStatusFilter(event.target.value as 'ALL' | 'FOLLOW_UPS' | MentoringStatus)
            }
          >
            <option value="ALL">All sessions</option>
            <option value="FOLLOW_UPS">Scheduled follow-ups</option>
            <option value="OPEN">Open</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="COMPLETED">Completed</option>
          </select>
        </div>
      </div>

      {filtered.length === 0 ? (
        <EmptyState
          title="No mentoring sessions match"
          description="Open a student profile under Students to record a mentoring session."
        />
      ) : (
        <DataTable label="Class mentoring sessions">
          <TableHead>
            <Th>Date</Th>
            <Th>Student</Th>
            <Th>Summary</Th>
            <Th>Visibility</Th>
            <Th>Follow-up</Th>
            <Th>Status</Th>
            <Th>Profile</Th>
          </TableHead>
          <TableBody>
            {filtered.map((s) => (
              <tr key={s.id}>
                <Td className="whitespace-nowrap tabular-nums">{formatDateOnly(s.sessionDate)}</Td>
                <Td>
                  <p className="font-medium">{s.studentName}</p>
                  <p className="font-mono text-xs text-muted-foreground">Roll {s.rollNumber}</p>
                </Td>
                <Td className="max-w-sm">
                  <p className="line-clamp-2 text-sm">{s.discussionSummary}</p>
                  {s.internalNotes ? (
                    <p className="mt-0.5 text-xs text-warning">Has private internal notes</p>
                  ) : null}
                </Td>
                <Td className="text-xs">
                  {s.shareWithStudent ? 'Action plan shared' : 'Staff only'}
                </Td>
                <Td className="whitespace-nowrap tabular-nums text-xs">
                  {s.followUpDate ? formatDateOnly(s.followUpDate) : '—'}
                </Td>
                <Td>
                  <select
                    aria-label={`Status for ${s.studentName} on ${formatDateOnly(s.sessionDate)}`}
                    className="h-8 rounded-md border border-input bg-surface px-2 text-xs"
                    value={s.status}
                    onChange={(event) =>
                      void handleStatusChange(s, event.target.value as MentoringStatus)
                    }
                  >
                    <option value="OPEN">Open</option>
                    <option value="IN_PROGRESS">In Progress</option>
                    <option value="COMPLETED">Completed</option>
                  </select>
                </Td>
                <Td>
                  <Button variant="outline" size="sm" asChild>
                    <Link to={`/mentor/students/${s.studentId}`}>Open profile</Link>
                  </Button>
                </Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}
    </section>
  )
}
