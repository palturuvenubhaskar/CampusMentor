package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceCalculator.AttendanceStats;
import com.ccmms.attendance.AttendanceDtos.AttendanceAuditDto;
import com.ccmms.attendance.AttendanceDtos.AttendanceCellUpdate;
import com.ccmms.attendance.AttendanceDtos.BulkAttendanceRequest;
import com.ccmms.attendance.AttendanceDtos.BulkDayActionType;
import com.ccmms.attendance.AttendanceDtos.DailyAttendanceEntryDto;
import com.ccmms.attendance.AttendanceDtos.LowAttendanceStudentDto;
import com.ccmms.attendance.AttendanceDtos.MentorDashboardResponse;
import com.ccmms.attendance.AttendanceDtos.MonthlyAttendanceBreakdownDto;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterResponse;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterRowDto;
import com.ccmms.attendance.AttendanceDtos.SaveAttendanceRequest;
import com.ccmms.attendance.AttendanceDtos.StudentAttendanceResponse;
import com.ccmms.attendance.AttendanceDtos.StudentEnrollmentOptionDto;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.leave.LeaveRequestRepository;
import com.ccmms.leave.LeaveStatus;
import com.ccmms.mentoring.MentoringSessionRepository;
import com.ccmms.mentoring.MentoringStatus;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AttendanceService {

    private final AttendanceRecordRepository recordRepository;
    private final AttendanceAuditRepository auditRepository;
    private final AttendancePolicyService policyService;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final ClassSectionService classSectionService;
    private final AccessScopeService accessScopeService;
    private final LeaveRequestRepository leaveRequestRepository;
    private final MentoringSessionRepository mentoringSessionRepository;

    public AttendanceService(
            AttendanceRecordRepository recordRepository,
            AttendanceAuditRepository auditRepository,
            AttendancePolicyService policyService,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            ClassSectionRepository classSectionRepository,
            ClassSectionService classSectionService,
            AccessScopeService accessScopeService,
            LeaveRequestRepository leaveRequestRepository,
            MentoringSessionRepository mentoringSessionRepository) {
        this.recordRepository = recordRepository;
        this.auditRepository = auditRepository;
        this.policyService = policyService;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.classSectionService = classSectionService;
        this.accessScopeService = accessScopeService;
        this.leaveRequestRepository = leaveRequestRepository;
        this.mentoringSessionRepository = mentoringSessionRepository;
    }

    @Transactional(readOnly = true)
    public MonthlyRegisterResponse getMentorMonthlyRegister(int year, int month) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSectionDto classInfo = describeRequiredClass(assignment.getClassSectionId());
        return buildMonthlyRegister(classInfo, year, month, classInfo.active());
    }

    @Transactional(readOnly = true)
    public MonthlyRegisterResponse getHodClassRegister(UUID classSectionId, int year, int month) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        ClassSectionDto classInfo = describeRequiredClass(classSectionId);
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildMonthlyRegister(classInfo, year, month, false);
    }

    @Transactional(readOnly = true)
    public MonthlyRegisterResponse getAdminClassRegister(UUID classSectionId, int year, int month) {
        accessScopeService.requireAdmin();
        ClassSectionDto classInfo = describeRequiredClass(classSectionId);
        return buildMonthlyRegister(classInfo, year, month, false);
    }

    @Transactional
    public MonthlyRegisterResponse saveMentorEntries(SaveAttendanceRequest request) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSection classSection = findActiveClass(assignment.getClassSectionId());

        List<StudentEnrollment> activeEnrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSection.getId());
        Set<UUID> enrolledStudentIds = activeEnrollments.stream()
                .map(StudentEnrollment::getStudentId)
                .collect(Collectors.toSet());

        Set<CellKey> seenCells = new HashSet<>();
        LocalDate minDate = null;
        LocalDate maxDate = null;
        for (AttendanceCellUpdate entry : request.entries()) {
            if (!enrolledStudentIds.contains(entry.studentId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
            if (entry.status() == AttendanceStatus.L) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Approved Leave (L) cannot be assigned directly from the register");
            }
            CellKey key = new CellKey(entry.studentId(), entry.date());
            if (!seenCells.add(key)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate attendance update in batch for " + entry.date());
            }
            if (minDate == null || entry.date().isBefore(minDate)) {
                minDate = entry.date();
            }
            if (maxDate == null || entry.date().isAfter(maxDate)) {
                maxDate = entry.date();
            }
        }

        Map<CellKey, AttendanceRecord> existingMap = new HashMap<>();
        if (minDate != null) {
            for (AttendanceRecord record : recordRepository.findByClassSectionIdAndAttendanceDateBetween(
                    classSection.getId(), minDate, maxDate)) {
                existingMap.put(new CellKey(record.getStudentId(), record.getAttendanceDate()), record);
            }
        }

        String defaultReason = blankToNull(request.defaultReason());
        for (AttendanceCellUpdate entry : request.entries()) {
            CellKey key = new CellKey(entry.studentId(), entry.date());
            AttendanceRecord existing = existingMap.get(key);
            AttendanceStatus previous = existing == null ? null : existing.getStatus();
            AttendanceStatus next = entry.status();

            if (Objects.equals(previous, next)) {
                continue;
            }
            String reason = blankToNull(entry.reason());
            if (reason == null) {
                reason = defaultReason;
            }
            if (previous == AttendanceStatus.L && reason == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Changing an Approved Leave (L) record on " + entry.date() + " requires a reason");
            }

            applyCellChange(
                    classSection.getId(), entry.studentId(), entry.date(),
                    existing, next, actor, reason, existingMap);
        }

        YearMonth targetMonth = YearMonth.from(request.entries().get(0).date());
        ClassSectionDto classInfo = describeRequiredClass(classSection.getId());
        return buildMonthlyRegister(classInfo, targetMonth.getYear(), targetMonth.getMonthValue(), true);
    }

    @Transactional
    public MonthlyRegisterResponse bulkMentorDay(BulkAttendanceRequest request) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSection classSection = findActiveClass(assignment.getClassSectionId());

        List<StudentEnrollment> activeEnrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSection.getId());
        if (activeEnrollments.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No students are enrolled in this class");
        }

        Map<UUID, Student> studentMap = studentRepository.findAllById(
                        activeEnrollments.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));

        Map<UUID, AttendanceRecord> existingByStudent = recordRepository
                .findByClassSectionIdAndAttendanceDate(classSection.getId(), request.date())
                .stream()
                .collect(Collectors.toMap(AttendanceRecord::getStudentId, Function.identity()));

        String reason = blankToNull(request.reason());
        if (request.action() == BulkDayActionType.CLEAR_DAY && reason == null) {
            boolean hasNonLeave = existingByStudent.values().stream()
                    .anyMatch(record -> record.getStatus() != AttendanceStatus.L);
            if (hasNonLeave) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Provide a reason when clearing marked attendance for a day");
            }
        }
        String effectiveReason = reason != null ? reason : defaultBulkReason(request.action());

        for (StudentEnrollment enrollment : activeEnrollments) {
            Student student = studentMap.get(enrollment.getStudentId());
            if (student == null || !student.isActive()) {
                continue;
            }
            AttendanceRecord existing = existingByStudent.get(student.getId());
            AttendanceStatus previous = existing == null ? null : existing.getStatus();

            // Never overwrite Approved Leave (L) in bulk actions.
            if (previous == AttendanceStatus.L) {
                continue;
            }

            AttendanceStatus target = switch (request.action()) {
                case MARK_UNMARKED_PRESENT -> previous == null ? AttendanceStatus.P : previous;
                case MARK_ALL_PRESENT -> AttendanceStatus.P;
                case MARK_DAY_HOLIDAY -> AttendanceStatus.H;
                case CLEAR_DAY -> null;
            };

            if (Objects.equals(previous, target)) {
                continue;
            }

            if (target == null) {
                if (existing != null) {
                    recordRepository.delete(existing);
                }
            } else if (existing == null) {
                recordRepository.save(new AttendanceRecord(
                        student.getId(), classSection.getId(), request.date(), target, actor.getId()));
            } else {
                existing.changeStatus(target, actor.getId());
                recordRepository.save(existing);
            }

            auditRepository.save(new AttendanceAudit(
                    student.getId(),
                    classSection.getId(),
                    request.date(),
                    actor.getId(),
                    actor.getUsername(),
                    previous,
                    target,
                    effectiveReason));
        }

        ClassSectionDto classInfo = describeRequiredClass(classSection.getId());
        return buildMonthlyRegister(
                classInfo, request.date().getYear(), request.date().getMonthValue(), true);
    }

    @Transactional(readOnly = true)
    public List<AttendanceAuditDto> getMentorMonthlyAudit(int year, int month) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        return getClassMonthlyAudit(assignment.getClassSectionId(), year, month);
    }

    @Transactional(readOnly = true)
    public List<AttendanceAuditDto> getHodClassMonthlyAudit(UUID classSectionId, int year, int month) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        ClassSectionDto classInfo = describeRequiredClass(classSectionId);
        if (!hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return getClassMonthlyAudit(classSectionId, year, month);
    }

    @Transactional(readOnly = true)
    public MentorDashboardResponse getMentorDashboard() {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSectionDto classInfo = describeRequiredClass(assignment.getClassSectionId());
        BigDecimal threshold = policyService.resolveThresholdForSemester(classInfo.semesterId());

        List<StudentEnrollment> enrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classInfo.id());
        Map<UUID, Student> students = studentRepository.findAllById(
                        enrollments.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));

        List<StudentEnrollment> activeRoster = enrollments.stream()
                .filter(e -> {
                    Student s = students.get(e.getStudentId());
                    return s != null && s.isActive();
                })
                .toList();

        LocalDate today = LocalDate.now();
        List<AttendanceRecord> allRecords = recordRepository.findByClassSectionId(classInfo.id());
        Map<UUID, List<AttendanceStatus>> statusesByStudent = new HashMap<>();
        Map<UUID, AttendanceStatus> todayStatusByStudent = new HashMap<>();
        for (AttendanceRecord record : allRecords) {
            statusesByStudent
                    .computeIfAbsent(record.getStudentId(), k -> new ArrayList<>())
                    .add(record.getStatus());
            if (today.equals(record.getAttendanceDate())) {
                todayStatusByStudent.put(record.getStudentId(), record.getStatus());
            }
        }

        int todayPresent = 0;
        int todayAbsent = 0;
        int todayLeave = 0;
        int todayHoliday = 0;
        int todayNotMarked = 0;

        BigDecimal percentageSum = BigDecimal.ZERO;
        int percentageCount = 0;
        List<LowAttendanceStudentDto> lowStudents = new ArrayList<>();

        for (StudentEnrollment enrollment : activeRoster) {
            Student student = students.get(enrollment.getStudentId());
            AttendanceStatus todayStatus = todayStatusByStudent.get(student.getId());
            if (todayStatus == null) {
                todayNotMarked++;
            } else {
                switch (todayStatus) {
                    case P -> todayPresent++;
                    case A -> todayAbsent++;
                    case L -> todayLeave++;
                    case H -> todayHoliday++;
                }
            }

            List<AttendanceStatus> studentStatuses = statusesByStudent.getOrDefault(student.getId(), List.of());
            AttendanceStats stats = AttendanceCalculator.summarize(
                    studentStatuses, studentStatuses.size(), threshold);
            if (stats.officialPercentage() != null) {
                percentageSum = percentageSum.add(stats.officialPercentage());
                percentageCount++;
                if (stats.belowThreshold()) {
                    lowStudents.add(new LowAttendanceStudentDto(
                            student.getId(),
                            student.getAdmissionNumber(),
                            enrollment.getRollNumber(),
                            student.getFullName(),
                            stats.presentCount(),
                            stats.absentCount(),
                            stats.approvedLeaveCount(),
                            stats.officialPercentage()));
                }
            }
        }

        lowStudents.sort(Comparator
                .comparing(LowAttendanceStudentDto::officialPercentage)
                .thenComparing(LowAttendanceStudentDto::rollNumber, String.CASE_INSENSITIVE_ORDER));

        BigDecimal averagePercent = percentageCount == 0
                ? null
                : percentageSum.divide(BigDecimal.valueOf(percentageCount), 2, RoundingMode.HALF_UP);

        int todayMarked = activeRoster.size() - todayNotMarked;
        int pendingLeaveCount = Math.toIntExact(
                leaveRequestRepository.countByClassSectionIdAndStatus(classInfo.id(), LeaveStatus.PENDING));
        int upcomingFollowUpCount = Math.toIntExact(
                mentoringSessionRepository.countByClassSectionIdAndStatusNotAndFollowUpDateIsNotNull(
                        classInfo.id(), MentoringStatus.COMPLETED));

        return new MentorDashboardResponse(
                classInfo,
                activeRoster.size(),
                today,
                todayMarked,
                todayPresent,
                todayAbsent,
                todayLeave,
                todayHoliday,
                todayNotMarked,
                averagePercent,
                threshold,
                pendingLeaveCount,
                upcomingFollowUpCount,
                lowStudents);
    }

    @Transactional(readOnly = true)
    public StudentAttendanceResponse getMentorStudentAttendance(UUID studentId, Integer year, Integer month) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null || !activeEnrollment.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildStudentAttendance(findStudent(studentId), activeEnrollment, List.of(activeEnrollment), year, month);
    }

    @Transactional(readOnly = true)
    public StudentAttendanceResponse getHodStudentAttendance(UUID studentId, Integer year, Integer month) {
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
        List<StudentEnrollment> allEnrollments =
                enrollmentRepository.findByStudentIdOrderByStartedAtDesc(studentId);
        return buildStudentAttendance(findStudent(studentId), activeEnrollment, allEnrollments, year, month);
    }

    @Transactional(readOnly = true)
    public StudentAttendanceResponse getAdminStudentAttendance(
            UUID studentId, UUID classSectionId, Integer year, Integer month) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        List<StudentEnrollment> enrollments = enrollmentRepository.findByStudentIdOrderByStartedAtDesc(studentId);
        if (enrollments.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No class enrollments found for this student");
        }
        StudentEnrollment selected = resolveEnrollmentChoice(enrollments, classSectionId, true);
        return buildStudentAttendance(student, selected, enrollments, year, month);
    }

    @Transactional(readOnly = true)
    public StudentAttendanceResponse getStudentSelfAttendance(UUID classSectionId, Integer year, Integer month) {
        AppUser user = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        List<StudentEnrollment> enrollments = enrollmentRepository.findByStudentIdOrderByStartedAtDesc(student.getId());
        if (enrollments.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No class enrollments found");
        }
        StudentEnrollment selected = resolveEnrollmentChoice(enrollments, classSectionId, false);
        return buildStudentAttendance(student, selected, enrollments, year, month);
    }

    private StudentEnrollment resolveEnrollmentChoice(
            List<StudentEnrollment> enrollments, UUID requestedClassSectionId, boolean isAdmin) {
        if (requestedClassSectionId == null) {
            return enrollments.stream()
                    .filter(e -> e.getEndedAt() == null)
                    .findFirst()
                    .orElse(enrollments.get(0));
        }
        return enrollments.stream()
                .filter(e -> requestedClassSectionId.equals(e.getClassSectionId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        isAdmin ? HttpStatus.NOT_FOUND : HttpStatus.FORBIDDEN,
                        isAdmin ? "Student has no enrollment in the requested class" : "Access denied"));
    }

    private StudentAttendanceResponse buildStudentAttendance(
            Student student,
            StudentEnrollment selectedEnrollment,
            List<StudentEnrollment> availableEnrollments,
            Integer yearParam,
            Integer monthParam) {
        YearMonth ym = resolveYearMonth(yearParam, monthParam);
        ClassSectionDto classInfo = describeRequiredClass(selectedEnrollment.getClassSectionId());
        BigDecimal threshold = policyService.resolveThresholdForSemester(classInfo.semesterId());

        List<AttendanceRecord> allClassRecords = recordRepository
                .findByStudentIdAndClassSectionIdOrderByAttendanceDateAsc(
                        student.getId(), selectedEnrollment.getClassSectionId());

        List<AttendanceStatus> allStatuses = allClassRecords.stream()
                .map(AttendanceRecord::getStatus)
                .toList();
        AttendanceStats overallStats = AttendanceCalculator.summarize(
                allStatuses, allStatuses.size(), threshold);

        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();
        List<AttendanceRecord> monthRecords = allClassRecords.stream()
                .filter(r -> !r.getAttendanceDate().isBefore(monthStart) && !r.getAttendanceDate().isAfter(monthEnd))
                .toList();
        AttendanceStats monthlyStats = AttendanceCalculator.summarize(
                monthRecords.stream().map(AttendanceRecord::getStatus).toList(),
                ym.lengthOfMonth(),
                threshold);

        List<DailyAttendanceEntryDto> dailyRecords = monthRecords.stream()
                .map(r -> new DailyAttendanceEntryDto(r.getAttendanceDate(), r.getStatus()))
                .toList();

        Map<YearMonth, List<AttendanceStatus>> byMonth = new TreeMap<>(Comparator.reverseOrder());
        for (AttendanceRecord r : allClassRecords) {
            YearMonth recordYm = YearMonth.from(r.getAttendanceDate());
            byMonth.computeIfAbsent(recordYm, k -> new ArrayList<>()).add(r.getStatus());
        }
        List<MonthlyAttendanceBreakdownDto> breakdown = byMonth.entrySet().stream()
                .map(entry -> {
                    YearMonth entryYm = entry.getKey();
                    AttendanceStats stats = AttendanceCalculator.summarize(
                            entry.getValue(), entryYm.lengthOfMonth(), threshold);
                    return new MonthlyAttendanceBreakdownDto(
                            entryYm.getYear(),
                            entryYm.getMonthValue(),
                            stats.presentCount(),
                            stats.absentCount(),
                            stats.approvedLeaveCount(),
                            stats.holidayCount(),
                            stats.officialPercentage(),
                            stats.belowThreshold());
                })
                .toList();

        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(
                availableEnrollments.stream().map(StudentEnrollment::getClassSectionId).collect(Collectors.toSet()));
        List<StudentEnrollmentOptionDto> enrollmentOptions = availableEnrollments.stream()
                .map(e -> {
                    ClassSectionDto info = classMap.get(e.getClassSectionId());
                    return new StudentEnrollmentOptionDto(
                            e.getClassSectionId(),
                            info == null ? "(unknown class)" : info.name(),
                            info == null ? null : info.academicYearName(),
                            info == null ? null : info.semesterNumber(),
                            e.getRollNumber(),
                            e.getEndedAt() == null);
                })
                .toList();

        return new StudentAttendanceResponse(
                student.getId(),
                student.getFullName(),
                student.getAdmissionNumber(),
                classInfo.id(),
                classInfo.name(),
                classInfo.academicYearName(),
                classInfo.semesterNumber(),
                selectedEnrollment.getRollNumber(),
                threshold,
                ym.getYear(),
                ym.getMonthValue(),
                ym.lengthOfMonth(),
                overallStats,
                monthlyStats,
                dailyRecords,
                breakdown,
                enrollmentOptions);
    }

    private MonthlyRegisterResponse buildMonthlyRegister(
            ClassSectionDto classInfo, int year, int month, boolean canEdit) {
        YearMonth ym = resolveYearMonth(year, month);
        int daysInMonth = ym.lengthOfMonth();
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        BigDecimal threshold = policyService.resolveThresholdForSemester(classInfo.semesterId());

        List<StudentEnrollment> enrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classInfo.id());
        if (enrollments.isEmpty()) {
            return new MonthlyRegisterResponse(
                    classInfo, ym.getYear(), ym.getMonthValue(), daysInMonth, threshold, canEdit, List.of());
        }

        Map<UUID, Student> students = studentRepository.findAllById(
                        enrollments.stream().map(StudentEnrollment::getStudentId).toList())
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));

        List<AttendanceRecord> monthRecords = recordRepository
                .findByClassSectionIdAndAttendanceDateBetween(classInfo.id(), start, end);
        Map<UUID, Map<Integer, AttendanceStatus>> statusByStudent = new HashMap<>();
        for (AttendanceRecord record : monthRecords) {
            statusByStudent
                    .computeIfAbsent(record.getStudentId(), k -> new LinkedHashMap<>())
                    .put(record.getAttendanceDate().getDayOfMonth(), record.getStatus());
        }

        List<MonthlyRegisterRowDto> rows = new ArrayList<>();
        for (StudentEnrollment enrollment : enrollments) {
            Student student = students.get(enrollment.getStudentId());
            if (student == null || !student.isActive()) {
                continue;
            }
            Map<Integer, AttendanceStatus> dayStatuses = statusByStudent.getOrDefault(student.getId(), Map.of());
            AttendanceStats stats = AttendanceCalculator.summarize(dayStatuses.values(), daysInMonth, threshold);
            rows.add(new MonthlyRegisterRowDto(
                    student.getId(),
                    student.getAdmissionNumber(),
                    enrollment.getRollNumber(),
                    student.getFullName(),
                    student.isActive(),
                    dayStatuses,
                    stats));
        }

        return new MonthlyRegisterResponse(
                classInfo, ym.getYear(), ym.getMonthValue(), daysInMonth, threshold, canEdit, rows);
    }

    private List<AttendanceAuditDto> getClassMonthlyAudit(UUID classSectionId, int year, int month) {
        YearMonth ym = resolveYearMonth(year, month);
        List<AttendanceAudit> audits = auditRepository
                .findByClassSectionIdAndAttendanceDateBetweenOrderByChangedAtDesc(
                        classSectionId, ym.atDay(1), ym.atEndOfMonth());
        if (audits.isEmpty()) {
            return List.of();
        }
        Map<UUID, Student> students = studentRepository.findAllById(
                        audits.stream().map(AttendanceAudit::getStudentId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, String> rollByStudent = new HashMap<>();
        for (StudentEnrollment enrollment :
                enrollmentRepository.findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSectionId)) {
            rollByStudent.putIfAbsent(enrollment.getStudentId(), enrollment.getRollNumber());
        }
        return audits.stream().map(audit -> {
            Student student = students.get(audit.getStudentId());
            return new AttendanceAuditDto(
                    audit.getId(),
                    audit.getStudentId(),
                    rollByStudent.getOrDefault(audit.getStudentId(), "—"),
                    student == null ? "(unknown)" : student.getFullName(),
                    audit.getAttendanceDate(),
                    audit.getActorUsername(),
                    audit.getPreviousStatus(),
                    audit.getNewStatus(),
                    audit.getReason(),
                    audit.getChangedAt());
        }).toList();
    }

    private void applyCellChange(
            UUID classSectionId,
            UUID studentId,
            LocalDate date,
            AttendanceRecord existing,
            AttendanceStatus next,
            AppUser actor,
            String reason,
            Map<CellKey, AttendanceRecord> existingMap) {
        AttendanceStatus previous = existing == null ? null : existing.getStatus();
        if (next == null) {
            if (existing != null) {
                recordRepository.delete(existing);
                existingMap.remove(new CellKey(studentId, date));
            }
        } else if (existing == null) {
            AttendanceRecord saved = recordRepository.save(
                    new AttendanceRecord(studentId, classSectionId, date, next, actor.getId()));
            existingMap.put(new CellKey(studentId, date), saved);
        } else {
            existing.changeStatus(next, actor.getId());
            recordRepository.save(existing);
        }
        auditRepository.save(new AttendanceAudit(
                studentId,
                classSectionId,
                date,
                actor.getId(),
                actor.getUsername(),
                previous,
                next,
                reason));
    }

    private ClassSectionDto describeRequiredClass(UUID classSectionId) {
        ClassSectionDto dto = classSectionService.describeClasses(List.of(classSectionId)).get(classSectionId);
        if (dto == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found");
        }
        return dto;
    }

    private ClassSection findActiveClass(UUID classSectionId) {
        return classSectionRepository.findById(classSectionId)
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Your assigned class is inactive"));
    }

    private Student findStudent(UUID studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private static YearMonth resolveYearMonth(Integer year, Integer month) {
        LocalDate now = LocalDate.now();
        int y = year == null ? now.getYear() : year;
        int m = month == null ? now.getMonthValue() : month;
        if (y < 2000 || y > 2100 || m < 1 || m > 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid year or month");
        }
        return YearMonth.of(y, m);
    }

    private static String defaultBulkReason(BulkDayActionType action) {
        return switch (action) {
            case MARK_UNMARKED_PRESENT -> "Bulk marked unmarked students Present";
            case MARK_ALL_PRESENT -> "Bulk marked class Present";
            case MARK_DAY_HOLIDAY -> "Marked date as Holiday";
            case CLEAR_DAY -> "Cleared attendance for date";
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record CellKey(UUID studentId, LocalDate date) {
    }
}
