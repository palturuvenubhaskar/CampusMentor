import { PageHeader } from '@/components/ui/page-header'
import { AttendanceSummaryPanel } from '@/features/attendance/AttendanceSummaryPanel'

export function StudentAttendancePage() {
  return (
    <section aria-labelledby="student-attendance-title" className="space-y-5">
      <PageHeader
        title="My attendance"
        titleId="student-attendance-title"
        description="Read-only view of your official attendance percentage, monthly breakdown, and daily register status."
      />

      <AttendanceSummaryPanel viewerRole="STUDENT" />
    </section>
  )
}
