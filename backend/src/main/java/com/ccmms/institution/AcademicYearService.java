package com.ccmms.institution;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.institution.InstitutionDtos.AcademicYearDto;
import com.ccmms.institution.InstitutionDtos.AcademicYearRequest;
import com.ccmms.institution.InstitutionDtos.SemesterDto;
import com.ccmms.institution.InstitutionDtos.SemesterRequest;
import java.util.HashMap;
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
public class AcademicYearService {

    private final AcademicYearRepository academicYearRepository;
    private final SemesterRepository semesterRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public AcademicYearService(
            AcademicYearRepository academicYearRepository,
            SemesterRepository semesterRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.academicYearRepository = academicYearRepository;
        this.semesterRepository = semesterRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<AcademicYearDto> listAcademicYears() {
        accessScopeService.requireAdmin();
        return academicYearRepository.findAllByOrderByStartDateDesc().stream()
                .map(AcademicYearService::toDto).toList();
    }

    @Transactional
    public AcademicYearDto createAcademicYear(AcademicYearRequest request) {
        accessScopeService.requireAdmin();
        String name = request.name().trim();
        if (!request.endDate().isAfter(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be after start date");
        }
        if (academicYearRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Academic year name is already in use");
        }
        AcademicYear year = new AcademicYear(name, request.startDate(), request.endDate());
        academicYearRepository.save(year);
        auditService.record(
                "ACADEMIC_YEAR_CREATED", "ACADEMIC_YEAR", year.getId().toString(),
                null, auditState(year), "Academic year created");
        return toDto(year);
    }

    @Transactional
    public AcademicYearDto updateAcademicYear(UUID id, AcademicYearRequest request) {
        accessScopeService.requireAdmin();
        AcademicYear year = findAcademicYear(id);
        String name = request.name().trim();
        if (!request.endDate().isAfter(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be after start date");
        }
        if (!name.equalsIgnoreCase(year.getName())
                && academicYearRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Academic year name is already in use");
        }
        Map<String, Object> before = auditState(year);
        year.setName(name);
        year.setStartDate(request.startDate());
        year.setEndDate(request.endDate());
        academicYearRepository.save(year);
        auditService.record(
                "ACADEMIC_YEAR_UPDATED", "ACADEMIC_YEAR", year.getId().toString(),
                before, auditState(year), "Academic year updated");
        return toDto(year);
    }

    @Transactional
    public AcademicYearDto setAcademicYearActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        AcademicYear year = findAcademicYear(id);
        Map<String, Object> before = Map.of("active", year.isActive());
        year.setActive(active);
        academicYearRepository.save(year);
        auditService.record(
                active ? "ACADEMIC_YEAR_ACTIVATED" : "ACADEMIC_YEAR_DEACTIVATED",
                "ACADEMIC_YEAR", year.getId().toString(),
                before, Map.of("active", active),
                active ? "Academic year activated" : "Academic year deactivated");
        return toDto(year);
    }

    @Transactional(readOnly = true)
    public List<SemesterDto> listSemesters(UUID academicYearId) {
        accessScopeService.requireAdmin();
        List<Semester> semesters = academicYearId == null
                ? semesterRepository.findAll()
                : semesterRepository.findByAcademicYearIdOrderByNumberAsc(academicYearId);
        Map<UUID, AcademicYear> years = academicYearRepository.findAll().stream()
                .collect(Collectors.toMap(AcademicYear::getId, Function.identity()));
        return semesters.stream()
                .sorted((a, b) -> {
                    AcademicYear ya = years.get(a.getAcademicYearId());
                    AcademicYear yb = years.get(b.getAcademicYearId());
                    int compare = (yb == null ? "" : yb.getName()).compareTo(ya == null ? "" : ya.getName());
                    return compare != 0 ? compare : Integer.compare(a.getNumber(), b.getNumber());
                })
                .map(semester -> toSemesterDto(semester, years.get(semester.getAcademicYearId())))
                .toList();
    }

    @Transactional
    public SemesterDto createSemester(SemesterRequest request) {
        accessScopeService.requireAdmin();
        AcademicYear year = academicYearRepository.findById(request.academicYearId())
                .filter(AcademicYear::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active academic year"));
        if (semesterRepository.existsByAcademicYearIdAndNumber(year.getId(), request.number())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This semester number already exists in the selected academic year");
        }
        Semester semester = new Semester(year.getId(), request.number());
        semesterRepository.save(semester);
        auditService.record(
                "SEMESTER_CREATED", "SEMESTER", semester.getId().toString(),
                null, AuditStates.map(
                        "academicYearId", year.getId(), "number", semester.getNumber(), "active", true),
                "Semester created");
        return toSemesterDto(semester, year);
    }

    @Transactional
    public SemesterDto updateSemester(UUID id, SemesterRequest request) {
        accessScopeService.requireAdmin();
        Semester semester = findSemester(id);
        AcademicYear year = academicYearRepository.findById(request.academicYearId())
                .filter(AcademicYear::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active academic year"));
        if ((!year.getId().equals(semester.getAcademicYearId()) || request.number() != semester.getNumber())
                && semesterRepository.existsByAcademicYearIdAndNumberAndIdNot(
                        year.getId(), request.number(), id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This semester number already exists in the selected academic year");
        }
        Map<String, Object> before = AuditStates.map(
                "academicYearId", semester.getAcademicYearId(),
                "number", semester.getNumber());
        semester.setAcademicYearId(year.getId());
        semester.setNumber(request.number());
        semesterRepository.save(semester);
        auditService.record(
                "SEMESTER_UPDATED", "SEMESTER", semester.getId().toString(),
                before, AuditStates.map(
                        "academicYearId", year.getId(), "number", semester.getNumber()),
                "Semester updated");
        return toSemesterDto(semester, year);
    }

    @Transactional
    public SemesterDto setSemesterActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Semester semester = findSemester(id);
        Map<String, Object> before = Map.of("active", semester.isActive());
        semester.setActive(active);
        semesterRepository.save(semester);
        auditService.record(
                active ? "SEMESTER_ACTIVATED" : "SEMESTER_DEACTIVATED",
                "SEMESTER", semester.getId().toString(),
                before, Map.of("active", active),
                active ? "Semester activated" : "Semester deactivated");
        AcademicYear year = academicYearRepository.findById(semester.getAcademicYearId()).orElse(null);
        return toSemesterDto(semester, year);
    }

    @Transactional
    public void deleteAcademicYear(UUID id) {
        accessScopeService.requireAdmin();
        AcademicYear year = findAcademicYear(id);
        deletionGuard.requireUnreferenced("public.academic_year", id, "academic year");
        auditService.record(
                "ACADEMIC_YEAR_DELETED", "ACADEMIC_YEAR", id.toString(),
                auditState(year), Map.of("deleted", true), "Academic year permanently deleted by administrator");
        academicYearRepository.delete(year);
    }

    @Transactional
    public void deleteSemester(UUID id) {
        accessScopeService.requireAdmin();
        Semester semester = findSemester(id);
        deletionGuard.requireUnreferenced("public.semester", id, "semester");
        auditService.record(
                "SEMESTER_DELETED", "SEMESTER", id.toString(),
                AuditStates.map(
                        "academicYearId", semester.getAcademicYearId(),
                        "number", semester.getNumber(),
                        "active", semester.isActive()),
                Map.of("deleted", true), "Semester permanently deleted by administrator");
        semesterRepository.delete(semester);
    }

    private AcademicYear findAcademicYear(UUID id) {
        return academicYearRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Academic year not found"));
    }

    private Semester findSemester(UUID id) {
        return semesterRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Semester not found"));
    }

    private static AcademicYearDto toDto(AcademicYear year) {
        return new AcademicYearDto(
                year.getId(), year.getName(), year.getStartDate(), year.getEndDate(),
                year.isActive(), year.getCreatedAt());
    }

    private static SemesterDto toSemesterDto(Semester semester, AcademicYear year) {
        return new SemesterDto(
                semester.getId(),
                semester.getAcademicYearId(),
                year == null ? null : year.getName(),
                semester.getNumber(),
                semester.isActive(),
                semester.getCreatedAt());
    }

    private static Map<String, Object> auditState(AcademicYear year) {
        return AuditStates.map(
                "name", year.getName(),
                "startDate", year.getStartDate().toString(),
                "endDate", year.getEndDate().toString(),
                "active", year.isActive());
    }
}
