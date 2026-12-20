package com.ccmms.students;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.audit.AuditLog;
import com.ccmms.classmanagement.ClassMentorAssignment;
import com.ccmms.classmanagement.ClassSection;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.Role;
import com.ccmms.institution.AcademicYear;
import com.ccmms.institution.Batch;
import com.ccmms.institution.Branch;
import com.ccmms.institution.Department;
import com.ccmms.institution.HodDepartmentAssignment;
import com.ccmms.institution.Semester;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

class Phase2StudentTest extends IntegrationTestSupport {

    private static final String PASSWORD = "ValidPass123!";

    private AppUser admin;
    private AppUser hodA;
    private AppUser mentorA;
    private Department deptA;
    private Department deptB;
    private ClassSection classA;
    private ClassSection classA2;
    private ClassSection classB;

    @BeforeEach
    void setUp() {
        admin = createUserEntity(unique("admin"), PASSWORD, Role.ADMIN, false);
        hodA = createUserEntity(unique("hoda"), PASSWORD, Role.HOD, false);
        mentorA = createUserEntity(unique("mentora"), PASSWORD, Role.CLASS_MENTOR, false);

        deptA = saveDepartment("CS");
        deptB = saveDepartment("EC");
        Branch branchA = saveBranch(deptA, "CSE");
        Branch branchB = saveBranch(deptB, "ECE");
        AcademicYear year = saveAcademicYear("2026-2027");
        Semester sem3 = saveSemester(year, 3);
        Semester sem4 = saveSemester(year, 4);
        Batch batch = saveBatch("2026-2030");
        var sectionA = saveSection(branchA, 2, "A");
        var sectionB = saveSection(branchB, 2, "A");
        classA = saveClass(sectionA, sem3, batch, "CSE Year 2 Sem 3 A");
        classA2 = saveClass(sectionA, sem4, batch, "CSE Year 2 Sem 4 A");
        classB = saveClass(sectionB, sem3, batch, "ECE Year 2 Sem 3 A");

        hodAssignmentRepository.saveAndFlush(new HodDepartmentAssignment(deptA.getId(), hodA.getId(), admin.getId()));
        mentorAssignmentRepository.saveAndFlush(new ClassMentorAssignment(classA.getId(), mentorA.getId(), admin.getId()));
    }

