import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { adminQueryKeys, listSemesters } from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import {
  attendanceQueryKeys,
  getAttendancePolicy,
  invalidateAttendance,
  updateInstitutionAttendancePolicy,
  updateSemesterAttendancePolicy,
} from '@/features/attendance/attendanceApi'
import { errorMessage } from '@/lib/api/client'
import { dash, formatDateTime } from '@/lib/format'

export function AttendancePolicyPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()

  const policyQuery = useQuery({
    queryKey: attendanceQueryKeys.policy,
    queryFn: getAttendancePolicy,
    retry: false,
  })
  const semestersQuery = useQuery({
    queryKey: adminQueryKeys.semesters,
    queryFn: listSemesters,
    retry: false,
  })

  const [institutionPercent, setInstitutionPercent] = useState<string | null>(null)
  const [selectedSemesterId, setSelectedSemesterId] = useState('')
  const [semesterPercent, setSemesterPercent] = useState('75.00')
  const [formError, setFormError] = useState<string | null>(null)

  if (policyQuery.isPending || semestersQuery.isPending) {
    return (
      <section aria-labelledby="attendance-policy-title" className="space-y-5">
        <PageHeader
          title="Attendance policy"
          titleId="attendance-policy-title"
          description="Configure the minimum official attendance threshold for the institution and individual semesters."
        />
        <LoadingState label="Loading attendance policy…" />
      </section>
    )
  }

  const failed = policyQuery.isError ? policyQuery : semestersQuery.isError ? semestersQuery : null
  if (failed || !policyQuery.data || !semestersQuery.data) {
    return (
      <section aria-labelledby="attendance-policy-title" className="space-y-5">
        <PageHeader
          title="Attendance policy"
          titleId="attendance-policy-title"
          description="Configure the minimum official attendance threshold for the institution and individual semesters."
        />
        <ErrorState
          message={failed ? errorMessage(failed.error) : 'Could not load attendance policy.'}
          onRetry={() => {
            void policyQuery.refetch()
            void semestersQuery.refetch()
          }}
        />
      </section>
    )
  }

  const policy = policyQuery.data
  const semesters = semestersQuery.data
  const institutionDefaultPercent = policy.institutionMinPercent
  const effectiveInstitutionInput = institutionPercent ?? institutionDefaultPercent.toFixed(2)
  const effectiveSemesterId = selectedSemesterId || (semesters[0]?.id ?? '')

  function parsePercent(raw: string): number | null {
    const num = Number(raw)
    if (!Number.isFinite(num) || num < 0 || num > 100) {
      return null
    }
    return Math.round(num * 100) / 100
  }

  async function handleSaveInstitution(event: FormEvent) {
    event.preventDefault()
    setFormError(null)
    const parsed = parsePercent(effectiveInstitutionInput)
    if (parsed === null) {
      setFormError('Institution threshold must be between 0 and 100.')
      return
    }
    const ok = await runAction(
      'institution-policy',
      async () => {
        await updateInstitutionAttendancePolicy(parsed)
        invalidateAttendance(queryClient)
      },
      {
        title: 'Institution threshold updated',
        message: `Default minimum attendance is now ${parsed.toFixed(2)}%.`,
      },
      'Could not update institution threshold',
    )
    if (ok) {
      setInstitutionPercent(null)
    }
  }

  async function handleSaveSemesterOverride(event: FormEvent) {
    event.preventDefault()
    setFormError(null)
    if (!effectiveSemesterId) {
      setFormError('Select a semester first.')
      return
    }
    const parsed = parsePercent(semesterPercent)
    if (parsed === null) {
      setFormError('Semester threshold must be between 0 and 100.')
      return
    }
    await runAction(
      `semester-policy-${effectiveSemesterId}`,
      async () => {
        await updateSemesterAttendancePolicy(effectiveSemesterId, parsed)
        invalidateAttendance(queryClient)
      },
      {
        title: 'Semester override saved',
        message: `Semester attendance threshold set to ${parsed.toFixed(2)}%.`,
      },
      'Could not save semester override',
    )
  }

  async function handleClearOverride(semesterId: string, label: string) {
    await runAction(
      `clear-policy-${semesterId}`,
      async () => {
        await updateSemesterAttendancePolicy(semesterId, null)
        invalidateAttendance(queryClient)
      },
      {
        title: 'Semester override cleared',
        message: `${label} now inherits the institution default (${institutionDefaultPercent.toFixed(2)}%).`,
      },
      'Could not clear semester override',
    )
  }

  return (
    <section aria-labelledby="attendance-policy-title" className="space-y-5">
      <PageHeader
        title="Attendance policy"
        titleId="attendance-policy-title"
        description="Configure the minimum official attendance threshold for the institution and individual semesters."
        actions={
          <HelpTip title="Attendance policy rules" label="How attendance thresholds and overrides work">
            <p>
              Official percentage = <strong className="text-foreground">Present / (Present + Absent)</strong>.
              Approved Leave (L), Holiday (H), and Not Marked (-) are excluded from the denominator.
            </p>
            <p>
              Semesters without an override automatically inherit the institution default (default
              75%).
            </p>
          </HelpTip>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {formError ? (
        <Notice tone="error" title="Validation error" onDismiss={() => setFormError(null)}>
          {formError}
        </Notice>
      ) : null}

      <div className="grid gap-5 lg:grid-cols-2">
        <form
          onSubmit={(event) => void handleSaveInstitution(event)}
          className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5"
        >
          <div>
            <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Institution default threshold</h2>
            <p className="mt-0.5 text-sm text-muted-foreground">
              Applies to all semesters unless a semester-specific override exists.
            </p>
          </div>
          <Field
            label="Minimum official attendance (%)"
            htmlFor="institution-threshold-input"
            hint={
              policy.institutionUpdatedAt
                ? `Last updated ${formatDateTime(policy.institutionUpdatedAt)}`
                : 'Default policy is 75.00%'
            }
          >
            <input
              id="institution-threshold-input"
              type="number"
              min={0}
              max={100}
              step="0.01"
              className={inputClassName}
              value={effectiveInstitutionInput}
              onChange={(event) => setInstitutionPercent(event.target.value)}
            />
          </Field>
          <div className="flex justify-end">
            <Button type="submit" disabled={busyKey === 'institution-policy'}>
              {busyKey === 'institution-policy' ? 'Saving…' : 'Save institution default'}
            </Button>
          </div>
        </form>

        <form
          onSubmit={(event) => void handleSaveSemesterOverride(event)}
          className="space-y-4 rounded-2xl border border-border bg-surface shadow-surface p-5"
        >
          <div>
            <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Semester override</h2>
            <p className="mt-0.5 text-sm text-muted-foreground">
              Optionally set a distinct minimum attendance threshold for one semester.
            </p>
          </div>
          {semesters.length === 0 ? (
            <Notice tone="info" title="No semesters configured">
              Create an academic year and semester first before setting semester overrides.
            </Notice>
          ) : (
            <>
              <Field label="Semester" htmlFor="policy-semester-select">
                <select
                  id="policy-semester-select"
                  className={selectClassName}
                  value={effectiveSemesterId}
                  onChange={(event) => setSelectedSemesterId(event.target.value)}
                >
                  {semesters.map((semester) => (
                    <option key={semester.id} value={semester.id}>
                      {dash(semester.academicYearName)} · Semester {semester.number}
                      {semester.active ? '' : ' (Inactive)'}
                    </option>
                  ))}
                </select>
              </Field>
              <Field label="Minimum attendance (%)" htmlFor="semester-threshold-input">
                <input
                  id="semester-threshold-input"
                  type="number"
                  min={0}
                  max={100}
                  step="0.01"
                  className={inputClassName}
                  value={semesterPercent}
                  onChange={(event) => setSemesterPercent(event.target.value)}
                />
              </Field>
              <div className="flex justify-end">
                <Button
                  type="submit"
                  variant="outline"
                  disabled={busyKey === `semester-policy-${effectiveSemesterId}`}
                >
                  {busyKey === `semester-policy-${effectiveSemesterId}`
                    ? 'Saving…'
                    : 'Save semester override'}
                </Button>
              </div>
            </>
          )}
        </form>
      </div>

      <section aria-labelledby="semester-overrides-heading" className="space-y-3">
        <h2 id="semester-overrides-heading" className="font-display text-lg font-semibold tracking-tight text-foreground">
          Configured semester overrides
        </h2>
        {policy.semesterOverrides.length === 0 ? (
          <EmptyState
            title="No semester overrides"
            description={`All semesters currently inherit the institution default (${policy.institutionMinPercent.toFixed(2)}%).`}
          />
        ) : (
          <DataTable label="Semester attendance threshold overrides">
            <TableHead>
              <Th>Academic year</Th>
              <Th>Semester</Th>
              <Th>Threshold</Th>
              <Th>Updated</Th>
              <Th>Actions</Th>
            </TableHead>
            <TableBody>
              {policy.semesterOverrides.map((override) => {
                const label = `${dash(override.academicYearName)} · Semester ${override.semesterNumber}`
                const rowBusy = busyKey === `clear-policy-${override.semesterId}`
                return (
                  <tr key={override.semesterId}>
                    <Td className="font-medium">{dash(override.academicYearName)}</Td>
                    <Td>Semester {override.semesterNumber}</Td>
                    <Td className="tabular-nums font-medium">{override.minAttendancePercent.toFixed(2)}%</Td>
                    <Td className="text-muted-foreground">{formatDateTime(override.updatedAt)}</Td>
                    <Td>
                      <ConfirmButton
                        label="Clear override"
                        confirmLabel="Confirm clear"
                        variant="outline"
                        busy={rowBusy}
                        onConfirm={() => handleClearOverride(override.semesterId, label)}
                      />
                    </Td>
                  </tr>
                )
              })}
            </TableBody>
          </DataTable>
        )}
      </section>
    </section>
  )
}
