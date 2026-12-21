import { useQuery } from '@tanstack/react-query'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { getStudentSelfMentoring, mentoringQueryKeys } from '@/features/mentoring/mentoringApi'
import { errorMessage } from '@/lib/api/client'
import { formatDateOnly } from '@/lib/format'

export function StudentMentoringPage() {
  const query = useQuery({
    queryKey: mentoringQueryKeys.selfMentoring,
    queryFn: getStudentSelfMentoring,
    retry: false,
  })

  if (query.isPending) {
    return (
      <section aria-labelledby="student-mentoring-title" className="space-y-5">
        <PageHeader title="My mentoring &amp; action plans" titleId="student-mentoring-title" />
        <LoadingState label="Loading your mentoring records…" />
      </section>
    )
  }

  if (query.isError) {
    return (
      <section aria-labelledby="student-mentoring-title" className="space-y-5">
        <PageHeader title="My mentoring &amp; action plans" titleId="student-mentoring-title" />
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      </section>
    )
  }

  const sessions = query.data

  return (
    <section aria-labelledby="student-mentoring-title" className="space-y-5">
      <PageHeader
        title="My mentoring &amp; action plans"
        titleId="student-mentoring-title"
        description="Read-only record of shared mentoring action plans, follow-up dates, and tasks from your Class Mentor."
      />

      {sessions.length === 0 ? (
        <EmptyState
          title="No shared mentoring action plans yet"
          description="Action plans shared with you after mentoring sessions will appear here."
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
                <span className="inline-flex items-center rounded-md border border-border bg-secondary px-2 py-0.5 text-xs font-medium text-foreground">
                  {session.status}
                </span>
              </div>

              {session.studentActionPlan ? (
                <div>
                  <p className="text-xs font-medium text-muted-foreground">Action plan</p>
                  <p className="mt-0.5 whitespace-pre-wrap text-sm text-foreground">
                    {session.studentActionPlan}
                  </p>
                </div>
              ) : null}

              {session.actionItems.length > 0 ? (
                <div className="border-t border-border pt-2">
                  <p className="mb-1 text-xs font-medium text-muted-foreground">Action items</p>
                  <ul className="space-y-1">
                    {session.actionItems.map((item) => (
                      <li key={item.id} className="flex flex-wrap items-center justify-between gap-2 text-sm">
                        <span className={item.status === 'COMPLETED' ? 'line-through text-muted-foreground' : 'text-foreground'}>
                          {item.title}
                          {item.dueDate ? (
                            <span className="ml-2 text-xs text-muted-foreground tabular-nums">
                              (Due {formatDateOnly(item.dueDate)})
                            </span>
                          ) : null}
                        </span>
                        <span className="text-xs text-muted-foreground">{item.status}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ) : null}
            </article>
          ))}
        </div>
      )}
    </section>
  )
}
