package com.ccmms.mentoring;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.mentoring.MentoringDtos.ActionItemInput;
import com.ccmms.mentoring.MentoringDtos.CreateMentoringSessionRequest;
import com.ccmms.mentoring.MentoringDtos.MentoringActionItemDto;
import com.ccmms.mentoring.MentoringDtos.MentoringSessionDto;
import com.ccmms.mentoring.MentoringDtos.StudentMentoringSessionDto;
import com.ccmms.mentoring.MentoringDtos.UpdateMentoringSessionRequest;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.util.ArrayList;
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

@Service
public class MentoringService {

    private final MentoringSessionRepository sessionRepository;
    private final MentoringActionItemRepository actionItemRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final ClassSectionService classSectionService;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;

    public MentoringService(
            MentoringSessionRepository sessionRepository,
            MentoringActionItemRepository actionItemRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            ClassSectionService classSectionService,
            AccessScopeService accessScopeService,
            AuditService auditService) {
        this.sessionRepository = sessionRepository;
        this.actionItemRepository = actionItemRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classSectionService = classSectionService;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<MentoringSessionDto> listMentorClassSessions() {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        return hydrateStaff(
                sessionRepository.findByClassSectionIdOrderBySessionDateDescCreatedAtDesc(
                        assignment.getClassSectionId()));
    }

    @Transactional(readOnly = true)
    public List<MentoringSessionDto> listMentorStudentSessions(UUID studentId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        requireStudentInMentorClass(studentId, assignment.getClassSectionId());
        return hydrateStaff(sessionRepository.findByStudentIdOrderBySessionDateDescCreatedAtDesc(studentId));
    }

    @Transactional
    public MentoringSessionDto createSession(UUID studentId, CreateMentoringSessionRequest request) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        requireStudentInMentorClass(studentId, assignment.getClassSectionId());

        MentoringSession session = sessionRepository.save(new MentoringSession(
                studentId,
                assignment.getClassSectionId(),
                mentor.getId(),
                mentor.getUsername(),
                request.sessionDate(),
                request.meetingType(),
                request.discussionSummary().trim(),
                blankToNull(request.internalNotes()),
                blankToNull(request.studentActionPlan()),
                request.shareWithStudent(),
                request.followUpDate(),
                request.status() == null ? MentoringStatus.OPEN : request.status()));

        if (request.actionItems() != null) {
            for (ActionItemInput item : request.actionItems()) {
                actionItemRepository.save(new MentoringActionItem(
                        session.getId(), studentId, item.title().trim(), item.dueDate()));
            }
        }

        auditService.record(
                "MENTORING_SESSION_CREATED",
                "MENTORING_SESSION",
                session.getId().toString(),
                null,
                AuditStates.map(
                        "studentId", studentId,
                        "classSectionId", assignment.getClassSectionId(),
                        "sessionDate", request.sessionDate().toString(),
                        "status", session.getStatus().name()),
                null);

        return hydrateStaff(List.of(session)).get(0);
    }

    @Transactional
    public MentoringSessionDto updateSession(UUID sessionId, UpdateMentoringSessionRequest request) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        MentoringSession session = findSession(sessionId);
        if (!session.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        MentoringStatus prevStatus = session.getStatus();
        session.update(
                request.sessionDate(),
                request.meetingType(),
                request.discussionSummary().trim(),
                blankToNull(request.internalNotes()),
                blankToNull(request.studentActionPlan()),
                request.shareWithStudent(),
                request.followUpDate(),
                request.status());
        sessionRepository.save(session);

        auditService.record(
                "MENTORING_SESSION_UPDATED",
                "MENTORING_SESSION",
                session.getId().toString(),
                AuditStates.map("status", prevStatus.name()),
                AuditStates.map("status", request.status().name()),
                null);

        return hydrateStaff(List.of(session)).get(0);
    }

    @Transactional
    public MentoringSessionDto addActionItem(UUID sessionId, ActionItemInput input) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        MentoringSession session = findSession(sessionId);
        if (!session.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        actionItemRepository.save(new MentoringActionItem(
                session.getId(), session.getStudentId(), input.title().trim(), input.dueDate()));
        return hydrateStaff(List.of(session)).get(0);
    }

