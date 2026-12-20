package com.ccmms.classmanagement;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.AssignMentorRequest;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionRequest;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionUpdateRequest;
import com.ccmms.classmanagement.ClassManagementDtos.MentorAssignmentDto;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.AcademicYearRepository;
import com.ccmms.institution.Batch;
import com.ccmms.institution.BatchRepository;
import com.ccmms.institution.Branch;
import com.ccmms.institution.BranchRepository;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import com.ccmms.institution.Semester;
import com.ccmms.institution.SemesterRepository;
import java.util.ArrayList;
import java.util.Collection;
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
public class ClassSectionService {

    private final ClassSectionRepository classSectionRepository;
    private final SectionRepository sectionRepository;
    private final SemesterRepository semesterRepository;
    private final AcademicYearRepository academicYearRepository;
    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final BatchRepository batchRepository;
    private final ClassMentorAssignmentRepository mentorAssignmentRepository;
    private final AppUserRepository userRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public ClassSectionService(
            ClassSectionRepository classSectionRepository,
            SectionRepository sectionRepository,
            SemesterRepository semesterRepository,
            AcademicYearRepository academicYearRepository,
            BranchRepository branchRepository,
            DepartmentRepository departmentRepository,
            BatchRepository batchRepository,
            ClassMentorAssignmentRepository mentorAssignmentRepository,
            AppUserRepository userRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.classSectionRepository = classSectionRepository;
        this.sectionRepository = sectionRepository;
        this.semesterRepository = semesterRepository;
        this.academicYearRepository = academicYearRepository;
        this.branchRepository = branchRepository;
        this.departmentRepository = departmentRepository;
        this.batchRepository = batchRepository;
        this.mentorAssignmentRepository = mentorAssignmentRepository;
        this.userRepository = userRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<ClassSectionDto> listClasses() {
        accessScopeService.requireAdmin();
        return toDtos(classSectionRepository.findAllByOrderByNameAsc());
    }

    @Transactional(readOnly = true)
    public List<ClassSectionDto> listClassesForDepartment(UUID departmentId) {
        accessScopeService.requireDepartmentAccess(departmentId);
        return toDtos(classSectionRepository.findAllByOrderByNameAsc()).stream()
                .filter(dto -> departmentId.equals(dto.departmentId()))
                .toList();
    }

    /**
     * Internal read-only projection helper for downstream domain services that
     * enforce their own caller authorization before exposing results.
     */
    @Transactional(readOnly = true)
    public Map<UUID, ClassSectionDto> describeClasses(Collection<UUID> classSectionIds) {
        if (classSectionIds == null || classSectionIds.isEmpty()) {
            return Map.of();
        }
        List<ClassSection> classes = classSectionRepository.findAllById(classSectionIds);
        return toDtos(classes).stream()
                .collect(Collectors.toMap(ClassSectionDto::id, Function.identity()));
    }

    @Transactional(readOnly = true)
    public ClassSectionDto getMyClass() {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        ClassSection classSection = findClass(assignment.getClassSectionId());
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional(readOnly = true)
    public ClassSectionDto getClassForMentor(UUID classSectionId) {
        accessScopeService.requireClassAccess(classSectionId);
        ClassSection classSection = findClass(classSectionId);
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional
    public ClassSectionDto createClass(ClassSectionRequest request) {
        accessScopeService.requireAdmin();
        Section section = sectionRepository.findById(request.sectionId())
                .filter(Section::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active section"));
        Semester semester = semesterRepository.findById(request.semesterId())
                .filter(Semester::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active semester"));
        AcademicYear year = academicYearRepository.findById(semester.getAcademicYearId())
                .filter(AcademicYear::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "The selected semester belongs to an inactive academic year"));
        Batch batch = batchRepository.findById(request.batchId())
                .filter(Batch::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active batch"));
        if (classSectionRepository.existsBySectionIdAndSemesterIdAndBatchId(
                section.getId(), semester.getId(), batch.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A class already exists for this section, semester, and batch");
        }
        ClassSection classSection = new ClassSection(
                section.getId(), semester.getId(), batch.getId(), request.name().trim());
        classSectionRepository.save(classSection);
        auditService.record(
                "CLASS_CREATED", "CLASS_SECTION", classSection.getId().toString(),
                null, auditState(classSection), "Class created for academic year " + year.getName());
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional
    public ClassSectionDto updateClass(UUID id, ClassSectionUpdateRequest request) {
        accessScopeService.requireAdmin();
        ClassSection classSection = findClass(id);
        Map<String, Object> before = auditState(classSection);
        classSection.setName(request.name().trim());
        classSectionRepository.save(classSection);
        auditService.record(
                "CLASS_UPDATED", "CLASS_SECTION", classSection.getId().toString(),
                before, auditState(classSection), "Class updated");
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional
    public ClassSectionDto setClassActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        ClassSection classSection = findClass(id);
        Map<String, Object> before = Map.of("active", classSection.isActive());
        classSection.setActive(active);
        classSectionRepository.save(classSection);
        auditService.record(
                active ? "CLASS_ACTIVATED" : "CLASS_DEACTIVATED",
                "CLASS_SECTION", classSection.getId().toString(),
                before, Map.of("active", active),
                active ? "Class activated" : "Class deactivated");
        if (!active) {
            mentorAssignmentRepository
                    .findFirstByClassSectionIdAndEndedAtIsNullOrderByAssignedAtDesc(id)
                    .ifPresent(assignment -> {
                        assignment.end("Class deactivated");
                        mentorAssignmentRepository.saveAndFlush(assignment);
                        auditService.record(
                                "MENTOR_UNASSIGNED", "CLASS_SECTION", id.toString(),
                                Map.of("classSectionId", id, "mentorUserId", assignment.getMentorUserId()),
                                AuditStates.map("classSectionId", id, "mentorUserId", null),
                                "Class mentor unassigned because the class was deactivated");
                    });
        }
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional
    public void deleteClass(UUID id) {
        accessScopeService.requireAdmin();
        ClassSection classSection = findClass(id);
        deletionGuard.requireUnreferenced("public.class_section", id, "class");
        auditService.record(
                "CLASS_DELETED", "CLASS_SECTION", id.toString(),
                auditState(classSection), Map.of("deleted", true), "Class permanently deleted by administrator");
        classSectionRepository.delete(classSection);
    }

    @Transactional
    public ClassSectionDto assignMentor(UUID classId, AssignMentorRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        ClassSection classSection = findClass(classId);
        if (!classSection.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Class is inactive");
        }
        AppUser mentor = userRepository.findById(request.mentorUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active mentor account"));
        if (mentor.getRole() != Role.CLASS_MENTOR) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Only accounts with the Class Mentor role can be assigned");
        }
        if (!mentor.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected mentor account is inactive");
        }
        ClassMentorAssignment current = mentorAssignmentRepository
                .findFirstByClassSectionIdAndEndedAtIsNullOrderByAssignedAtDesc(classId).orElse(null);
        if (current != null && current.getMentorUserId().equals(mentor.getId())) {
            return toDtos(List.of(classSection)).get(0);
        }
        UUID previousMentorId = current == null ? null : current.getMentorUserId();
        if (current != null) {
            current.end("Reassigned by administrator");
            mentorAssignmentRepository.saveAndFlush(current);
        }
        mentorAssignmentRepository.findFirstByMentorUserIdAndEndedAtIsNullOrderByAssignedAtDesc(mentor.getId())
                .ifPresent(other -> {
                    other.end("Reassigned to another class");
                    mentorAssignmentRepository.saveAndFlush(other);
                    auditService.record(
                            "MENTOR_UNASSIGNED", "CLASS_SECTION", other.getClassSectionId().toString(),
                            AuditStates.map("classSectionId", other.getClassSectionId(), "mentorUserId", mentor.getId()),
                            AuditStates.map("classSectionId", other.getClassSectionId(), "mentorUserId", null),
                            "Class mentor reassigned to another class");
                });
        mentorAssignmentRepository.save(new ClassMentorAssignment(classId, mentor.getId(), actor.getId()));
        auditService.record(
                "MENTOR_ASSIGNED", "CLASS_SECTION", classId.toString(),
                AuditStates.map("classSectionId", classId, "mentorUserId", previousMentorId),
                AuditStates.map("classSectionId", classId, "mentorUserId", mentor.getId()),
                "Class mentor assignment updated by administrator");
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional
    public ClassSectionDto unassignMentor(UUID classId) {
        accessScopeService.requireAdmin();
        ClassSection classSection = findClass(classId);
        ClassMentorAssignment current = mentorAssignmentRepository
                .findFirstByClassSectionIdAndEndedAtIsNullOrderByAssignedAtDesc(classId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No class mentor is assigned to this class"));
        current.end("Unassigned by administrator");
        mentorAssignmentRepository.save(current);
        auditService.record(
                "MENTOR_UNASSIGNED", "CLASS_SECTION", classId.toString(),
                Map.of("classSectionId", classId, "mentorUserId", current.getMentorUserId()),
                AuditStates.map("classSectionId", classId, "mentorUserId", null),
                "Class mentor unassigned by administrator");
        return toDtos(List.of(classSection)).get(0);
    }

    @Transactional(readOnly = true)
    public List<MentorAssignmentDto> mentorHistory(UUID classId) {
        accessScopeService.requireAdmin();
        ClassSection classSection = findClass(classId);
        List<MentorAssignmentDto> result = new ArrayList<>();
        for (ClassMentorAssignment assignment
                : mentorAssignmentRepository.findByClassSectionIdOrderByAssignedAtDesc(classId)) {
            AppUser mentor = userRepository.findById(assignment.getMentorUserId()).orElse(null);
            result.add(new MentorAssignmentDto(
                    assignment.getId(),
                    classId,
                    classSection.getName(),
                    assignment.getMentorUserId(),
                    mentor == null ? "(deleted user)" : mentor.getFullName(),
                    mentor == null ? null : mentor.getUsername(),
                    assignment.getAssignedAt(),
                    assignment.getEndedAt(),
                    assignment.getEndReason()));
        }
        return result;
    }

    private ClassSection findClass(UUID id) {
        return classSectionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
    }

    private List<ClassSectionDto> toDtos(List<ClassSection> classes) {
        if (classes.isEmpty()) {
            return List.of();
        }
        Map<UUID, Section> sections = sectionRepository.findAll().stream()
                .collect(Collectors.toMap(Section::getId, Function.identity()));
        Map<UUID, Branch> branches = branchRepository.findAll().stream()
                .collect(Collectors.toMap(Branch::getId, Function.identity()));
        Map<UUID, Department> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        Map<UUID, Semester> semesters = semesterRepository.findAll().stream()
                .collect(Collectors.toMap(Semester::getId, Function.identity()));
        Map<UUID, AcademicYear> years = academicYearRepository.findAll().stream()
                .collect(Collectors.toMap(AcademicYear::getId, Function.identity()));
        Map<UUID, Batch> batches = batchRepository.findAll().stream()
                .collect(Collectors.toMap(Batch::getId, Function.identity()));
        Map<UUID, ClassMentorAssignment> activeAssignments = new HashMap<>();
        for (ClassMentorAssignment assignment : mentorAssignmentRepository.findByEndedAtIsNull()) {
            activeAssignments.putIfAbsent(assignment.getClassSectionId(), assignment);
        }
        Map<UUID, AppUser> mentors = userRepository.findAllById(
                        activeAssignments.values().stream().map(ClassMentorAssignment::getMentorUserId).toList())
                .stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
        return classes.stream().map(classSection -> {
            Section section = sections.get(classSection.getSectionId());
            Branch branch = section == null ? null : branches.get(section.getBranchId());
            Department department = branch == null ? null : departments.get(branch.getDepartmentId());
            Semester semester = semesters.get(classSection.getSemesterId());
            AcademicYear year = semester == null ? null : years.get(semester.getAcademicYearId());
            Batch batch = batches.get(classSection.getBatchId());
            ClassMentorAssignment assignment = activeAssignments.get(classSection.getId());
            AppUser mentor = assignment == null ? null : mentors.get(assignment.getMentorUserId());
            return new ClassSectionDto(
                    classSection.getId(),
                    classSection.getName(),
                    classSection.getSectionId(),
                    branch == null ? null : branch.getId(),
                    branch == null ? null : branch.getCode(),
                    branch == null ? null : branch.getName(),
                    department == null ? null : department.getId(),
                    department == null ? null : department.getCode(),
                    department == null ? null : department.getName(),
                    year == null ? null : year.getId(),
                    year == null ? null : year.getName(),
                    semester == null ? null : semester.getId(),
                    semester == null ? 0 : semester.getNumber(),
                    classSection.getBatchId(),
                    batch == null ? null : batch.getName(),
                    section == null ? 0 : section.getYearOfStudy(),
                    section == null ? null : section.getName(),
                    classSection.isActive(),
                    mentor == null ? null : mentor.getId(),
                    mentor == null ? null : mentor.getFullName(),
                    mentor == null ? null : mentor.getUsername(),
                    assignment == null ? null : assignment.getAssignedAt(),
                    classSection.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(ClassSection classSection) {
        return AuditStates.map(
                "name", classSection.getName(),
                "sectionId", classSection.getSectionId(),
                "semesterId", classSection.getSemesterId(),
                "batchId", classSection.getBatchId(),
                "active", classSection.isActive());
    }
}
