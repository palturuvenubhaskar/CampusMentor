package com.ccmms.identity;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassMentorAssignmentRepository;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.identity.IdentityDtos.CreateUserRequest;
import com.ccmms.identity.IdentityDtos.CreatedUserResponse;
import com.ccmms.identity.IdentityDtos.TemporaryPasswordResponse;
import com.ccmms.identity.IdentityDtos.UpdateUserRequest;
import com.ccmms.identity.IdentityDtos.UserDto;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.HodDepartmentAssignmentRepository;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private final AppUserRepository userRepository;
    private final FacultyProfileRepository facultyProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final HodDepartmentAssignmentRepository hodAssignmentRepository;
    private final ClassMentorAssignmentRepository mentorAssignmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public UserService(
            AppUserRepository userRepository,
            FacultyProfileRepository facultyProfileRepository,
            DepartmentRepository departmentRepository,
            HodDepartmentAssignmentRepository hodAssignmentRepository,
            ClassMentorAssignmentRepository mentorAssignmentRepository,
            ClassSectionRepository classSectionRepository,
            PasswordEncoder passwordEncoder,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.userRepository = userRepository;
        this.facultyProfileRepository = facultyProfileRepository;
        this.departmentRepository = departmentRepository;
        this.hodAssignmentRepository = hodAssignmentRepository;
        this.mentorAssignmentRepository = mentorAssignmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.passwordEncoder = passwordEncoder;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<UserDto> listUsers(Role roleFilter) {
        accessScopeService.requireAdmin();
        List<AppUser> users = roleFilter == null
                ? userRepository.findAllByOrderByFullNameAsc()
                : userRepository.findByRoleOrderByFullNameAsc(roleFilter);
        return toDtos(users);
    }

    @Transactional(readOnly = true)
    public List<UserDto> listFacultyInDepartment(UUID departmentId) {
        accessScopeService.requireDepartmentAccess(departmentId);
        List<UUID> userIds = facultyProfileRepository.findByDepartmentId(departmentId).stream()
                .map(FacultyProfile::getUserId)
                .toList();
        if (userIds.isEmpty()) {
            return List.of();
        }
        List<AppUser> users = userRepository.findAllById(userIds).stream()
                .sorted((a, b) -> a.getFullName().compareToIgnoreCase(b.getFullName()))
                .toList();
        return toDtos(users);
    }

    @Transactional
    public CreatedUserResponse createUser(CreateUserRequest request) {
        accessScopeService.requireAdmin();
        if (request.role() != Role.HOD && request.role() != Role.CLASS_MENTOR) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only HOD and faculty accounts can be created here; student accounts are created with student records");
        }
        String username = CcmmsUserDetailsService.normalize(request.username());
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already in use");
        }
        Department department = departmentRepository.findById(request.departmentId())
                .filter(Department::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active department"));
        String employeeCode = request.employeeCode().trim().toUpperCase(Locale.ROOT);
        if (facultyProfileRepository.existsByEmployeeCodeIgnoreCase(employeeCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee code is already in use");
        }
        String temporaryPassword = PasswordSupport.generateTemporaryPassword();
        boolean active = request.active() == null || request.active();
        AppUser user = new AppUser(
                username,
                passwordEncoder.encode(temporaryPassword),
                request.fullName().trim(),
                blankToNull(request.email()),
                request.role(),
                active,
                true);
        userRepository.save(user);
        FacultyProfile profile = new FacultyProfile(
                user.getId(), employeeCode, blankToNull(request.designation()), department.getId());
        facultyProfileRepository.save(profile);
        auditService.record(
                "USER_CREATED", "APP_USER", user.getId().toString(),
                null, auditState(user, profile), "Account created with a temporary password");
        return new CreatedUserResponse(toDtos(List.of(user)).get(0), temporaryPassword);
    }

    @Transactional
    public UserDto updateUser(UUID userId, UpdateUserRequest request) {
        accessScopeService.requireAdmin();
        AppUser user = findUser(userId);
        if (user.getRole() != Role.HOD && user.getRole() != Role.CLASS_MENTOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only HOD and faculty accounts can be edited");
        }
        FacultyProfile profile = facultyProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Faculty profile not found"));
        Department department = departmentRepository.findById(request.departmentId())
                .filter(Department::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Select an active department"));
        String employeeCode = request.employeeCode().trim().toUpperCase(Locale.ROOT);
        if (!employeeCode.equalsIgnoreCase(profile.getEmployeeCode())
                && facultyProfileRepository.existsByEmployeeCodeIgnoreCase(employeeCode)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee code is already in use");
        }
        Map<String, Object> before = auditState(user, profile);
        user.setFullName(request.fullName().trim());
        user.setEmail(blankToNull(request.email()));
        profile.setEmployeeCode(employeeCode);
        profile.setDesignation(blankToNull(request.designation()));
        profile.setDepartmentId(department.getId());
        userRepository.save(user);
        facultyProfileRepository.save(profile);
        auditService.record(
                "USER_UPDATED", "APP_USER", user.getId().toString(),
                before, auditState(user, profile), "Account details updated by administrator");
        return toDtos(List.of(user)).get(0);
    }

    @Transactional
    public UserDto setActive(UUID userId, boolean active) {
        AppUser actor = accessScopeService.requireAdmin();
        AppUser user = findUser(userId);
        if (!active && user.getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot deactivate your own account");
        }
        if (user.isActive() == active) {
            return toDtos(List.of(user)).get(0);
        }
        Map<String, Object> before = Map.of("active", user.isActive());
        user.setActive(active);
        if (!active) {
            user.bumpCredentialVersion();
        }
        userRepository.save(user);
        auditService.record(
                active ? "USER_ACTIVATED" : "USER_DEACTIVATED",
                "APP_USER", user.getId().toString(),
                before, Map.of("active", active),
                active ? "Account activated by administrator" : "Account deactivated by administrator");
        if (!active) {
            if (user.getRole() == Role.HOD) {
                hodAssignmentRepository
                        .findFirstByHodUserIdAndEndedAtIsNullOrderByAssignedAtDesc(user.getId())
                        .ifPresent(assignment -> {
                            assignment.end("Account deactivated");
                            hodAssignmentRepository.saveAndFlush(assignment);
                            auditService.record(
                                    "HOD_UNASSIGNED", "DEPARTMENT", assignment.getDepartmentId().toString(),
                                    AuditStates.map("departmentId", assignment.getDepartmentId(), "hodUserId", user.getId()),
                                    AuditStates.map("departmentId", assignment.getDepartmentId(), "hodUserId", null),
                                    "HOD unassigned because the account was deactivated");
                        });
            } else if (user.getRole() == Role.CLASS_MENTOR) {
                mentorAssignmentRepository
                        .findFirstByMentorUserIdAndEndedAtIsNullOrderByAssignedAtDesc(user.getId())
                        .ifPresent(assignment -> {
                            assignment.end("Account deactivated");
                            mentorAssignmentRepository.saveAndFlush(assignment);
                            auditService.record(
                                    "MENTOR_UNASSIGNED", "CLASS_SECTION", assignment.getClassSectionId().toString(),
                                    AuditStates.map("classSectionId", assignment.getClassSectionId(), "mentorUserId", user.getId()),
                                    AuditStates.map("classSectionId", assignment.getClassSectionId(), "mentorUserId", null),
                                    "Class mentor unassigned because the account was deactivated");
                        });
            }
        }
        return toDtos(List.of(user)).get(0);
    }

    @Transactional
    public TemporaryPasswordResponse resetPassword(UUID userId) {
        AppUser actor = accessScopeService.requireAdmin();
        AppUser user = findUser(userId);
        if (user.getId().equals(actor.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Use Change password for your own account");
        }
        String temporaryPassword = PasswordSupport.generateTemporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.bumpCredentialVersion();
        userRepository.save(user);
        auditService.record(
                "USER_PASSWORD_RESET", "APP_USER", user.getId().toString(),
                null, Map.of("mustChangePassword", true),
                "Temporary password issued by administrator");
        return new TemporaryPasswordResponse(temporaryPassword);
    }

    @Transactional
    public void deleteUser(UUID userId) {
        AppUser actor = accessScopeService.requireAdmin();
        AppUser user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account");
        }
        if (user.getRole() != Role.HOD && user.getRole() != Role.CLASS_MENTOR) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Only HOD and Class Mentor accounts can be permanently deleted here");
        }
        deletionGuard.requireUnreferenced(
                "public.app_user", userId, "user", "public.faculty_profile", "public.password_reset_token");

        FacultyProfile profile = facultyProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Faculty profile not found"));
        auditService.record(
                "USER_DELETED", "APP_USER", user.getId().toString(),
                auditState(user, profile), Map.of("deleted", true),
                "Account permanently deleted by administrator; audit history retained");
        facultyProfileRepository.delete(profile);
        facultyProfileRepository.flush();
        userRepository.delete(user);
    }

    private AppUser findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private List<UserDto> toDtos(List<AppUser> users) {
        if (users.isEmpty()) {
            return List.of();
        }
        Map<UUID, FacultyProfile> profiles = facultyProfileRepository.findAll().stream()
                .collect(Collectors.toMap(FacultyProfile::getUserId, Function.identity()));
        Map<UUID, Department> departments = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Function.identity()));
        Map<UUID, HodDepartmentAssignment> hodAssignments = new HashMap<>();
        for (HodDepartmentAssignment assignment : hodAssignmentRepository.findByEndedAtIsNull()) {
            hodAssignments.putIfAbsent(assignment.getHodUserId(), assignment);
        }
        Map<UUID, ClassMentorAssignment> mentorAssignments = new HashMap<>();
        for (ClassMentorAssignment assignment : mentorAssignmentRepository.findByEndedAtIsNull()) {
            mentorAssignments.putIfAbsent(assignment.getMentorUserId(), assignment);
        }
        Map<UUID, ClassSection> classSections = new HashMap<>();
        for (ClassSection classSection : classSectionRepository.findAll()) {
            classSections.put(classSection.getId(), classSection);
        }
        return users.stream().map(user -> {
            FacultyProfile profile = profiles.get(user.getId());
            UUID departmentId = profile == null ? null : profile.getDepartmentId();
            Department department = departmentId == null ? null : departments.get(departmentId);
            ClassMentorAssignment mentorAssignment = mentorAssignments.get(user.getId());
            ClassSection mentorClass = mentorAssignment == null
                    ? null : classSections.get(mentorAssignment.getClassSectionId());
            HodDepartmentAssignment hodAssignment = hodAssignments.get(user.getId());
            Department hodDepartment = hodAssignment == null
                    ? null : departments.get(hodAssignment.getDepartmentId());
            return new UserDto(
                    user.getId(),
                    user.getUsername(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getRole(),
                    user.isActive(),
                    user.isMustChangePassword(),
                    profile == null ? null : profile.getEmployeeCode(),
                    profile == null ? null : profile.getDesignation(),
                    departmentId,
                    department == null ? null : department.getName(),
                    mentorClass == null ? null : mentorClass.getId(),
                    mentorClass == null ? null : mentorClass.getName(),
                    hodDepartment == null ? null : hodDepartment.getId(),
                    hodDepartment == null ? null : hodDepartment.getName(),
                    user.getCreatedAt());
        }).toList();
    }

    private static Map<String, Object> auditState(AppUser user, FacultyProfile profile) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("username", user.getUsername());
        state.put("fullName", user.getFullName());
        state.put("email", user.getEmail());
        state.put("role", user.getRole().name());
        state.put("active", user.isActive());
        state.put("employeeCode", profile.getEmployeeCode());
        state.put("designation", profile.getDesignation());
        state.put("departmentId", profile.getDepartmentId());
        return state;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
