package com.ccmms.leave;

import com.ccmms.attendance.AttendanceAudit;
import com.ccmms.attendance.AttendanceAuditRepository;
import com.ccmms.attendance.AttendanceRecord;
import com.ccmms.attendance.AttendanceRecordRepository;
import com.ccmms.attendance.AttendanceStatus;
import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.files.FileMetadata;
import com.ccmms.files.FileMetadataRepository;
import com.ccmms.files.PrivateFileService;
import com.ccmms.files.PrivateFileService.StoredFileContent;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.leave.LeaveDtos.AdjustLeaveDatesRequest;
import com.ccmms.leave.LeaveDtos.LeaveConflictDto;
import com.ccmms.leave.LeaveDtos.LeaveDecisionHistoryDto;
import com.ccmms.leave.LeaveDtos.LeaveDocumentDto;
import com.ccmms.leave.LeaveDtos.LeaveRequestDto;
import com.ccmms.leave.LeaveDtos.ResolveConflictRequest;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LeaveService {

    private static final long MAX_LEAVE_DAYS = 90L;
    private static final List<LeaveStatus> OVERLAP_BLOCKING_STATUSES =
            List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveDecisionHistoryRepository historyRepository;
    private final LeaveAttendanceConflictRepository conflictRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final AttendanceAuditRepository attendanceAuditRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final ClassSectionService classSectionService;
    private final AccessScopeService accessScopeService;
    private final PrivateFileService privateFileService;
    private final FileMetadataRepository fileMetadataRepository;
    private final AuditService auditService;

    public LeaveService(
            LeaveRequestRepository leaveRequestRepository,
            LeaveDecisionHistoryRepository historyRepository,
            LeaveAttendanceConflictRepository conflictRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            AttendanceAuditRepository attendanceAuditRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            ClassSectionRepository classSectionRepository,
            ClassSectionService classSectionService,
            AccessScopeService accessScopeService,
            PrivateFileService privateFileService,
            FileMetadataRepository fileMetadataRepository,
            AuditService auditService) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.historyRepository = historyRepository;
        this.conflictRepository = conflictRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.attendanceAuditRepository = attendanceAuditRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.classSectionService = classSectionService;
        this.accessScopeService = accessScopeService;
        this.privateFileService = privateFileService;
        this.fileMetadataRepository = fileMetadataRepository;
        this.auditService = auditService;
    }

    @Transactional
    public LeaveRequestDto submitStudentLeave(
            LocalDate startDate, LocalDate endDate, String reason, MultipartFile attachment) {
        AppUser actor = accessScopeService.requireStudent();
        Student student = requireAuthenticatedStudent(actor);
        if (!student.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student profile is inactive");
        }
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(student.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "No active class enrollment found for your account"));
        ClassSection classSection = classSectionRepository.findById(activeEnrollment.getClassSectionId())
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Your assigned class is inactive"));

        validateDateRange(startDate, endDate);
        String trimmedReason = requireText(reason, "Leave reason is required", 1000);

        if (leaveRequestRepository.existsOverlappingRequest(
                student.getId(), OVERLAP_BLOCKING_STATUSES, startDate, endDate, null)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have a pending or approved leave request overlapping these dates");
        }

        UUID fileId = null;
        if (attachment != null && !attachment.isEmpty()) {
            FileMetadata metadata = privateFileService.storePrivateDocument(
                    student.getId(), "LEAVE_SUPPORTING", attachment, actor.getId());
            fileId = metadata.getId();
        }

        LeaveRequest request = leaveRequestRepository.save(new LeaveRequest(
                student.getId(),
                classSection.getId(),
                startDate,
                endDate,
                trimmedReason,
                fileId));

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.SUBMITTED,
                null,
                LeaveStatus.PENDING,
                actor.getId(),
                actor.getUsername(),
                trimmedReason));

        auditService.record(
                "LEAVE_SUBMITTED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                null,
                AuditStates.map(
                        "studentId", student.getId(),
                        "classSectionId", classSection.getId(),
                        "startDate", startDate.toString(),
                        "endDate", endDate.toString(),
                        "status", LeaveStatus.PENDING.name()),
                null);

        return hydrateSingle(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> listStudentLeaveRequests() {
        AppUser actor = accessScopeService.requireStudent();
        Student student = requireAuthenticatedStudent(actor);
        return hydrate(leaveRequestRepository.findByStudentIdOrderByCreatedAtDesc(student.getId()));
    }

    @Transactional
    public LeaveRequestDto cancelStudentPendingLeave(UUID leaveRequestId, String reason) {
        AppUser actor = accessScopeService.requireStudent();
        Student student = requireAuthenticatedStudent(actor);
        LeaveRequest request = findRequest(leaveRequestId);
        if (!request.getStudentId().equals(student.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only pending leave requests can be withdrawn");
        }
        String effectiveReason = blankToNull(reason) == null ? "Withdrawn by student" : reason.trim();
        request.cancel(actor.getId(), actor.getUsername(), effectiveReason);
        leaveRequestRepository.save(request);

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.CANCELLED,
                LeaveStatus.PENDING,
                LeaveStatus.CANCELLED,
                actor.getId(),
                actor.getUsername(),
                effectiveReason));

        auditService.record(
                "LEAVE_WITHDRAWN",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map("status", LeaveStatus.PENDING.name()),
                AuditStates.map("status", LeaveStatus.CANCELLED.name()),
                effectiveReason);

        return hydrateSingle(request);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadStudentAttachment(UUID leaveRequestId) {
        AppUser actor = accessScopeService.requireStudent();
        Student student = requireAuthenticatedStudent(actor);
        LeaveRequest request = findRequest(leaveRequestId);
        if (!request.getStudentId().equals(student.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadRequiredAttachment(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> listMentorLeaveRequests(LeaveStatus status, boolean unresolvedConflictsOnly) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        List<LeaveRequest> requests = status == null
                ? leaveRequestRepository.findByClassSectionIdOrderByCreatedAtDesc(assignment.getClassSectionId())
                : leaveRequestRepository.findByClassSectionIdAndStatusOrderByCreatedAtDesc(
                        assignment.getClassSectionId(), status);
        List<LeaveRequestDto> hydrated = hydrate(requests);
        if (!unresolvedConflictsOnly) {
            return hydrated;
        }
        return hydrated.stream()
                .filter(dto -> dto.conflicts().stream()
                        .anyMatch(c -> c.resolution() == ConflictResolution.PENDING))
                .toList();
    }

    @Transactional
    public LeaveRequestDto approveLeave(UUID leaveRequestId, String remarks) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Leave request has already been decided");
        }

        String trimmedRemarks = blankToNull(remarks);
        request.decide(LeaveStatus.APPROVED, actor.getId(), actor.getUsername(), trimmedRemarks);
        leaveRequestRepository.save(request);

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.APPROVED,
                LeaveStatus.PENDING,
                LeaveStatus.APPROVED,
                actor.getId(),
                actor.getUsername(),
                trimmedRemarks));

        applyApprovedDatesToAttendance(
                request,
                listDatesInclusive(request.getStartDate(), request.getEndDate()),
                actor,
                buildLeaveAuditNote("Approved leave", request.getId(), trimmedRemarks));

        auditService.record(
                "LEAVE_APPROVED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map("status", LeaveStatus.PENDING.name()),
                AuditStates.map("status", LeaveStatus.APPROVED.name(), "remarks", trimmedRemarks),
                trimmedRemarks);

        return hydrateSingle(request);
    }

    @Transactional
    public LeaveRequestDto rejectLeave(UUID leaveRequestId, String remarks) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        if (request.getStatus() != LeaveStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Leave request has already been decided");
        }

        String trimmedRemarks = requireText(remarks, "Rejection remarks are required", 1000);
        request.decide(LeaveStatus.REJECTED, actor.getId(), actor.getUsername(), trimmedRemarks);
        leaveRequestRepository.save(request);

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.REJECTED,
                LeaveStatus.PENDING,
                LeaveStatus.REJECTED,
                actor.getId(),
                actor.getUsername(),
                trimmedRemarks));

        auditService.record(
                "LEAVE_REJECTED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map("status", LeaveStatus.PENDING.name()),
                AuditStates.map("status", LeaveStatus.REJECTED.name(), "remarks", trimmedRemarks),
                trimmedRemarks);

        return hydrateSingle(request);
    }

    @Transactional
    public LeaveRequestDto resolveConflict(
            UUID leaveRequestId, UUID conflictId, ResolveConflictRequest body) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        if (request.getStatus() != LeaveStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Conflicts can only be resolved on approved leave requests");
        }
        if (body.resolution() != ConflictResolution.REPLACE_WITH_L
                && body.resolution() != ConflictResolution.KEEP_EXISTING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Resolution must be REPLACE_WITH_L or KEEP_EXISTING");
        }
        String trimmedReason = requireText(body.reason(), "Resolution reason is required", 500);

        LeaveAttendanceConflict conflict = conflictRepository
                .findByIdAndLeaveRequestId(conflictId, leaveRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conflict not found"));
        if (conflict.getResolution() != ConflictResolution.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Conflict on " + conflict.getConflictDate() + " is already resolved");
        }

        conflict.resolve(body.resolution(), actor.getId(), actor.getUsername(), trimmedReason);
        conflictRepository.save(conflict);

        if (body.resolution() == ConflictResolution.REPLACE_WITH_L) {
            AttendanceRecord existing = attendanceRecordRepository
                    .findByStudentIdAndClassSectionIdAndAttendanceDate(
                            request.getStudentId(), request.getClassSectionId(), conflict.getConflictDate())
                    .orElse(null);
            AttendanceStatus previous = existing == null ? null : existing.getStatus();
            if (existing == null) {
                attendanceRecordRepository.save(new AttendanceRecord(
                        request.getStudentId(),
                        request.getClassSectionId(),
                        conflict.getConflictDate(),
                        AttendanceStatus.L,
                        actor.getId()));
            } else {
                existing.changeStatus(AttendanceStatus.L, actor.getId());
                attendanceRecordRepository.save(existing);
            }
            attendanceAuditRepository.save(new AttendanceAudit(
                    request.getStudentId(),
                    request.getClassSectionId(),
                    conflict.getConflictDate(),
                    actor.getId(),
                    actor.getUsername(),
                    previous,
                    AttendanceStatus.L,
                    "Leave conflict replaced with L: " + trimmedReason));
        }

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.CONFLICT_RESOLVED,
                LeaveStatus.APPROVED,
                LeaveStatus.APPROVED,
                actor.getId(),
                actor.getUsername(),
                conflict.getConflictDate() + " -> " + body.resolution() + ": " + trimmedReason));

        auditService.record(
                "LEAVE_CONFLICT_RESOLVED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map(
                        "conflictDate", conflict.getConflictDate().toString(),
                        "existingStatus", conflict.getExistingStatus().name(),
                        "resolution", ConflictResolution.PENDING.name()),
                AuditStates.map(
                        "conflictDate", conflict.getConflictDate().toString(),
                        "resolution", body.resolution().name()),
                trimmedReason);

        return hydrateSingle(request);
    }

    @Transactional
    public LeaveRequestDto adjustApprovedDates(UUID leaveRequestId, AdjustLeaveDatesRequest body) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        if (request.getStatus() != LeaveStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only approved leave dates can be adjusted");
        }

        validateDateRange(body.startDate(), body.endDate());
        String trimmedReason = requireText(body.reason(), "Reason is required when changing approved dates", 500);

        if (leaveRequestRepository.existsOverlappingRequest(
                request.getStudentId(),
                OVERLAP_BLOCKING_STATUSES,
                body.startDate(),
                body.endDate(),
                request.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Updated dates overlap another pending or approved leave request for this student");
        }

        LocalDate oldStart = request.getStartDate();
        LocalDate oldEnd = request.getEndDate();
        Set<LocalDate> oldDates = Set.copyOf(listDatesInclusive(oldStart, oldEnd));
        Set<LocalDate> newDates = Set.copyOf(listDatesInclusive(body.startDate(), body.endDate()));

        List<LocalDate> removedDates = oldDates.stream()
                .filter(d -> !newDates.contains(d))
                .sorted()
                .toList();
        List<LocalDate> addedDates = newDates.stream()
                .filter(d -> !oldDates.contains(d))
                .sorted()
                .toList();

        revertLeaveAttendanceForDates(
                request,
                removedDates,
                actor,
                "Approved leave dates adjusted (" + oldStart + ".." + oldEnd + " -> "
                        + body.startDate() + ".." + body.endDate() + "): " + trimmedReason);

        applyApprovedDatesToAttendance(
                request,
                addedDates,
                actor,
                "Approved leave dates adjusted: " + trimmedReason);

        request.updateDates(body.startDate(), body.endDate());
        leaveRequestRepository.save(request);

        String summary = oldStart + ".." + oldEnd + " -> " + body.startDate() + ".." + body.endDate()
                + ": " + trimmedReason;
        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.DATES_MODIFIED,
                LeaveStatus.APPROVED,
                LeaveStatus.APPROVED,
                actor.getId(),
                actor.getUsername(),
                summary));

        auditService.record(
                "LEAVE_DATES_ADJUSTED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map("startDate", oldStart.toString(), "endDate", oldEnd.toString()),
                AuditStates.map("startDate", body.startDate().toString(), "endDate", body.endDate().toString()),
                trimmedReason);

        return hydrateSingle(request);
    }

    @Transactional
    public LeaveRequestDto reverseApprovedLeave(UUID leaveRequestId, String reason) {
        AppUser actor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        if (request.getStatus() != LeaveStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only approved leave requests can be reversed");
        }
        String trimmedReason = requireText(reason, "Reversal reason is required", 500);

        List<LocalDate> dates = listDatesInclusive(request.getStartDate(), request.getEndDate());
        revertLeaveAttendanceForDates(
                request, dates, actor, "Approved leave reversed: " + trimmedReason);

        request.cancel(actor.getId(), actor.getUsername(), trimmedReason);
        leaveRequestRepository.save(request);

        historyRepository.save(new LeaveDecisionHistory(
                request.getId(),
                LeaveDecisionAction.CANCELLED,
                LeaveStatus.APPROVED,
                LeaveStatus.CANCELLED,
                actor.getId(),
                actor.getUsername(),
                "Reversed approved leave: " + trimmedReason));

        auditService.record(
                "LEAVE_REVERSED",
                "LEAVE_REQUEST",
                request.getId().toString(),
                AuditStates.map("status", LeaveStatus.APPROVED.name()),
                AuditStates.map("status", LeaveStatus.CANCELLED.name()),
                trimmedReason);

        return hydrateSingle(request);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadMentorAttachment(UUID leaveRequestId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        requireMentorClassMatch(request, assignment);
        return loadRequiredAttachment(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> listHodLeaveRequests(UUID classSectionId, LeaveStatus status) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        List<ClassSectionDto> deptClasses = classSectionService.listClassesForDepartment(hod.getDepartmentId());
        if (deptClasses.isEmpty()) {
            return List.of();
        }
        Set<UUID> deptClassIds = deptClasses.stream()
                .map(ClassSectionDto::id)
                .collect(Collectors.toSet());

        Collection<UUID> targetClassIds;
        if (classSectionId != null) {
            if (!deptClassIds.contains(classSectionId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
            targetClassIds = List.of(classSectionId);
        } else {
            targetClassIds = deptClassIds;
        }

        List<LeaveRequest> requests = status == null
                ? leaveRequestRepository.findByClassSectionIdInOrderByCreatedAtDesc(targetClassIds)
                : leaveRequestRepository.findByClassSectionIdInAndStatusOrderByCreatedAtDesc(
                        targetClassIds, status);
        return hydrate(requests);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadHodAttachment(UUID leaveRequestId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        LeaveRequest request = findRequest(leaveRequestId);
        ClassSectionDto classInfo = classSectionService
                .describeClasses(List.of(request.getClassSectionId()))
                .get(request.getClassSectionId());
        if (classInfo == null || !hod.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadRequiredAttachment(request);
    }

    private void applyApprovedDatesToAttendance(
            LeaveRequest request, List<LocalDate> dates, AppUser actor, String auditReason) {
        if (dates.isEmpty()) {
            return;
        }
        LocalDate minDate = dates.get(0);
        LocalDate maxDate = dates.get(dates.size() - 1);
        Map<LocalDate, AttendanceRecord> existingByDate = attendanceRecordRepository
                .findByStudentIdAndClassSectionIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        request.getStudentId(), request.getClassSectionId(), minDate, maxDate)
                .stream()
                .collect(Collectors.toMap(AttendanceRecord::getAttendanceDate, Function.identity()));

        Map<LocalDate, LeaveAttendanceConflict> existingConflictsByDate = conflictRepository
                .findByLeaveRequestIdOrderByConflictDateAsc(request.getId())
                .stream()
                .collect(Collectors.toMap(LeaveAttendanceConflict::getConflictDate, Function.identity()));

        for (LocalDate date : dates) {
            AttendanceRecord existing = existingByDate.get(date);
            if (existing == null) {
                attendanceRecordRepository.save(new AttendanceRecord(
                        request.getStudentId(),
                        request.getClassSectionId(),
                        date,
                        AttendanceStatus.L,
                        actor.getId()));
                attendanceAuditRepository.save(new AttendanceAudit(
                        request.getStudentId(),
                        request.getClassSectionId(),
                        date,
                        actor.getId(),
                        actor.getUsername(),
                        null,
                        AttendanceStatus.L,
                        auditReason));
            } else if (existing.getStatus() == AttendanceStatus.H) {
                // Holidays remain H explicitly and are never overwritten with L.
                continue;
            } else {
                // D-07: preserve existing attendance (P/A/L) and flag for explicit mentor resolution.
                LeaveAttendanceConflict conflict = existingConflictsByDate.get(date);
                if (conflict == null) {
                    conflictRepository.save(new LeaveAttendanceConflict(
                            request.getId(),
                            request.getStudentId(),
                            request.getClassSectionId(),
                            date,
                            existing.getStatus()));
                } else if (conflict.getResolution() == ConflictResolution.CANCELLED) {
                    conflict.resolve(ConflictResolution.PENDING, null, null, null);
                    conflictRepository.save(conflict);
                }
            }
        }
    }

    private void revertLeaveAttendanceForDates(
            LeaveRequest request, List<LocalDate> dates, AppUser actor, String auditReason) {
        if (dates.isEmpty()) {
            return;
        }
        Set<LocalDate> targetSet = Set.copyOf(dates);
        LocalDate minDate = dates.get(0);
        LocalDate maxDate = dates.get(dates.size() - 1);

        List<AttendanceRecord> existingRecords = attendanceRecordRepository
                .findByStudentIdAndClassSectionIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        request.getStudentId(), request.getClassSectionId(), minDate, maxDate);
        for (AttendanceRecord record : existingRecords) {
            if (targetSet.contains(record.getAttendanceDate())
                    && record.getStatus() == AttendanceStatus.L) {
                attendanceRecordRepository.delete(record);
                attendanceAuditRepository.save(new AttendanceAudit(
                        request.getStudentId(),
                        request.getClassSectionId(),
                        record.getAttendanceDate(),
                        actor.getId(),
                        actor.getUsername(),
                        AttendanceStatus.L,
                        null,
                        auditReason));
            }
        }

        List<LeaveAttendanceConflict> conflicts = conflictRepository
                .findByLeaveRequestIdOrderByConflictDateAsc(request.getId());
        for (LeaveAttendanceConflict conflict : conflicts) {
            if (targetSet.contains(conflict.getConflictDate())
                    && conflict.getResolution() == ConflictResolution.PENDING) {
                conflict.resolve(
                        ConflictResolution.CANCELLED, actor.getId(), actor.getUsername(), auditReason);
                conflictRepository.save(conflict);
            }
        }
    }

    private LeaveRequestDto hydrateSingle(LeaveRequest request) {
        return hydrate(List.of(request)).get(0);
    }

    private List<LeaveRequestDto> hydrate(List<LeaveRequest> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        Set<UUID> studentIds = requests.stream().map(LeaveRequest::getStudentId).collect(Collectors.toSet());
        Set<UUID> classIds = requests.stream().map(LeaveRequest::getClassSectionId).collect(Collectors.toSet());
        Set<UUID> fileIds = requests.stream()
                .map(LeaveRequest::getSupportingFileId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<UUID> requestIds = requests.stream().map(LeaveRequest::getId).toList();

        Map<UUID, Student> students = studentRepository.findAllById(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, ClassSectionDto> classes = classSectionService.describeClasses(classIds);
        Map<UUID, FileMetadata> files = fileIds.isEmpty()
                ? Map.of()
                : fileMetadataRepository.findAllById(fileIds).stream()
                        .collect(Collectors.toMap(FileMetadata::getId, Function.identity()));

        Map<StudentClassKey, String> rollByStudentClass = new HashMap<>();
        for (StudentEnrollment enrollment :
                enrollmentRepository.findByClassSectionIdInAndEndedAtIsNullOrderByRollNumberAsc(classIds)) {
            rollByStudentClass.putIfAbsent(
                    new StudentClassKey(enrollment.getStudentId(), enrollment.getClassSectionId()),
                    enrollment.getRollNumber());
        }

        Map<UUID, List<LeaveConflictDto>> conflictsByRequest = new HashMap<>();
        for (LeaveAttendanceConflict conflict :
                conflictRepository.findByLeaveRequestIdInOrderByConflictDateAsc(requestIds)) {
            conflictsByRequest
                    .computeIfAbsent(conflict.getLeaveRequestId(), k -> new ArrayList<>())
                    .add(new LeaveConflictDto(
                            conflict.getId(),
                            conflict.getConflictDate(),
                            conflict.getExistingStatus(),
                            conflict.getResolution(),
                            conflict.getResolvedByUsername(),
                            conflict.getResolutionReason(),
                            conflict.getResolvedAt()));
        }

        Map<UUID, List<LeaveDecisionHistoryDto>> historyByRequest = new HashMap<>();
        for (LeaveDecisionHistory entry :
                historyRepository.findByLeaveRequestIdInOrderByActedAtAsc(requestIds)) {
            historyByRequest
                    .computeIfAbsent(entry.getLeaveRequestId(), k -> new ArrayList<>())
                    .add(new LeaveDecisionHistoryDto(
                            entry.getId(),
                            entry.getAction(),
                            entry.getPreviousStatus(),
                            entry.getNewStatus(),
                            entry.getActorUsername(),
                            entry.getRemarks(),
                            entry.getActedAt()));
        }

        return requests.stream().map(req -> {
            Student student = students.get(req.getStudentId());
            ClassSectionDto classInfo = classes.get(req.getClassSectionId());
            FileMetadata doc = req.getSupportingFileId() == null ? null : files.get(req.getSupportingFileId());
            String rollNumber = rollByStudentClass.getOrDefault(
                    new StudentClassKey(req.getStudentId(), req.getClassSectionId()), "—");
            long days = ChronoUnit.DAYS.between(req.getStartDate(), req.getEndDate()) + 1;
            return new LeaveRequestDto(
                    req.getId(),
                    req.getStudentId(),
                    student == null ? "(unknown)" : student.getFullName(),
                    student == null ? "—" : student.getAdmissionNumber(),
                    rollNumber,
                    req.getClassSectionId(),
                    classInfo == null ? "(unknown class)" : classInfo.name(),
                    req.getStartDate(),
                    req.getEndDate(),
                    days,
                    req.getReason(),
                    req.getStatus(),
                    doc == null
                            ? null
                            : new LeaveDocumentDto(
                                    doc.getId(),
                                    doc.getOriginalFilename(),
                                    doc.getContentType(),
                                    doc.getSizeBytes(),
                                    doc.getUploadedAt()),
                    req.getReviewedByUsername(),
                    req.getReviewedAt(),
                    req.getReviewerRemarks(),
                    req.getCancelledByUsername(),
                    req.getCancelledAt(),
                    req.getCancellationReason(),
                    req.getCreatedAt(),
                    req.getUpdatedAt(),
                    conflictsByRequest.getOrDefault(req.getId(), List.of()),
                    historyByRequest.getOrDefault(req.getId(), List.of()));
        }).toList();
    }

    private StoredFileContent loadRequiredAttachment(LeaveRequest request) {
        if (request.getSupportingFileId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No supporting document attached");
        }
        return privateFileService.loadAuthorizedFile(request.getSupportingFileId());
    }

    private Student requireAuthenticatedStudent(AppUser user) {
        return studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
    }

    private LeaveRequest findRequest(UUID leaveRequestId) {
        return leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave request not found"));
    }

    private static void requireMentorClassMatch(LeaveRequest request, ClassMentorAssignment assignment) {
        if (!request.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    private static void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date and end date are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "End date cannot be earlier than start date");
        }
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > MAX_LEAVE_DAYS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Single leave request cannot exceed " + MAX_LEAVE_DAYS + " days");
        }
    }

    private static List<LocalDate> listDatesInclusive(LocalDate startDate, LocalDate endDate) {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            dates.add(d);
        }
        return dates;
    }

    private static String requireText(String raw, String message, int maxLength) {
        String trimmed = blankToNull(raw);
        if (trimmed == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        if (trimmed.length() > maxLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Input exceeds maximum length of " + maxLength);
        }
        return trimmed;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String buildLeaveAuditNote(String prefix, UUID leaveRequestId, String remarks) {
        return remarks == null
                ? prefix + " (" + leaveRequestId + ")"
                : prefix + " (" + leaveRequestId + "): " + remarks;
    }

    private record StudentClassKey(UUID studentId, UUID classSectionId) {
    }
}