    @Transactional
    public MentoringActionItemDto updateActionItemStatus(UUID itemId, MentoringStatus status) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        MentoringActionItem item = actionItemRepository.findById(itemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action item not found"));
        MentoringSession session = findSession(item.getSessionId());
        if (!session.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        item.changeStatus(status);
        actionItemRepository.save(item);
        return toActionItemDto(item);
    }

    @Transactional(readOnly = true)
    public List<MentoringSessionDto> listHodDepartmentSessions(UUID classSectionId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        List<ClassSectionDto> deptClasses = classSectionService.listClassesForDepartment(hod.getDepartmentId());
        if (deptClasses.isEmpty()) {
            return List.of();
        }
        Set<UUID> deptClassIds = deptClasses.stream()
                .map(ClassSectionDto::id)
                .collect(Collectors.toSet());
        if (classSectionId != null) {
            if (!deptClassIds.contains(classSectionId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
            return hydrateStaff(
                    sessionRepository.findByClassSectionIdOrderBySessionDateDescCreatedAtDesc(classSectionId));
        }
        return hydrateStaff(
                sessionRepository.findByClassSectionIdInOrderBySessionDateDescCreatedAtDesc(deptClassIds));
    }

    @Transactional(readOnly = true)
    public List<MentoringSessionDto> listHodStudentSessions(UUID studentId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassSectionDto cls = classSectionService
                .describeClasses(List.of(activeEnrollment.getClassSectionId()))
                .get(activeEnrollment.getClassSectionId());
        if (cls == null || !hod.getDepartmentId().equals(cls.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return hydrateStaff(sessionRepository.findByStudentIdOrderBySessionDateDescCreatedAtDesc(studentId));
    }

    @Transactional(readOnly = true)
    public List<MentoringSessionDto> listAdminStudentSessions(UUID studentId) {
        accessScopeService.requireAdmin();
        if (!studentRepository.existsById(studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
        }
        return hydrateStaff(sessionRepository.findByStudentIdOrderBySessionDateDescCreatedAtDesc(studentId));
    }

    @Transactional(readOnly = true)
    public List<StudentMentoringSessionDto> listStudentSelfMentoring() {
        AppUser actor = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        List<MentoringSession> shared = sessionRepository
                .findByStudentIdAndShareWithStudentTrueOrderBySessionDateDescCreatedAtDesc(student.getId());
        if (shared.isEmpty()) {
            return List.of();
        }
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(
                shared.stream().map(MentoringSession::getClassSectionId).collect(Collectors.toSet()));
        Map<UUID, List<MentoringActionItemDto>> itemsBySession = loadActionItems(
                shared.stream().map(MentoringSession::getId).toList());

        return shared.stream().map(s -> {
            ClassSectionDto cls = classMap.get(s.getClassSectionId());
            return new StudentMentoringSessionDto(
                    s.getId(),
                    cls == null ? "(unknown class)" : cls.name(),
                    s.getMentorUsername(),
                    s.getSessionDate(),
                    s.getMeetingType(),
                    s.getStudentActionPlan(),
                    s.getFollowUpDate(),
                    s.getStatus(),
                    itemsBySession.getOrDefault(s.getId(), List.of()));
        }).toList();
    }

    private List<MentoringSessionDto> hydrateStaff(List<MentoringSession> sessions) {
        if (sessions.isEmpty()) {
            return List.of();
        }
        Set<UUID> studentIds = sessions.stream().map(MentoringSession::getStudentId).collect(Collectors.toSet());
        Set<UUID> classIds = sessions.stream().map(MentoringSession::getClassSectionId).collect(Collectors.toSet());
        Map<UUID, Student> students = studentRepository.findAllById(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(classIds);

        Map<StudentClassKey, String> rollMap = new HashMap<>();
        for (StudentEnrollment e :
                enrollmentRepository.findByClassSectionIdInAndEndedAtIsNullOrderByRollNumberAsc(classIds)) {
            rollMap.putIfAbsent(
                    new StudentClassKey(e.getStudentId(), e.getClassSectionId()), e.getRollNumber());
        }

        Map<UUID, List<MentoringActionItemDto>> itemsBySession = loadActionItems(
                sessions.stream().map(MentoringSession::getId).toList());

        return sessions.stream().map(s -> {
            Student student = students.get(s.getStudentId());
            ClassSectionDto cls = classMap.get(s.getClassSectionId());
            return new MentoringSessionDto(
                    s.getId(),
                    s.getStudentId(),
                    student == null ? "(unknown)" : student.getFullName(),
                    rollMap.getOrDefault(new StudentClassKey(s.getStudentId(), s.getClassSectionId()), "—"),
                    s.getClassSectionId(),
                    cls == null ? "(unknown class)" : cls.name(),
                    s.getMentorUsername(),
                    s.getSessionDate(),
                    s.getMeetingType(),
                    s.getDiscussionSummary(),
                    s.getInternalNotes(),
                    s.getStudentActionPlan(),
                    s.isShareWithStudent(),
                    s.getFollowUpDate(),
                    s.getStatus(),
                    s.getCreatedAt(),
                    s.getUpdatedAt(),
                    itemsBySession.getOrDefault(s.getId(), List.of()));
        }).toList();
    }

    private Map<UUID, List<MentoringActionItemDto>> loadActionItems(List<UUID> sessionIds) {
        Map<UUID, List<MentoringActionItemDto>> map = new HashMap<>();
        for (MentoringActionItem item : actionItemRepository.findBySessionIdInOrderByCreatedAtAsc(sessionIds)) {
            map.computeIfAbsent(item.getSessionId(), k -> new ArrayList<>()).add(toActionItemDto(item));
        }
        return map;
    }

    private static MentoringActionItemDto toActionItemDto(MentoringActionItem item) {
        return new MentoringActionItemDto(
                item.getId(),
                item.getTitle(),
                item.getDueDate(),
                item.getStatus(),
                item.getCompletedAt());
    }

    private void requireStudentInMentorClass(UUID studentId, UUID mentorClassSectionId) {
        StudentEnrollment active = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (active == null || !active.getClassSectionId().equals(mentorClassSectionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    private MentoringSession findSession(UUID sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mentoring session not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record StudentClassKey(UUID studentId, UUID classSectionId) {
    }
}
