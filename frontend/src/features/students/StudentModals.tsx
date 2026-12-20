import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button'
import { Field } from '@/components/ui/form'
import { formGridClassName, inputClassName, selectClassName, textareaClassName } from '@/components/ui/formStyles'
import { Modal } from '@/components/ui/modal'
import { Notice } from '@/components/ui/notice'
import {
  createStudent,
  invalidateStudents,
  transitionStudentEnrollment,
  updateStudent,
} from '@/features/students/studentsApi'
import { errorMessage } from '@/lib/api/client'
import type { ClassSectionDto, StudentProfileDto } from '@/lib/api/types'

interface StudentFormModalProps {
  mode: 'create' | 'edit'
  initialStudent?: StudentProfileDto
  classes: ClassSectionDto[]
  onClose: () => void
  onCreated?: (username: string, temporaryPassword: string) => void
  onUpdated?: (student: StudentProfileDto) => void
}

interface StudentFormState {
  username: string
  admissionNumber: string
  fullName: string
  classSectionId: string
  rollNumber: string
  dateOfBirth: string
  gender: string
  phone: string
  email: string
  address: string
  active: boolean
  guardianName: string
  guardianRelationship: string
  guardianPhone: string
  guardianEmail: string
}

function buildInitialState(
  mode: 'create' | 'edit',
  student: StudentProfileDto | undefined,
  activeClasses: ClassSectionDto[],
): StudentFormState {
  if (mode === 'edit' && student) {
    const primaryGuardian = student.guardians.find((g) => g.primary) ?? student.guardians[0]
    return {
      username: student.username,
      admissionNumber: student.admissionNumber,
      fullName: student.fullName,
      classSectionId: student.currentEnrollment?.classSectionId ?? '',
      rollNumber: student.currentEnrollment?.rollNumber ?? '',
      dateOfBirth: student.dateOfBirth ?? '',
      gender: student.gender ?? '',
      phone: student.phone ?? '',
      email: student.email ?? '',
      address: student.address ?? '',
      active: student.active,
      guardianName: primaryGuardian?.name ?? '',
      guardianRelationship: primaryGuardian?.relationship ?? '',
      guardianPhone: primaryGuardian?.phone ?? '',
      guardianEmail: primaryGuardian?.email ?? '',
    }
  }
  return {
    username: '',
    admissionNumber: '',
    fullName: '',
    classSectionId: activeClasses[0]?.id ?? '',
    rollNumber: '',
    dateOfBirth: '',
    gender: '',
    phone: '',
    email: '',
    address: '',
    active: true,
    guardianName: '',
    guardianRelationship: '',
    guardianPhone: '',
    guardianEmail: '',
  }
}

