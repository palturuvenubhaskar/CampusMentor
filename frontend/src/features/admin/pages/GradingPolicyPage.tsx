import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { ErrorState, LoadingState } from '@/components/ui/state'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import { useAdminAction } from '@/features/admin/useAdminAction'
import {
  academicsQueryKeys,
  getAdminGradingPolicy,
  invalidateAcademics,
  updateAdminGradingPolicy,
} from '@/features/academics/academicsApi'
import { errorMessage } from '@/lib/api/client'
import type { PolicyRoundingMode } from '@/lib/api/types'
import { formatDateTime } from '@/lib/format'

interface EditableBand {
  letterGrade: string
  gradePoint: string
  minPercentage: string
  maxPercentage: string
  passing: boolean
}

export function GradingPolicyPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const query = useQuery({
    queryKey: academicsQueryKeys.gradingPolicy,
    queryFn: getAdminGradingPolicy,
    retry: false,
  })

  const [passMin, setPassMin] = useState<string | null>(null)
  const [creditWeighted, setCreditWeighted] = useState<boolean | null>(null)
  const [roundingScale, setRoundingScale] = useState<string | null>(null)
  const [roundingMode, setRoundingMode] = useState<PolicyRoundingMode | null>(null)
  const [bandsDraft, setBandsDraft] = useState<EditableBand[] | null>(null)
  const [formError, setFormError] = useState<string | null>(null)

  if (query.isPending) {
    return (
      <section aria-labelledby="grading-policy-title" className="space-y-5">
        <PageHeader title="Grading policy" titleId="grading-policy-title" />
        <LoadingState label="Loading grading configuration…" />
      </section>
    )
  }

  if (query.isError || !query.data) {
    return (
      <section aria-labelledby="grading-policy-title" className="space-y-5">
        <PageHeader title="Grading policy" titleId="grading-policy-title" />
        <ErrorState
          message={query.error ? errorMessage(query.error) : 'Could not load grading policy.'}
          onRetry={() => void query.refetch()}
        />
      </section>
    )
  }

  const policy = query.data
  const activePassMin = passMin ?? policy.passMinimumPercentage.toFixed(2)
  const activeCreditWeighted = creditWeighted ?? policy.creditWeighted
  const activeRoundingScale = roundingScale ?? String(policy.roundingScale)
  const activeRoundingMode = roundingMode ?? policy.roundingMode
  const activeBands: EditableBand[] =
    bandsDraft ??
    policy.bands.map((b) => ({
      letterGrade: b.letterGrade,
      gradePoint: String(b.gradePoint),
      minPercentage: String(b.minPercentage),
      maxPercentage: String(b.maxPercentage),
      passing: b.passing,
    }))

  function updateBand(index: number, patch: Partial<EditableBand>) {
    setBandsDraft((prev) => {
      const base = prev ?? activeBands
      return base.map((item, i) => (i === index ? { ...item, ...patch } : item))
    })
  }

  function addBand() {
    setBandsDraft([
      ...activeBands,
      { letterGrade: '', gradePoint: '0', minPercentage: '0', maxPercentage: '0', passing: true },
    ])
  }

  function removeBand(index: number) {
    setBandsDraft(activeBands.filter((_, i) => i !== index))
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setFormError(null)

    const passNum = Number(activePassMin)
    const scaleNum = Number(activeRoundingScale)
    if (!Number.isFinite(passNum) || passNum < 0 || passNum > 100) {
      setFormError('Pass minimum percentage must be between 0 and 100.')
      return
    }
    if (!Number.isInteger(scaleNum) || scaleNum < 0 || scaleNum > 4) {
      setFormError('Rounding decimal places must be an integer from 0 to 4.')
      return
    }
    if (activeBands.length < 2) {
      setFormError('Configure at least one passing band and one failing band.')
      return
    }

    const parsedBands = activeBands.map((b) => ({
      letterGrade: b.letterGrade.trim(),
      gradePoint: Number(b.gradePoint),
      minPercentage: Number(b.minPercentage),
      maxPercentage: Number(b.maxPercentage),
      passing: b.passing,
    }))

    if (
      parsedBands.some(
        (b) =>
          !b.letterGrade ||
          !Number.isFinite(b.gradePoint) ||
          !Number.isFinite(b.minPercentage) ||
          !Number.isFinite(b.maxPercentage),
      )
    ) {
      setFormError('Every grade band requires a letter grade, grade point, and percentage range.')
      return
    }

    const ok = await runAction(
      'save-grading-policy',
      async () => {
        await updateAdminGradingPolicy({
          passMinimumPercentage: passNum,
          creditWeighted: activeCreditWeighted,
          roundingScale: scaleNum,
          roundingMode: activeRoundingMode,
          bands: parsedBands,
        })
        invalidateAcademics(queryClient)
      },
      {
        title: 'Grading policy saved',
        message: 'SGPA, CGPA, grade letters, and backlog calculations will use the updated configuration.',
      },
      'Could not save grading policy',
    )
    if (ok) {
      setPassMin(null)
      setCreditWeighted(null)
      setRoundingScale(null)
      setRoundingMode(null)
      setBandsDraft(null)
    }
  }

  return (
    <section aria-labelledby="grading-policy-title" className="space-y-5">
      <PageHeader
        title="Grading policy"
        titleId="grading-policy-title"
        description="Configure grade letters, grade points, pass thresholds, credit weighting, and rounding rules."
        actions={
          <HelpTip title="Grading calculation rules" label="How grading policy rules work">
            <ul className="space-y-1.5">
              <li>
                <strong className="text-foreground">Pass minimum (%)</strong> — Any subject below
                this percentage fails and creates an open backlog.
              </li>
              <li>
                <strong className="text-foreground">Weighting</strong> — Credit-weighted multiplies
                grade points by subject credits; equal weight averages subjects equally.
              </li>
              <li>
                <strong className="text-foreground">Rounding</strong> — Controls decimal places and
                mode (Half Up, Half Even, Down, Up) for SGPA/CGPA.
              </li>
              <li>
                <strong className="text-foreground">Grade bands</strong> — Must cover non-overlapping
                percentage intervals with at least one passing and one failing band.
              </li>
            </ul>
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

      <form onSubmit={(event) => void handleSubmit(event)} className="space-y-5">
        <div className="grid gap-4 rounded-2xl border border-border bg-surface shadow-surface p-5 sm:grid-cols-2 lg:grid-cols-4">
          <Field label="Pass minimum (%)" htmlFor="gp-pass-min" hint="Subject fails below this %">
            <input
              id="gp-pass-min"
              type="number"
              min={0}
              max={100}
              step="0.01"
              className={inputClassName}
              value={activePassMin}
              onChange={(event) => setPassMin(event.target.value)}
            />
          </Field>

          <Field label="SGPA / CGPA weighting" htmlFor="gp-credit-weighted">
            <select
              id="gp-credit-weighted"
              className={selectClassName}
              value={activeCreditWeighted ? 'CREDIT_WEIGHTED' : 'UNWEIGHTED'}
              onChange={(event) => setCreditWeighted(event.target.value === 'CREDIT_WEIGHTED')}
            >
              <option value="CREDIT_WEIGHTED">Credit-weighted</option>
              <option value="UNWEIGHTED">Equal subject weight</option>
            </select>
          </Field>

          <Field label="Rounding precision" htmlFor="gp-scale">
            <select
              id="gp-scale"
              className={selectClassName}
              value={activeRoundingScale}
              onChange={(event) => setRoundingScale(event.target.value)}
            >
              <option value="0">0 decimals</option>
              <option value="1">1 decimal</option>
              <option value="2">2 decimals</option>
              <option value="3">3 decimals</option>
              <option value="4">4 decimals</option>
            </select>
          </Field>

          <Field label="Rounding mode" htmlFor="gp-mode">
            <select
              id="gp-mode"
              className={selectClassName}
              value={activeRoundingMode}
              onChange={(event) => setRoundingMode(event.target.value as PolicyRoundingMode)}
            >
              <option value="HALF_UP">Half Up (standard)</option>
              <option value="HALF_EVEN">Half Even (banker)</option>
              <option value="DOWN">Round Down</option>
              <option value="UP">Round Up</option>
            </select>
          </Field>
        </div>

        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="font-display text-lg font-semibold tracking-tight text-foreground">Grade scale bands</h2>
              <p className="text-xs text-muted-foreground">
                Non-overlapping percentage intervals · Last updated {formatDateTime(policy.updatedAt)}
              </p>
            </div>
            <Button type="button" variant="outline" size="sm" onClick={addBand}>
              Add grade band
            </Button>
          </div>

          <DataTable label="Grading scale bands">
            <TableHead>
              <Th>Letter</Th>
              <Th>Grade point</Th>
              <Th>Min %</Th>
              <Th>Max %</Th>
              <Th>Outcome</Th>
              <Th>Remove</Th>
            </TableHead>
            <TableBody>
              {activeBands.map((band, index) => (
                <tr key={index}>
                  <Td>
                    <input
                      aria-label={`Letter grade row ${index + 1}`}
                      type="text"
                      maxLength={10}
                      className={inputClassName}
                      value={band.letterGrade}
                      onChange={(event) => updateBand(index, { letterGrade: event.target.value })}
                    />
                  </Td>
                  <Td>
                    <input
                      aria-label={`Grade point row ${index + 1}`}
                      type="number"
                      min={0}
                      max={20}
                      step="0.01"
                      className={inputClassName}
                      value={band.gradePoint}
                      onChange={(event) => updateBand(index, { gradePoint: event.target.value })}
                    />
                  </Td>
                  <Td>
                    <input
                      aria-label={`Minimum percentage row ${index + 1}`}
                      type="number"
                      min={0}
                      max={100}
                      step="0.01"
                      className={inputClassName}
                      value={band.minPercentage}
                      onChange={(event) => updateBand(index, { minPercentage: event.target.value })}
                    />
                  </Td>
                  <Td>
                    <input
                      aria-label={`Maximum percentage row ${index + 1}`}
                      type="number"
                      min={0}
                      max={100}
                      step="0.01"
                      className={inputClassName}
                      value={band.maxPercentage}
                      onChange={(event) => updateBand(index, { maxPercentage: event.target.value })}
                    />
                  </Td>
                  <Td>
                    <select
                      aria-label={`Outcome row ${index + 1}`}
                      className={selectClassName}
                      value={band.passing ? 'PASS' : 'FAIL'}
                      onChange={(event) => updateBand(index, { passing: event.target.value === 'PASS' })}
                    >
                      <option value="PASS">Passing</option>
                      <option value="FAIL">Fail / Backlog</option>
                    </select>
                  </Td>
                  <Td>
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      disabled={activeBands.length <= 2}
                      onClick={() => removeBand(index)}
                    >
                      Remove
                    </Button>
                  </Td>
                </tr>
              ))}
            </TableBody>
          </DataTable>
        </div>

        <div className="flex flex-wrap items-center justify-end gap-2">
          {bandsDraft || passMin !== null || creditWeighted !== null || roundingScale !== null || roundingMode !== null ? (
            <Button
              type="button"
              variant="outline"
              onClick={() => {
                setPassMin(null)
                setCreditWeighted(null)
                setRoundingScale(null)
                setRoundingMode(null)
                setBandsDraft(null)
                setFormError(null)
              }}
            >
              Reset unsaved changes
            </Button>
          ) : null}
          <Button type="submit" disabled={busyKey === 'save-grading-policy'}>
            {busyKey === 'save-grading-policy' ? 'Saving…' : 'Save grading policy'}
          </Button>
        </div>
      </form>
    </section>
  )
}
