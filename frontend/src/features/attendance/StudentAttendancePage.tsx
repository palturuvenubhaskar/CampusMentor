import { Notice } from '@/components/ui/notice'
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

      <Notice tone="info" title="Official calculation">
        Official attendance percentage uses Present / (Present + Absent). Approved Leave (L),
        Holiday (H), and Not Marked days are excluded from the denominator.
      </Notice>

      <AttendanceSummaryPanel viewerRole="STUDENT" />
    </section>
  )
}
