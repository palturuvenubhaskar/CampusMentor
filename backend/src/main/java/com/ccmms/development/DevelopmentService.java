package com.ccmms.development;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.development.DevelopmentDtos.DevelopmentRecordDto;
import com.ccmms.development.DevelopmentDtos.EvidenceFileDto;
import com.ccmms.files.FileMetadata;
import com.ccmms.files.FileMetadataRepository;
import com.ccmms.files.PrivateFileService;
import com.ccmms.files.PrivateFileService.StoredFileContent;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.students.Student;
import com.ccmms.students.StudentEnrollment;
import com.ccmms.students.StudentEnrollmentRepository;
import com.ccmms.students.StudentRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DevelopmentService {

    private final DevelopmentRecordRepository recordRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final ClassSectionService classSectionService;
    private final PrivateFileService privateFileService;
    private final FileMetadataRepository fileMetadataRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;

    public DevelopmentService(
            DevelopmentRecordRepository recordRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            ClassSectionService classSectionService,
            PrivateFileService privateFileService,
            FileMetadataRepository fileMetadataRepository,
            AccessScopeService accessScopeService,
            AuditService auditService) {
        this.recordRepository = recordRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classSectionService = classSectionService;
        this.privateFileService = privateFileService;
        this.fileMetadataRepository = fileMetadataRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DevelopmentRecordDto> listMentorStudentRecords(UUID studentId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        requireStudentInMentorClass(studentId, assignment.getClassSectionId());
        return hydrate(recordRepository.findByStudentIdOrderByCreatedAtDesc(studentId));
    }

    @Transactional(readOnly = true)
    public List<DevelopmentRecordDto> listHodStudentRecords(UUID studentId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        requireStudentInHodDepartment(studentId, hod.getDepartmentId());
        return hydrate(recordRepository.findByStudentIdOrderByCreatedAtDesc(studentId));
    }

    @Transactional(readOnly = true)
    public List<DevelopmentRecordDto> listAdminStudentRecords(UUID studentId) {
        accessScopeService.requireAdmin();
        if (!studentRepository.existsById(studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found");
        }
        return hydrate(recordRepository.findByStudentIdOrderByCreatedAtDesc(studentId));
    }

    @Transactional(readOnly = true)
    public List<DevelopmentRecordDto> listStudentSelfRecords() {
        AppUser actor = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        return hydrate(recordRepository.findByStudentIdAndPublishedTrueOrderByCreatedAtDesc(student.getId()));
    }

    @Transactional
    public DevelopmentRecordDto createRecord(
            UUID studentId,
            DevelopmentCategory category,
            String title,
            String organization,
            String outcome,
            LocalDate startDate,
            LocalDate endDate,
            String credentialId,
            String skills,
            String description,
            boolean published,
            MultipartFile evidence) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        requireStudentInMentorClass(studentId, assignment.getClassSectionId());
        validateDates(startDate, endDate);
        String cleanTitle = requireText(title, "Title is required", 200);

        UUID fileId = null;
        if (evidence != null && !evidence.isEmpty()) {
            FileMetadata metadata = privateFileService.storePrivateDocument(
                    studentId, "DEVELOPMENT_" + category.name(), evidence, mentor.getId());
            fileId = metadata.getId();
        }

        DevelopmentRecord saved = recordRepository.save(new DevelopmentRecord(
                studentId,
                assignment.getClassSectionId(),
                category,
                cleanTitle,
                trimMax(organization, 200),
                trimMax(outcome, 150),
                startDate,
                endDate,
                trimMax(credentialId, 120),
                trimMax(skills, 300),
                trimMax(description, 1500),
                published,
                fileId,
                mentor.getId(),
                mentor.getUsername()));

        auditService.record(
                "DEVELOPMENT_RECORD_CREATED",
                "DEVELOPMENT_RECORD",
                saved.getId().toString(),
                null,
                AuditStates.map(
                        "studentId", studentId,
                        "category", category.name(),
                        "title", cleanTitle,
                        "published", published),
                null);

        return hydrate(List.of(saved)).get(0);
    }

    @Transactional
    public DevelopmentRecordDto updateRecord(
            UUID recordId,
            DevelopmentCategory category,
            String title,
            String organization,
            String outcome,
            LocalDate startDate,
            LocalDate endDate,
            String credentialId,
            String skills,
            String description,
            boolean published,
            MultipartFile evidence) {
        AppUser mentor = accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        DevelopmentRecord record = findRecord(recordId);
        if (!record.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        validateDates(startDate, endDate);
        String cleanTitle = requireText(title, "Title is required", 200);

        UUID newFileId = null;
        if (evidence != null && !evidence.isEmpty()) {
            FileMetadata metadata = privateFileService.storePrivateDocument(
                    record.getStudentId(), "DEVELOPMENT_" + category.name(), evidence, mentor.getId());
            newFileId = metadata.getId();
        }

        var before = AuditStates.map(
                "title", record.getTitle(),
                "category", record.getCategory().name(),
                "published", record.isPublished());
        record.update(
                category,
                cleanTitle,
                trimMax(organization, 200),
                trimMax(outcome, 150),
                startDate,
                endDate,
                trimMax(credentialId, 120),
                trimMax(skills, 300),
                trimMax(description, 1500),
                published,
                newFileId);
        recordRepository.save(record);

        auditService.record(
                "DEVELOPMENT_RECORD_UPDATED",
                "DEVELOPMENT_RECORD",
                record.getId().toString(),
                before,
                AuditStates.map(
                        "title", record.getTitle(),
                        "category", record.getCategory().name(),
                        "published", record.isPublished()),
                null);

        return hydrate(List.of(record)).get(0);
    }

    @Transactional
    public void deleteRecord(UUID recordId) {
        accessScopeService.requireMentor();
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        DevelopmentRecord record = findRecord(recordId);
        if (!record.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        auditService.record(
                "DEVELOPMENT_RECORD_DELETED",
                "DEVELOPMENT_RECORD",
                record.getId().toString(),
                AuditStates.map("studentId", record.getStudentId(), "title", record.getTitle()),
                null,
                null);
        recordRepository.delete(record);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadMentorEvidence(UUID recordId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        DevelopmentRecord record = findRecord(recordId);
        if (!record.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadEvidence(record);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadHodEvidence(UUID recordId) {
        HodDepartmentAssignment hod = accessScopeService.requireCurrentHodAssignment();
        DevelopmentRecord record = findRecord(recordId);
        ClassSectionDto cls = classSectionService
                .describeClasses(List.of(record.getClassSectionId()))
                .get(record.getClassSectionId());
        if (cls == null || !hod.getDepartmentId().equals(cls.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadEvidence(record);
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadAdminEvidence(UUID recordId) {
        accessScopeService.requireAdmin();
        return loadEvidence(findRecord(recordId));
    }

    @Transactional(readOnly = true)
    public StoredFileContent downloadStudentEvidence(UUID recordId) {
        AppUser actor = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(actor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        DevelopmentRecord record = findRecord(recordId);
        if (!record.getStudentId().equals(student.getId()) || !record.isPublished()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return loadEvidence(record);
    }

    private StoredFileContent loadEvidence(DevelopmentRecord record) {
        if (record.getEvidenceFileId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No evidence file attached");
        }
        return privateFileService.loadAuthorizedFile(record.getEvidenceFileId());
    }

    private List<DevelopmentRecordDto> hydrate(List<DevelopmentRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Set<UUID> studentIds = records.stream().map(DevelopmentRecord::getStudentId).collect(Collectors.toSet());
        Set<UUID> classIds = records.stream().map(DevelopmentRecord::getClassSectionId).collect(Collectors.toSet());
        Set<UUID> fileIds = records.stream()
                .map(DevelopmentRecord::getEvidenceFileId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, Student> students = studentRepository.findAllById(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(classIds);
        Map<UUID, FileMetadata> files = fileIds.isEmpty()
                ? Map.of()
                : fileMetadataRepository.findAllById(fileIds).stream()
                        .collect(Collectors.toMap(FileMetadata::getId, Function.identity()));

        return records.stream().map(r -> {
            Student s = students.get(r.getStudentId());
            ClassSectionDto cls = classMap.get(r.getClassSectionId());
            FileMetadata file = r.getEvidenceFileId() == null ? null : files.get(r.getEvidenceFileId());
            return new DevelopmentRecordDto(
                    r.getId(),
                    r.getStudentId(),
                    s == null ? "(unknown)" : s.getFullName(),
                    r.getClassSectionId().toString(),
                    cls == null ? "(unknown class)" : cls.name(),
                    r.getCategory(),
                    r.getTitle(),
                    r.getOrganization(),
                    r.getOutcome(),
                    r.getStartDate(),
                    r.getEndDate(),
                    r.getCredentialId(),
                    r.getSkills(),
                    r.getDescription(),
                    r.isPublished(),
                    file == null
                            ? null
                            : new EvidenceFileDto(
                                    file.getId(),
                                    file.getOriginalFilename(),
                                    file.getContentType(),
                                    file.getSizeBytes(),
                                    file.getUploadedAt()),
                    r.getCreatedByUsername(),
                    r.getCreatedAt(),
                    r.getUpdatedAt());
        }).toList();
    }

    private void requireStudentInMentorClass(UUID studentId, UUID mentorClassSectionId) {
        StudentEnrollment active = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (active == null || !active.getClassSectionId().equals(mentorClassSectionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    private void requireStudentInHodDepartment(UUID studentId, UUID hodDepartmentId) {
        StudentEnrollment active = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (active == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassSectionDto cls = classSectionService
                .describeClasses(List.of(active.getClassSectionId()))
                .get(active.getClassSectionId());
        if (cls == null || !hodDepartmentId.equals(cls.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    private DevelopmentRecord findRecord(UUID id) {
        return recordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Development record not found"));
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "End date cannot be earlier than start date");
        }
    }

    private static String requireText(String raw, String message, int max) {
        String trimmed = trimMax(raw, max);
        if (trimmed == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return trimmed;
    }

    private static String trimMax(String raw, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > max) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Field exceeds maximum length of " + max);
        }
        return trimmed;
    }
}
