package com.ccmms.institution;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.identity.Role;
import com.ccmms.institution.InstitutionDtos.AssignHodRequest;
import com.ccmms.institution.InstitutionDtos.CodeNameRequest;
import com.ccmms.institution.InstitutionDtos.DepartmentDto;
import com.ccmms.institution.InstitutionDtos.HodAssignmentDto;
import java.util.ArrayList;
import java.util.HashMap;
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
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final HodDepartmentAssignmentRepository hodAssignmentRepository;
    private final AppUserRepository userRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public DepartmentService(
            DepartmentRepository departmentRepository,
            HodDepartmentAssignmentRepository hodAssignmentRepository,
            AppUserRepository userRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.departmentRepository = departmentRepository;
        this.hodAssignmentRepository = hodAssignmentRepository;
        this.userRepository = userRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments() {
        accessScopeService.requireAdmin();
        return toDtos(departmentRepository.findAllByOrderByCodeAsc());
    }

    @Transactional
    public DepartmentDto createDepartment(CodeNameRequest request) {
        accessScopeService.requireAdmin();
        String code = normalizeCode(request.code());
        if (departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department code is already in use");
        }
        Department department = new Department(code, request.name().trim());
        departmentRepository.save(department);
        auditService.record(
                "DEPARTMENT_CREATED", "DEPARTMENT", department.getId().toString(),
                null, auditState(department), "Department created");
        return toDtos(List.of(department)).get(0);
    }

    @Transactional
    public DepartmentDto updateDepartment(UUID id, CodeNameRequest request) {
        accessScopeService.requireAdmin();
        Department department = findDepartment(id);
        String code = normalizeCode(request.code());
        if (!code.equalsIgnoreCase(department.getCode())
                && departmentRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department code is already in use");
        }
        Map<String, Object> before = auditState(department);
        department.setCode(code);
        department.setName(request.name().trim());
        departmentRepository.save(department);
        auditService.record(
                "DEPARTMENT_UPDATED", "DEPARTMENT", department.getId().toString(),
                before, auditState(department), "Department updated");
        return toDtos(List.of(department)).get(0);
    }

    @Transactional
    public DepartmentDto setDepartmentActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Department department = findDepartment(id);
        Map<String, Object> before = Map.of("active", department.isActive());
        department.setActive(active);
        departmentRepository.save(department);
        auditService.record(
                active ? "DEPARTMENT_ACTIVATED" : "DEPARTMENT_DEACTIVATED",
                "DEPARTMENT", department.getId().toString(),
                before, Map.of("active", active),
                active ? "Department activated" : "Department deactivated");
        if (!active) {
            hodAssignmentRepository
                    .findFirstByDepartmentIdAndEndedAtIsNullOrderByAssignedAtDesc(id)
                    .ifPresent(assignment -> {
                        assignment.end("Department deactivated");
                        hodAssignmentRepository.saveAndFlush(assignment);
                        auditService.record(
                                "HOD_UNASSIGNED", "DEPARTMENT", id.toString(),
                                AuditStates.map("departmentId", id, "hodUserId", assignment.getHodUserId()),
                                AuditStates.map("departmentId", id, "hodUserId", null),
                                "HOD unassigned because the department was deactivated");
                    });
        }
        return toDtos(List.of(department)).get(0);
    }

    @Transactional
    public void deleteDepartment(UUID id) {
        accessScopeService.requireAdmin();
        Department department = findDepartment(id);
        deletionGuard.requireUnreferenced("public.department", id, "department");
        auditService.record(
                "DEPARTMENT_DELETED", "DEPARTMENT", id.toString(),
                auditState(department), Map.of("deleted", true), "Department permanently deleted by administrator");
        departmentRepository.delete(department);
    }

    @Transactional
    public DepartmentDto assignHod(UUID departmentId, AssignHodRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        Department department = findDepartment(departmentId);
        if (!department.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department is inactive");
        }
        AppUser hod = userRepository.findById(request.hodUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active HOD account"));
        if (hod.getRole() != Role.HOD) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Only accounts with the HOD role can be assigned as HOD");
        }
        if (!hod.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected HOD account is inactive");
        }
        HodDepartmentAssignment current = hodAssignmentRepository
                .findFirstByDepartmentIdAndEndedAtIsNullOrderByAssignedAtDesc(departmentId).orElse(null);
        if (current != null && current.getHodUserId().equals(hod.getId())) {
            return toDtos(List.of(department)).get(0);
        }
        UUID previousHodId = current == null ? null : current.getHodUserId();
        if (current != null) {
            current.end("Reassigned by administrator");
            hodAssignmentRepository.saveAndFlush(current);
        }
        hodAssignmentRepository.findFirstByHodUserIdAndEndedAtIsNullOrderByAssignedAtDesc(hod.getId())
                .ifPresent(other -> {
                    other.end("Reassigned to another department");
                    hodAssignmentRepository.saveAndFlush(other);
                    auditService.record(
                            "HOD_UNASSIGNED", "DEPARTMENT", other.getDepartmentId().toString(),
                            AuditStates.map("departmentId", other.getDepartmentId(), "hodUserId", hod.getId()),
                            AuditStates.map("departmentId", other.getDepartmentId(), "hodUserId", null),
                            "HOD reassigned to another department");
                });
        hodAssignmentRepository.save(new HodDepartmentAssignment(departmentId, hod.getId(), actor.getId()));
        auditService.record(
                "HOD_ASSIGNED", "DEPARTMENT", departmentId.toString(),
                AuditStates.map("departmentId", departmentId, "hodUserId", previousHodId),
                AuditStates.map("departmentId", departmentId, "hodUserId", hod.getId()),
                "HOD assignment updated by administrator");
        return toDtos(List.of(department)).get(0);
    }

    @Transactional
    public DepartmentDto unassignHod(UUID departmentId) {
        accessScopeService.requireAdmin();
        Department department = findDepartment(departmentId);
        HodDepartmentAssignment current = hodAssignmentRepository
                .findFirstByDepartmentIdAndEndedAtIsNullOrderByAssignedAtDesc(departmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No HOD is assigned to this department"));
        current.end("Unassigned by administrator");
        hodAssignmentRepository.save(current);
        auditService.record(
                "HOD_UNASSIGNED", "DEPARTMENT", departmentId.toString(),
                AuditStates.map("departmentId", departmentId, "hodUserId", current.getHodUserId()),
                AuditStates.map("departmentId", departmentId, "hodUserId", null),
                "HOD assignment removed by administrator");
        return toDtos(List.of(department)).get(0);
    }

    @Transactional(readOnly = true)
    public List<HodAssignmentDto> hodHistory(UUID departmentId) {
        accessScopeService.requireAdmin();
        Department department = findDepartment(departmentId);
        List<HodAssignmentDto> result = new ArrayList<>();
        for (HodDepartmentAssignment assignment
                : hodAssignmentRepository.findByDepartmentIdOrderByAssignedAtDesc(departmentId)) {
            AppUser hod = userRepository.findById(assignment.getHodUserId()).orElse(null);
            result.add(new HodAssignmentDto(
                    assignment.getId(),
                    departmentId,
                    department.getName(),
                    assignment.getHodUserId(),
                    hod == null ? "(deleted user)" : hod.getFullName(),
                    hod == null ? null : hod.getUsername(),
                    assignment.getAssignedAt(),
                    assignment.getEndedAt(),
                    assignment.getEndReason()));
        }
        return result;
    }

    private Department findDepartment(UUID id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
    }

    private List<DepartmentDto> toDtos(List<Department> departments) {
        if (departments.isEmpty()) {
            return List.of();
        }
        Map<UUID, HodDepartmentAssignment> activeHods = new HashMap<>();
        for (HodDepartmentAssignment assignment : hodAssignmentRepository.findByEndedAtIsNull()) {
            activeHods.putIfAbsent(assignment.getDepartmentId(), assignment);
        }
        Map<UUID, AppUser> users = userRepository.findAllById(
                        activeHods.values().stream().map(HodDepartmentAssignment::getHodUserId).toList())
                .stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
        return departments.stream().map(department -> {
            HodDepartmentAssignment assignment = activeHods.get(department.getId());
            AppUser hod = assignment == null ? null : users.get(assignment.getHodUserId());
            return new DepartmentDto(
                    department.getId(),
                    department.getCode(),
                    department.getName(),
                    department.isActive(),
                    hod == null ? null : hod.getId(),
                    hod == null ? null : hod.getFullName(),
                    hod == null ? null : hod.getUsername(),
                    department.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(Department department) {
        return AuditStates.map(
                "code", department.getCode(),
                "name", department.getName(),
                "active", department.isActive());
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
