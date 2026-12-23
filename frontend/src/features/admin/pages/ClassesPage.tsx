import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { ConfirmButton } from '@/components/ui/confirm-button'
import { Field } from '@/components/ui/form'
import { inputClassName, selectClassName } from '@/components/ui/formStyles'
import { HelpTip } from '@/components/ui/help-tip'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import { PageHeader } from '@/components/ui/page-header'
import { EmptyState, ErrorState, LoadingState } from '@/components/ui/state'
import { StatusBadge } from '@/components/ui/status-badge'
import { DataTable, TableBody, TableHead, Td, Th } from '@/components/ui/table'
import {
  adminQueryKeys,
  deleteAdminRecord,
  assignMentor,
  createClass,
  invalidateAdmin,
  listBatches,
  listClasses,
  listMentorHistory,
  listSections,
  listSemesters,
  listUsers,
  setClassActive,
  unassignMentor,
  updateClass,
} from '@/features/admin/adminApi'
import { useAdminAction } from '@/features/admin/useAdminAction'
import { errorMessage } from '@/lib/api/client'
import type { ClassSectionDto, MentorAssignmentDto, SectionDto } from '@/lib/api/types'
import { dash, formatDateTime } from '@/lib/format'

interface ClassFormState {
  sectionId: string
  semesterId: string
  batchId: string
  name: string
}

