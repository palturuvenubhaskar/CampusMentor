import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  deleteAdminRecord,
  createSection,
  invalidateAdmin,
  listBranches,
  listSections,
  setSectionActive,
  updateSection,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { BranchDto, SectionDto } from '@/lib/api/types'
import { dash } from '@/lib/format'

interface SectionFormState {
  branchId: string
  yearOfStudy: number
  name: string
}

export function AdminSectionsPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const sectionsQuery = useQuery({
    queryKey: adminQueryKeys.sections,
    queryFn: () => listSections(),
    retry: false,
  })
  const branchesQuery = useQuery({
    queryKey: adminQueryKeys.branches,
    queryFn: () => listBranches(),
    retry: false,
  })

  const [editing, setEditing] = useState<SectionDto | null>(null)
  const [form, setForm] = useState<SectionFormState>({ branchId: '', yearOfStudy: 1, name: '' })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  if (sectionsQuery.isPending || branchesQuery.isPending) {
    return (
      <section aria-labelledby="admin-sections-title" className="space-y-5">
        <PageHeader
          title="Sections"
          titleId="admin-sections-title"
          description="Create sections within branches."
        />
        <LoadingState label="Loading sections…" />
      </section>
    )
  }

  if (sectionsQuery.isError || branchesQuery.isError) {
    return (
      <section aria-labelledby="admin-sections-title" className="space-y-5">
        <PageHeader
          title="Sections"
          titleId="admin-sections-title"
          description="Create sections within branches."
        />
        <ErrorState
          message={errorMessage(
            sectionsQuery.isError ? sectionsQuery.error : branchesQuery.error,
          )}
          onRetry={() => {
            if (sectionsQuery.isError) void sectionsQuery.refetch()
            if (branchesQuery.isError) void branchesQuery.refetch()
          }}
        />
      </section>
    )
  }

  const sections = sectionsQuery.data ?? []
  const branches = branchesQuery.data ?? []
  const activeBranches = branches.filter((branch) => branch.active)
  const branchOptions = editing
    ? branches.filter((branch) => branch.active || branch.id === editing.branchId)
    : activeBranches

  function openCreate() {
    setForm({ branchId: activeBranches[0]?.id ?? '', yearOfStudy: 1, name: '' })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(section: SectionDto) {
    setForm({ branchId: section.branchId, yearOfStudy: section.yearOfStudy, name: section.name })
    setEditing(section)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.branchId || !form.name.trim() || !Number.isInteger(form.yearOfStudy) || form.yearOfStudy < 1 || form.yearOfStudy > 6) {
      setFormError('Branch, year of study (1 to 6), and section name are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      if (editing) {
        await updateSection(editing.id, {
          yearOfStudy: form.yearOfStudy,
          name: form.name.trim(),
        })
      } else {
        await createSection({
          branchId: form.branchId,
          yearOfStudy: form.yearOfStudy,
          name: form.name.trim(),
        })
      }
      setFormOpen(false)
      await invalidateAdmin(queryClient)
    } catch (caught) {
      setFormError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleActive(section: SectionDto) {
    const nextActive = !section.active
    await runAction(
      `toggle-${section.id}`,
      () => setSectionActive(section.id, nextActive),
      {
        title: nextActive ? 'Section activated' : 'Section deactivated',
        message: `${section.displayName} is now ${nextActive ? 'active' : 'inactive'}.`,
      },
      'Could not update section status',
    )
  }

  return (
    <section aria-labelledby="admin-sections-title" className="space-y-5">
      <PageHeader
        title="Sections"
        titleId="admin-sections-title"
        description="Create sections within branches."
        actions={<Button onClick={openCreate}>New section</Button>}
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {sections.length === 0 ? (
        <EmptyState title="No sections" description="Create a section within an active branch." />
      ) : (
        <DataTable label="Sections">
          <TableHead>
            <Th>Section</Th>
            <Th>Department</Th>
            <Th>Branch</Th>
            <Th numeric>Year of study</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {sections.map((section) => {
              const rowBusy = busyKey === `toggle-${section.id}` || busyKey === `delete-${section.id}`
              return (
                <tr key={section.id}>
                  <Td className="font-medium">{section.name}</Td>
                  <Td>{dash(section.departmentCode)}</Td>
                  <Td>{dash(section.branchCode)}</Td>
                  <Td numeric>{section.yearOfStudy}</Td>
                  <Td>
                    <StatusBadge active={section.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap gap-2">
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(section)}
                      >
                        Edit
                      </Button>
                      {section.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={rowBusy}
                          onConfirm={() => handleToggleActive(section)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(section)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${section.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${section.id}`,
                            () => deleteAdminRecord('sections', section.id),
                            { title: 'Section deleted', message: `${section.name} was permanently deleted.` },
                            'Could not delete section',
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
        <Modal
          title={editing ? 'Edit section' : 'New section'}
          description={editing ? 'Branch cannot be changed after creation.' : undefined}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the section">{formError}</Notice> : null}
            {!editing && activeBranches.length === 0 ? (
              <Notice tone="warning" title="No active branches">
                Create and activate a branch before creating a section.
              </Notice>
            ) : null}
            <Field label="Branch" htmlFor="section-branch" required>
              <select
                id="section-branch"
                className={selectClassName}
                value={form.branchId}
                onChange={(event) => setForm({ ...form, branchId: event.target.value })}
                disabled={busy || Boolean(editing)}
              >
                <option value="">Select a branch</option>
                {branchOptions.map((branch: BranchDto) => (
                  <option key={branch.id} value={branch.id}>
                    {branch.code} — {branch.name}
                    {branch.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field label="Year of study" htmlFor="section-year" required hint="Between 1 and 6.">
                <input
                  id="section-year"
                  type="number"
                  min={1}
                  max={6}
                  className={inputClassName}
                  value={form.yearOfStudy}
                  onChange={(event) => setForm({ ...form, yearOfStudy: Number(event.target.value) })}
                  disabled={busy}
                />
              </Field>
              <Field label="Name" htmlFor="section-name" required hint="For example, A or B.">
                <input
                  id="section-name"
                  className={inputClassName}
                  value={form.name}
                  onChange={(event) => setForm({ ...form, name: event.target.value })}
                  maxLength={20}
                  required
                  disabled={busy}
                />
              </Field>
            </div>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy || (!editing && activeBranches.length === 0)} aria-busy={busy}>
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
