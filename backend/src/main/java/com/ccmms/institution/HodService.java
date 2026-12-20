package com.ccmms.institution;

import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.UserService;
import com.ccmms.institution.InstitutionDtos.HodDepartmentOverview;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HodService {

    private final AccessScopeService accessScopeService;
    private final DepartmentRepository departmentRepository;
    private final BranchService branchService;
    private final ClassSectionService classSectionService;
    private final UserService userService;

    public HodService(
            AccessScopeService accessScopeService,
            DepartmentRepository departmentRepository,
            BranchService branchService,
            ClassSectionService classSectionService,
            UserService userService) {
        this.accessScopeService = accessScopeService;
        this.departmentRepository = departmentRepository;
        this.branchService = branchService;
        this.classSectionService = classSectionService;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public HodDepartmentOverview getMyDepartment() {
        AppUser hod = accessScopeService.requireHod();
        HodDepartmentAssignment assignment = accessScopeService.requireCurrentHodAssignment();
        return buildOverview(assignment.getDepartmentId(), hod);
    }

    @Transactional(readOnly = true)
    public HodDepartmentOverview getDepartment(UUID departmentId) {
        AppUser hod = accessScopeService.requireHod();
        accessScopeService.requireDepartmentAccess(departmentId);
        return buildOverview(departmentId, hod);
    }

    private HodDepartmentOverview buildOverview(UUID departmentId, AppUser hod) {
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
        return new HodDepartmentOverview(
                department.getId(),
                department.getCode(),
                department.getName(),
                hod.getFullName(),
                hod.getUsername(),
                branchService.listBranchesForDepartment(departmentId),
                classSectionService.listClassesForDepartment(departmentId),
                userService.listFacultyInDepartment(departmentId));
    }
}
