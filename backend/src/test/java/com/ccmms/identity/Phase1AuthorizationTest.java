package com.ccmms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.Batch;
import com.ccmms.institution.Branch;
import com.ccmms.institution.Department;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.Semester;
import com.ccmms.support.IntegrationTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class Phase1AuthorizationTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private AppUser mentorB;
    private AppUser student;
    private Department deptA;
    private Department deptB;
    private ClassSection classA;
    private ClassSection classB;

    @BeforeEach
    void setUp() {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        hodA = createUserEntity(unique("hoda"), PASSWORD, Role.HOD, false);
        mentorA = createUserEntity(unique("mentora"), PASSWORD, Role.CLASS_MENTOR, false);
        mentorB = createUserEntity(unique("mentorb"), PASSWORD, Role.CLASS_MENTOR, false);
        student = createUserEntity(unique("student"), PASSWORD, Role.STUDENT, false);

        deptA = saveDepartment("CS");
        deptB = saveDepartment("EC");
        Branch branchA = saveBranch(deptA, "CSE");
        Branch branchB = saveBranch(deptB, "ECE");
        AcademicYear year = saveAcademicYear("2026-2027");
        Semester semester = saveSemester(year, 3);
        Batch batch = saveBatch("2026-2030");
        classA = saveClass(saveSection(branchA, 2, "A"), semester, batch, "CSE Year 2 Sem 3 A");
        classB = saveClass(saveSection(branchB, 2, "A"), semester, batch, "ECE Year 2 Sem 3 A");

        facultyProfileRepository.saveAndFlush(new FacultyProfile(
                mentorA.getId(), unique("EMP"), "Assistant Professor", deptA.getId()));
        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(
                new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
    }

    @Test
    void adminEndpointsAreRejectedForNonAdminRoles() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession studentSession = login(student.getUsername(), PASSWORD);

        getJson("/api/admin/departments", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        getJson("/api/admin/users", adminSession).andExpect(status().isOk());
        getJson("/api/admin/classes", adminSession).andExpect(status().isOk());
        getJson("/api/admin/audit-logs", adminSession).andExpect(status().isOk());

        for (MockHttpSession session : List.of(hodSession, mentorSession, studentSession)) {
            getJson("/api/admin/departments", session).andExpect(status().isForbidden());
            getJson("/api/admin/users", session).andExpect(status().isForbidden());
            getJson("/api/admin/audit-logs", session).andExpect(status().isForbidden());
            postJson("/api/admin/departments", Map.of("code", "ME", "name", "Mechanical"), session)
                    .andExpect(status().isForbidden());
        }
        getJson("/api/admin/departments", null).andExpect(status().isUnauthorized());
    }

    @Test
    void hodSeesOnlyAssignedDepartmentAndTamperedIdIsRejected() throws Exception {
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession studentSession = login(student.getUsername(), PASSWORD);

        getJson("/api/hod/department", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentCode").value("CS"))
                .andExpect(jsonPath("$.classes.length()").value(1))
                .andExpect(jsonPath("$.classes[0].id").value(classA.getId().toString()))
                .andExpect(jsonPath("$.faculty.length()").value(1))
                .andExpect(jsonPath("$.faculty[0].username").value(mentorA.getUsername()));

        getJson("/api/hod/departments/" + deptA.getId(), hodSession).andExpect(status().isOk());
        getJson("/api/hod/departments/" + deptB.getId(), hodSession)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        getJson("/api/hod/department", mentorSession).andExpect(status().isForbidden());
        getJson("/api/hod/department", studentSession).andExpect(status().isForbidden());
        getJson("/api/hod/department", null).andExpect(status().isUnauthorized());
    }

    @Test
    void mentorSeesOnlyAssignedClassAndTamperedIdIsRejected() throws Exception {
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession studentSession = login(student.getUsername(), PASSWORD);

        getJson("/api/mentor/class", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(classA.getId().toString()))
                .andExpect(jsonPath("$.mentorUserId").value(mentorA.getId().toString()));
        getJson("/api/mentor/classes/" + classA.getId(), mentorSession).andExpect(status().isOk());
        getJson("/api/mentor/classes/" + classB.getId(), mentorSession)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        getJson("/api/mentor/class", hodSession).andExpect(status().isForbidden());
        getJson("/api/mentor/class", studentSession).andExpect(status().isForbidden());
    }

    @Test
    void studentShellUsesOwnIdentityOnly() throws Exception {
        MockHttpSession studentSession = login(student.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        getJson("/api/student/me", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(student.getUsername()))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        getJson("/api/student/me", mentorSession).andExpect(status().isForbidden());
        getJson("/api/student/me", null).andExpect(status().isUnauthorized());
    }

    @Test
    void reassigningHodTakesEffectImmediatelyAndKeepsHistory() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);

        putJson("/api/admin/departments/" + deptB.getId() + "/hod",
                Map.of("hodUserId", hodA.getId()), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hodUserId").value(hodA.getId().toString()));

        getJson("/api/hod/department", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentCode").value("EC"));
        getJson("/api/hod/departments/" + deptA.getId(), hodSession).andExpect(status().isForbidden());
        getJson("/api/hod/departments/" + deptB.getId(), hodSession).andExpect(status().isOk());

        List<HodDepartmentAssignment> deptAHistory =
                hodAssignmentRepository.findByDepartmentIdOrderByAssignedAtDesc(deptA.getId());
        assertThat(deptAHistory).hasSize(1);
        assertThat(deptAHistory.get(0).getEndedAt()).isNotNull();
        List<HodDepartmentAssignment> active = hodAssignmentRepository.findByEndedAtIsNull();
        assertThat(active).hasSize(1);
        assertThat(active.get(0).getDepartmentId()).isEqualTo(deptB.getId());

        getJson("/api/admin/departments/" + deptA.getId() + "/hod-history", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].endedAt").isNotEmpty());

        assertThat(auditLogRepository.findTop200ByOrderByCreatedAtDesc())
                .anySatisfy(log -> {
                    assertThat(log.getAction()).isEqualTo("HOD_UNASSIGNED");
                    assertThat(log.getTargetId()).isEqualTo(deptA.getId().toString());
                });

        // Deactivating deptB closes its active HOD assignment and ends HOD scope access.
        postJson("/api/admin/departments/" + deptB.getId() + "/deactivate", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.hodUserId").doesNotExist());
        getJson("/api/hod/department", hodSession).andExpect(status().isForbidden());
    }

    @Test
    void reassigningMentorTakesEffectImmediatelyAndEnforcesOneClass() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession mentorBSession = login(mentorB.getUsername(), PASSWORD);

        // Moving mentor A to class B closes the old assignment.
        putJson("/api/admin/classes/" + classB.getId() + "/mentor",
                Map.of("mentorUserId", mentorA.getId()), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mentorUserId").value(mentorA.getId().toString()));

        getJson("/api/mentor/class", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(classB.getId().toString()));
        getJson("/api/mentor/classes/" + classA.getId(), mentorSession).andExpect(status().isForbidden());
        getJson("/api/mentor/classes/" + classB.getId(), mentorSession).andExpect(status().isOk());

        List<ClassMentorAssignment> active = mentorAssignmentRepository.findByEndedAtIsNull();
        assertThat(active).hasSize(1);
        getJson("/api/admin/classes/" + classA.getId() + "/mentor-assignments", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].endedAt").isNotEmpty());

        // Reassigning class B to mentor B leaves mentor A without a class.
        putJson("/api/admin/classes/" + classB.getId() + "/mentor",
                Map.of("mentorUserId", mentorB.getId()), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mentorUserId").value(mentorB.getId().toString()));

        getJson("/api/mentor/class", mentorSession).andExpect(status().isForbidden());
        getJson("/api/mentor/class", mentorBSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(classB.getId().toString()));
        assertThat(mentorAssignmentRepository.findByEndedAtIsNull()).hasSize(1);
        assertThat(mentorAssignmentRepository.findByClassSectionIdOrderByAssignedAtDesc(classB.getId())).hasSize(2);
        assertThat(auditLogRepository.findTop200ByOrderByCreatedAtDesc())
                .anySatisfy(log -> {
                    assertThat(log.getAction()).isEqualTo("MENTOR_UNASSIGNED");
                    assertThat(log.getTargetId()).isEqualTo(classA.getId().toString());
                });
    }
}