    @Test
    void onlyAdminCanCreateStudentsAndMentorOrHodAreRejected() throws Exception {
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);
        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);

        Map<String, Object> body = Map.of(
                "username", unique("stu"),
                "admissionNumber", "ADM-2026-001",
                "fullName", "Aarav Sharma",
                "classSectionId", classA.getId().toString(),
                "rollNumber", "26CS001");

        postJson("/api/admin/students", body, mentorSession).andExpect(status().isForbidden());
        postJson("/api/admin/students", body, hodSession).andExpect(status().isForbidden());
        postJsonNoSession("/api/admin/students", body).andExpect(status().isUnauthorized());
    }

    @Test
    void adminCreateEditTransitionEnrollmentAndStudentSelfServicePreserveHistory() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);
        String studentUsername = unique("student");

        MvcResult createResult = postJson("/api/admin/students", Map.ofEntries(
                        Map.entry("username", studentUsername),
                        Map.entry("admissionNumber", "adm-2026-010"),
                        Map.entry("fullName", "Ananya Verma"),
                        Map.entry("classSectionId", classA.getId().toString()),
                        Map.entry("rollNumber", "26cs010"),
                        Map.entry("dateOfBirth", "2008-05-12"),
                        Map.entry("gender", "Female"),
                        Map.entry("phone", "9876543210"),
                        Map.entry("email", "ananya.verma@example.test"),
                        Map.entry("address", "12 Hostel Block B"),
                        Map.entry("guardianName", "Rakesh Verma"),
                        Map.entry("guardianRelationship", "Father"),
                        Map.entry("guardianPhone", "9876500001")), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.student.admissionNumber").value("ADM-2026-010"))
                .andExpect(jsonPath("$.student.currentEnrollment.rollNumber").value("26CS010"))
                .andExpect(jsonPath("$.student.guardians[0].name").value("Rakesh Verma"))
                .andReturn();

        JsonNode createdNode = readJson(createResult);
        String studentId = createdNode.get("student").get("id").asText();
        String tempPassword = createdNode.get("temporaryPassword").asText();
        assertThat(tempPassword).hasSizeGreaterThanOrEqualTo(10);

        // Update personal & guardian details (audited).
        patchJson("/api/admin/students/" + studentId, Map.of(
                        "fullName", "Ananya K. Verma",
                        "dateOfBirth", "2008-05-12",
                        "gender", "Female",
                        "phone", "9876543299",
                        "email", "ananya.k@example.test",
                        "address", "14 Hostel Block B",
                        "guardianName", "Rakesh Verma",
                        "guardianRelationship", "Father",
                        "guardianPhone", "9876500002"), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ananya K. Verma"))
                .andExpect(jsonPath("$.phone").value("9876543299"));

        // Move student to Semester 4 (D-05): old enrollment closes, new one becomes active.
        postJson("/api/admin/students/" + studentId + "/enrollments", Map.of(
                        "classSectionId", classA2.getId().toString(),
                        "rollNumber", "26CS010-S4",
                        "reason", "Promoted to Semester 4"), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentEnrollment.classSectionId").value(classA2.getId().toString()))
                .andExpect(jsonPath("$.currentEnrollment.rollNumber").value("26CS010-S4"))
                .andExpect(jsonPath("$.enrollments.length()").value(2))
                .andExpect(jsonPath("$.enrollments[0].endedAt").doesNotExist())
                .andExpect(jsonPath("$.enrollments[1].endedAt").isNotEmpty())
                .andExpect(jsonPath("$.enrollments[1].endReason").value("Promoted to Semester 4"));

        List<StudentEnrollment> history = studentEnrollmentRepository
                .findByStudentIdOrderByStartedAtDesc(UUID.fromString(studentId));
        assertThat(history).hasSize(2);
        assertThat(history.get(1).getClassSectionId()).isEqualTo(classA.getId());
        assertThat(history.get(1).getRollNumber()).isEqualTo("26CS010");

        // Old roll number in Class A is now free for another student.
        assertThat(studentEnrollmentRepository
                .existsByClassSectionIdAndRollNumberIgnoreCaseAndEndedAtIsNull(classA.getId(), "26CS010"))
                .isFalse();

        // Student logs in with temporary password, changes it, and views read-only own profile.
        MockHttpSession studentSession = login(studentUsername, tempPassword);
        getJson("/api/student/me/profile", studentSession).andExpect(status().isForbidden());
        postJson("/api/auth/change-password",
                Map.of("currentPassword", tempPassword, "newPassword", "StudentPass123!"), studentSession)
                .andExpect(status().isNoContent());

        getJson("/api/student/me/profile", studentSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admissionNumber").value("ADM-2026-010"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.currentEnrollment.rollNumber").value("26CS010-S4"))
                .andExpect(jsonPath("$.enrollments.length()").value(2));

        // Deactivation immediately blocks student session.
        postJson("/api/admin/students/" + studentId + "/deactivate", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        getJson("/api/student/me/profile", studentSession).andExpect(status().isUnauthorized());

        List<AuditLog> logs = auditLogRepository.findTop200ByOrderByCreatedAtDesc();
        assertThat(logs).extracting(AuditLog::getAction).contains(
                "STUDENT_CREATED", "STUDENT_PROFILE_UPDATED", "ENROLLMENT_TRANSITIONED", "STUDENT_DEACTIVATED");
        assertThat(logs).allSatisfy(log -> {
            if (log.getAfterState() != null) {
                assertThat(log.getAfterState()).doesNotContain(tempPassword);
            }
        });
    }

    @Test
    void mentorAndHodAreStrictlyScopedAndDirectoryExcludesSensitiveFields() throws Exception {
        MockHttpSession adminSession = login(admin.getUsername(), PASSWORD);

        String stuAId = readJson(postJson("/api/admin/students", Map.of(
                        "username", unique("stua"),
                        "admissionNumber", "ADM-A-001",
                        "fullName", "Student Alpha",
                        "classSectionId", classA.getId().toString(),
                        "rollNumber", "01",
                        "phone", "9000011111",
                        "address", "Private Address A"), adminSession)
                .andExpect(status().isCreated())
                .andReturn()).get("student").get("id").asText();

        String stuBId = readJson(postJson("/api/admin/students", Map.of(
                        "username", unique("stub"),
                        "admissionNumber", "ADM-B-001",
                        "fullName", "Student Beta",
                        "classSectionId", classB.getId().toString(),
                        "rollNumber", "01",
                        "phone", "9000022222",
                        "address", "Private Address B"), adminSession)
                .andExpect(status().isCreated())
                .andReturn()).get("student").get("id").asText();

        MockHttpSession mentorSession = login(mentorA.getUsername(), PASSWORD);
        MockHttpSession hodSession = login(hodA.getUsername(), PASSWORD);

        // Mentor directory returns only Class A and omits sensitive fields like phone/address.
        getJson("/api/mentor/students", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(stuAId))
                .andExpect(jsonPath("$[0].phone").doesNotExist())
                .andExpect(jsonPath("$[0].address").doesNotExist());

        getJson("/api/mentor/students/" + stuAId, mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        getJson("/api/mentor/students/" + stuBId, mentorSession)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        // HOD directory returns only Dept A; tampered classB or stuBId is rejected.
        getJson("/api/hod/students", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(stuAId));
        getJson("/api/hod/students?classSectionId=" + classB.getId(), hodSession)
                .andExpect(status().isForbidden());
        getJson("/api/hod/students/" + stuAId, hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        getJson("/api/hod/students/" + stuBId, hodSession)
                .andExpect(status().isForbidden());
    }
}
