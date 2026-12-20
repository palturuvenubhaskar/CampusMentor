package com.ccmms.classmanagement;

import com.ccmms.classmanagement.ClassManagementDtos.SectionDto;
import com.ccmms.classmanagement.ClassManagementDtos.SectionRequest;
import com.ccmms.classmanagement.ClassManagementDtos.SectionUpdateRequest;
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
@RequestMapping("/api/admin/sections")
public class AdminSectionController {

    private final SectionService sectionService;

    public AdminSectionController(SectionService sectionService) {
        this.sectionService = sectionService;
    }

    @GetMapping
    public List<SectionDto> list() {
        return sectionService.listSections();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SectionDto create(@Valid @RequestBody SectionRequest request) {
        return sectionService.createSection(request);
    }

    @PatchMapping("/{id}")
    public SectionDto update(@PathVariable UUID id, @Valid @RequestBody SectionUpdateRequest request) {
        return sectionService.updateSection(id, request);
    }

    @PostMapping("/{id}/activate")
    public SectionDto activate(@PathVariable UUID id) {
        return sectionService.setSectionActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public SectionDto deactivate(@PathVariable UUID id) {
        return sectionService.setSectionActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        sectionService.deleteSection(id);
    }
}
