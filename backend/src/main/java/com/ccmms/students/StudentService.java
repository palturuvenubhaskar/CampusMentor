package com.ccmms.students;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.classmanagement.ClassSectionService;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.AppUserRepository;
import com.ccmms.identity.CcmmsUserDetailsService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.identity.IdentityDtos.TemporaryPasswordResponse;
import com.ccmms.identity.PasswordSupport;
import com.ccmms.identity.Role;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.students.StudentDtos.CreateStudentRequest;
import com.ccmms.students.StudentDtos.CreatedStudentResponse;
import com.ccmms.students.StudentDtos.EnrollmentHistoryDto;
import com.ccmms.students.StudentDtos.GuardianDto;
import com.ccmms.students.StudentDtos.StudentDocumentDto;
import com.ccmms.students.StudentDtos.StudentProfileDto;
import com.ccmms.students.StudentDtos.StudentSelfProfileDto;
import com.ccmms.students.StudentDtos.StudentSummaryDto;
import com.ccmms.students.StudentDtos.TransitionEnrollmentRequest;
import com.ccmms.students.StudentDtos.UpdateStudentRequest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class StudentService {

    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentDocumentRepository documentRepository;
    private final AppUserRepository userRepository;
    private final ClassSectionRepository classSectionRepository;
    private final ClassSectionService classSectionService;
    private final PasswordEncoder passwordEncoder;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public StudentService(
            StudentRepository studentRepository,
            GuardianRepository guardianRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentDocumentRepository documentRepository,
            AppUserRepository userRepository,
            ClassSectionRepository classSectionRepository,
            ClassSectionService classSectionService,
            PasswordEncoder passwordEncoder,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.classSectionRepository = classSectionRepository;
        this.classSectionService = classSectionService;
        this.passwordEncoder = passwordEncoder;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<StudentSummaryDto> listAdminStudents(
            UUID classSectionId, UUID departmentId, Boolean active, String query) {
        accessScopeService.requireAdmin();
        List<Student> students = studentRepository.findAllByOrderByFullNameAsc();
        return filterAndSummarize(students, classSectionId, departmentId, active, query);
    }

    @Transactional(readOnly = true)
    public StudentProfileDto getAdminStudent(UUID studentId) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        return buildProfile(student, true);
    }

    @Transactional(readOnly = true)
    public List<StudentSummaryDto> listMentorStudents(String query) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        List<StudentEnrollment> activeEnrollments = enrollmentRepository
                .findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(assignment.getClassSectionId());
        if (activeEnrollments.isEmpty()) {
            return List.of();
        }
        List<Student> students = studentRepository.findAllById(
                activeEnrollments.stream().map(StudentEnrollment::getStudentId).toList());
        return filterAndSummarize(students, assignment.getClassSectionId(), null, null, query);
    }

    @Transactional(readOnly = true)
    public StudentProfileDto getMentorStudent(UUID studentId) {
        ClassMentorAssignment assignment = accessScopeService.requireCurrentMentorAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null || !activeEnrollment.getClassSectionId().equals(assignment.getClassSectionId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildProfile(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public List<StudentSummaryDto> listHodStudents(UUID classSectionId, String query) {
        HodDepartmentAssignment hodAssignment = accessScopeService.requireCurrentHodAssignment();
        List<ClassSectionDto> deptClasses = classSectionService.listClassesForDepartment(hodAssignment.getDepartmentId());
        Set<UUID> deptClassIds = deptClasses.stream().map(ClassSectionDto::id).collect(Collectors.toSet());
        if (classSectionId != null && !deptClassIds.contains(classSectionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        if (deptClassIds.isEmpty()) {
            return List.of();
        }
        List<StudentEnrollment> activeEnrollments = classSectionId != null
                ? enrollmentRepository.findByClassSectionIdAndEndedAtIsNullOrderByRollNumberAsc(classSectionId)
                : enrollmentRepository.findByClassSectionIdInAndEndedAtIsNullOrderByRollNumberAsc(deptClassIds);
        if (activeEnrollments.isEmpty()) {
            return List.of();
        }
        List<Student> students = studentRepository.findAllById(
                activeEnrollments.stream().map(StudentEnrollment::getStudentId).toList());
        return filterAndSummarize(students, classSectionId, hodAssignment.getDepartmentId(), null, query);
    }

    @Transactional(readOnly = true)
    public StudentProfileDto getHodStudent(UUID studentId) {
        HodDepartmentAssignment hodAssignment = accessScopeService.requireCurrentHodAssignment();
        StudentEnrollment activeEnrollment = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (activeEnrollment == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassSectionDto classInfo = classSectionService
                .describeClasses(List.of(activeEnrollment.getClassSectionId()))
                .get(activeEnrollment.getClassSectionId());
        if (classInfo == null || !hodAssignment.getDepartmentId().equals(classInfo.departmentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return buildProfile(findStudent(studentId), false);
    }

    @Transactional(readOnly = true)
    public StudentSelfProfileDto getStudentSelfProfile() {
        AppUser user = accessScopeService.requireStudent();
        Student student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
        StudentProfileDto profile = buildProfile(student, false);
        return new StudentSelfProfileDto(
                profile.id(),
                profile.username(),
                profile.admissionNumber(),
                profile.fullName(),
                profile.active(),
                profile.dateOfBirth(),
                profile.gender(),
                profile.phone(),
                profile.email(),
                profile.address(),
                profile.currentEnrollment(),
                profile.enrollments(),
                profile.guardians(),
                true,
                profile.createdAt());
    }

    @Transactional
    public CreatedStudentResponse createStudent(CreateStudentRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        CreateStudentOutcome outcome = createStudentInternal(
                new CreateStudentCommand(
                        request.username(),
                        request.admissionNumber(),
                        request.fullName(),
                        request.classSectionId(),
                        request.rollNumber(),
                        request.dateOfBirth(),
                        request.gender(),
                        request.phone(),
                        request.email(),
                        request.address(),
                        request.active() == null || request.active(),
                        request.guardianName(),
                        request.guardianRelationship(),
                        request.guardianPhone(),
                        request.guardianEmail()),
                actor,
                true);
        return new CreatedStudentResponse(buildProfile(outcome.student(), true), outcome.temporaryPassword());
    }

    @Transactional
    CreateStudentOutcome createStudentInternal(
            CreateStudentCommand command, AppUser actor, boolean writeAudit) {
        String username = CcmmsUserDetailsService.normalize(command.username());
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already in use: " + username);
        }
        String admissionNumber = normalizeIdentifier(command.admissionNumber());
        if (studentRepository.existsByAdmissionNumberIgnoreCase(admissionNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Admission number is already in use: " + admissionNumber);
        }
        ClassSection classSection = classSectionRepository.findById(command.classSectionId())
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active class"));
        String rollNumber = normalizeIdentifier(command.rollNumber());
        if (enrollmentRepository.existsByClassSectionIdAndRollNumberIgnoreCaseAndEndedAtIsNull(
                classSection.getId(), rollNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Roll number is already assigned in this class: " + rollNumber);
        }
        validateDateOfBirth(command.dateOfBirth());

        String fullName = command.fullName().trim();
        String email = blankToNull(command.email());
        String temporaryPassword = PasswordSupport.generateTemporaryPassword();
        AppUser user = new AppUser(
                username,
                passwordEncoder.encode(temporaryPassword),
                fullName,
                email,
                Role.STUDENT,
                command.active(),
                true);
        userRepository.save(user);

        Student student = new Student(
                user.getId(),
                admissionNumber,
                fullName,
                command.dateOfBirth(),
                blankToNull(command.gender()),
                blankToNull(command.phone()),
                email,
                blankToNull(command.address()),
                command.active());
        studentRepository.save(student);

        StudentEnrollment enrollment = new StudentEnrollment(
                student.getId(), classSection.getId(), rollNumber, actor.getId());
        enrollmentRepository.save(enrollment);

        saveOrUpdatePrimaryGuardian(
                student.getId(),
                command.guardianName(),
                command.guardianRelationship(),
                command.guardianPhone(),
                command.guardianEmail());

        if (writeAudit) {
            auditService.record(
                    "STUDENT_CREATED", "STUDENT", student.getId().toString(),
                    null,
                    AuditStates.map(
                            "admissionNumber", student.getAdmissionNumber(),
                            "username", user.getUsername(),
                            "fullName", student.getFullName(),
                            "classSectionId", classSection.getId(),
                            "rollNumber", rollNumber,
                            "active", student.isActive()),
                    "Student record and account created by administrator");
        }
        return new CreateStudentOutcome(student, user, enrollment, temporaryPassword);
    }

    @Transactional
    public StudentProfileDto updateStudent(UUID studentId, UpdateStudentRequest request) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        AppUser user = userRepository.findById(student.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));
        validateDateOfBirth(request.dateOfBirth());

        List<Guardian> existingGuardians = guardianRepository.findByStudentIdOrderByPrimaryDescNameAsc(studentId);
        Guardian primaryBefore = existingGuardians.stream().filter(Guardian::isPrimary).findFirst().orElse(null);
        Map<String, Object> before = profileAuditState(student, primaryBefore);

        String fullName = request.fullName().trim();
        String email = blankToNull(request.email());
        student.setFullName(fullName);
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(blankToNull(request.gender()));
        student.setPhone(blankToNull(request.phone()));
        student.setEmail(email);
        student.setAddress(blankToNull(request.address()));
        studentRepository.save(student);

        user.setFullName(fullName);
        user.setEmail(email);
        userRepository.save(user);

        Guardian primaryAfter = saveOrUpdatePrimaryGuardian(
                studentId,
                request.guardianName(),
                request.guardianRelationship(),
                request.guardianPhone(),
                request.guardianEmail());

        auditService.record(
                "STUDENT_PROFILE_UPDATED", "STUDENT", student.getId().toString(),
                before, profileAuditState(student, primaryAfter),
                "Student profile details updated by administrator");
        return buildProfile(student, true);
    }

    @Transactional
    public StudentProfileDto transitionEnrollment(UUID studentId, TransitionEnrollmentRequest request) {
        AppUser actor = accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        if (!student.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Activate the student account before enrolling in a class");
        }
        ClassSection targetClass = classSectionRepository.findById(request.classSectionId())
                .filter(ClassSection::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active class"));
        String rollNumber = normalizeIdentifier(request.rollNumber());
        String reason = request.reason().trim();

        StudentEnrollment current = enrollmentRepository
                .findFirstByStudentIdAndEndedAtIsNullOrderByStartedAtDesc(studentId)
                .orElse(null);
        if (current != null
                && current.getClassSectionId().equals(targetClass.getId())
                && current.getRollNumber().equalsIgnoreCase(rollNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Student is already actively enrolled in this class with this roll number");
        }

        Map<String, Object> before = current == null
                ? null
                : AuditStates.map(
                        "enrollmentId", current.getId(),
                        "classSectionId", current.getClassSectionId(),
                        "rollNumber", current.getRollNumber());

        if (current != null) {
            current.end(reason);
            enrollmentRepository.saveAndFlush(current);
        }

        if (enrollmentRepository.existsByClassSectionIdAndRollNumberIgnoreCaseAndEndedAtIsNull(
                targetClass.getId(), rollNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Roll number is already assigned in the target class: " + rollNumber);
        }

        StudentEnrollment next = new StudentEnrollment(
                student.getId(), targetClass.getId(), rollNumber, actor.getId());
        enrollmentRepository.save(next);

        auditService.record(
                "ENROLLMENT_TRANSITIONED", "STUDENT", student.getId().toString(),
                before,
                AuditStates.map(
                        "enrollmentId", next.getId(),
                        "classSectionId", targetClass.getId(),
                        "rollNumber", rollNumber),
                reason);
        return buildProfile(student, true);
    }

    @Transactional
    public StudentProfileDto setStudentActive(UUID studentId, boolean active) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        AppUser user = userRepository.findById(student.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));
        if (student.isActive() == active && user.isActive() == active) {
            return buildProfile(student, true);
        }
        Map<String, Object> before = Map.of("active", student.isActive());
        student.setActive(active);
        user.setActive(active);
        if (!active) {
            user.bumpCredentialVersion();
        }
        studentRepository.save(student);
        userRepository.save(user);
        auditService.record(
                active ? "STUDENT_ACTIVATED" : "STUDENT_DEACTIVATED",
                "STUDENT", student.getId().toString(),
                before, Map.of("active", active),
                active ? "Student activated by administrator" : "Student deactivated by administrator");
        return buildProfile(student, true);
    }

    @Transactional
    public void deleteStudent(UUID studentId) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        deletionGuard.requireUnreferenced("public.student", studentId, "student");
        deletionGuard.requireNoAuditHistory("STUDENT", studentId, "student");
        AppUser user = userRepository.findByIdForUpdate(student.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));
        if (user.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student account role is invalid");
        }
        deletionGuard.requireUnreferenced(
                "public.app_user", user.getId(), "student account", "public.student", "public.password_reset_token");
        deletionGuard.requireNoAuditHistory("APP_USER", user.getId(), "student account");

        auditService.record(
                "STUDENT_DELETED", "STUDENT", studentId.toString(),
                AuditStates.map("userId", user.getId(), "active", student.isActive()),
                Map.of("deleted", true), "Unused student record permanently deleted by administrator");
        auditService.record(
                "USER_DELETED", "APP_USER", user.getId().toString(),
                AuditStates.map("role", user.getRole().name(), "active", user.isActive()),
                Map.of("deleted", true), "Unused student account permanently deleted by administrator");
        studentRepository.delete(student);
        studentRepository.flush();
        userRepository.delete(user);
    }

    @Transactional
    public TemporaryPasswordResponse resetStudentPassword(UUID studentId) {
        accessScopeService.requireAdmin();
        Student student = findStudent(studentId);
        AppUser user = userRepository.findById(student.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));
        String temporaryPassword = PasswordSupport.generateTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.bumpCredentialVersion();
        userRepository.save(user);
        auditService.record(
                "USER_PASSWORD_RESET", "APP_USER", user.getId().toString(),
                null, Map.of("mustChangePassword", true, "studentId", student.getId()),
                "Temporary password issued for student by administrator");
        return new TemporaryPasswordResponse(temporaryPassword);
    }

    private Guardian saveOrUpdatePrimaryGuardian(
            UUID studentId, String name, String relationship, String phone, String email) {
        String cleanName = blankToNull(name);
        String cleanRel = blankToNull(relationship);
        String cleanPhone = blankToNull(phone);
        String cleanEmail = blankToNull(email);
        List<Guardian> existing = guardianRepository.findByStudentIdOrderByPrimaryDescNameAsc(studentId);
        Guardian primary = existing.stream().filter(Guardian::isPrimary).findFirst().orElse(null);

        if (cleanName == null) {
            if (cleanPhone != null || cleanEmail != null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Guardian name is required when guardian contact details are provided");
            }
            return primary;
        }
        String resolvedRel = cleanRel == null ? "Guardian" : cleanRel;
        if (primary == null) {
            return guardianRepository.save(
                    new Guardian(studentId, cleanName, resolvedRel, cleanPhone, cleanEmail, true));
        }
        primary.setName(cleanName);
        primary.setRelationship(resolvedRel);
        primary.setPhone(cleanPhone);
        primary.setEmail(cleanEmail);
        return guardianRepository.save(primary);
    }

    private List<StudentSummaryDto> filterAndSummarize(
            List<Student> students,
            UUID classSectionId,
            UUID departmentId,
            Boolean active,
            String query) {
        if (students.isEmpty()) {
            return List.of();
        }
        Map<UUID, AppUser> users = userRepository.findAllById(
                        students.stream().map(Student::getUserId).toList())
                .stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
        Map<UUID, StudentEnrollment> activeEnrollments = new HashMap<>();
        for (StudentEnrollment enrollment : enrollmentRepository.findByEndedAtIsNull()) {
            activeEnrollments.putIfAbsent(enrollment.getStudentId(), enrollment);
        }
        Set<UUID> classIds = new HashSet<>();
        for (StudentEnrollment enrollment : activeEnrollments.values()) {
            classIds.add(enrollment.getClassSectionId());
        }
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(classIds);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        return students.stream()
                .map(student -> {
                    AppUser user = users.get(student.getUserId());
                    StudentEnrollment enrollment = activeEnrollments.get(student.getId());
                    ClassSectionDto classInfo = enrollment == null
                            ? null : classMap.get(enrollment.getClassSectionId());
                    return new StudentSummaryDto(
                            student.getId(),
                            student.getUserId(),
                            user == null ? "" : user.getUsername(),
                            student.getAdmissionNumber(),
                            student.getFullName(),
                            student.isActive(),
                            user != null && user.isMustChangePassword(),
                            enrollment == null ? null : enrollment.getClassSectionId(),
                            classInfo == null ? null : classInfo.name(),
                            classInfo == null ? null : classInfo.departmentId(),
                            classInfo == null ? null : classInfo.departmentCode(),
                            classInfo == null ? null : classInfo.departmentName(),
                            classInfo == null ? null : classInfo.branchCode(),
                            classInfo == null ? null : classInfo.semesterNumber(),
                            enrollment == null ? null : enrollment.getRollNumber(),
                            student.getCreatedAt());
                })
                .filter(dto -> active == null || dto.active() == active)
                .filter(dto -> classSectionId == null || classSectionId.equals(dto.classSectionId()))
                .filter(dto -> departmentId == null || departmentId.equals(dto.departmentId()))
                .filter(dto -> needle.isEmpty()
                        || dto.fullName().toLowerCase(Locale.ROOT).contains(needle)
                        || dto.admissionNumber().toLowerCase(Locale.ROOT).contains(needle)
                        || dto.username().toLowerCase(Locale.ROOT).contains(needle)
                        || (dto.rollNumber() != null && dto.rollNumber().toLowerCase(Locale.ROOT).contains(needle)))
                .sorted((a, b) -> {
                    String ra = a.rollNumber() == null ? "" : a.rollNumber();
                    String rb = b.rollNumber() == null ? "" : b.rollNumber();
                    int cmp = ra.compareToIgnoreCase(rb);
                    return cmp != 0 ? cmp : a.fullName().compareToIgnoreCase(b.fullName());
                })
                .toList();
    }

    private StudentProfileDto buildProfile(Student student, boolean canEdit) {
        AppUser user = userRepository.findById(student.getUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student account not found"));
        List<StudentEnrollment> rawEnrollments =
                enrollmentRepository.findByStudentIdOrderByStartedAtDesc(student.getId());
        Map<UUID, ClassSectionDto> classMap = classSectionService.describeClasses(
                rawEnrollments.stream().map(StudentEnrollment::getClassSectionId).collect(Collectors.toSet()));
        List<EnrollmentHistoryDto> enrollments = rawEnrollments.stream().map(enrollment -> {
            ClassSectionDto classInfo = classMap.get(enrollment.getClassSectionId());
            return new EnrollmentHistoryDto(
                    enrollment.getId(),
                    enrollment.getClassSectionId(),
                    classInfo == null ? "(unknown class)" : classInfo.name(),
                    classInfo == null ? null : classInfo.departmentCode(),
                    classInfo == null ? null : classInfo.departmentName(),
                    classInfo == null ? null : classInfo.branchCode(),
                    classInfo == null ? null : classInfo.branchName(),
                    classInfo == null ? null : classInfo.academicYearName(),
                    classInfo == null ? null : classInfo.semesterNumber(),
                    classInfo == null ? null : classInfo.batchName(),
                    classInfo == null ? null : classInfo.yearOfStudy(),
                    classInfo == null ? null : classInfo.sectionName(),
                    enrollment.getRollNumber(),
                    enrollment.getStartedAt(),
                    enrollment.getEndedAt(),
                    enrollment.getEndReason());
        }).toList();
        EnrollmentHistoryDto currentEnrollment = enrollments.stream()
                .filter(entry -> entry.endedAt() == null)
                .findFirst()
                .orElse(null);

        List<GuardianDto> guardians = guardianRepository
                .findByStudentIdOrderByPrimaryDescNameAsc(student.getId())
                .stream()
                .map(guardian -> new GuardianDto(
                        guardian.getId(),
                        guardian.getName(),
                        guardian.getRelationship(),
                        guardian.getPhone(),
                        guardian.getEmail(),
                        guardian.isPrimary()))
                .toList();

        List<StudentDocumentDto> documents = documentRepository
                .findByStudentIdOrderByUploadedAtDesc(student.getId())
                .stream()
                .map(doc -> new StudentDocumentDto(
                        doc.getId(),
                        doc.getCategory(),
                        doc.getOriginalFilename(),
                        doc.getContentType(),
                        doc.getSizeBytes(),
                        doc.getUploadedAt(),
                        doc.getAccessClassification()))
                .toList();

        return new StudentProfileDto(
                student.getId(),
                student.getUserId(),
                user.getUsername(),
                student.getAdmissionNumber(),
                student.getFullName(),
                student.isActive(),
                user.isMustChangePassword(),
                student.getDateOfBirth(),
                student.getGender(),
                student.getPhone(),
                student.getEmail(),
                student.getAddress(),
                currentEnrollment,
                enrollments,
                guardians,
                documents,
                canEdit,
                student.getCreatedAt());
    }

    private Student findStudent(UUID studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private static void validateDateOfBirth(LocalDate dateOfBirth) {
        if (dateOfBirth == null) {
            return;
        }
        if (dateOfBirth.isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date of birth cannot be in the future");
        }
        if (dateOfBirth.getYear() < 1900) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date of birth must be in or after 1900");
        }
    }

    private static Map<String, Object> profileAuditState(Student student, Guardian primaryGuardian) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("fullName", student.getFullName());
        state.put("dateOfBirth", student.getDateOfBirth() == null ? null : student.getDateOfBirth().toString());
        state.put("gender", student.getGender());
        state.put("phone", student.getPhone());
        state.put("email", student.getEmail());
        state.put("address", student.getAddress());
        if (primaryGuardian != null) {
            state.put("guardianName", primaryGuardian.getName());
            state.put("guardianRelationship", primaryGuardian.getRelationship());
            state.put("guardianPhone", primaryGuardian.getPhone());
            state.put("guardianEmail", primaryGuardian.getEmail());
        }
        return state;
    }

    static String normalizeIdentifier(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    record CreateStudentCommand(
            String username,
            String admissionNumber,
            String fullName,
            UUID classSectionId,
            String rollNumber,
            LocalDate dateOfBirth,
            String gender,
            String phone,
            String email,
            String address,
            boolean active,
            String guardianName,
            String guardianRelationship,
            String guardianPhone,
            String guardianEmail) {
    }

    record CreateStudentOutcome(
            Student student,
            AppUser user,
            StudentEnrollment enrollment,
            String temporaryPassword) {
    }
}
