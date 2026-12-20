package com.ccmms.identity;

import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassMentorAssignmentRepository;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.classmanagement.ClassSectionRepository;
import com.ccmms.identity.IdentityDtos.SessionUserDto;
import com.ccmms.institution.Department;
import com.ccmms.institution.DepartmentRepository;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.HodDepartmentAssignmentRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Single authority for role and scope checks. Every scoped operation calls this
 * service; route-level rules in SecurityConfig are only the first layer.
 */
@Service
public class AccessScopeService {

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final HodDepartmentAssignmentRepository hodAssignmentRepository;
    private final ClassSectionRepository classSectionRepository;
    private final ClassMentorAssignmentRepository mentorAssignmentRepository;

    public AccessScopeService(
            AppUserRepository userRepository,
            DepartmentRepository departmentRepository,
            HodDepartmentAssignmentRepository hodAssignmentRepository,
            ClassSectionRepository classSectionRepository,
            ClassMentorAssignmentRepository mentorAssignmentRepository) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.hodAssignmentRepository = hodAssignmentRepository;
        this.classSectionRepository = classSectionRepository;
        this.mentorAssignmentRepository = mentorAssignmentRepository;
    }

    public CcmmsUserPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CcmmsUserPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return principal;
    }

    public AppUser currentUser() {
        UUID userId = currentPrincipal().userId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    public AppUser requireRole(Role role) {
        AppUser user = currentUser();
        if (user.getRole() != role) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return user;
    }

    public AppUser requireAdmin() {
        return requireRole(Role.ADMIN);
    }

    public AppUser requireHod() {
        return requireRole(Role.HOD);
    }

    public AppUser requireMentor() {
        return requireRole(Role.CLASS_MENTOR);
    }

    public AppUser requireStudent() {
        return requireRole(Role.STUDENT);
    }

    @Transactional(readOnly = true)
    public Optional<HodDepartmentAssignment> findCurrentHodAssignment(UUID hodUserId) {
        return hodAssignmentRepository.findFirstByHodUserIdAndEndedAtIsNullOrderByAssignedAtDesc(hodUserId);
    }

    @Transactional(readOnly = true)
    public HodDepartmentAssignment requireCurrentHodAssignment() {
        AppUser hod = requireHod();
        return findCurrentHodAssignment(hod.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "No department is assigned to your account"));
    }

    @Transactional(readOnly = true)
    public void requireDepartmentAccess(UUID departmentId) {
        if (departmentId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        HodDepartmentAssignment assignment = requireCurrentHodAssignment();
        if (!assignment.getDepartmentId().equals(departmentId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    @Transactional(readOnly = true)
    public Optional<ClassMentorAssignment> findCurrentMentorAssignment(UUID mentorUserId) {
        return mentorAssignmentRepository.findFirstByMentorUserIdAndEndedAtIsNullOrderByAssignedAtDesc(mentorUserId);
    }

    @Transactional(readOnly = true)
    public ClassMentorAssignment requireCurrentMentorAssignment() {
        AppUser mentor = requireMentor();
        return findCurrentMentorAssignment(mentor.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "No class is assigned to your account"));
    }

    @Transactional(readOnly = true)
    public ClassMentorAssignment requireClassAccess(UUID classSectionId) {
        if (classSectionId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        ClassMentorAssignment assignment = requireCurrentMentorAssignment();
        if (!assignment.getClassSectionId().equals(classSectionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return assignment;
    }

    @Transactional(readOnly = true)
    public SessionUserDto toSessionUser(AppUser user) {
        UUID departmentId = null;
        String departmentName = null;
        UUID classSectionId = null;
        String classSectionName = null;
        if (user.getRole() == Role.HOD) {
            Optional<HodDepartmentAssignment> assignment = findCurrentHodAssignment(user.getId());
            if (assignment.isPresent()) {
                departmentId = assignment.get().getDepartmentId();
                departmentName = departmentRepository.findById(departmentId)
                        .map(Department::getName).orElse(null);
            }
        } else if (user.getRole() == Role.CLASS_MENTOR) {
            Optional<ClassMentorAssignment> assignment = findCurrentMentorAssignment(user.getId());
            if (assignment.isPresent()) {
                classSectionId = assignment.get().getClassSectionId();
                classSectionName = classSectionRepository.findById(classSectionId)
                        .map(ClassSection::getName).orElse(null);
            }
        }
        return new SessionUserDto(
                user.getId(), user.getUsername(), user.getFullName(), user.getEmail(),
                user.getRole(), user.isMustChangePassword(),
                departmentId, departmentName, classSectionId, classSectionName);
    }
}
