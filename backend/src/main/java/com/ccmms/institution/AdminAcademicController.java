package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.AcademicYearDto;
import com.ccmms.institution.InstitutionDtos.AcademicYearRequest;
import com.ccmms.institution.InstitutionDtos.SemesterDto;
import com.ccmms.institution.InstitutionDtos.SemesterRequest;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminAcademicController {

    private final AcademicYearService academicYearService;

    public AdminAcademicController(AcademicYearService academicYearService) {
        this.academicYearService = academicYearService;
    }

    @GetMapping("/academic-years")
    public List<AcademicYearDto> listYears() {
        return academicYearService.listAcademicYears();
    }

    @PostMapping("/academic-years")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademicYearDto createYear(@Valid @RequestBody AcademicYearRequest request) {
        return academicYearService.createAcademicYear(request);
    }

    @PatchMapping("/academic-years/{id}")
    public AcademicYearDto updateYear(
            @PathVariable UUID id, @Valid @RequestBody AcademicYearRequest request) {
        return academicYearService.updateAcademicYear(id, request);
    }

    @PostMapping("/academic-years/{id}/activate")
    public AcademicYearDto activateYear(@PathVariable UUID id) {
        return academicYearService.setAcademicYearActive(id, true);
    }

    @PostMapping("/academic-years/{id}/deactivate")
    public AcademicYearDto deactivateYear(@PathVariable UUID id) {
        return academicYearService.setAcademicYearActive(id, false);
    }

    @DeleteMapping("/academic-years/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteYear(@PathVariable UUID id) {
        academicYearService.deleteAcademicYear(id);
    }

    @GetMapping("/semesters")
    public List<SemesterDto> listSemesters(@RequestParam(required = false) UUID academicYearId) {
        return academicYearService.listSemesters(academicYearId);
    }

    @PostMapping("/semesters")
    @ResponseStatus(HttpStatus.CREATED)
    public SemesterDto createSemester(@Valid @RequestBody SemesterRequest request) {
        return academicYearService.createSemester(request);
    }

    @PatchMapping("/semesters/{id}")
    public SemesterDto updateSemester(
            @PathVariable UUID id, @Valid @RequestBody SemesterRequest request) {
        return academicYearService.updateSemester(id, request);
    }

    @PostMapping("/semesters/{id}/activate")
    public SemesterDto activateSemester(@PathVariable UUID id) {
        return academicYearService.setSemesterActive(id, true);
    }

    @PostMapping("/semesters/{id}/deactivate")
    public SemesterDto deactivateSemester(@PathVariable UUID id) {
        return academicYearService.setSemesterActive(id, false);
    }

    @DeleteMapping("/semesters/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSemester(@PathVariable UUID id) {
        academicYearService.deleteSemester(id);
    }
}
