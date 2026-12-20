import { PageHeader } from '@/components/ui/page-header'
import { StudentAcademicsPanel } from '@/features/academics/StudentAcademicsPanel'

export function StudentAcademicsPage() {
  return (
    <section aria-labelledby="student-academics-title" className="space-y-5">
      <PageHeader
        title="My academics"
        titleId="student-academics-title"
        description="Read-only record of verified subject marks, semester grades, SGPA, CGPA, and backlog status."
      />

      <StudentAcademicsPanel viewerRole="STUDENT" />
    </section>
  )
}