export function StudentFormModal({
  mode,
  initialStudent,
  classes,
  onClose,
  onCreated,
  onUpdated,
}: StudentFormModalProps) {
  const queryClient = useQueryClient()
  const activeClasses = classes.filter((c) => c.active)
  const [form, setForm] = useState<StudentFormState>(() =>
    buildInitialState(mode, initialStudent, activeClasses),
  )
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const isEdit = mode === 'edit'
  const missingActiveClass = !isEdit && activeClasses.length === 0

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!form.fullName.trim()) {
      setError('Full name is required.')
      return
    }
    if (!isEdit) {
      if (!form.username.trim() || !form.admissionNumber.trim() || !form.classSectionId || !form.rollNumber.trim()) {
        setError('Username, admission number, target class, and roll number are required.')
        return
      }
    }
    if (!form.guardianName.trim() && (form.guardianPhone.trim() || form.guardianEmail.trim())) {
      setError('Enter a guardian name when providing guardian contact details.')
      return
    }

    setBusy(true)
    setError(null)
    try {
      if (isEdit && initialStudent) {
        const updated = await updateStudent(initialStudent.id, {
          fullName: form.fullName.trim(),
          dateOfBirth: form.dateOfBirth || undefined,
          gender: form.gender.trim() || undefined,
          phone: form.phone.trim() || undefined,
          email: form.email.trim() || undefined,
          address: form.address.trim() || undefined,
          guardianName: form.guardianName.trim() || undefined,
          guardianRelationship: form.guardianRelationship.trim() || undefined,
          guardianPhone: form.guardianPhone.trim() || undefined,
          guardianEmail: form.guardianEmail.trim() || undefined,
        })
        await invalidateStudents(queryClient)
        onUpdated?.(updated)
        onClose()
      } else {
        const created = await createStudent({
          username: form.username.trim(),
          admissionNumber: form.admissionNumber.trim(),
          fullName: form.fullName.trim(),
          classSectionId: form.classSectionId,
          rollNumber: form.rollNumber.trim(),
          dateOfBirth: form.dateOfBirth || undefined,
          gender: form.gender.trim() || undefined,
          phone: form.phone.trim() || undefined,
          email: form.email.trim() || undefined,
          address: form.address.trim() || undefined,
          active: form.active,
          guardianName: form.guardianName.trim() || undefined,
          guardianRelationship: form.guardianRelationship.trim() || undefined,
          guardianPhone: form.guardianPhone.trim() || undefined,
          guardianEmail: form.guardianEmail.trim() || undefined,
        })
        await invalidateStudents(queryClient)
        onCreated?.(created.student.username, created.temporaryPassword)
        onClose()
      }
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={isEdit ? `Edit student · ${initialStudent?.admissionNumber ?? ''}` : 'New student'}
      description={
        isEdit
          ? 'Username, admission number, and class placement are preserved. Use Move class to change enrollment.'
          : 'Creates a student record, linked login account (with temporary password), and initial class enrollment.'
      }
      size="lg"
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        {error ? <Notice tone="error" title="Could not save student">{error}</Notice> : null}
        {missingActiveClass ? (
          <Notice tone="warning" title="No active classes">
            Create and activate a class before adding students.
          </Notice>
        ) : null}

        <div className="space-y-3">
          <h3 className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
            Identity and placement
          </h3>
          <div className={formGridClassName}>
            <Field label="Admission number" htmlFor="stu-admission" required>
              <input
                id="stu-admission"
                className={inputClassName}
                value={form.admissionNumber}
                onChange={(event) => setForm({ ...form, admissionNumber: event.target.value })}
                maxLength={40}
                required
                disabled={busy || isEdit}
              />
            </Field>
            <Field label="Username" htmlFor="stu-username" required hint="Letters, digits, dot, underscore, or hyphen.">
              <input
                id="stu-username"
                className={inputClassName}
                value={form.username}
                onChange={(event) => setForm({ ...form, username: event.target.value })}
                maxLength={60}
                required
                disabled={busy || isEdit}
              />
            </Field>
            <Field label="Full name" htmlFor="stu-fullname" required className="sm:col-span-2">
              <input
                id="stu-fullname"
                className={inputClassName}
                value={form.fullName}
                onChange={(event) => setForm({ ...form, fullName: event.target.value })}
                maxLength={150}
                required
                disabled={busy}
              />
            </Field>
            {!isEdit ? (
              <>
                <Field label="Target class" htmlFor="stu-class" required>
                  <select
                    id="stu-class"
                    className={selectClassName}
                    value={form.classSectionId}
                    onChange={(event) => setForm({ ...form, classSectionId: event.target.value })}
                    disabled={busy}
                  >
                    <option value="">Select a class</option>
                    {activeClasses.map((classSection) => (
                      <option key={classSection.id} value={classSection.id}>
                        {classSection.name}
                      </option>
                    ))}
                  </select>
                </Field>
                <Field label="Roll number" htmlFor="stu-roll" required>
                  <input
                    id="stu-roll"
                    className={inputClassName}
                    value={form.rollNumber}
                    onChange={(event) => setForm({ ...form, rollNumber: event.target.value })}
                    maxLength={40}
                    required
                    disabled={busy}
                  />
                </Field>
              </>
            ) : null}
          </div>
        </div>

        <div className="space-y-3 border-t border-border pt-4">
          <h3 className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
            Personal and contact details
          </h3>
          <div className={formGridClassName}>
            <Field label="Date of birth" htmlFor="stu-dob">
              <input
                id="stu-dob"
                type="date"
                className={inputClassName}
                value={form.dateOfBirth}
                onChange={(event) => setForm({ ...form, dateOfBirth: event.target.value })}
                disabled={busy}
              />
            </Field>
            <Field label="Gender" htmlFor="stu-gender">
              <input
                id="stu-gender"
                className={inputClassName}
                value={form.gender}
                onChange={(event) => setForm({ ...form, gender: event.target.value })}
                maxLength={30}
                disabled={busy}
              />
            </Field>
            <Field label="Phone" htmlFor="stu-phone">
              <input
                id="stu-phone"
                className={inputClassName}
                value={form.phone}
                onChange={(event) => setForm({ ...form, phone: event.target.value })}
                maxLength={30}
                disabled={busy}
              />
            </Field>
            <Field label="Email" htmlFor="stu-email">
              <input
                id="stu-email"
                type="email"
                className={inputClassName}
                value={form.email}
                onChange={(event) => setForm({ ...form, email: event.target.value })}
                maxLength={200}
                disabled={busy}
              />
            </Field>
            <Field label="Address" htmlFor="stu-address" className="sm:col-span-2">
              <textarea
                id="stu-address"
                className={textareaClassName}
                value={form.address}
                onChange={(event) => setForm({ ...form, address: event.target.value })}
                maxLength={500}
                disabled={busy}
              />
            </Field>
          </div>
        </div>

        <div className="space-y-3 border-t border-border pt-4">
          <h3 className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">
            Primary guardian (optional)
          </h3>
          <div className={formGridClassName}>
            <Field label="Guardian name" htmlFor="stu-g-name">
              <input
                id="stu-g-name"
                className={inputClassName}
                value={form.guardianName}
                onChange={(event) => setForm({ ...form, guardianName: event.target.value })}
                maxLength={150}
                disabled={busy}
              />
            </Field>
            <Field label="Relationship" htmlFor="stu-g-rel" hint="For example, Father, Mother, Guardian.">
              <input
                id="stu-g-rel"
                className={inputClassName}
                value={form.guardianRelationship}
                onChange={(event) => setForm({ ...form, guardianRelationship: event.target.value })}
                maxLength={50}
                disabled={busy}
              />
            </Field>
            <Field label="Guardian phone" htmlFor="stu-g-phone">
              <input
                id="stu-g-phone"
                className={inputClassName}
                value={form.guardianPhone}
                onChange={(event) => setForm({ ...form, guardianPhone: event.target.value })}
                maxLength={30}
                disabled={busy}
              />
            </Field>
            <Field label="Guardian email" htmlFor="stu-g-email">
              <input
                id="stu-g-email"
                type="email"
                className={inputClassName}
                value={form.guardianEmail}
                onChange={(event) => setForm({ ...form, guardianEmail: event.target.value })}
                maxLength={200}
                disabled={busy}
              />
            </Field>
          </div>
        </div>

        <div className="flex gap-2 border-t border-border pt-4">
          <Button type="submit" disabled={busy || missingActiveClass} aria-busy={busy}>
            {busy ? 'Saving…' : isEdit ? 'Save changes' : 'Create student'}
          </Button>
          <Button type="button" variant="outline" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
        </div>
      </form>
    </Modal>
  )
}

