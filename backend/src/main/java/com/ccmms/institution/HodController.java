package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.HodDepartmentOverview;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod")
public class HodController {

    private final HodService hodService;

    public HodController(HodService hodService) {
        this.hodService = hodService;
    }

    @GetMapping("/department")
    public HodDepartmentOverview myDepartment() {
        return hodService.getMyDepartment();
    }

    @GetMapping("/departments/{departmentId}")
    public HodDepartmentOverview departmentById(@PathVariable UUID departmentId) {
        return hodService.getDepartment(departmentId);
    }
}
