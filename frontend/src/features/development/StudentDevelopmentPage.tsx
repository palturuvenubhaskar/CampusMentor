import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { PageHeader } from '@/components/ui/page-header'
import { StudentDevelopmentPanel } from '@/features/development/StudentDevelopmentPanel'

export function StudentDevelopmentPage() {
  return (
    <section aria-labelledby="student-development-title" className="space-y-5">
      <PageHeader
        title="My development portfolio"
        titleId="student-development-title"
        description="Published courses, certifications, achievements, internships, and project milestones recorded by your mentor."
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="outline" size="sm" asChild>
              <Link to="/student/summary">Summary report</Link>
            </Button>
            <Button variant="outline" size="sm" asChild>
              <Link to="/">Back to dashboard</Link>
            </Button>
          </div>
        }
      />

      <StudentDevelopmentPanel viewerRole="STUDENT" />
    </section>
  )
}