interface TransitionEnrollmentModalProps {
  student: {
    id: string
    fullName: string
    admissionNumber: string
    currentClassSectionId?: string | null
    currentClassName?: string | null
    currentRollNumber?: string | null
  }
  classes: ClassSectionDto[]
  onClose: () => void
  onTransitioned?: (profile: StudentProfileDto) => void
}

export function TransitionEnrollmentModal({
  student,
  classes,
  onClose,
  onTransitioned,
}: TransitionEnrollmentModalProps) {
  const queryClient = useQueryClient()
  const activeClasses = classes.filter((c) => c.active)
  const defaultTarget =
    activeClasses.find((c) => c.id !== student.currentClassSectionId)?.id ??
    activeClasses[0]?.id ??
    ''
  const [classSectionId, setClassSectionId] = useState(defaultTarget)
  const [rollNumber, setRollNumber] = useState(student.currentRollNumber ?? '')
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!classSectionId || !rollNumber.trim() || !reason.trim()) {
      setError('Target class, roll number, and transition reason are required.')
      return
    }
    setBusy(true)
    setError(null)
    try {
      const updated = await transitionStudentEnrollment(student.id, {
        classSectionId,
        rollNumber: rollNumber.trim(),
        reason: reason.trim(),
      })
      await invalidateStudents(queryClient)
      onTransitioned?.(updated)
      onClose()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`Move class · ${student.fullName}`}
      description={`Admission ${student.admissionNumber}. Closes the current enrollment and creates a new record without overwriting history.`}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        {error ? <Notice tone="error" title="Could not move student">{error}</Notice> : null}
        {student.currentClassName ? (
          <Notice tone="info" title="Current enrollment">
            {student.currentClassName} (Roll {student.currentRollNumber ?? '—'})
          </Notice>
        ) : null}
        <Field label="Target class" htmlFor="move-class" required>
          <select
            id="move-class"
            className={selectClassName}
            value={classSectionId}
            onChange={(event) => setClassSectionId(event.target.value)}
            disabled={busy}
          >
            <option value="">Select target class</option>
            {activeClasses.map((classSection) => (
              <option key={classSection.id} value={classSection.id}>
                {classSection.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Roll number in target class" htmlFor="move-roll" required>
          <input
            id="move-roll"
            className={inputClassName}
            value={rollNumber}
            onChange={(event) => setRollNumber(event.target.value)}
            maxLength={40}
            required
            disabled={busy}
          />
        </Field>
        <Field
          label="Reason for transition"
          htmlFor="move-reason"
          required
          hint="Recorded in enrollment history and audit log (for example, Promoted to Semester 4)."
        >
          <input
            id="move-reason"
            className={inputClassName}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            maxLength={300}
            required
            disabled={busy}
          />
        </Field>
        <div className="flex gap-2">
          <Button type="submit" disabled={busy || activeClasses.length === 0} aria-busy={busy}>
            {busy ? 'Moving…' : 'Confirm class move'}
          </Button>
          <Button type="button" variant="outline" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
        </div>
      </form>
    </Modal>
  )
}
