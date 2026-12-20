package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.SubjectDto;
import com.ccmms.institution.InstitutionDtos.SubjectRequest;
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
@RequestMapping("/api/admin/subjects")
public class AdminSubjectController {

    private final SubjectService subjectService;

    public AdminSubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping
    public List<SubjectDto> list() {
        return subjectService.listSubjects();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDto create(@Valid @RequestBody SubjectRequest request) {
        return subjectService.createSubject(request);
    }

    @PatchMapping("/{id}")
    public SubjectDto update(@PathVariable UUID id, @Valid @RequestBody SubjectRequest request) {
        return subjectService.updateSubject(id, request);
    }

    @PostMapping("/{id}/activate")
    public SubjectDto activate(@PathVariable UUID id) {
        return subjectService.setSubjectActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public SubjectDto deactivate(@PathVariable UUID id) {
        return subjectService.setSubjectActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        subjectService.deleteSubject(id);
    }
}
