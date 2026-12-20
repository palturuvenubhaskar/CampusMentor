package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.BacklogDto;
import com.ccmms.academics.AcademicsDtos.CreateExamRequest;
import com.ccmms.academics.AcademicsDtos.CreateSubjectOfferingRequest;
import com.ccmms.academics.AcademicsDtos.ExamDto;
import com.ccmms.academics.AcademicsDtos.ExamMarkRowDto;
import com.ccmms.academics.AcademicsDtos.ExamMarksSheetResponse;
import com.ccmms.academics.AcademicsDtos.HodAcademicsOverviewResponse;
import com.ccmms.academics.AcademicsDtos.HodClassAcademicsSummaryDto;
import com.ccmms.academics.AcademicsDtos.HodExamQueueItemDto;
import com.ccmms.academics.AcademicsDtos.MarkAuditDto;
import com.ccmms.academics.AcademicsDtos.MarkEntryInput;
import com.ccmms.academics.AcademicsDtos.MentorAcademicsOverviewResponse;
import com.ccmms.academics.AcademicsDtos.SaveExamMarksRequest;
import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import com.ccmms.academics.AcademicsDtos.StudentExamScoreDto;
import com.ccmms.academics.AcademicsDtos.StudentSemesterAcademicsDto;
import com.ccmms.academics.AcademicsDtos.StudentSubjectSummaryDto;
import com.ccmms.academics.AcademicsDtos.SubjectOfferingDto;
import com.ccmms.academics.GradingCalculator.ComponentScore;
import com.ccmms.academics.GradingCalculator.GpaSummary;
import com.ccmms.academics.GradingCalculator.GradingPolicySpec;
import com.ccmms.academics.GradingCalculator.SubjectOutcome;
import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.InstitutionDtos.SubjectDto;
import com.ccmms.institution.Subject;
import com.ccmms.institution.SubjectRepository;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AcademicsService {

    private final SubjectRepository subjectRepository;
    private final DepartmentRepository departmentRepository;
    private final SubjectOfferingRepository offeringRepository;
    private final ExamRepository examRepository;
    private final MarkRecordRepository markRecordRepository;
    private final MarkAuditRepository markAuditRepository;
    private final SemesterResultRepository semesterResultRepository;
    private final BacklogRecordRepository backlogRepository;
    private final ClassSectionRepository classSectionRepository;
    private final ClassSectionService classSectionService;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final GradingPolicyService gradingPolicyService;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;

    public AcademicsService(
            SubjectRepository subjectRepository,
            DepartmentRepository departmentRepository,
            SubjectOfferingRepository offeringRepository,
            ExamRepository examRepository,
            MarkRecordRepository markRecordRepository,
            MarkAuditRepository markAuditRepository,
            SemesterResultRepository semesterResultRepository,
            BacklogRecordRepository backlogRepository,
            ClassSectionRepository classSectionRepository,
            ClassSectionService classSectionService,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            GradingPolicyService gradingPolicyService,
            AccessScopeService accessScopeService,
            AuditService auditService) {
        this.subjectRepository = subjectRepository;
        this.departmentRepository = departmentRepository;
        this.offeringRepository = offeringRepository;
        this.examRepository = examRepository;
        this.markRecordRepository = markRecordRepository;
        this.markAuditRepository = markAuditRepository;
        this.semesterResultRepository = semesterResultRepository;
        this.backlogRepository = backlogRepository;
        this.classSectionRepository = classSectionRepository;
        this.classSectionService = classSectionService;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradingPolicyService = gradingPolicyService;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public MentorAcademicsOverviewResponse getMentorOverview() {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSectionDto classInfo = describeRequiredClass(assignment.getClassSectionId());
        List<SubjectDto> availableSubjects = listActiveMasterSubjects();
        List<SubjectOfferingDto> offerings = buildOfferingsForClass(classInfo.id());
        return new MentorAcademicsOverviewResponse(
                classInfo.id(), classInfo.name(), availableSubjects, offerings);
    }

    @Transactional
    public SubjectOfferingDto createMentorOffering(CreateSubjectOfferingRequest request) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSection classSection = findActiveClass(assignment.getClassSectionId());

        Subject subject = subjectRepository.findById(request.subjectId())
                .filter(Subject::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active subject from the master catalogue"));

        if (offeringRepository.existsByClassSectionIdAndSubjectId(classSection.getId(), subject.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This subject is already offered in your class");
        }

        BigDecimal credits = request.credits() == null ? subject.getCredits() : request.credits();
        SubjectOffering offering = offeringRepository.save(
                new SubjectOffering(classSection.getId(), subject.getId(), credits, mentor.getId()));

        auditService.record(
                "SUBJECT_OFFERING_CREATED",
                "SUBJECT_OFFERING",
                offering.getId().toString(),
                null,
                AuditStates.map(
                        "classSectionId", classSection.getId(),
                        "subjectCode", subject.getCode(),
                        "credits", credits),
                "Mentor created class subject offering");

        return buildOfferingsForClass(classSection.getId()).stream()
                .filter(o -> o.id().equals(offering.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public ExamDto createMentorExam(UUID offeringId, CreateExamRequest request) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        SubjectOffering offering = findOffering(offeringId);
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        String name = request.name().trim();
        if (examRepository.existsBySubjectOfferingIdAndNameIgnoreCase(offering.getId(), name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "An assessment named '" + name + "' already exists for this subject");
        }
        Exam exam = examRepository.save(new Exam(
                offering.getId(),
                name,
                request.examType(),
                request.maxMarks(),
                request.weightagePercent(),
                request.examDate()));

        auditService.record(
                "EXAM_CREATED",
                "EXAM",
                exam.getId().toString(),
                null,
                AuditStates.map(
                        "offeringId", offering.getId(),
                        "name", exam.getName(),
                        "examType", exam.getExamType().name(),
                        "maxMarks", exam.getMaxMarks()),
                null);

        int studentCount = activeRoster(offering.getClassSectionId()).size();
        return toExamDto(exam, 0, studentCount);
    }

    @Transactional(readOnly = true)
    public ExamMarksSheetResponse getMentorExamMarks(UUID examId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        boolean canEdit = isEditable(exam);
        return buildExamMarksSheet(exam, offering, canEdit);
    }

    @Transactional
    public ExamMarksSheetResponse saveMentorExamMarks(UUID examId, SaveExamMarksRequest request) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (!isEditable(exam)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Exam marks are " + exam.getVerificationStatus() + "; return or reopen to Draft before editing");
        }

        List<StudentEnrollment> roster = activeRoster(offering.getClassSectionId());
        Set<UUID> enrolledIds = roster.stream()
                .map(StudentEnrollment::getStudentId)
                .collect(Collectors.toSet());

        applyMarkUpdates(exam, enrolledIds, request.entries(), mentor, blankToNull(request.reason()));
        return buildExamMarksSheet(exam, offering, true);
    }

    @Transactional
    public ExamDto submitExamForVerification(UUID examId) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (exam.getVerificationStatus() != ExamVerificationStatus.DRAFT
                && exam.getVerificationStatus() != ExamVerificationStatus.RETURNED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only Draft or Returned exams can be submitted for verification");
        }
        ExamVerificationStatus previous = exam.getVerificationStatus();
        exam.submitForVerification(mentor.getId());
        examRepository.save(exam);

        auditService.record(
                "EXAM_MARKS_SUBMITTED",
                "EXAM",
                exam.getId().toString(),
                AuditStates.map("status", previous.name()),
                AuditStates.map("status", ExamVerificationStatus.SUBMITTED.name()),
                "Submitted exam marks to HOD for verification");

        int marked = markRecordRepository.findByExamId(exam.getId()).size();
        int total = activeRoster(offering.getClassSectionId()).size();
        return toExamDto(exam, marked, total);
    }

    @Transactional
    public ExamDto reopenExamToDraft(UUID examId, String reason) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        String trimmedReason = blankToNull(reason);
        if (trimmedReason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reason is required to reopen marks");
        }
        ExamVerificationStatus previous = exam.getVerificationStatus();
        exam.reopenToDraft(trimmedReason);
        examRepository.save(exam);
        recalculateClassVerifiedResults(offering.getClassSectionId());

        auditService.record(
                "EXAM_MARKS_REOPENED",
                "EXAM",
                exam.getId().toString(),
                AuditStates.map("status", previous.name()),
                AuditStates.map("status", ExamVerificationStatus.DRAFT.name()),
                trimmedReason);

        int marked = markRecordRepository.findByExamId(exam.getId()).size();
        int total = activeRoster(offering.getClassSectionId()).size();
        return toExamDto(exam, marked, total);
    }

    @Transactional(readOnly = true)
    public List<MarkAuditDto> getMentorExamAudit(UUID examId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        if (!offering.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadExamAuditDtos(exam.getId(), offering.getClassSectionId());
    }

    @Transactional(readOnly = true)
    public HodAcademicsOverviewResponse getHodAcademicsOverview() {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        Department dept = departmentRepository.findById(hod.getDepartmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
        List<ClassSectionDto> classes = classSectionService.listClassesForDepartment(dept.getId());
        if (classes.isEmpty()) {
            return new HodAcademicsOverviewResponse(dept.getName(), List.of(), List.of());
        }

        List<UUID> classIds = classes.stream().map(ClassSectionDto::id).toList();
        List<SubjectOffering> offerings = offeringRepository.findByClassSectionIdInOrderByCreatedAtAsc(classIds);
        Map<UUID, Subject> subjects = subjectRepository.findAllById(
                        offerings.stream().map(SubjectOffering::getSubjectId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Subject::getId, Function.identity()));
        Map<UUID, SubjectOffering> offeringById = offerings.stream()
                .collect(Collectors.toMap(SubjectOffering::getId, Function.identity()));

        List<Exam> exams = offerings.isEmpty()
                ? List.of()
                : examRepository.findBySubjectOfferingIdInOrderByCreatedAtAsc(
                        offerings.stream().map(SubjectOffering::getId).toList());
        Map<UUID, Long> openBacklogsByClass = backlogRepository.findByClassSectionIdIn(classIds).stream()
                .filter(b -> b.getStatus() == BacklogStatus.OPEN)
                .collect(Collectors.groupingBy(BacklogRecord::getClassSectionId, Collectors.counting()));

        Map<UUID, ClassSectionDto> classMap = classes.stream()
                .collect(Collectors.toMap(ClassSectionDto::id, Function.identity()));

        List<HodClassAcademicsSummaryDto> classSummaries = new ArrayList<>();
        for (ClassSectionDto cls : classes) {
            List<SubjectOffering> classOfferings = offerings.stream()
                    .filter(o -> o.getClassSectionId().equals(cls.id()))
                    .toList();
            Set<UUID> classOfferingIds = classOfferings.stream()
                    .map(SubjectOffering::getId)
                    .collect(Collectors.toSet());
            List<Exam> classExams = exams.stream()
                    .filter(e -> classOfferingIds.contains(e.getSubjectOfferingId()))
                    .toList();
            int draft = (int) classExams.stream()
                    .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.DRAFT).count();
            int submitted = (int) classExams.stream()
                    .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.SUBMITTED).count();
            int verified = (int) classExams.stream()
                    .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.VERIFIED).count();
            int returned = (int) classExams.stream()
                    .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.RETURNED).count();
            classSummaries.add(new HodClassAcademicsSummaryDto(
                    cls.id(),
                    cls.name(),
                    cls.semesterNumber(),
                    cls.mentorName(),
                    classOfferings.size(),
                    draft,
                    submitted,
                    verified,
                    returned,
                    openBacklogsByClass.getOrDefault(cls.id(), 0L).intValue()));
        }

        List<HodExamQueueItemDto> examQueue = exams.stream().map(exam -> {
            SubjectOffering off = offeringById.get(exam.getSubjectOfferingId());
            ClassSectionDto cls = classMap.get(off.getClassSectionId());
            Subject sub = subjects.get(off.getSubjectId());
            return new HodExamQueueItemDto(
                    exam.getId(),
                    cls.id(),
                    cls.name(),
                    sub == null ? "—" : sub.getCode(),
                    sub == null ? "(unknown)" : sub.getName(),
                    exam.getName(),
                    exam.getExamType(),
                    exam.getMaxMarks(),
                    exam.getVerificationStatus(),
                    exam.getSubmittedAt(),
                    exam.getVerifiedByUsername(),
                    exam.getVerifiedAt(),
                    exam.getVerificationRemarks());
        }).toList();

        return new HodAcademicsOverviewResponse(dept.getName(), classSummaries, examQueue);
    }

    @Transactional(readOnly = true)
    public ExamMarksSheetResponse getHodExamMarks(UUID examId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        ClassSectionDto classInfo = describeRequiredClass(offering.getClassSectionId());
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        // D-04: HOD reviews/verifies marks without editing values.
        return buildExamMarksSheet(exam, offering, false);
    }

    @Transactional(readOnly = true)
    public List<MarkAuditDto> getHodExamAudit(UUID examId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        ClassSectionDto classInfo = describeRequiredClass(offering.getClassSectionId());
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadExamAuditDtos(exam.getId(), offering.getClassSectionId());
    }

    @Transactional
    public ExamDto verifyHodExam(UUID examId, String remarks) {
        AppUser hodActor = accessScopeService.requireHod();
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        ClassSectionDto classInfo = describeRequiredClass(offering.getClassSectionId());
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (exam.getVerificationStatus() != ExamVerificationStatus.SUBMITTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only submitted exams can be verified");
        }
        String trimmedRemarks = blankToNull(remarks);
        exam.verify(hodActor.getId(), hodActor.getUsername(), trimmedRemarks);
        examRepository.save(exam);
        recalculateClassVerifiedResults(offering.getClassSectionId());

        auditService.record(
                "EXAM_MARKS_VERIFIED",
                "EXAM",
                exam.getId().toString(),
                AuditStates.map("status", ExamVerificationStatus.SUBMITTED.name()),
                AuditStates.map("status", ExamVerificationStatus.VERIFIED.name()),
                trimmedRemarks == null ? "Verified by HOD" : trimmedRemarks);

        int marked = markRecordRepository.findByExamId(exam.getId()).size();
        int total = activeRoster(offering.getClassSectionId()).size();
        return toExamDto(exam, marked, total);
    }

    @Transactional
    public ExamDto returnHodExam(UUID examId, String remarks) {
        AppUser hodActor = accessScopeService.requireHod();
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        Exam exam = findExam(examId);
        SubjectOffering offering = findOffering(exam.getSubjectOfferingId());
        ClassSectionDto classInfo = describeRequiredClass(offering.getClassSectionId());
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (exam.getVerificationStatus() != ExamVerificationStatus.SUBMITTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only submitted exams can be returned for correction");
        }
        String trimmedRemarks = blankToNull(remarks);
        if (trimmedRemarks == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Remarks are required when returning marks for correction");
        }
        exam.returnForCorrection(hodActor.getId(), hodActor.getUsername(), trimmedRemarks);
        examRepository.save(exam);

        auditService.record(
                "EXAM_MARKS_RETURNED",
                "EXAM",
                exam.getId().toString(),
                AuditStates.map("status", ExamVerificationStatus.SUBMITTED.name()),
                AuditStates.map("status", ExamVerificationStatus.RETURNED.name()),
                trimmedRemarks);

        int marked = markRecordRepository.findByExamId(exam.getId()).size();
        int total = activeRoster(offering.getClassSectionId()).size();
        return toExamDto(exam, marked, total);
    }

    @Transactional(readOnly = true)
    public StudentAcademicsResponse getStudentSelfAcademics() {
        AppUser actor = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return buildStudentAcademics(student, true);
    }

    @Transactional(readOnly = true)
    public StudentAcademicsResponse getMentorStudentAcademics(UUID studentId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null || !activeEnrollment.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildStudentAcademics(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public StudentAcademicsResponse getHodStudentAcademics(UUID studentId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassSectionDto classInfo = describeRequiredClass(activeEnrollment.getClassSectionId());
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildStudentAcademics(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public StudentAcademicsResponse getAdminStudentAcademics(UUID studentId) {
        accessScopeService.requireAdmin();
        return buildStudentAcademics(findStudent(studentId), false);
    }

    void applyMarkUpdates(
            Exam exam,
            Set<UUID> allowedStudentIds,
            List<MarkEntryInput> entries,
            AppUser actor,
            String reason) {
        Map<UUID, MarkRecord> existingByStudent = markRecordRepository.findByExamId(exam.getId())
                .stream()
                .collect(Collectors.toMap(MarkRecord::getStudentId, Function.identity()));

        for (MarkEntryInput entry : entries) {
            if (!allowedStudentIds.contains(entry.studentId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
            if (!entry.absent()) {
                if (entry.marksObtained() == null) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Enter marks obtained or mark the student absent");
                }
                if (entry.marksObtained().compareTo(BigDecimal.ZERO) < 0
                        || entry.marksObtained().compareTo(exam.getMaxMarks()) > 0) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Marks must be between 0 and " + exam.getMaxMarks());
                }
            }

            MarkRecord existing = existingByStudent.get(entry.studentId());
            BigDecimal prevMarks = existing == null ? null : existing.getMarksObtained();
            Boolean prevAbsent = existing == null ? null : existing.isAbsent();
            BigDecimal newMarks = entry.absent() ? null : entry.marksObtained();
            boolean newAbsent = entry.absent();
            String entryRemarks = blankToNull(entry.remarks());

            if (existing != null
                    && Objects.equals(prevMarks, newMarks)
                    && Objects.equals(prevAbsent, newAbsent)
                    && Objects.equals(existing.getRemarks(), entryRemarks)) {
                continue;
            }

            if (existing == null) {
                existing = markRecordRepository.save(new MarkRecord(
                        exam.getId(), entry.studentId(), newMarks, newAbsent, entryRemarks, actor.getId()));
                existingByStudent.put(entry.studentId(), existing);
            } else {
                existing.updateScore(newMarks, newAbsent, entryRemarks, actor.getId());
                markRecordRepository.save(existing);
            }

            markAuditRepository.save(new MarkAudit(
                    exam.getId(),
                    entry.studentId(),
                    prevMarks,
                    prevAbsent,
                    newMarks,
                    newAbsent,
                    actor.getId(),
                    actor.getUsername(),
                    reason != null ? reason : "Mentor entered/updated marks"));
        }
    }

    private void recalculateClassVerifiedResults(UUID classSectionId) {
        GradingPolicySpec policy = gradingPolicyService.loadPolicySpec();
        List<StudentEnrollment> enrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSectionId);
        if (enrollments.isEmpty()) {
            return;
        }
        List<SubjectOffering> offerings = offeringRepository.findByClassSectionIdOrderByCreatedAtAsc(classSectionId);
        List<Exam> verifiedExams = offerings.isEmpty()
                ? List.of()
                : examRepository.findBySubjectOfferingIdInOrderByCreatedAtAsc(
                                offerings.stream().map(SubjectOffering::getId).toList())
                        .stream()
                        .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.VERIFIED)
                        .toList();
        Map<UUID, List<Exam>> verifiedExamsByOffering = verifiedExams.stream()
                .collect(Collectors.groupingBy(Exam::getSubjectOfferingId));
        Map<UUID, List<MarkRecord>> marksByExam = verifiedExams.isEmpty()
                ? Map.of()
                : markRecordRepository.findByExamIdIn(verifiedExams.stream().map(Exam::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(MarkRecord::getExamId));

        for (StudentEnrollment enrollment : enrollments) {
            UUID studentId = enrollment.getStudentId();
            List<SubjectOutcome> outcomes = new ArrayList<>();
            for (SubjectOffering offering : offerings) {
                List<Exam> subExams = verifiedExamsByOffering.getOrDefault(offering.getId(), List.of());
                List<ComponentScore> scores = buildScoresForStudent(studentId, subExams, marksByExam);
                SubjectOutcome outcome = GradingCalculator.evaluateSubject(
                        offering.getCredits(), scores, policy);
                outcomes.add(outcome);

                if (outcome.evaluated()) {
                    BacklogRecord existingBacklog = backlogRepository
                            .findByStudentIdAndSubjectOfferingId(studentId, offering.getId())
                            .orElse(null);
                    if (!outcome.passed()) {
                        if (existingBacklog == null) {
                            backlogRepository.save(new BacklogRecord(
                                    studentId,
                                    classSectionId,
                                    offering.getId(),
                                    "Grade " + outcome.letterGrade() + " (" + outcome.percentage() + "%)"));
                        } else {
                            existingBacklog.reopen("Grade " + outcome.letterGrade() + " (" + outcome.percentage() + "%)");
                            backlogRepository.save(existingBacklog);
                        }
                    } else if (existingBacklog != null && existingBacklog.getStatus() == BacklogStatus.OPEN) {
                        existingBacklog.clear("Cleared with grade " + outcome.letterGrade());
                        backlogRepository.save(existingBacklog);
                    }
                }
            }

            GpaSummary gpaSummary = GradingCalculator.summarizeSubjects(outcomes, policy);
            SemesterResult result = semesterResultRepository
                    .findByStudentIdAndClassSectionId(studentId, classSectionId)
                    .orElseGet(() -> new SemesterResult(studentId, classSectionId));
            result.updateSummary(
                    gpaSummary.gpa(),
                    gpaSummary.totalCredits(),
                    gpaSummary.earnedCredits(),
                    gpaSummary.backlogCount(),
                    gpaSummary.evaluatedSubjects() > 0);
            semesterResultRepository.save(result);
        }
    }

    @Transactional(readOnly = true)
    public StudentAcademicsResponse computeStudentAcademicsUnchecked(Student student, boolean verifiedOnly) {
        return buildStudentAcademics(student, verifiedOnly);
    }

    private StudentAcademicsResponse buildStudentAcademics(Student student, boolean verifiedOnly) {
        GradingPolicySpec policy = gradingPolicyService.loadPolicySpec();
        List<StudentEnrollment> enrollments = enrollmentRepository.findByStudentIdOrderByStartedAtDesc(student.getId());
        if (enrollments.isEmpty()) {
            return new StudentAcademicsResponse(
                    student.getId(),
                    student.getFullName(),
                    student.getAdmissionNumber(),
                    null,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    0,
                    policy.creditWeighted(),
                    List.of(),
                    List.of());
        }

        List<UUID> classIds = enrollments.stream().map(StudentEnrollment::getClassSectionId).toList();
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(classIds);
        List<SubjectOffering> allOfferings = offeringRepository.findByClassSectionIdInOrderByCreatedAtAsc(classIds);
        Map<UUID, Subject> subjectMap = subjectRepository.findAllById(
                        allOfferings.stream().map(SubjectOffering::getSubjectId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Subject::getId, Function.identity()));
        List<Exam> allExams = allOfferings.isEmpty()
                ? List.of()
                : examRepository.findBySubjectOfferingIdInOrderByCreatedAtAsc(
                        allOfferings.stream().map(SubjectOffering::getId).toList());
        if (verifiedOnly) {
            allExams = allExams.stream()
                    .filter(e -> e.getVerificationStatus() == ExamVerificationStatus.VERIFIED)
                    .toList();
        }
        Map<UUID, MarkRecord> studentMarksByExam = allExams.isEmpty()
                ? Map.of()
                : markRecordRepository.findByStudentIdAndExamIdIn(
                                student.getId(), allExams.stream().map(Exam::getId).toList())
                        .stream().collect(Collectors.toMap(MarkRecord::getExamId, Function.identity()));

        Map<UUID, List<SubjectOffering>> offeringsByClass = allOfferings.stream()
                .collect(Collectors.groupingBy(SubjectOffering::getClassSectionId));
        Map<UUID, List<Exam>> examsByOffering = allExams.stream()
                .collect(Collectors.groupingBy(Exam::getSubjectOfferingId));

        List<SubjectOutcome> cumulativeOutcomes = new ArrayList<>();
        List<StudentSemesterAcademicsDto> semesterDtos = new ArrayList<>();

        for (StudentEnrollment enrollment : enrollments) {
            ClassSectionDto cls = classMap.get(enrollment.getClassSectionId());
            List<SubjectOffering> classOfferings = offeringsByClass.getOrDefault(enrollment.getClassSectionId(), List.of());
            List<SubjectOutcome> semOutcomes = new ArrayList<>();
            List<StudentSubjectSummaryDto> subjectSummaries = new ArrayList<>();

            for (SubjectOffering offering : classOfferings) {
                Subject subject = subjectMap.get(offering.getSubjectId());
                List<Exam> exams = examsByOffering.getOrDefault(offering.getId(), List.of());
                List<ComponentScore> scores = new ArrayList<>();
                List<StudentExamScoreDto> examScoreDtos = new ArrayList<>();

                for (Exam exam : exams) {
                    MarkRecord mr = studentMarksByExam.get(exam.getId());
                    if (mr != null) {
                        scores.add(new ComponentScore(
                                mr.getMarksObtained(), exam.getMaxMarks(), exam.getWeightagePercent(), mr.isAbsent()));
                    }
                    examScoreDtos.add(new StudentExamScoreDto(
                            exam.getId(),
                            exam.getName(),
                            exam.getExamType(),
                            exam.getMaxMarks(),
                            exam.getWeightagePercent(),
                            exam.getVerificationStatus(),
                            mr == null ? null : mr.getMarksObtained(),
                            mr != null && mr.isAbsent(),
                            mr == null ? null : mr.getRemarks()));
                }

                SubjectOutcome outcome = GradingCalculator.evaluateSubject(
                        offering.getCredits(), scores, policy);
                semOutcomes.add(outcome);
                cumulativeOutcomes.add(outcome);

                subjectSummaries.add(new StudentSubjectSummaryDto(
                        offering.getId(),
                        subject == null ? "—" : subject.getCode(),
                        subject == null ? "(unknown)" : subject.getName(),
                        offering.getCredits(),
                        outcome.percentage(),
                        outcome.letterGrade(),
                        outcome.gradePoint(),
                        outcome.passed(),
                        outcome.evaluated(),
                        examScoreDtos));
            }

            GpaSummary semSummary = GradingCalculator.summarizeSubjects(semOutcomes, policy);
            semesterDtos.add(new StudentSemesterAcademicsDto(
                    enrollment.getClassSectionId(),
                    cls == null ? "(unknown class)" : cls.name(),
                    cls == null ? null : cls.academicYearName(),
                    cls == null ? null : cls.semesterNumber(),
                    enrollment.getEndedAt() == null,
                    semSummary.gpa(),
                    semSummary.totalCredits(),
                    semSummary.earnedCredits(),
                    semSummary.backlogCount(),
                    subjectSummaries));
        }

        GpaSummary cumulative = GradingCalculator.summarizeSubjects(cumulativeOutcomes, policy);
        List<BacklogDto> backlogs = loadBacklogDtos(student.getId(), classMap, allOfferings, subjectMap);

        return new StudentAcademicsResponse(
                student.getId(),
                student.getFullName(),
                student.getAdmissionNumber(),
                cumulative.gpa(),
                cumulative.totalCredits(),
                cumulative.earnedCredits(),
                (int) backlogs.stream().filter(b -> b.status() == BacklogStatus.OPEN).count(),
                policy.creditWeighted(),
                semesterDtos,
                backlogs);
    }

    private List<BacklogDto> loadBacklogDtos(
            UUID studentId,
            Map<UUID, ClassSectionDto> classMap,
            List<SubjectOffering> allOfferings,
            Map<UUID, Subject> subjectMap) {
        Map<UUID, SubjectOffering> offeringMap = allOfferings.stream()
                .collect(Collectors.toMap(SubjectOffering::getId, Function.identity()));
        return backlogRepository.findByStudentIdOrderByRecordedAtDesc(studentId).stream().map(b -> {
            ClassSectionDto cls = classMap.get(b.getClassSectionId());
            SubjectOffering off = offeringMap.get(b.getSubjectOfferingId());
            Subject sub = off == null ? null : subjectMap.get(off.getSubjectId());
            return new BacklogDto(
                    b.getId(),
                    b.getClassSectionId(),
                    cls == null ? "(unknown)" : cls.name(),
                    b.getSubjectOfferingId(),
                    sub == null ? "—" : sub.getCode(),
                    sub == null ? "(unknown)" : sub.getName(),
                    b.getStatus(),
                    b.getRemarks(),
                    b.getRecordedAt(),
                    b.getClearedAt());
        }).toList();
    }

    private List<ComponentScore> buildScoresForStudent(
            UUID studentId, List<Exam> exams, Map<UUID, List<MarkRecord>> marksByExam) {
        List<ComponentScore> scores = new ArrayList<>();
        for (Exam exam : exams) {
            for (MarkRecord mr : marksByExam.getOrDefault(exam.getId(), List.of())) {
                if (studentId.equals(mr.getStudentId())) {
                    scores.add(new ComponentScore(
                            mr.getMarksObtained(), exam.getMaxMarks(), exam.getWeightagePercent(), mr.isAbsent()));
                }
            }
        }
        return scores;
    }

    private ExamMarksSheetResponse buildExamMarksSheet(Exam exam, SubjectOffering offering, boolean canEdit) {
        ClassSectionDto classInfo = describeRequiredClass(offering.getClassSectionId());
        Subject subject = subjectRepository.findById(offering.getSubjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found"));

        List<StudentEnrollment> enrollments = activeRoster(offering.getClassSectionId());
        Map<UUID, Student> students = studentRepository.findAllById(
                        enrollments.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, MarkRecord> marksByStudent = markRecordRepository.findByExamId(exam.getId())
                .stream().collect(Collectors.toMap(MarkRecord::getStudentId, Function.identity()));

        List<ExamMarkRowDto> rows = new ArrayList<>();
        for (StudentEnrollment enrollment : enrollments) {
            Student student = students.get(enrollment.getStudentId());
            if (student == null || !student.isActive()) {
                continue;
            }
            MarkRecord mr = marksByStudent.get(student.getId());
            rows.add(new ExamMarkRowDto(
                    student.getId(),
                    student.getAdmissionNumber(),
                    enrollment.getRollNumber(),
                    student.getFullName(),
                    mr == null ? null : mr.getMarksObtained(),
                    mr != null && mr.isAbsent(),
                    mr == null ? null : mr.getRemarks(),
                    mr == null ? null : mr.getUpdatedAt()));
        }

        SubjectOfferingDto offeringDto = new SubjectOfferingDto(
                offering.getId(),
                offering.getClassSectionId(),
                subject.getId(),
                subject.getCode(),
                subject.getName(),
                offering.getCredits(),
                List.of());
        ExamDto examDto = toExamDto(exam, marksByStudent.size(), rows.size());

        return new ExamMarksSheetResponse(examDto, offeringDto, classInfo.name(), canEdit, rows);
    }

    private List<SubjectOfferingDto> buildOfferingsForClass(UUID classSectionId) {
        List<SubjectOffering> offerings = offeringRepository.findByClassSectionIdOrderByCreatedAtAsc(classSectionId);
        if (offerings.isEmpty()) {
            return List.of();
        }
        Map<UUID, Subject> subjects = subjectRepository.findAllById(
                        offerings.stream().map(SubjectOffering::getSubjectId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Subject::getId, Function.identity()));
        List<Exam> exams = examRepository.findBySubjectOfferingIdInOrderByCreatedAtAsc(
                offerings.stream().map(SubjectOffering::getId).toList());
        Map<UUID, Long> markedCountByExam = exams.isEmpty()
                ? Map.of()
                : markRecordRepository.findByExamIdIn(exams.stream().map(Exam::getId).toList())
                        .stream().collect(Collectors.groupingBy(MarkRecord::getExamId, Collectors.counting()));
        int rosterCount = activeRoster(classSectionId).size();

        Map<UUID, List<Exam>> examsByOffering = exams.stream()
                .collect(Collectors.groupingBy(Exam::getSubjectOfferingId));

        return offerings.stream().map(off -> {
            Subject sub = subjects.get(off.getSubjectId());
            List<ExamDto> examDtos = examsByOffering.getOrDefault(off.getId(), List.of()).stream()
                    .map(e -> toExamDto(
                            e, markedCountByExam.getOrDefault(e.getId(), 0L).intValue(), rosterCount))
                    .toList();
            return new SubjectOfferingDto(
                    off.getId(),
                    off.getClassSectionId(),
                    off.getSubjectId(),
                    sub == null ? "—" : sub.getCode(),
                    sub == null ? "(unknown)" : sub.getName(),
                    off.getCredits(),
                    examDtos);
        }).toList();
    }

    private List<MarkAuditDto> loadExamAuditDtos(UUID examId, UUID classSectionId) {
        List<MarkAudit> audits = markAuditRepository.findByExamIdOrderByChangedAtDesc(examId);
        if (audits.isEmpty()) {
            return List.of();
        }
        Map<UUID, Student> students = studentRepository.findAllById(
                        audits.stream().map(MarkAudit::getStudentId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, String> rollByStudent = new HashMap<>();
        for (StudentEnrollment e : activeRoster(classSectionId)) {
            rollByStudent.putIfAbsent(e.getStudentId(), e.getRollNumber());
        }
        return audits.stream().map(a -> {
            Student s = students.get(a.getStudentId());
            return new MarkAuditDto(
                    a.getId(),
                    a.getStudentId(),
                    rollByStudent.getOrDefault(a.getStudentId(), "—"),
                    s == null ? "(unknown)" : s.getFullName(),
                    a.getPreviousMarks(),
                    a.getPreviousAbsent(),
                    a.getNewMarks(),
                    a.isNewAbsent(),
                    a.getActorUsername(),
                    a.getReason(),
                    a.getChangedAt());
        }).toList();
    }

    private List<SubjectDto> listActiveMasterSubjects() {
        Map<UUID, Department> depts = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        return subjectRepository.findAllByOrderByCodeAsc().stream()
                .filter(Subject::isActive)
                .map(s -> new SubjectDto(
                        s.getId(),
                        s.getCode(),
                        s.getName(),
                        s.getDepartmentId(),
                        s.getDepartmentId() == null || !depts.containsKey(s.getDepartmentId())
                                ? null
                                : depts.get(s.getDepartmentId()).getName(),
                        s.getCredits(),
                        s.isActive(),
                        s.getCreatedAt()))
                .toList();
    }

    static boolean isEditable(Exam exam) {
        return exam.getVerificationStatus() == ExamVerificationStatus.DRAFT
                || exam.getVerificationStatus() == ExamVerificationStatus.RETURNED;
    }

    private ExamDto toExamDto(Exam exam, int markedCount, int studentCount) {
        return new ExamDto(
                exam.getId(),
                exam.getSubjectOfferingId(),
                exam.getName(),
                exam.getExamType(),
                exam.getMaxMarks(),
                exam.getWeightagePercent(),
                exam.getExamDate(),
                exam.getVerificationStatus(),
                exam.getSubmittedAt(),
                exam.getVerifiedByUsername(),
                exam.getVerifiedAt(),
                exam.getVerificationRemarks(),
                markedCount,
                studentCount);
    }

    List<StudentEnrollment> activeRoster(UUID classSectionId) {
        return enrollmentRepository.findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSectionId);
    }

    SubjectOffering findOffering(UUID offeringId) {
        return offeringRepository.findById(offeringId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject offering not found"));
    }

    Exam findExam(UUID examId) {
        return examRepository.findById(examId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exam not found"));
    }

    private ClassSection findActiveClass(UUID classSectionId) {
        return classSectionRepository.findById(classSectionId)
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Your assigned class is inactive"));
    }

    private ClassSectionDto describeRequiredClass(UUID classSectionId) {
        ClassSectionDto dto = classSectionService.describeClasses(List.of(classSectionId)).get(classSectionId);
        if (dto == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
        }
        return dto;
    }

    private Student findStudent(UUID studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
