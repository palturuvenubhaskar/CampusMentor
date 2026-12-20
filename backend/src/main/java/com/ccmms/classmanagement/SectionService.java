package com.ccmms.classmanagement;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.SectionDto;
import com.ccmms.classmanagement.ClassManagementDtos.SectionRequest;
import com.ccmms.classmanagement.ClassManagementDtos.SectionUpdateRequest;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.institution.Branch;
import com.ccmms.institution.BranchRepository;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SectionService {

    private final SectionRepository sectionRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public SectionService(
            SectionRepository sectionRepository,
            BranchRepository branchRepository,
            DepartmentRepository departmentRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.sectionRepository = sectionRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<SectionDto> listSections() {
        accessScopeService.requireAdmin();
        return toDtos(sectionRepository.findAllByOrderByYearOfStudyAscNameAsc());
    }

    @Transactional
    public SectionDto createSection(SectionRequest request) {
        accessScopeService.requireAdmin();
        Branch branch = branchRepository.findById(request.branchId())
                .filter(Branch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active branch"));
        String name = request.name().trim();
        if (sectionRepository.existsByBranchIdAndYearOfStudyAndNameIgnoreCase(
                branch.getId(), request.yearOfStudy(), name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This section already exists for the branch and year");
        }
        Section section = new Section(branch.getId(), request.yearOfStudy(), name);
        sectionRepository.save(section);
        auditService.record(
                "SECTION_CREATED", "SECTION", section.getId().toString(),
                null, auditState(section), "Section created");
        return toDtos(List.of(section)).get(0);
    }

    @Transactional
    public SectionDto updateSection(UUID id, SectionUpdateRequest request) {
        accessScopeService.requireAdmin();
        Section section = findSection(id);
        String name = request.name().trim();
        if ((request.yearOfStudy() != section.getYearOfStudy()
                || !name.equalsIgnoreCase(section.getName()))
                && sectionRepository.existsByBranchIdAndYearOfStudyAndNameIgnoreCaseAndIdNot(
                        section.getBranchId(), request.yearOfStudy(), name, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This section already exists for the branch and year");
        }
        Map<String, Object> before = auditState(section);
        section.setYearOfStudy(request.yearOfStudy());
        section.setName(name);
        sectionRepository.save(section);
        auditService.record(
                "SECTION_UPDATED", "SECTION", section.getId().toString(),
                before, auditState(section), "Section updated");
        return toDtos(List.of(section)).get(0);
    }

    @Transactional
    public SectionDto setSectionActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Section section = findSection(id);
        Map<String, Object> before = Map.of("active", section.isActive());
        section.setActive(active);
        sectionRepository.save(section);
        auditService.record(
                active ? "SECTION_ACTIVATED" : "SECTION_DEACTIVATED",
                "SECTION", section.getId().toString(),
                before, Map.of("active", active),
                active ? "Section activated" : "Section deactivated");
        return toDtos(List.of(section)).get(0);
    }

    @Transactional
    public void deleteSection(UUID id) {
        accessScopeService.requireAdmin();
        Section section = findSection(id);
        deletionGuard.requireUnreferenced("public.section", id, "section");
        auditService.record(
                "SECTION_DELETED", "SECTION", id.toString(),
                auditState(section), Map.of("deleted", true), "Section permanently deleted by administrator");
        sectionRepository.delete(section);
    }

    private Section findSection(UUID id) {
        return sectionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
    }

    private List<SectionDto> toDtos(List<Section> sections) {
        Map<UUID, Branch> branches = branchRepository.findAll().stream()
                .collect(Collectors.toMap(Branch::getId, Function.identity()));
        Map<UUID, Department> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        return sections.stream().map(section -> {
            Branch branch = branches.get(section.getBranchId());
            Department department = branch == null ? null : departments.get(branch.getDepartmentId());
            String branchCode = branch == null ? "" : branch.getCode();
            String displayName = branchCode + " · Year " + section.getYearOfStudy()
                    + " · Section " + section.getName();
            return new SectionDto(
                    section.getId(),
                    section.getBranchId(),
                    branchCode,
                    branch == null ? null : branch.getName(),
                    branch == null ? null : branch.getDepartmentId(),
                    department == null ? null : department.getCode(),
                    department == null ? null : department.getName(),
                    section.getYearOfStudy(),
                    section.getName(),
                    displayName,
                    section.isActive(),
                    section.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(Section section) {
        return AuditStates.map(
                "branchId", section.getBranchId(),
                "yearOfStudy", section.getYearOfStudy(),
                "name", section.getName(),
                "active", section.isActive());
    }
}
