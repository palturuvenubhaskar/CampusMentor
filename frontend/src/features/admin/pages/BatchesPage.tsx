import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  deleteAdminRecord,
  createBatch,
  invalidateAdmin,
  listBatches,
  setBatchActive,
  updateBatch,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { BatchDto } from '@/lib/api/types'

interface BatchFormState {
  name: string
  startYear: number
  endYear: number
}

export function AdminBatchesPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const batchesQuery = useQuery({
    queryKey: adminQueryKeys.batches,
    queryFn: () => listBatches(),
    retry: false,
  })

  const [editing, setEditing] = useState<BatchDto | null>(null)
  const [form, setForm] = useState<BatchFormState>({ name: '', startYear: 2026, endYear: 2030 })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (batchesQuery.isPending) {
    return (
      <section aria-labelledby="admin-batches-title" className="space-y-5">
        <PageHeader
          title="Batches"
          titleId="admin-batches-title"
          description="Create student cohort batches (for example, 2026-2030)."
        />
        <LoadingState label="Loading batches…" />
      </section>
    )
  }

  if (batchesQuery.isError) {
    return (
      <section aria-labelledby="admin-batches-title" className="space-y-5">
        <PageHeader
          title="Batches"
          titleId="admin-batches-title"
          description="Create student cohort batches (for example, 2026-2030)."
        />
        <ErrorState
          message={errorMessage(batchesQuery.error)}
          onRetry={() => void batchesQuery.refetch()}
        />
      </section>
    )
  }

  const batches = batchesQuery.data ?? []

  function openCreate() {
    setForm({ name: '', startYear: 2026, endYear: 2030 })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(batch: BatchDto) {
    setForm({ name: batch.name, startYear: batch.startYear, endYear: batch.endYear })
    setEditing(batch)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (
      !form.name.trim() ||
      !Number.isInteger(form.startYear) ||
      !Number.isInteger(form.endYear) ||
      form.startYear < 2000 ||
      form.startYear > 2200 ||
      form.endYear < 2000 ||
      form.endYear > 2300 ||
      form.endYear <= form.startYear
    ) {
      setFormError('Enter a batch name and valid years (2000–2300), with end year after start year.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      const body = {
        name: form.name.trim(),
        startYear: form.startYear,
        endYear: form.endYear,
      }
      if (editing) {
        await updateBatch(editing.id, body)
      } else {
        await createBatch(body)
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(batch: BatchDto) {
    const nextActive = !batch.active
    await runAction(
      `toggle-${batch.id}`,
      () => setBatchActive(batch.id, nextActive),
      {
        title: nextActive ? 'Batch activated' : 'Batch deactivated',
        message: `${batch.name} is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update batch status',
    )
  }

  return (
    <section aria-labelledby="admin-batches-title" className="space-y-5">
      <PageHeader
        title="Batches"
        titleId="admin-batches-title"
        description="Create student cohort batches (for example, 2026-2030)."
        actions={<Button onClick={openCreate}>New batch</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {batches.length === 0 ? (
        <EmptyState title="No batches" description="Create a student cohort batch to begin." />
      ) : (
        <DataTable label="Batches">
          <TableHead>
            <Th>Name</Th>
            <Th numeric>Start year</Th>
            <Th numeric>End year</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {batches.map((batch) => {
              const rowBusy = busyKey === `toggle-${batch.id}` || busyKey === `delete-${batch.id}`
              return (
                <tr key={batch.id}>
                  <Td className="font-medium">{batch.name}</Td>
                  <Td numeric>{batch.startYear}</Td>
                  <Td numeric>{batch.endYear}</Td>
                  <Td>
                    <StatusBadge active={batch.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(batch)}
                      >
                        Edit
                      </Button>
                      {batch.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(batch)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(batch)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${batch.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${batch.id}`,
                            () => deleteAdminRecord('batches', batch.id),
                            { title: 'Batch deleted', message: `${batch.name} was permanently deleted.` },
                            'Could not delete batch',
                          )
                        }
                      />
                    </div>
                  </Td>
                </tr>
              )
            })}
          </TableBody>
        </DataTable>
      )}

      {formOpen ? (
        <Modal title={editing ? 'Edit batch' : 'New batch'} onClose={() => setFormOpen(false)}>
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the batch">{formError}</Notice> : null}
            <Field label="Name" htmlFor="batch-name" required hint="For example, 2026-2030.">
              <input
                id="batch-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={60}
                required
                disabled={busy}
              />
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Start year" htmlFor="batch-start" required>
                <input
                  id="batch-start"
                  type="number"
                  min={2000}
                  max={2200}
                  className={inputClassName}
                  value={form.startYear}
                  onChange={(event) => setForm({ ...form, startYear: Number(event.target.value) })}
                  disabled={busy}
                />
              </Field>
              <Field label="End year" htmlFor="batch-end" required>
                <input
                  id="batch-end"
                  type="number"
                  min={2000}
                  max={2300}
                  className={inputClassName}
                  value={form.endYear}
                  onChange={(event) => setForm({ ...form, endYear: Number(event.target.value) })}
                  disabled={busy}
                />
              </Field>
            </div>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy} aria-busy={busy}>
                {busy ? 'Saving…' : 'Save'}
              </Button>
              <Button type="button" variant="outline" onClick={() => setFormOpen(false)} disabled={busy}>
                Cancel
              </Button>
            </div>
          </form>
        </Modal>
      ) : null}
    </section>
  )
}
