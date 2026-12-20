package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.BranchDto;
import com.ccmms.institution.InstitutionDtos.BranchRequest;
import com.ccmms.institution.InstitutionDtos.CodeNameRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/branches")
public class AdminBranchController {

    private final BranchService branchService;

    public AdminBranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public List<BranchDto> list() {
        return branchService.listBranches();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BranchDto create(@Valid @RequestBody BranchRequest request) {
        return branchService.createBranch(request);
    }

    @PatchMapping("/{id}")
    public BranchDto update(@PathVariable UUID id, @Valid @RequestBody CodeNameRequest request) {
        return branchService.updateBranch(id, request);
    }

    @PostMapping("/{id}/activate")
    public BranchDto activate(@PathVariable UUID id) {
        return branchService.setBranchActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public BranchDto deactivate(@PathVariable UUID id) {
        return branchService.setBranchActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        branchService.deleteBranch(id);
    }
}