export function AdminClassesPage() {
  const queryClient = useQueryClient()
  const { busyKey, banner, clearBanner, runAction } = useAdminAction()
  const classesQuery = useQuery({
    queryKey: adminQueryKeys.classes,
    queryFn: () => listClasses(),
    retry: false,
  })
  const sectionsQuery = useQuery({
    queryKey: adminQueryKeys.sections,
    queryFn: () => listSections(),
    retry: false,
  })
  const semestersQuery = useQuery({
    queryKey: adminQueryKeys.semesters,
    queryFn: () => listSemesters(),
    retry: false,
  })
  const batchesQuery = useQuery({
    queryKey: adminQueryKeys.batches,
    queryFn: () => listBatches(),
    retry: false,
  })
  const usersQuery = useQuery({
    queryKey: adminQueryKeys.users,
    queryFn: () => listUsers(),
    retry: false,
  })

  const [editing, setEditing] = useState<ClassSectionDto | null>(null)
  const [form, setForm] = useState<ClassFormState>({ sectionId: '', semesterId: '', batchId: '', name: '' })
  const [formOpen, setFormOpen] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [historyClass, setHistoryClass] = useState<ClassSectionDto | null>(null)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL')

  const queries = [classesQuery, sectionsQuery, semestersQuery, batchesQuery, usersQuery]

  if (queries.some((query) => query.isPending)) {
    return (
      <section aria-labelledby="admin-classes-title" className="space-y-5">
        <PageHeader
          title="Classes and mentors"
          titleId="admin-classes-title"
          description="Create classes and assign Class Mentors."
        />
        <LoadingState label="Loading classes…" />
      </section>
    )
  }

  const failed = queries.find((query) => query.isError)
  if (failed) {
    return (
      <section aria-labelledby="admin-classes-title" className="space-y-5">
        <PageHeader
          title="Classes and mentors"
          titleId="admin-classes-title"
          description="Create classes and assign Class Mentors."
        />
        <ErrorState
          message={errorMessage(failed.error)}
          onRetry={() => {
            for (const query of queries) {
              if (query.isError) void query.refetch()
            }
          }}
        />
      </section>
    )
  }

  const classes = classesQuery.data ?? []
  const sections = sectionsQuery.data ?? []
  const semesters = semestersQuery.data ?? []
  const batches = batchesQuery.data ?? []
  const users = usersQuery.data ?? []
  const activeSections = sections.filter((section) => section.active)
  const activeSemesters = semesters.filter((semester) => semester.active)
  const activeBatches = batches.filter((batch) => batch.active)
  const mentorCandidates = users.filter((user) => user.role === 'CLASS_MENTOR' && user.active)

  const searchTerm = search.trim().toLowerCase()
  const filteredClasses = classes.filter((classSection) => {
    if (statusFilter === 'ACTIVE' && !classSection.active) {
      return false
    }
    if (statusFilter === 'INACTIVE' && classSection.active) {
      return false
    }
    if (!searchTerm) {
      return true
    }
    return (
      classSection.name.toLowerCase().includes(searchTerm) ||
      (classSection.departmentCode ?? '').toLowerCase().includes(searchTerm) ||
      (classSection.branchCode ?? '').toLowerCase().includes(searchTerm) ||
      (classSection.mentorName ?? '').toLowerCase().includes(searchTerm) ||
      (classSection.batchName ?? '').toLowerCase().includes(searchTerm)
    )
  })

  function openCreate() {
    setForm({
      sectionId: activeSections[0]?.id ?? '',
      semesterId: activeSemesters[0]?.id ?? '',
      batchId: activeBatches[0]?.id ?? '',
      name: '',
    })
    setEditing(null)
    setFormOpen(true)
    setFormError(null)
  }

  function openEdit(classSection: ClassSectionDto) {
    setForm({
      sectionId: classSection.sectionId,
      semesterId: classSection.semesterId,
      batchId: classSection.batchId,
      name: classSection.name,
    })
    setEditing(classSection)
    setFormOpen(true)
    setFormError(null)
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.sectionId || !form.semesterId || !form.batchId || !form.name.trim()) {
      setFormError('Section, semester, batch, and class name are required.')
      return
    }
    setBusy(true)
    setFormError(null)
    try {
      if (editing) {
        await updateClass(editing.id, form.name.trim())
      } else {
        await createClass({
          sectionId: form.sectionId,
          semesterId: form.semesterId,
          batchId: form.batchId,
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

  async function handleAssignMentor(classSection: ClassSectionDto, mentorUserId: string) {
    const selected = mentorCandidates.find((candidate) => candidate.id === mentorUserId)
    await runAction(
      `mentor-${classSection.id}`,
      () => assignMentor(classSection.id, mentorUserId),
      {
        title: 'Class Mentor assigned',
        message: `${selected?.fullName ?? 'Selected faculty'} is now assigned to ${classSection.name}.`,
      },
      'Could not assign Class Mentor',
    )
  }

  async function handleUnassignMentor(classSection: ClassSectionDto) {
    await runAction(
      `unassign-${classSection.id}`,
      () => unassignMentor(classSection.id),
      {
        title: 'Class Mentor unassigned',
        message: `Removed Class Mentor from ${classSection.name}.`,
      },
      'Could not unassign Class Mentor',
    )
  }

  async function handleToggleActive(classSection: ClassSectionDto) {
    const nextActive = !classSection.active
    await runAction(
      `toggle-${classSection.id}`,
      () => setClassActive(classSection.id, nextActive),
      {
        title: nextActive ? 'Class activated' : 'Class deactivated',
        message: nextActive
          ? `${classSection.name} is now active.`
          : `${classSection.name} was deactivated and any active mentor assignment was closed.`,
      },
      'Could not update class status',
    )
  }

  const missingPrerequisites =
    !editing &&
    (activeSections.length === 0 || activeSemesters.length === 0 || activeBatches.length === 0)

  const sectionOptions = editing
    ? sections.filter((section) => section.active || section.id === editing.sectionId)
    : activeSections
  const semesterOptions = editing
    ? semesters.filter((semester) => semester.active || semester.id === editing.semesterId)
    : activeSemesters
  const batchOptions = editing
    ? batches.filter((batch) => batch.active || batch.id === editing.batchId)
    : activeBatches

  return (
    <section aria-labelledby="admin-classes-title" className="space-y-5">
      <PageHeader
        title="Classes and mentors"
        titleId="admin-classes-title"
        description="Create classes and assign Class Mentors."
        actions={
          <>
            <HelpTip title="Class Mentor assignment rules" label="Class Mentor assignment rules">
              <p>
                A Class Mentor can manage <strong className="text-foreground">exactly one active class at a time</strong>.
              </p>
              <p>
                Reassigning or unassigning a mentor updates access immediately and writes an audit
                log entry.
              </p>
            </HelpTip>
            <Button onClick={openCreate}>New class</Button>
          </>
        }
      />

      {banner ? (
        <Notice tone={banner.tone} title={banner.title} onDismiss={clearBanner}>
          {banner.message}
        </Notice>
      ) : null}

      {classes.length > 0 ? (
        <div className="filter-bar flex flex-wrap items-end gap-3 rounded-2xl border border-border bg-surface shadow-surface p-3.5">
          <div className="min-w-[200px] flex-1">
            <label htmlFor="classes-search" className="mb-1 block text-xs font-medium text-muted-foreground">
              Search classes
            </label>
            <input
              id="classes-search"
              type="search"
              className={inputClassName}
              placeholder="Class name, branch, batch, or mentor…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </div>
          <div className="w-36">
            <label htmlFor="classes-status-filter" className="mb-1 block text-xs font-medium text-muted-foreground">
              Status
            </label>
            <select
              id="classes-status-filter"
              className={selectClassName}
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE')}
            >
              <option value="ALL">All statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </div>
        </div>
      ) : null}

      {classes.length === 0 ? (
        <EmptyState title="No classes" description="Create a class from a section, semester, and batch." />
      ) : filteredClasses.length === 0 ? (
        <EmptyState title="No matching classes" description="Adjust your search or filter criteria." />
      ) : (
        <DataTable label="Classes and mentors">
          <TableHead>
            <Th>Class</Th>
            <Th>Department and section</Th>
            <Th>Academic period</Th>
            <Th>Batch</Th>
            <Th>Class Mentor</Th>
            <Th>Status</Th>
            <Th>Actions</Th>
          </TableHead>
          <TableBody>
            {filteredClasses.map((classSection) => {
              const rowBusy =
                busyKey === `mentor-${classSection.id}` ||
                busyKey === `unassign-${classSection.id}` ||
                busyKey === `toggle-${classSection.id}` ||
                busyKey === `delete-${classSection.id}`

              return (
                <tr key={classSection.id}>
                  <Td className="font-medium">{classSection.name}</Td>
                  <Td>
                    <p>
                      {dash(classSection.departmentCode)} · {dash(classSection.branchCode)}
                    </p>
                    <p className="text-xs text-muted-foreground">
                      Year {classSection.yearOfStudy} · Section {dash(classSection.sectionName)}
                    </p>
                  </Td>
                  <Td>
                    <p>{dash(classSection.academicYearName)}</p>
                    <p className="text-xs text-muted-foreground">Semester {classSection.semesterNumber}</p>
                  </Td>
                  <Td>{dash(classSection.batchName)}</Td>
                  <Td>{classSection.mentorName ?? 'Not assigned'}</Td>
                  <Td>
                    <StatusBadge active={classSection.active} />
                  </Td>
                  <Td>
                    <div className="flex flex-wrap items-center gap-2">
                      <select
                        aria-label={`Class mentor for ${classSection.name}`}
                        className="h-8 rounded-md border border-input bg-surface px-2 text-sm disabled:cursor-not-allowed disabled:bg-secondary disabled:text-muted-foreground"
                        value={classSection.mentorUserId ?? ''}
                        disabled={!classSection.active || rowBusy || mentorCandidates.length === 0}
                        onChange={(event) => {
                          if (event.target.value) {
                            void handleAssignMentor(classSection, event.target.value)
                          }
                        }}
                      >
                        <option value="">
                          {mentorCandidates.length === 0 ? 'No active mentor accounts' : 'Select a Class Mentor'}
                        </option>
                        {mentorCandidates.map((user) => (
                          <option key={user.id} value={user.id}>
                            {user.fullName}
                          </option>
                        ))}
                      </select>
                      {classSection.mentorUserId ? (
                        <ConfirmButton
                          label="Unassign"
                          confirmLabel="Confirm unassign"
                          busy={busyKey === `unassign-${classSection.id}`}
                          disabled={rowBusy}
                          onConfirm={() => handleUnassignMentor(classSection)}
                        />
                      ) : null}
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => openEdit(classSection)}
                      >
                        Edit
                      </Button>
                      <Button variant="outline" size="sm" asChild>
                        <Link to={`/admin/classes/${classSection.id}/attendance`}>Register</Link>
                      </Button>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={rowBusy}
                        onClick={() => setHistoryClass(classSection)}
                      >
                        History
                      </Button>
                      {classSection.active ? (
                        <ConfirmButton
                          label="Deactivate"
                          confirmLabel="Confirm deactivate"
                          destructive
                          busy={busyKey === `toggle-${classSection.id}`}
                          disabled={rowBusy}
                          onConfirm={() => handleToggleActive(classSection)}
                        />
                      ) : (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          disabled={rowBusy}
                          onClick={() => void handleToggleActive(classSection)}
                        >
                          Activate
                        </Button>
                      )}
                      <ConfirmButton
                        label="Delete"
                        confirmLabel="Delete permanently"
                        destructive
                        busy={busyKey === `delete-${classSection.id}`}
                        onConfirm={() =>
                          runAction(
                            `delete-${classSection.id}`,
                            () => deleteAdminRecord('classes', classSection.id),
                            { title: 'Class deleted', message: `${classSection.name} was permanently deleted.` },
                            'Could not delete class',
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
          title={editing ? 'Edit class' : 'New class'}
          description={editing ? 'Section, semester, and batch cannot be changed after creation.' : undefined}
          onClose={() => setFormOpen(false)}
        >
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            {formError ? <Notice tone="error" title="Could not save the class">{formError}</Notice> : null}
            {missingPrerequisites ? (
              <Notice tone="warning" title="Setup prerequisites missing">
                Active sections, semesters, and batches are all required before creating a class.
              </Notice>
            ) : null}
            <Field label="Section" htmlFor="class-section" required>
              <select
                id="class-section"
                className={selectClassName}
                value={form.sectionId}
                onChange={(event) => setForm({ ...form, sectionId: event.target.value })}
                disabled={busy || Boolean(editing)}
              >
                <option value="">Select a section</option>
                {sectionOptions.map((section: SectionDto) => (
                  <option key={section.id} value={section.id}>
                    {section.displayName}
                    {section.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Semester" htmlFor="class-semester" required>
              <select
                id="class-semester"
                className={selectClassName}
                value={form.semesterId}
                onChange={(event) => setForm({ ...form, semesterId: event.target.value })}
                disabled={busy || Boolean(editing)}
              >
                <option value="">Select a semester</option>
                {semesterOptions.map((semester) => (
                  <option key={semester.id} value={semester.id}>
                    {semester.academicYearName ?? 'Academic year'} — Semester {semester.number}
                    {semester.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Batch" htmlFor="class-batch" required>
              <select
                id="class-batch"
                className={selectClassName}
                value={form.batchId}
                onChange={(event) => setForm({ ...form, batchId: event.target.value })}
                disabled={busy || Boolean(editing)}
              >
                <option value="">Select a batch</option>
                {batchOptions.map((batch) => (
                  <option key={batch.id} value={batch.id}>
                    {batch.name}
                    {batch.active ? '' : ' (Inactive)'}
                  </option>
                ))}
              </select>
            </Field>
            <Field
              label="Class name"
              htmlFor="class-name"
              required
              hint="For example, CSE 2026-2030 · Year 2 · Sem 3 · Section A."
            >
              <input
                id="class-name"
                className={inputClassName}
                value={form.name}
                onChange={(event) => setForm({ ...form, name: event.target.value })}
                maxLength={120}
                required
                disabled={busy}
              />
            </Field>
            <div className="flex gap-2">
              <Button type="submit" disabled={busy || missingPrerequisites} aria-busy={busy}>
                {busy ? 'Saving…' : 'Save'}
              </Button>
              <Button type="button" variant="outline" onClick={() => setFormOpen(false)} disabled={busy}>
                Cancel
              </Button>
            </div>
          </form>
        </Modal>
      ) : null}

      {historyClass ? (
        <MentorHistoryModal classSection={historyClass} onClose={() => setHistoryClass(null)} />
      ) : null}
    </section>
  )
}

function MentorHistoryModal({
  classSection,
  onClose,
}: {
  classSection: ClassSectionDto
  onClose: () => void
}) {
  const query = useQuery({
    queryKey: adminQueryKeys.mentorHistory(classSection.id),
    queryFn: () => listMentorHistory(classSection.id),
    retry: false,
  })

  return (
    <Modal
      title="Class Mentor assignment history"
      description={classSection.name}
      size="lg"
      onClose={onClose}
    >
      {query.isPending ? (
        <LoadingState label="Loading mentor assignment history…" />
      ) : query.isError ? (
        <ErrorState message={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : (query.data ?? []).length === 0 ? (
        <EmptyState title="No mentor assignments recorded" description="Assign a Class Mentor to start tracking history." />
      ) : (
        <DataTable label="Class Mentor assignment history">
          <TableHead>
            <Th>Mentor</Th>
            <Th>Assigned</Th>
            <Th>Ended</Th>
            <Th>Reason</Th>
          </TableHead>
          <TableBody>
            {(query.data ?? []).map((entry: MentorAssignmentDto) => (
              <tr key={entry.id}>
                <Td>
                  <p className="font-medium">{entry.mentorName}</p>
                  {entry.mentorUsername ? (
                    <p className="text-xs text-muted-foreground">{entry.mentorUsername}</p>
                  ) : null}
                </Td>
                <Td className="tabular-nums">{formatDateTime(entry.assignedAt)}</Td>
                <Td className="tabular-nums">
                  {entry.endedAt ? formatDateTime(entry.endedAt) : 'Active'}
                </Td>
                <Td>{entry.endReason ?? '—'}</Td>
              </tr>
            ))}
          </TableBody>
        </DataTable>
      )}
    </Modal>
  )
}
