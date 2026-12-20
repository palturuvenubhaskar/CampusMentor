package com.ccmms.institution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ccmms.audit.AuditLog;
import com.ccmms.identity.AppUser;
import com.ccmms.identity.Role;
import com.ccmms.support.IntegrationTestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

class Phase1AdminSetupFlowTest extends IntegrationTestSupport {

    @Test
    void adminSetupJourneyWorksEndToEndAndWritesAuditRecords() throws Exception {
        String adminName = unique("admin");
        createUserEntity(adminName, "AdminPass123!", Role.ADMIN, false);
        MockHttpSession adminSession = login(adminName, "AdminPass123!");

        // 1. Create department
        MvcResult deptResult = postJson("/api/admin/departments",
                Map.of("code", "cse", "name", "Computer Science and Engineering"), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CSE"))
                .andReturn();
        JsonNode deptNode = readJson(deptResult);
        String deptId = deptNode.get("id").asText();

        postJson("/api/admin/departments",
                Map.of("code", "CSE", "name", "Duplicate"), adminSession)
                .andExpect(status().isConflict());

        // 2. Create the HOD account and assign the department
        String hodUsername = unique("hod");
        MvcResult hodResult = postJson("/api/admin/users", Map.of(
                        "username", hodUsername,
                        "fullName", "Dr. Meera Rao",
                        "email", "meera.rao@example.test",
                        "role", "HOD",
                        "employeeCode", "EMP-HOD-001",
                        "designation", "Associate Professor",
                        "departmentId", deptId,
                        "active", true), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("HOD"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(true))
                .andExpect(jsonPath("$.user.active").value(true))
                .andReturn();
        JsonNode hodNode = readJson(hodResult);
        String hodId = hodNode.get("user").get("id").asText();
        String hodTempPassword = hodNode.get("temporaryPassword").asText();
        assertThat(hodTempPassword).hasSizeGreaterThanOrEqualTo(10);

        postJson("/api/admin/users", Map.of(
                        "username", hodUsername,
                        "fullName", "Duplicate User",
                        "role", "HOD",
                        "employeeCode", "EMP-HOD-999",
                        "departmentId", deptId), adminSession)
                .andExpect(status().isConflict());
        postJson("/api/admin/users", Map.of(
                        "username", unique("admin2"),
                        "fullName", "Second Admin",
                        "role", "ADMIN",
                        "employeeCode", "EMP-ADM-002",
                        "departmentId", deptId), adminSession)
                .andExpect(status().isBadRequest());

        putJson("/api/admin/departments/" + deptId + "/hod",
                Map.of("hodUserId", hodId), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hodUserId").value(hodId))
                .andExpect(jsonPath("$.hodUsername").value(hodUsername));

        // 3. Add faculty (class mentor), edit, deactivate, reactivate
        String facultyUsername = unique("faculty");
        MvcResult facultyResult = postJson("/api/admin/users", Map.of(
                        "username", facultyUsername,
                        "fullName", "Prof. Arjun Nair",
                        "role", "CLASS_MENTOR",
                        "employeeCode", "EMP-FAC-001",
                        "designation", "Assistant Professor",
                        "departmentId", deptId), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("CLASS_MENTOR"))
                .andReturn();
        JsonNode facultyNode = readJson(facultyResult);
        String facultyId = facultyNode.get("user").get("id").asText();
        String facultyTempPassword = facultyNode.get("temporaryPassword").asText();

        patchJson("/api/admin/users/" + facultyId, Map.of(
                        "fullName", "Prof. Arjun K. Nair",
                        "email", "arjun.nair@example.test",
                        "employeeCode", "EMP-FAC-001",
                        "designation", "Assistant Professor",
                        "departmentId", deptId), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Prof. Arjun K. Nair"));
        postJson("/api/admin/users/" + facultyId + "/deactivate", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        postJson("/api/admin/users/" + facultyId + "/activate", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        // 4. Academic structure
        MvcResult yearResult = postJson("/api/admin/academic-years", Map.of(
                        "name", "2026-2027",
                        "startDate", "2026-06-01",
                        "endDate", "2027-05-31"), adminSession)
                .andExpect(status().isCreated())
                .andReturn();
        String yearId = readJson(yearResult).get("id").asText();
        postJson("/api/admin/academic-years", Map.of(
                        "name", "Bad Year",
                        "startDate", "2027-06-01",
                        "endDate", "2027-01-01"), adminSession)
                .andExpect(status().isBadRequest());
        postJson("/api/admin/academic-years", Map.of(
                        "name", "2026-2027",
                        "startDate", "2026-06-01",
                        "endDate", "2027-05-31"), adminSession)
                .andExpect(status().isConflict());

        MvcResult semesterResult = postJson("/api/admin/semesters",
                Map.of("academicYearId", yearId, "number", 3), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.academicYearName").value("2026-2027"))
                .andReturn();
        String semesterId = readJson(semesterResult).get("id").asText();
        postJson("/api/admin/semesters",
                Map.of("academicYearId", yearId, "number", 3), adminSession)
                .andExpect(status().isConflict());

        MvcResult branchResult = postJson("/api/admin/branches",
                Map.of("departmentId", deptId, "code", "cse", "name", "CSE"), adminSession)
                .andExpect(status().isCreated())
                .andReturn();
        String branchId = readJson(branchResult).get("id").asText();
        postJson("/api/admin/branches",
                Map.of("departmentId", deptId, "code", "CSE", "name", "Duplicate"), adminSession)
                .andExpect(status().isConflict());

        MvcResult batchResult = postJson("/api/admin/batches",
                Map.of("name", "2026-2030", "startYear", 2026, "endYear", 2030), adminSession)
                .andExpect(status().isCreated())
                .andReturn();
        String batchId = readJson(batchResult).get("id").asText();
        postJson("/api/admin/batches",
                Map.of("name", "Bad Batch", "startYear", 2030, "endYear", 2030), adminSession)
                .andExpect(status().isBadRequest());

        MvcResult sectionResult = postJson("/api/admin/sections",
                Map.of("branchId", branchId, "yearOfStudy", 2, "name", "A"), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayName").value("CSE · Year 2 · Section A"))
                .andReturn();
        String sectionId = readJson(sectionResult).get("id").asText();
        postJson("/api/admin/sections",
                Map.of("branchId", branchId, "yearOfStudy", 2, "name", "A"), adminSession)
                .andExpect(status().isConflict());

        postJson("/api/admin/subjects", Map.of(
                        "code", "CS301",
                        "name", "Data Structures",
                        "departmentId", deptId,
                        "credits", 3.0), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.credits").value(3.0));
        postJson("/api/admin/subjects", Map.of(
                        "code", "HUM101",
                        "name", "Professional Communication",
                        "credits", 2.0), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentId").doesNotExist());
        getJson("/api/admin/subjects", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("CS301"));

        // 5. Create class and assign class mentor
        MvcResult classResult = postJson("/api/admin/classes", Map.of(
                        "sectionId", sectionId,
                        "semesterId", semesterId,
                        "batchId", batchId,
                        "name", "CSE 2026-2030 · Year 2 · Sem 3 · Section A"), adminSession)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.departmentCode").value("CSE"))
                .andExpect(jsonPath("$.mentorUserId").doesNotExist())
                .andReturn();
        String classId = readJson(classResult).get("id").asText();

        putJson("/api/admin/classes/" + classId + "/mentor",
                Map.of("mentorUserId", hodId), adminSession)
                .andExpect(status().isBadRequest());
        putJson("/api/admin/classes/" + classId + "/mentor",
                Map.of("mentorUserId", facultyId), adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mentorUserId").value(facultyId))
                .andExpect(jsonPath("$.mentorUsername").value(facultyUsername));

        getJson("/api/admin/classes/" + classId + "/mentor-assignments", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].mentorUserId").value(facultyId));

        // 6. Audit trail covers access-control and setup changes; no passwords recorded
        getJson("/api/admin/audit-logs", adminSession)
                .andExpect(status().isOk());
        List<AuditLog> logs = auditLogRepository.findTop200ByOrderByCreatedAtDesc();
        assertThat(logs).extracting(AuditLog::getAction).contains(
                "DEPARTMENT_CREATED", "USER_CREATED", "HOD_ASSIGNED",
                "USER_UPDATED", "USER_DEACTIVATED", "USER_ACTIVATED",
                "ACADEMIC_YEAR_CREATED", "CLASS_CREATED", "MENTOR_ASSIGNED");
        assertThat(logs).allSatisfy(log -> {
            if (log.getBeforeState() != null) {
                assertThat(log.getBeforeState()).doesNotContainIgnoringCase("password");
            }
            if (log.getAfterState() != null) {
                assertThat(log.getAfterState()).doesNotContainIgnoringCase("password");
            }
        });
        assertThat(logs).filteredOn(log -> "HOD_ASSIGNED".equals(log.getAction()))
                .allSatisfy(log -> {
                    assertThat(log.getActorUsername()).isEqualTo(adminName);
                    assertThat(log.getBeforeState()).contains("hodUserId");
                    assertThat(log.getAfterState()).contains(hodId);
                });

        // 7. HOD signs in with temporary password, is forced to change it, then sees own department
        MockHttpSession hodSession = login(hodUsername, hodTempPassword);
        getJson("/api/auth/me", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
        getJson("/api/hod/department", hodSession)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Password change required"));
        postJson("/api/auth/change-password",
                Map.of("currentPassword", hodTempPassword, "newPassword", "HodNewPass123!"), hodSession)
                .andExpect(status().isNoContent());
        getJson("/api/hod/department", hodSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departmentCode").value("CSE"))
                .andExpect(jsonPath("$.classes.length()").value(1))
                .andExpect(jsonPath("$.classes[0].id").value(classId))
                .andExpect(jsonPath("$.faculty.length()").value(2));

        // 8. Mentor signs in with temporary password, changes it, and sees assigned class
        MockHttpSession mentorSession = login(facultyUsername, facultyTempPassword);
        postJson("/api/auth/change-password",
                Map.of("currentPassword", facultyTempPassword, "newPassword", "MentorNewPass123!"), mentorSession)
                .andExpect(status().isNoContent());
        getJson("/api/mentor/class", mentorSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(classId))
                .andExpect(jsonPath("$.name").value("CSE 2026-2030 · Year 2 · Sem 3 · Section A"))
                .andExpect(jsonPath("$.semesterNumber").value(3));

        // 9. Deactivating the mentor ends access and closes the active assignment immediately
        postJson("/api/admin/users/" + facultyId + "/deactivate", null, adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        getJson("/api/mentor/class", mentorSession).andExpect(status().isUnauthorized());
        getJson("/api/admin/classes/" + classId + "/mentor-assignments", adminSession)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].endedAt").isNotEmpty())
                .andExpect(jsonPath("$[0].endReason").value("Account deactivated"));
    }
}
