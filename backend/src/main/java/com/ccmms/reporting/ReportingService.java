package com.ccmms.reporting;

import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import com.ccmms.academics.AcademicsService;
import com.ccmms.academics.BacklogRecord;
import com.ccmms.academics.BacklogRecordRepository;
import com.ccmms.academics.BacklogStatus;
import com.ccmms.academics.SubjectOffering;
import com.ccmms.academics.SubjectOfferingRepository;
import com.ccmms.attendance.AttendanceCalculator;
import com.ccmms.attendance.AttendanceCalculator.AttendanceStats;
import com.ccmms.attendance.AttendancePolicyService;
import com.ccmms.attendance.AttendanceRecord;
import com.ccmms.attendance.AttendanceRecordRepository;
import com.ccmms.attendance.AttendanceStatus;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.development.DevelopmentRecord;
import com.ccmms.development.DevelopmentRecordRepository;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.Subject;
import com.ccmms.institution.SubjectRepository;
import com.ccmms.mentoring.MentoringSession;
import com.ccmms.mentoring.MentoringSessionRepository;
import com.ccmms.mentoring.MentoringStatus;
import com.ccmms.reporting.ReportingDtos.DevelopmentSummaryRow;
import com.ccmms.reporting.ReportingDtos.EnrollmentSummaryRow;
import com.ccmms.reporting.ReportingDtos.MentoringSummaryRow;
import com.ccmms.reporting.ReportingDtos.StudentSummaryReportDto;
import com.ccmms.reporting.ReportingDtos.SummaryMetric;
import com.ccmms.reporting.ReportingDtos.TabularReportDto;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Generates role-scoped reports strictly from live database records and omits
 * restricted personal/guardian contact, address, DOB, and private mentoring
 * internalNotes by default (SECURITY_AND_PRIVACY.md section 2).
 */
@Service
public class ReportingService {

    private final AccessScopeService accessScopeService;
    private final ClassSectionService classSectionService;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AttendancePolicyService attendancePolicyService;
    private final AcademicsService academicsService;
    private final BacklogRecordRepository backlogRepository;
    private final SubjectOfferingRepository offeringRepository;
    private final SubjectRepository subjectRepository;
    private final MentoringSessionRepository mentoringRepository;
    private final DevelopmentRecordRepository developmentRepository;

    public ReportingService(
            AccessScopeService accessScopeService,
            ClassSectionService classSectionService,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            AttendancePolicyService attendancePolicyService,
            AcademicsService academicsService,
            BacklogRecordRepository backlogRepository,
            SubjectOfferingRepository offeringRepository,
            SubjectRepository subjectRepository,
            MentoringSessionRepository mentoringRepository,
            DevelopmentRecordRepository developmentRepository) {
        this.accessScopeService = accessScopeService;
        this.classSectionService = classSectionService;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.attendancePolicyService = attendancePolicyService;
        this.academicsService = academicsService;
        this.backlogRepository = backlogRepository;
        this.offeringRepository = offeringRepository;
        this.subjectRepository = subjectRepository;
        this.mentoringRepository = mentoringRepository;
        this.developmentRepository = developmentRepository;
    }

    @Transactional(readOnly = true)
    public TabularReportDto getAdminCohortReport(
            ReportType type, UUID departmentId, UUID classSectionId) {
        accessScopeService.requireAdmin();
        List<ClassSectionDto> allClasses = classSectionService.listClasses();
        List<ClassSectionDto> scopedClasses = allClasses.stream()
                .filter(c -> departmentId == null || departmentId.equals(c.departmentId()))
                .filter(c -> classSectionId == null || classSectionId.equals(c.id()))
                .toList();
        if (classSectionId != null && scopedClasses.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found in selected scope");
        }
        String scopeLabel = classSectionId != null && !scopedClasses.isEmpty()
                ? "Institution · " + scopedClasses.get(0).name()
                : departmentId != null
                        ? "Institution · Filtered Department"
                        : "Institution-wide";
        return buildCohortReport(type, scopedClasses, scopeLabel);
    }

