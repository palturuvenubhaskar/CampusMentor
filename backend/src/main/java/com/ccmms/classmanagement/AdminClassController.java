package com.ccmms.classmanagement;

import com.ccmms.classmanagement.ClassManagementDtos.AssignMentorRequest;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionRequest;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionUpdateRequest;
import com.ccmms.classmanagement.ClassManagementDtos.MentorAssignmentDto;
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
@RequestMapping("/api/admin/classes")
public class AdminClassController {

    private final ClassSectionService classSectionService;

    public AdminClassController(ClassSectionService classSectionService) {
        this.classSectionService = classSectionService;
    }

    @GetMapping
    public List<ClassSectionDto> list() {
        return classSectionService.listClasses();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClassSectionDto create(@Valid @RequestBody ClassSectionRequest request) {
        return classSectionService.createClass(request);
    }

    @PatchMapping("/{id}")
    public ClassSectionDto update(
            @PathVariable UUID id, @Valid @RequestBody ClassSectionUpdateRequest request) {
        return classSectionService.updateClass(id, request);
    }

    @PostMapping("/{id}/activate")
    public ClassSectionDto activate(@PathVariable UUID id) {
        return classSectionService.setClassActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public ClassSectionDto deactivate(@PathVariable UUID id) {
        return classSectionService.setClassActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        classSectionService.deleteClass(id);
    }

    @PutMapping("/{id}/mentor")
    public ClassSectionDto assignMentor(
            @PathVariable UUID id, @Valid @RequestBody AssignMentorRequest request) {
        return classSectionService.assignMentor(id, request);
    }

    @DeleteMapping("/{id}/mentor")
    public ClassSectionDto unassignMentor(@PathVariable UUID id) {
        return classSectionService.unassignMentor(id);
    }

    @GetMapping("/{id}/mentor-assignments")
    public List<MentorAssignmentDto> mentorHistory(@PathVariable UUID id) {
        return classSectionService.mentorHistory(id);
    }
}
