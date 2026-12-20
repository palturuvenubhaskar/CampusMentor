package com.ccmms.institution;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.institution.InstitutionDtos.SubjectDto;
import com.ccmms.institution.InstitutionDtos.SubjectRequest;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubjectService {

    private final SubjectRepository subjectRepository;
    private final DepartmentRepository departmentRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public SubjectService(
            SubjectRepository subjectRepository,
            DepartmentRepository departmentRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.subjectRepository = subjectRepository;
        this.departmentRepository = departmentRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<SubjectDto> listSubjects() {
        accessScopeService.requireAdmin();
        return toDtos(subjectRepository.findAllByOrderByCodeAsc());
    }

    @Transactional
    public SubjectDto createSubject(SubjectRequest request) {
        accessScopeService.requireAdmin();
        String code = normalizeCode(request.code());
        if (subjectRepository.existsByCodeIgnoreCase(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Subject code is already in use");
        }
        UUID departmentId = resolveDepartmentId(request.departmentId());
        Subject subject = new Subject(departmentId, code, request.name().trim(), request.credits());
        subjectRepository.save(subject);
        auditService.record(
                "SUBJECT_CREATED", "SUBJECT", subject.getId().toString(),
                null, auditState(subject), "Subject created");
        return toDtos(List.of(subject)).get(0);
    }

    @Transactional
    public SubjectDto updateSubject(UUID id, SubjectRequest request) {
        accessScopeService.requireAdmin();
        Subject subject = findSubject(id);
        String code = normalizeCode(request.code());
        if (!code.equalsIgnoreCase(subject.getCode())
                && subjectRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Subject code is already in use");
        }
        UUID departmentId = resolveDepartmentId(request.departmentId());
        Map<String, Object> before = auditState(subject);
        subject.setCode(code);
        subject.setName(request.name().trim());
        subject.setDepartmentId(departmentId);
        subject.setCredits(request.credits());
        subjectRepository.save(subject);
        auditService.record(
                "SUBJECT_UPDATED", "SUBJECT", subject.getId().toString(),
                before, auditState(subject), "Subject updated");
        return toDtos(List.of(subject)).get(0);
    }

    @Transactional
    public SubjectDto setSubjectActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Subject subject = findSubject(id);
        Map<String, Object> before = Map.of("active", subject.isActive());
        subject.setActive(active);
        subjectRepository.save(subject);
        auditService.record(
                active ? "SUBJECT_ACTIVATED" : "SUBJECT_DEACTIVATED",
                "SUBJECT", subject.getId().toString(),
                before, Map.of("active", active),
                active ? "Subject activated" : "Subject deactivated");
        return toDtos(List.of(subject)).get(0);
    }

    @Transactional
    public void deleteSubject(UUID id) {
        accessScopeService.requireAdmin();
        Subject subject = findSubject(id);
        deletionGuard.requireUnreferenced("public.subject", id, "subject");
        auditService.record(
                "SUBJECT_DELETED", "SUBJECT", id.toString(),
                auditState(subject), Map.of("deleted", true), "Subject permanently deleted by administrator");
        subjectRepository.delete(subject);
    }

    private UUID resolveDepartmentId(UUID departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentRepository.findById(departmentId)
                .filter(Department::isActive)
                .map(Department::getId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active department or leave it blank"));
    }

    private Subject findSubject(UUID id) {
        return subjectRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subject not found"));
    }

    private List<SubjectDto> toDtos(List<Subject> subjects) {
        Map<UUID, Department> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        return subjects.stream().map(subject -> {
            Department department = subject.getDepartmentId() == null
                    ? null : departments.get(subject.getDepartmentId());
            return new SubjectDto(
                    subject.getId(),
                    subject.getCode(),
                    subject.getName(),
                    subject.getDepartmentId(),
                    department == null ? null : department.getName(),
                    subject.getCredits(),
                    subject.isActive(),
                    subject.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(Subject subject) {
        return AuditStates.map(
                "code", subject.getCode(),
                "name", subject.getName(),
                "departmentId", subject.getDepartmentId(),
                "credits", subject.getCredits(),
                "active", subject.isActive());
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