    @Transactional(readOnly = true)
    public TabularReportDto getHodCohortReport(ReportType type, UUID classSectionId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        List<ClassSectionDto> deptClasses = classSectionService.listClassesForDepartment(hod.getDepartmentId());
        if (classSectionId != null) {
            boolean inDept = deptClasses.stream().anyMatch(c -> classSectionId.equals(c.id()));
            if (!inDept) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
            deptClasses = deptClasses.stream().filter(c -> classSectionId.equals(c.id())).toList();
        }
        String deptName = deptClasses.isEmpty() ? "Assigned Department" : deptClasses.get(0).departmentName();
        String scopeLabel = classSectionId != null && !deptClasses.isEmpty()
                ? deptName + " · " + deptClasses.get(0).name()
                : deptName + " (Department)";
        return buildCohortReport(type, deptClasses, scopeLabel);
    }

    @Transactional(readOnly = true)
    public TabularReportDto getMentorCohortReport(ReportType type) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSectionDto cls = classSectionService
                .describeClasses(List.of(assignment.getClassSectionId()))
                .get(assignment.getClassSectionId());
        if (cls == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned class not found");
        }
        return buildCohortReport(type, List.of(cls), cls.name() + " (Assigned Class)");
    }

    @Transactional(readOnly = true)
    public StudentSummaryReportDto getAdminStudentSummary(UUID studentId) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        return buildStudentSummary(student, false);
    }

    @Transactional(readOnly = true)
    public StudentSummaryReportDto getHodStudentSummary(UUID studentId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        StudentEnrollment active = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (active == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassSectionDto cls = classSectionService
                .describeClasses(List.of(active.getClassSectionId()))
                .get(active.getClassSectionId());
        if (cls == null || !hod.getDepartmentId().equals(cls.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildStudentSummary(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public StudentSummaryReportDto getMentorStudentSummary(UUID studentId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        StudentEnrollment active = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (active == null || !active.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildStudentSummary(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public StudentSummaryReportDto getStudentSelfSummary() {
        AppUser actor = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return buildStudentSummary(student, true);
    }

    private TabularReportDto buildCohortReport(
            ReportType type, List<ClassSectionDto> classes, String scopeLabel) {
        Instant now = Instant.now();
        if (classes.isEmpty()) {
            return new TabularReportDto(
                    type,
                    reportTitle(type),
                    scopeLabel,
                    now,
                    List.of("No classes in the selected scope."),
                    List.of(new SummaryMetric("Classes", "0"), new SummaryMetric("Records", "0")),
                    List.of("Message"),
                    List.of());
        }

        List<UUID> classIds = classes.stream().map(ClassSectionDto::id).toList();
        Map<UUID, ClassSectionDto> classMap = classes.stream()
                .collect(Collectors.toMap(ClassSectionDto::id, Function.identity()));
        List<StudentEnrollment> enrollments =
                enrollmentRepository.findByClassSectionIdInAndEndedAtIsNullOrderByRollNumberAsc(classIds);
        Map<UUID, Student> students = enrollments.isEmpty()
                ? Map.of()
                : studentRepository.findAllById(
                                enrollments.stream().map(StudentEnrollment::getStudentId).collect(Collectors.toSet()))
                        .stream().collect(Collectors.toMap(Student::getId, Function.identity()));

        List<StudentEnrollment> activeRoster = enrollments.stream()
                .filter(e -> {
                    Student s = students.get(e.getStudentId());
                    return s != null && s.isActive();
                })
                .sorted(Comparator
                        .comparing((StudentEnrollment e) -> classMap.get(e.getClassSectionId()).name())
                        .thenComparing(StudentEnrollment::getRollNumber, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return switch (type) {
            case ATTENDANCE -> buildAttendanceReport(scopeLabel, now, classMap, activeRoster, students);
            case ACADEMIC_PERFORMANCE -> buildAcademicsReport(scopeLabel, now, classMap, activeRoster, students);
            case BACKLOGS -> buildBacklogsReport(scopeLabel, now, classIds, classMap);
            case MENTORING_ACTIVITY -> buildMentoringReport(scopeLabel, now, classIds, classMap);
            case DEVELOPMENT -> buildDevelopmentReport(scopeLabel, now, classIds, classMap);
        };
    }

    private TabularReportDto buildAttendanceReport(
            String scopeLabel,
            Instant now,
            Map<UUID, ClassSectionDto> classMap,
            List<StudentEnrollment> roster,
            Map<UUID, Student> students) {
        List<UUID> classIds = List.copyOf(classMap.keySet());
        Map<UUID, BigDecimal> thresholdByClass = new HashMap<>();
        for (ClassSectionDto cls : classMap.values()) {
            thresholdByClass.put(cls.id(), attendancePolicyService.resolveThresholdForSemester(cls.semesterId()));
        }

        Map<StudentClassKey, List<AttendanceStatus>> statusesByStudentClass = new HashMap<>();
        for (AttendanceRecord r : attendanceRecordRepository.findByClassSectionIdIn(classIds)) {
            statusesByStudentClass
                    .computeIfAbsent(new StudentClassKey(r.getStudentId(), r.getClassSectionId()), k -> new ArrayList<>())
                    .add(r.getStatus());
        }

        List<List<String>> rows = new ArrayList<>();
        int belowThresholdCount = 0;
        BigDecimal pctSum = BigDecimal.ZERO;
        int pctCount = 0;

        for (StudentEnrollment e : roster) {
            Student s = students.get(e.getStudentId());
            ClassSectionDto cls = classMap.get(e.getClassSectionId());
            BigDecimal threshold = thresholdByClass.getOrDefault(cls.id(), AttendanceCalculator.DEFAULT_THRESHOLD);
            List<AttendanceStatus> statuses = statusesByStudentClass.getOrDefault(
                    new StudentClassKey(s.getId(), cls.id()), List.of());
            AttendanceStats stats = AttendanceCalculator.summarize(statuses, statuses.size(), threshold);

            String pctStr;
            String statusStr;
            if (stats.officialPercentage() == null) {
                pctStr = "Not marked";
                statusStr = "Not marked";
            } else {
                pctStr = stats.officialPercentage().toPlainString() + "%";
                statusStr = stats.belowThreshold() ? "Below " + threshold + "%" : "Meets " + threshold + "%";
                pctSum = pctSum.add(stats.officialPercentage());
                pctCount++;
                if (stats.belowThreshold()) {
                    belowThresholdCount++;
                }
            }

            rows.add(List.of(
                    cls.name(),
                    e.getRollNumber(),
                    s.getAdmissionNumber(),
                    s.getFullName(),
                    String.valueOf(stats.presentCount()),
                    String.valueOf(stats.absentCount()),
                    String.valueOf(stats.approvedLeaveCount()),
                    String.valueOf(stats.holidayCount()),
                    pctStr,
                    statusStr));
        }

        String avg = pctCount == 0
                ? "Not marked"
                : pctSum.divide(BigDecimal.valueOf(pctCount), 2, RoundingMode.HALF_UP) + "%";

        return new TabularReportDto(
                ReportType.ATTENDANCE,
                reportTitle(ReportType.ATTENDANCE),
                scopeLabel,
                now,
                List.of(
                        "Official % = Present / (Present + Absent). Approved Leave (L), Holiday (H), and Not Marked are excluded.",
                        "Restricted contact, address, DOB, and guardian fields are omitted."),
                List.of(
                        new SummaryMetric("Students", String.valueOf(roster.size())),
                        new SummaryMetric("Average Official %", avg),
                        new SummaryMetric("Below Threshold", String.valueOf(belowThresholdCount))),
                List.of("Class", "Roll No", "Admission No", "Student", "Present", "Absent", "Leave (L)", "Holiday (H)", "Official %", "Status"),
                rows);
    }

    private TabularReportDto buildAcademicsReport(
            String scopeLabel,
            Instant now,
            Map<UUID, ClassSectionDto> classMap,
            List<StudentEnrollment> roster,
            Map<UUID, Student> students) {
        List<List<String>> rows = new ArrayList<>();
        BigDecimal cgpaSum = BigDecimal.ZERO;
        int cgpaCount = 0;
        int totalOpenBacklogs = 0;

        for (StudentEnrollment e : roster) {
            Student s = students.get(e.getStudentId());
            ClassSectionDto cls = classMap.get(e.getClassSectionId());
            StudentAcademicsResponse acad = academicsService.computeStudentAcademicsUnchecked(s, true);
            var activeSem = acad.semesters().stream()
                    .filter(sem -> cls.id().equals(sem.classSectionId()))
                    .findFirst()
                    .orElse(null);

            if (acad.cgpa() != null) {
                cgpaSum = cgpaSum.add(acad.cgpa());
                cgpaCount++;
            }
            totalOpenBacklogs += acad.openBacklogCount();

            rows.add(List.of(
                    cls.name(),
                    e.getRollNumber(),
                    s.getAdmissionNumber(),
                    s.getFullName(),
                    activeSem == null || activeSem.sgpa() == null ? "Pending" : activeSem.sgpa().toPlainString(),
                    acad.cgpa() == null ? "Pending" : acad.cgpa().toPlainString(),
                    acad.earnedCredits() + " / " + acad.totalCredits(),
                    String.valueOf(acad.openBacklogCount())));
        }

        String avgCgpa = cgpaCount == 0
                ? "Pending"
                : cgpaSum.divide(BigDecimal.valueOf(cgpaCount), 2, RoundingMode.HALF_UP).toPlainString();

        return new TabularReportDto(
                ReportType.ACADEMIC_PERFORMANCE,
                reportTitle(ReportType.ACADEMIC_PERFORMANCE),
                scopeLabel,
                now,
                List.of("Calculated from HOD-verified exam marks using the Admin-configured grading policy (D-04, D-14)."),
                List.of(
                        new SummaryMetric("Students", String.valueOf(roster.size())),
                        new SummaryMetric("Average Verified CGPA", avgCgpa),
                        new SummaryMetric("Open Backlogs", String.valueOf(totalOpenBacklogs))),
                List.of("Class", "Roll No", "Admission No", "Student", "Current SGPA", "Verified CGPA", "Credits (Earned/Total)", "Open Backlogs"),
                rows);
    }

    private TabularReportDto buildBacklogsReport(
            String scopeLabel, Instant now, List<UUID> classIds, Map<UUID, ClassSectionDto> classMap) {
        List<BacklogRecord> backlogs = backlogRepository.findByClassSectionIdIn(classIds);
        Set<UUID> studentIds = backlogs.stream().map(BacklogRecord::getStudentId).collect(Collectors.toSet());
        Map<UUID, Student> students = studentIds.isEmpty()
                ? Map.of()
                : studentRepository.findAllById(studentIds).stream()
                        .collect(Collectors.toMap(Student::getId, Function.identity()));
        List<SubjectOffering> offerings = offeringRepository.findByClassSectionIdInOrderByCreatedAtAsc(classIds);
        Map<UUID, SubjectOffering> offeringMap = offerings.stream()
                .collect(Collectors.toMap(SubjectOffering::getId, Function.identity()));
        Map<UUID, Subject> subjectMap = offerings.isEmpty()
                ? Map.of()
                : subjectRepository.findAllById(
                                offerings.stream().map(SubjectOffering::getSubjectId).collect(Collectors.toSet()))
                        .stream().collect(Collectors.toMap(Subject::getId, Function.identity()));

        List<List<String>> rows = new ArrayList<>();
        long openCount = 0;
        long clearedCount = 0;
        for (BacklogRecord b : backlogs) {
            if (b.getStatus() == BacklogStatus.OPEN) openCount++;
            else clearedCount++;

            Student s = students.get(b.getStudentId());
            ClassSectionDto cls = classMap.get(b.getClassSectionId());
            SubjectOffering off = offeringMap.get(b.getSubjectOfferingId());
            Subject sub = off == null ? null : subjectMap.get(off.getSubjectId());

            rows.add(List.of(
                    cls == null ? "-" : cls.name(),
                    s == null ? "-" : s.getAdmissionNumber(),
                    s == null ? "-" : s.getFullName(),
                    sub == null ? "-" : sub.getCode(),
                    sub == null ? "-" : sub.getName(),
                    b.getStatus().name(),
                    b.getRemarks() == null ? "-" : b.getRemarks()));
        }

        return new TabularReportDto(
                ReportType.BACKLOGS,
                reportTitle(ReportType.BACKLOGS),
                scopeLabel,
                now,
                List.of("Reflects verified subject outcomes under configured pass thresholds and grading bands."),
                List.of(
                        new SummaryMetric("Total Records", String.valueOf(backlogs.size())),
                        new SummaryMetric("Open", String.valueOf(openCount)),
                        new SummaryMetric("Cleared", String.valueOf(clearedCount))),
                List.of("Class", "Admission No", "Student", "Subject Code", "Subject", "Status", "Remarks"),
                rows);
    }

    private TabularReportDto buildMentoringReport(
            String scopeLabel, Instant now, List<UUID> classIds, Map<UUID, ClassSectionDto> classMap) {
        List<MentoringSession> sessions =
                mentoringRepository.findByClassSectionIdInOrderBySessionDateDescCreatedAtDesc(classIds);
        Set<UUID> studentIds = sessions.stream().map(MentoringSession::getStudentId).collect(Collectors.toSet());
        Map<UUID, Student> students = studentIds.isEmpty()
                ? Map.of()
                : studentRepository.findAllById(studentIds).stream()
                        .collect(Collectors.toMap(Student::getId, Function.identity()));

        long openCount = sessions.stream().filter(s -> s.getStatus() != MentoringStatus.COMPLETED).count();
        long completedCount = sessions.size() - openCount;

        List<List<String>> rows = new ArrayList<>();
        for (MentoringSession s : sessions) {
            Student student = students.get(s.getStudentId());
            ClassSectionDto cls = classMap.get(s.getClassSectionId());
            // Security & Privacy: NEVER export private internalNotes in mentoring reports!
            rows.add(List.of(
                    s.getSessionDate().toString(),
                    cls == null ? "-" : cls.name(),
                    student == null ? "-" : student.getFullName(),
                    s.getMeetingType().name(),
                    s.getStatus().name(),
                    s.getFollowUpDate() == null ? "-" : s.getFollowUpDate().toString(),
                    s.getMentorUsername(),
                    s.getStudentActionPlan() == null ? "-" : s.getStudentActionPlan()));
        }

        return new TabularReportDto(
                ReportType.MENTORING_ACTIVITY,
                reportTitle(ReportType.MENTORING_ACTIVITY),
                scopeLabel,
                now,
                List.of("Private internal mentoring observations are excluded from default mentoring reports (FR-015, SECURITY_AND_PRIVACY.md)."),
                List.of(
                        new SummaryMetric("Sessions", String.valueOf(sessions.size())),
                        new SummaryMetric("Open / In Progress", String.valueOf(openCount)),
                        new SummaryMetric("Completed", String.valueOf(completedCount))),
                List.of("Date", "Class", "Student", "Type", "Status", "Follow-up", "Mentor", "Action Plan"),
                rows);
    }

    private TabularReportDto buildDevelopmentReport(
            String scopeLabel, Instant now, List<UUID> classIds, Map<UUID, ClassSectionDto> classMap) {
        List<DevelopmentRecord> records = developmentRepository.findByClassSectionIdInOrderByCreatedAtDesc(classIds);
        Set<UUID> studentIds = records.stream().map(DevelopmentRecord::getStudentId).collect(Collectors.toSet());
        Map<UUID, Student> students = studentIds.isEmpty()
                ? Map.of()
                : studentRepository.findAllById(studentIds).stream()
                        .collect(Collectors.toMap(Student::getId, Function.identity()));

        long publishedCount = records.stream().filter(DevelopmentRecord::isPublished).count();
        List<List<String>> rows = new ArrayList<>();
        for (DevelopmentRecord r : records) {
            Student s = students.get(r.getStudentId());
            ClassSectionDto cls = classMap.get(r.getClassSectionId());
            rows.add(List.of(
                    cls == null ? "-" : cls.name(),
                    s == null ? "-" : s.getAdmissionNumber(),
                    s == null ? "-" : s.getFullName(),
                    r.getCategory().name(),
                    r.getTitle(),
                    r.getOrganization() == null ? "-" : r.getOrganization(),
                    r.getOutcome() == null ? "-" : r.getOutcome(),
                    r.isPublished() ? "Published" : "Draft"));
        }

        return new TabularReportDto(
                ReportType.DEVELOPMENT,
                reportTitle(ReportType.DEVELOPMENT),
                scopeLabel,
                now,
                List.of("Summarizes recorded courses, certifications, internships, projects, and achievements."),
                List.of(
                        new SummaryMetric("Total Records", String.valueOf(records.size())),
                        new SummaryMetric("Published", String.valueOf(publishedCount))),
                List.of("Class", "Admission No", "Student", "Category", "Title", "Organization", "Outcome", "Visibility"),
                rows);
    }

    private StudentSummaryReportDto buildStudentSummary(Student student, boolean studentSelfScope) {
        List<StudentEnrollment> enrollments = enrollmentRepository.findByStudentIdOrderByStartedAtDesc(student.getId());
        Map<UUID, ClassSectionDto> classMap = enrollments.isEmpty()
                ? Map.of()
                : classSectionService.describeClasses(
                        enrollments.stream().map(StudentEnrollment::getClassSectionId).collect(Collectors.toSet()));

        StudentEnrollment activeEnrollment = enrollments.stream()
                .filter(e -> e.getEndedAt() == null)
                .findFirst()
                .orElse(enrollments.isEmpty() ? null : enrollments.get(0));
        ClassSectionDto activeCls = activeEnrollment == null ? null : classMap.get(activeEnrollment.getClassSectionId());

        List<EnrollmentSummaryRow> enrollmentRows = enrollments.stream().map(e -> {
            ClassSectionDto cls = classMap.get(e.getClassSectionId());
            return new EnrollmentSummaryRow(
                    cls == null ? "(unknown)" : cls.name(),
                    cls == null ? null : cls.academicYearName(),
                    cls == null ? null : cls.semesterNumber(),
                    e.getRollNumber(),
                    e.getEndedAt() == null);
        }).toList();

        AttendanceStats overallAttendance;
        if (activeEnrollment == null) {
            overallAttendance = AttendanceCalculator.summarize(List.of(), 0, AttendanceCalculator.DEFAULT_THRESHOLD);
        } else {
            List<AttendanceStatus> statuses = attendanceRecordRepository
                    .findByStudentIdAndClassSectionIdOrderByAttendanceDateAsc(
                            student.getId(), activeEnrollment.getClassSectionId())
                    .stream().map(AttendanceRecord::getStatus).toList();
            BigDecimal threshold = attendancePolicyService.resolveThresholdForSemester(
                    activeCls == null ? null : activeCls.semesterId());
            overallAttendance = AttendanceCalculator.summarize(statuses, statuses.size(), threshold);
        }

        StudentAcademicsResponse academics = academicsService.computeStudentAcademicsUnchecked(student, studentSelfScope);

        List<MentoringSession> rawMentoring = studentSelfScope
                ? mentoringRepository.findByStudentIdAndShareWithStudentTrueOrderBySessionDateDescCreatedAtDesc(student.getId())
                : mentoringRepository.findByStudentIdOrderBySessionDateDescCreatedAtDesc(student.getId());
        List<MentoringSummaryRow> mentoringRows = rawMentoring.stream()
                .map(m -> new MentoringSummaryRow(
                        m.getSessionDate(),
                        m.getMeetingType(),
                        m.getStatus(),
                        m.getFollowUpDate(),
                        m.getStudentActionPlan()))
                .toList();

        List<DevelopmentRecord> rawDev = studentSelfScope
                ? developmentRepository.findByStudentIdAndPublishedTrueOrderByCreatedAtDesc(student.getId())
                : developmentRepository.findByStudentIdOrderByCreatedAtDesc(student.getId());
        List<DevelopmentSummaryRow> devRows = rawDev.stream()
                .map(d -> new DevelopmentSummaryRow(
                        d.getCategory(),
                        d.getTitle(),
                        d.getOrganization(),
                        d.getOutcome(),
                        d.getStartDate(),
                        d.getEndDate(),
                        d.isPublished()))
                .toList();

        return new StudentSummaryReportDto(
                student.getId(),
                student.getFullName(),
                student.getAdmissionNumber(),
                activeCls == null ? "Not enrolled" : activeCls.name(),
                activeEnrollment == null ? "-" : activeEnrollment.getRollNumber(),
                Instant.now(),
                enrollmentRows,
                overallAttendance,
                academics,
                mentoringRows,
                devRows);
    }

    private Student findStudent(UUID studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private static String reportTitle(ReportType type) {
        return switch (type) {
            case ATTENDANCE -> "Attendance Summary Report";
            case ACADEMIC_PERFORMANCE -> "Academic Performance Report";
            case BACKLOGS -> "Subject Backlog Report";
            case MENTORING_ACTIVITY -> "Mentoring Activity Report";
            case DEVELOPMENT -> "Student Development Portfolio Report";
        };
    }

    private record StudentClassKey(UUID studentId, UUID classSectionId) {
    }
}
