package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.AssignHodRequest;
import com.ccmms.institution.InstitutionDtos.CodeNameRequest;
import com.ccmms.institution.InstitutionDtos.DepartmentDto;
import com.ccmms.institution.InstitutionDtos.HodAssignmentDto;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/departments")
public class AdminDepartmentController {

    private final DepartmentService departmentService;

    public AdminDepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    public List<DepartmentDto> list() {
        return departmentService.listDepartments();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentDto create(@Valid @RequestBody CodeNameRequest request) {
        return departmentService.createDepartment(request);
    }

    @PatchMapping("/{id}")
    public DepartmentDto update(@PathVariable UUID id, @Valid @RequestBody CodeNameRequest request) {
        return departmentService.updateDepartment(id, request);
    }

    @PostMapping("/{id}/activate")
    public DepartmentDto activate(@PathVariable UUID id) {
        return departmentService.setDepartmentActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public DepartmentDto deactivate(@PathVariable UUID id) {
        return departmentService.setDepartmentActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        departmentService.deleteDepartment(id);
    }

    @PutMapping("/{id}/hod")
    public DepartmentDto assignHod(@PathVariable UUID id, @Valid @RequestBody AssignHodRequest request) {
        return departmentService.assignHod(id, request);
    }

    @DeleteMapping("/{id}/hod")
    public DepartmentDto unassignHod(@PathVariable UUID id) {
        return departmentService.unassignHod(id);
    }

    @GetMapping("/{id}/hod-history")
    public List<HodAssignmentDto> hodHistory(@PathVariable UUID id) {
        return departmentService.hodHistory(id);
    }
}
