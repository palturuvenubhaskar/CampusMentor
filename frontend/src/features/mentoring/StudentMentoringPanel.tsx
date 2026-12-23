import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { formGridClassName, inputClassName, selectClassName, textareaClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import {
  createMentoringSession,
  invalidateMentoring,
  listScopedStudentMentoring,
  mentoringQueryKeys,
  updateMentoringActionItemStatus,
  updateMentoringSession,
} from '@/features/mentoring/mentoringApi'
import { errorMessage } from '@/lib/api/client'
import type { MeetingType, MentoringSessionDto, MentoringStatus, Role } from '@/lib/api/types'
import { formatDateOnly } from '@/lib/format'
import { cn } from '@/lib/utils'

const STATUS_BADGE: Record<MentoringStatus, string> = {
  OPEN: 'border-warning/30 bg-warning/10 text-warning',
  IN_PROGRESS: 'border-primary/30 bg-primary-soft text-navy',
  COMPLETED: 'border-success/30 bg-success/10 text-success',
}

export function StudentMentoringPanel({
  viewerRole,
  studentId,
}: {
  viewerRole: Extract<Role, 'ADMIN' | 'HOD' | 'CLASS_MENTOR'>
  studentId: string
}) {
  const queryClient = useQueryClient()
  const query = useQuery({
    queryKey: mentoringQueryKeys.studentDetail(viewerRole, studentId),
    queryFn: () => listScopedStudentMentoring(viewerRole, studentId),
    retry: false,
  })

  const [formOpen, setFormOpen] = useState(false)
  const [sessionDate, setSessionDate] = useState(() => new Date().toISOString().slice(0, 10))
  const [meetingType, setMeetingType] = useState<MeetingType>('IN_PERSON')
  const [discussionSummary, setDiscussionSummary] = useState('')
  const [internalNotes, setInternalNotes] = useState('')
  const [studentActionPlan, setStudentActionPlan] = useState('')
  const [shareWithStudent, setShareWithStudent] = useState(true)
  const [followUpDate, setFollowUpDate] = useState('')
  const [status, setStatus] = useState<MentoringStatus>('OPEN')
  const [actionItemTitle, setActionItemTitle] = useState('')
  const [actionItemDue, setActionItemDue] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [banner, setBanner] = useState<{ tone: 'success' | 'error'; title: string; message: string } | null>(null)

  const canWrite = viewerRole === 'CLASS_MENTOR'

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    if (!discussionSummary.trim()) {
      setError('Enter a discussion summary.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      await createMentoringSession(studentId, {
        sessionDate,
        meetingType,
        discussionSummary: discussionSummary.trim(),
        internalNotes: internalNotes.trim() || null,
        studentActionPlan: studentActionPlan.trim() || null,
        shareWithStudent,
        followUpDate: followUpDate || null,
        status,
        actionItems: actionItemTitle.trim()
          ? [{ title: actionItemTitle.trim(), dueDate: actionItemDue || null }]
          : [],
      })
      setDiscussionSummary('')
      setInternalNotes('')
      setStudentActionPlan('')
      setFollowUpDate('')
      setActionItemTitle('')
      setActionItemDue('')
      setFormOpen(false)
      invalidateMentoring(queryClient)
      setBanner({
        tone: 'success',
        title: 'Mentoring session recorded',
        message: 'Private internal notes stay restricted to authorized staff.',
      })
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleSessionStatus(session: MentoringSessionDto, nextStatus: MentoringStatus) {
    try {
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
    } catch (caught) {
      setBanner({ tone: 'error', title: 'Could not update status', message: errorMessage(caught) })
    }
  }

  async function handleToggleActionItem(itemId: string, nextStatus: MentoringStatus) {
    try {
      await updateMentoringActionItemStatus(itemId, nextStatus)
      invalidateMentoring(queryClient)
    } catch (caught) {
      setBanner({ tone: 'error', title: 'Could not update action item', message: errorMessage(caught) })
    }
  }

  if (query.isPending) {
    return <LoadingState label="Loading mentoring history…" />
  }

  if (query.isError) {
    return <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
  }

  const sessions = query.data

  return (
    <div className="space-y-4">
      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={() => setBanner(null)}>
          {banner.message}
        </Notice>
      ) : null}

      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <h3 className="text-sm font-semibold text-foreground">Mentoring sessions</h3>
          <HelpTip
            title="Mentoring privacy & visibility"
            label="How mentoring visibility and private notes work"
          >
            <p>
              Private internal observations are stored separately and{' '}
              <strong className="text-foreground">never shown to students</strong>.
            </p>
            <p>
              Only the student-facing action plan and follow-up date appear in student self-service
              when sharing is enabled.
            </p>
          </HelpTip>
        </div>
        {canWrite ? (
          <Button type="button" size="sm" onClick={() => setFormOpen((open) => !open)}>
            {formOpen ? 'Close form' : 'Record mentoring session'}
          </Button>
        ) : null}
      </div>

      {formOpen && canWrite ? (
        <form
          onSubmit={(event) => void handleCreate(event)}
          className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5"
        >
          <h3 className="font-display text-lg font-semibold tracking-tight text-foreground">New mentoring session</h3>
          {error ? (
            <Notice tone="error" title="Could not save session" onDismiss={() => setError(null)}>
              {error}
            </Notice>
          ) : null}

          <div className={formGridClassName}>
            <Field label="Session date" htmlFor="mentoring-date" required>
              <input
                id="mentoring-date"
                type="date"
                className={inputClassName}
                value={sessionDate}
                onChange={(event) => setSessionDate(event.target.value)}
              />
            </Field>
            <Field label="Meeting type" htmlFor="mentoring-type" required>
              <select
                id="mentoring-type"
                className={selectClassName}
                value={meetingType}
                onChange={(event) => setMeetingType(event.target.value as MeetingType)}
              >
                <option value="IN_PERSON">In person</option>
                <option value="PHONE">Phone</option>
                <option value="VIDEO">Video call</option>
                <option value="GROUP">Group</option>
              </select>
            </Field>
            <Field label="Follow-up date (optional)" htmlFor="mentoring-followup">
              <input
                id="mentoring-followup"
                type="date"
                className={inputClassName}
                value={followUpDate}
                onChange={(event) => setFollowUpDate(event.target.value)}
              />
            </Field>
            <Field label="Status" htmlFor="mentoring-status">
              <select
                id="mentoring-status"
                className={selectClassName}
                value={status}
                onChange={(event) => setStatus(event.target.value as MentoringStatus)}
              >
                <option value="OPEN">Open</option>
                <option value="IN_PROGRESS">In Progress</option>
                <option value="COMPLETED">Completed</option>
              </select>
            </Field>
          </div>

          <Field label="Discussion summary (staff record)" htmlFor="mentoring-discussion" required>
            <textarea
              id="mentoring-discussion"
              className={textareaClassName}
              value={discussionSummary}
              onChange={(event) => setDiscussionSummary(event.target.value)}
              placeholder="Academic progress, attendance concerns, or goals discussed…"
            />
          </Field>

          <Field
            label="Private internal notes (restricted — never visible to student)"
            htmlFor="mentoring-internal-notes"
            hint="Stored separately and excluded from all student self-service endpoints."
          >
            <textarea
              id="mentoring-internal-notes"
              className={textareaClassName}
              value={internalNotes}
              onChange={(event) => setInternalNotes(event.target.value)}
              placeholder="Sensitive mentor observations or private context…"
            />
          </Field>

          <Field label="Student-facing action plan" htmlFor="mentoring-action-plan">
            <textarea
              id="mentoring-action-plan"
              className={textareaClassName}
              value={studentActionPlan}
              onChange={(event) => setStudentActionPlan(event.target.value)}
              placeholder="Concrete next steps shared with the student…"
            />
          </Field>

          <label className="inline-flex items-center gap-2 text-sm text-foreground">
            <input
              type="checkbox"
              checked={shareWithStudent}
              onChange={(event) => setShareWithStudent(event.target.checked)}
            />
            Share action plan and follow-up date with student (private internal notes remain hidden)
          </label>

          <div className={formGridClassName}>
            <Field label="Initial action item (optional)" htmlFor="mentoring-item-title">
              <input
                id="mentoring-item-title"
                type="text"
                className={inputClassName}
                value={actionItemTitle}
                onChange={(event) => setActionItemTitle(event.target.value)}
                placeholder="e.g., Complete backlog lab submission"
              />
            </Field>
            <Field label="Action item due date" htmlFor="mentoring-item-due">
              <input
                id="mentoring-item-due"
                type="date"
                className={inputClassName}
                value={actionItemDue}
                onChange={(event) => setActionItemDue(event.target.value)}
              />
            </Field>
          </div>

          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={busy}>
              {busy ? 'Saving…' : 'Save session'}
            </Button>
          </div>
        </form>
      ) : null}

      {sessions.length === 0 ? (
        <EmptyState
          title="No mentoring sessions recorded"
          description={
            canWrite
              ? 'Use Record mentoring session to document guidance, action plans, and follow-up dates.'
              : 'No mentoring sessions are on record for this student yet.'
          }
        />
      ) : (
        <div className="space-y-3">
          {sessions.map((session) => (
            <article
              key={session.id}
              className="space-y-3 rounded-2xl border border-border bg-surface shadow-surface p-4"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <p className="text-sm font-semibold text-foreground tabular-nums">
                    {formatDateOnly(session.sessionDate)} · {session.meetingType.replace('_', ' ')}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {session.classSectionName} · Mentor {session.mentorUsername}
                    {session.followUpDate ? ` · Follow-up ${formatDateOnly(session.followUpDate)}` : ''}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <span
                    className={cn(
                      'inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-medium',
                      session.shareWithStudent
                        ? 'border-border bg-secondary text-foreground'
                        : 'border-warning/30 bg-warning/10 text-warning',
                    )}
                  >
                    {session.shareWithStudent ? 'Action plan shared' : 'Staff only'}
                  </span>
                  {canWrite ? (
                    <select
                      aria-label={`Session status on ${formatDateOnly(session.sessionDate)}`}
                      className="h-7 rounded-md border border-input bg-surface px-2 text-xs font-medium"
                      value={session.status}
                      onChange={(event) =>
                        void handleToggleSessionStatus(session, event.target.value as MentoringStatus)
                      }
                    >
                      <option value="OPEN">Open</option>
                      <option value="IN_PROGRESS">In Progress</option>
                      <option value="COMPLETED">Completed</option>
                    </select>
                  ) : (
                    <span
                      className={cn(
                        'inline-flex items-center rounded-md border px-2 py-0.5 text-xs font-medium',
                        STATUS_BADGE[session.status],
                      )}
                    >
                      {session.status}
                    </span>
                  )}
                </div>
              </div>

              <div className="grid gap-3 md:grid-cols-2">
                <div>
                  <p className="text-xs font-medium text-muted-foreground">Discussion summary</p>
                  <p className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">
                    {session.discussionSummary}
                  </p>
                </div>
                {session.studentActionPlan ? (
                  <div>
                    <p className="text-xs font-medium text-muted-foreground">Student action plan</p>
                    <p className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">
                      {session.studentActionPlan}
                    </p>
                  </div>
                ) : null}
              </div>

              {session.internalNotes ? (
                <div className="rounded-lg border border-warning/30 bg-warning/5 p-3">
                  <p className="text-xs font-semibold text-warning">
                    Private internal notes (hidden from student)
                  </p>
                  <p className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">
                    {session.internalNotes}
                  </p>
                </div>
              ) : null}

              {session.actionItems.length > 0 ? (
                <div className="border-t border-border pt-2">
                  <p className="mb-1.5 text-xs font-medium text-muted-foreground">Action items</p>
                  <ul className="space-y-1.5">
                    {session.actionItems.map((item) => (
                      <li
                        key={item.id}
                        className="flex flex-wrap items-center justify-between gap-2 text-sm"
                      >
                        <span>
                          <span className={item.status === 'COMPLETED' ? 'line-through text-muted-foreground' : 'text-foreground'}>
                            {item.title}
                          </span>
                          {item.dueDate ? (
                            <span className="ml-2 text-xs text-muted-foreground tabular-nums">
                              (Due {formatDateOnly(item.dueDate)})
                            </span>
                          ) : null}
                        </span>
                        {canWrite ? (
                          <select
                            aria-label={`Action item status: ${item.title}`}
                            className="h-7 rounded-md border border-input bg-surface px-2 text-xs"
                            value={item.status}
                            onChange={(event) =>
                              void handleToggleActionItem(item.id, event.target.value as MentoringStatus)
                            }
                          >
                            <option value="OPEN">Open</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="COMPLETED">Completed</option>
                          </select>
                        ) : (
                          <span className="text-xs text-muted-foreground">{item.status}</span>
                        )}
                      </li>
                    ))}
                  </ul>
                </div>
              ) : null}
            </article>
          ))}
        </div>
      )}
    </div>
  )
}
