package com.ccmms.institution;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.institution.InstitutionDtos.BranchDto;
import com.ccmms.institution.InstitutionDtos.BranchRequest;
import com.ccmms.institution.InstitutionDtos.CodeNameRequest;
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
public class BranchService {

    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public BranchService(
            BranchRepository branchRepository,
            DepartmentRepository departmentRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<BranchDto> listBranches() {
        accessScopeService.requireAdmin();
        return toDtos(branchRepository.findAllByOrderByCodeAsc());
    }

    @Transactional(readOnly = true)
    public List<BranchDto> listBranchesForDepartment(UUID departmentId) {
        accessScopeService.requireDepartmentAccess(departmentId);
        return toDtos(branchRepository.findByDepartmentIdOrderByCodeAsc(departmentId));
    }

    @Transactional
    public BranchDto createBranch(BranchRequest request) {
        accessScopeService.requireAdmin();
        Department department = departmentRepository.findById(request.departmentId())
                .filter(Department::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active department"));
        String code = normalizeCode(request.code());
        if (branchRepository.existsByDepartmentIdAndCodeIgnoreCase(department.getId(), code)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Branch code is already in use in this department");
        }
        Branch branch = new Branch(department.getId(), code, request.name().trim());
        branchRepository.save(branch);
        auditService.record(
                "BRANCH_CREATED", "BRANCH", branch.getId().toString(),
                null, auditState(branch), "Branch created");
        return toDtos(List.of(branch)).get(0);
    }

    @Transactional
    public BranchDto updateBranch(UUID id, CodeNameRequest request) {
        accessScopeService.requireAdmin();
        Branch branch = findBranch(id);
        String code = normalizeCode(request.code());
        if (!code.equalsIgnoreCase(branch.getCode())
                && branchRepository.existsByDepartmentIdAndCodeIgnoreCaseAndIdNot(
                        branch.getDepartmentId(), code, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Branch code is already in use in this department");
        }
        Map<String, Object> before = auditState(branch);
        branch.setCode(code);
        branch.setName(request.name().trim());
        branchRepository.save(branch);
        auditService.record(
                "BRANCH_UPDATED", "BRANCH", branch.getId().toString(),
                before, auditState(branch), "Branch updated");
        return toDtos(List.of(branch)).get(0);
    }

    @Transactional
    public BranchDto setBranchActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Branch branch = findBranch(id);
        Map<String, Object> before = Map.of("active", branch.isActive());
        branch.setActive(active);
        branchRepository.save(branch);
        auditService.record(
                active ? "BRANCH_ACTIVATED" : "BRANCH_DEACTIVATED",
                "BRANCH", branch.getId().toString(),
                before, Map.of("active", active),
                active ? "Branch activated" : "Branch deactivated");
        return toDtos(List.of(branch)).get(0);
    }

    @Transactional
    public void deleteBranch(UUID id) {
        accessScopeService.requireAdmin();
        Branch branch = findBranch(id);
        deletionGuard.requireUnreferenced("public.branch", id, "branch");
        auditService.record(
                "BRANCH_DELETED", "BRANCH", id.toString(),
                auditState(branch), Map.of("deleted", true), "Branch permanently deleted by administrator");
        branchRepository.delete(branch);
    }

    private Branch findBranch(UUID id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
    }

    private List<BranchDto> toDtos(List<Branch> branches) {
        Map<UUID, Department> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        return branches.stream().map(branch -> {
            Department department = departments.get(branch.getDepartmentId());
            return new BranchDto(
                    branch.getId(),
                    branch.getDepartmentId(),
                    department == null ? null : department.getCode(),
                    department == null ? null : department.getName(),
                    branch.getCode(),
                    branch.getName(),
                    branch.isActive(),
                    branch.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(Branch branch) {
        return AuditStates.map(
                "departmentId", branch.getDepartmentId(),
                "code", branch.getCode(),
                "name", branch.getName(),
                "active", branch.isActive());
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
